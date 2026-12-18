"""Generate an explicitly synthetic planar or recessed-surface V4 replay."""
import argparse
import copy
import csv
import json
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

from aslishot_lab.schema import ROOT, read_json


def create_motion_fixture(destination: Path, recessed: bool) -> None:
    destination.mkdir(parents=True, exist_ok=True)
    if any(destination.iterdir()):
        raise FileExistsError("fixture destination must be empty")
    metadata = read_json(ROOT / "fixtures/synthetic-light-session.json")
    name = "recessed" if recessed else "planar"
    metadata["session_id"] = "11af5c9a-85aa-4a0d-9558-5985c10c74ab" if recessed else "4cd7f1f8-1e54-455e-b2bb-04d0dfbf7898"
    metadata["claim_id"] = f"synthetic-{name}"
    metadata["device"]["model"] = "synthetic-motion-fixture"
    base = np.random.default_rng(42).integers(55, 155, (192, 192), dtype=np.uint8)
    base = cv2.GaussianBlur(base, (3, 3), .6)
    claim = np.zeros_like(base)
    reference = np.zeros_like(base)
    claim[25:167, 20:65] = 255
    reference[25:167, 105:155] = 255
    obj = np.zeros_like(base)
    obj[15:177, 13:158] = 255
    for filename, image in (("obj.png", obj), ("claim.png", claim), ("ref.png", reference)):
        Image.fromarray(image).save(destination / filename)
    Image.fromarray(base).save(destination / "main.jpg")
    for frame in metadata["frames"]:
        Image.fromarray(base + (24 if frame["actual_torch"] else 0)).save(destination / frame["path"])

    # Orthogonal camera translation gives flow inversely proportional to depth.
    # The recessed left region has 3/4 the reference-plane displacement.
    y, x = np.indices(base.shape, dtype=np.float32)
    start_ns = 1_700_000_000
    metadata["motion_request"] = {"direction": "LEFT", "prompt_elapsed_ns": str(start_ns)}
    template = metadata["frames"][0]
    for index, displacement in enumerate((0, 1, 3, 6, 10, 14, 18, 21, 24)):
        local_displacement = displacement * .75 if recessed else displacement
        map_x = np.where(x < 90 + local_displacement, x - local_displacement, x - displacement)
        image = cv2.remap(base, map_x.astype(np.float32), y, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101)
        frame = copy.deepcopy(template)
        frame_id = f"f{len(metadata['frames'])}"
        timestamp = str(start_ns + index * 50_000_000)
        frame.update(frame_id=frame_id, path=f"{frame_id}.png", timestamp_ns=timestamp,
                     arrival_elapsed_ns=timestamp, phase="MOTION", pose=1)
        Image.fromarray(image).save(destination / frame["path"])
        metadata["frames"].append(frame)
    metadata["gyro_path"] = "gyro.csv"
    with (destination / "gyro.csv").open("w", newline="") as file:
        writer = csv.writer(file)
        writer.writerow(["timestamp_ns", "x", "y", "z", "accuracy", "source"])
        for timestamp in range(start_ns, start_ns + 400_000_001, 10_000_000):
            writer.writerow([timestamp, 0, 0, 0, 3, "GYROSCOPE"])
    # No accelerometer measurement is invented. Timing must remain inconclusive.
    (destination / "session.json").write_text(json.dumps(metadata, indent=2) + "\n")
    (destination / "fixture-provenance.json").write_text(json.dumps({
        "source": "SYNTHETIC_FIXTURE",
        "scenario": name,
        "reference_displacement_px": 24,
        "claim_displacement_px": 18 if recessed else 24,
        "torch_delta_y_code": 24,
        "gyro": "simulated translation without rotation",
        "accelerometer": "absent",
        "limitations": "Two-depth image warp with simplified illumination; no physical recording or dent label."
    }, indent=2) + "\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--scenario", choices=("planar", "recessed"), required=True)
    args = parser.parse_args()
    create_motion_fixture(args.out, recessed=args.scenario == "recessed")


if __name__ == "__main__":
    main()
