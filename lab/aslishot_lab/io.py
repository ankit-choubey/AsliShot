"""Bounded loader for the exact V4 Lab export. Every lab run is replay."""
import csv
import hashlib
import math
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image, ImageOps

from .schema import read_json, safe_relative, timestamp_ns, validate

MAX_PIXELS = 4_194_304
MAX_FILE_BYTES = 32 * 1024 * 1024
MAX_SENSOR_ROWS = 20_000


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as file:
        for block in iter(lambda: file.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


@dataclass(frozen=True)
class SensorSample:
    timestamp_ns: int
    x: float
    y: float
    z: float
    accuracy: int
    source: str


@dataclass
class Session:
    root: Path
    metadata: dict
    masks: dict[str, np.ndarray]
    sensors: dict[str, list[SensorSample]]
    input_sha256: str

    @property
    def shape(self) -> tuple[int, int]:
        size = self.metadata["frame_size"]
        return size["height"], size["width"]

    def frame(self, frame: dict) -> np.ndarray:
        return read_gray(resolve(self.root, frame["path"]), self.shape)

    def main_gray(self) -> tuple[np.ndarray, int, int]:
        photo=self.metadata["main_photo"]
        if photo is None:
            raise ValueError("original image unavailable")
        with Image.open(resolve(self.root,photo["path"])) as image:
            if image.format!="JPEG" or image.width*image.height>40_000_000:
                raise ValueError("invalid original JPEG")
            upright=ImageOps.exif_transpose(image).convert("L")
            width,height=upright.size
            scale=min(1.0, (MAX_PIXELS/(width*height))**.5, 4096/max(width,height))
            if scale<1.0:
                upright=upright.resize((max(1,int(width*scale)),max(1,int(height*scale))),Image.Resampling.BILINEAR)
            return np.array(upright,dtype=np.uint8),width,height


def resolve(root: Path, relative: str) -> Path:
    safe = safe_relative(relative)
    candidate = root
    for part in safe.parts:
        candidate = candidate / part
        if candidate.is_symlink():
            raise ValueError(f"symlink forbidden: {relative}")
    if not candidate.is_file():
        raise ValueError(f"missing session file: {relative}")
    if not candidate.resolve().is_relative_to(root.resolve()):
        raise ValueError("session path escapes root")
    if candidate.stat().st_size > MAX_FILE_BYTES:
        raise ValueError(f"session file too large: {relative}")
    return candidate


def read_gray(path: Path, shape: tuple[int, int], *, binary: bool = False) -> np.ndarray:
    with Image.open(path) as image:
        if image.format != "PNG" or image.mode != "L" or image.size != (shape[1], shape[0]):
            raise ValueError(f"expected lossless upright 8-bit Y PNG, shape {shape}: {path.name}")
        pixels = np.array(image, dtype=np.uint8)
    if binary and not np.isin(pixels, (0, 255)).all():
        raise ValueError(f"non-binary mask: {path.name}")
    return pixels


def read_sensors(path: Path, allowed_sources: set[str]) -> list[SensorSample]:
    samples = []
    with path.open(encoding="utf-8", newline="") as file:
        reader = csv.DictReader(file)
        if reader.fieldnames != ["timestamp_ns", "x", "y", "z", "accuracy", "source"]:
            raise ValueError("invalid sensor CSV header")
        for row in reader:
            if len(samples) >= MAX_SENSOR_ROWS:
                raise ValueError("sensor row limit exceeded")
            if None in row or any(value is None for value in row.values()):
                raise ValueError("malformed sensor row")
            timestamp = timestamp_ns(row["timestamp_ns"])
            vector = tuple(float(row[k]) for k in ("x", "y", "z"))
            accuracy = int(row["accuracy"])
            source = row["source"]
            if not all(math.isfinite(v) for v in vector) or accuracy not in (-1, 0, 1, 2, 3) or source not in allowed_sources:
                raise ValueError("invalid sensor value or source")
            if samples and timestamp <= samples[-1].timestamp_ns:
                raise ValueError("sensor timestamps must be strictly increasing")
            if samples and source != samples[0].source:
                raise ValueError("mixed sensor source")
            samples.append(SensorSample(timestamp, *vector, accuracy, source))
    return samples


def _check_time(record: dict, keys: tuple[str, ...]) -> None:
    for key in keys:
        if record.get(key) is not None:
            timestamp_ns(record[key])


def load_session(root: Path) -> Session:
    root = root.resolve(strict=True)
    session_file = resolve(root, "session.json")
    data = read_json(session_file)
    validate("session", data)
    width, height = data["frame_size"]["width"], data["frame_size"]["height"]
    if width > 4096 or height > 4096 or width * height > MAX_PIXELS:
        raise ValueError("analysis dimensions exceed limit")
    shape = (height, width)
    frames = data["frames"]
    frame_ids = set()
    paths = {"session.json"}
    last = None
    for frame in frames:
        _check_time(frame, ("timestamp_ns", "arrival_elapsed_ns", "exposure_ns"))
        stamp = timestamp_ns(frame["timestamp_ns"])
        if frame["frame_id"] in frame_ids or frame["path"] in paths:
            raise ValueError("duplicate frame id or path")
        if last is not None and stamp <= last:
            raise ValueError("non-increasing frame timestamps")
        if frame["rotation_deg"] != 0:
            raise ValueError("exported Y frame must already be upright")
        paths.add(frame["path"])
        frame_ids.add(frame["frame_id"])
        last = stamp
        # Inspect header only here; actual decode happens when a frame is used.
        path = resolve(root, frame["path"])
        with Image.open(path) as image:
            if image.format != "PNG" or image.mode != "L" or image.size != (width, height):
                raise ValueError("invalid frame image format or dimensions")
    by_id = {frame["frame_id"]: frame for frame in frames}
    slots = set()
    for event in data["torch_events"]:
        _check_time(event, ("command_elapsed_ns", "future_completed_elapsed_ns"))
        if event["future_completed_elapsed_ns"] is not None and timestamp_ns(event["future_completed_elapsed_ns"]) < timestamp_ns(event["command_elapsed_ns"]):
            raise ValueError("torch completion precedes command")
        key = (event["pose"], event["slot"])
        if key in slots:
            raise ValueError("duplicate torch slot event")
        slots.add(key)
        stable = event["first_stable_frame_id"]
        if stable is not None and (stable not in by_id or (by_id[stable]["pose"], by_id[stable]["slot"]) != key):
            raise ValueError("stable frame does not belong to torch slot")
    if data["motion_request"] is not None:
        _check_time(data["motion_request"], ("prompt_elapsed_ns",))
    photo = data["main_photo"]
    if photo is not None:
        _check_time(photo, ("frame_timestamp_ns",))
        if photo["analysis_frame_id"] is not None and photo["analysis_frame_id"] not in frame_ids:
            raise ValueError("unknown original analysis frame")
        if photo["source"] != data["source"]:
            raise ValueError("original source differs from session")
        if photo["path"] in paths:
            raise ValueError("duplicate original path")
        original=resolve(root,photo["path"])
        with Image.open(original) as image:
            if image.format!="JPEG" or image.width*image.height>40_000_000:
                raise ValueError("invalid original JPEG")
        paths.add(photo["path"])
    masks = {}
    regions = data["region_set"]
    if regions is not None:
        if regions["anchor_frame_id"] not in frame_ids:
            raise ValueError("unknown anchor frame")
        for region in ("object", "claim", "reference", "background"):
            path = regions[f"{region}_mask"]
            if path is not None:
                if path in paths:
                    raise ValueError("duplicate image path")
                masks[region] = read_gray(resolve(root, path), shape, binary=True)
                paths.add(path)
        object_mask = masks["object"] > 0
        claim = masks["claim"] > 0
        if np.any(claim & ~object_mask):
            raise ValueError("claim mask exceeds object")
        if "reference" in masks:
            ref = masks["reference"] > 0
            if np.any(ref & (~object_mask | claim)):
                raise ValueError("reference overlaps claim or exceeds object")
        if "background" in masks and np.any((masks["background"] > 0) & object_mask):
            raise ValueError("background overlaps object")
    sensors = {}
    for key, sources in (("gyro", {"GYROSCOPE"}), ("accel", {"LINEAR_ACCELERATION", "ACCELEROMETER"})):
        path = data[f"{key}_path"]
        if path and path in paths:
            raise ValueError("duplicate sensor path")
        sensors[key] = read_sensors(resolve(root, path), sources) if path else []
        if path:
            paths.add(path)
    # Stable digest covers every consumed input, including exact original bytes.
    digest = hashlib.sha256()
    for path in sorted(paths):
        digest.update(path.encode("utf-8") + b"\0" + bytes.fromhex(sha256_file(resolve(root, path))))
    return Session(root, data, masks, sensors, digest.hexdigest())
