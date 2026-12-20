"""Evaluate an advisory anomaly baseline on frozen, group-separated descriptors."""
from dataclasses import dataclass
import hashlib
import math
from pathlib import Path

import numpy as np

from ..schema import MAX_JSON_BYTES, read_json, safe_relative, strict_json
from .anomaly import nearest_normal_distance

MAX_CORPUS_BYTES = 64 * 1024 * 1024


@dataclass(frozen=True)
class Example:
    item_id: str
    group: str
    split: str
    label: str
    descriptors: np.ndarray


def load_manifest(path: Path) -> list[Example]:
    """Load one versioned descriptor corpus and check provenance and split isolation."""
    document = read_json(path)
    if not isinstance(document, dict) or set(document) != {"extractor", "revision", "license", "examples"}:
        raise ValueError("Invalid anomaly manifest")
    if any(not isinstance(document[key], str) or not document[key].strip() for key in ("extractor", "revision", "license")):
        raise ValueError("Missing descriptor provenance")
    rows = document["examples"]
    if not isinstance(rows, list) or not 1 <= len(rows) <= 1000:
        raise ValueError("Invalid manifest size")
    examples = []
    ids = set()
    groups = {}
    seen_digests = set()
    root = path.resolve().parent
    bytes_loaded = 0
    for row in rows:
        if not isinstance(row, dict) or set(row) != {"item_id", "group", "split", "label", "path", "sha256", "source"}:
            raise ValueError("Invalid anomaly example")
        if any(not isinstance(value, str) or not value.strip() for value in row.values()):
            raise ValueError("Missing example identity or provenance")
        item_id, group, split, label = (row[key] for key in ("item_id", "group", "split", "label"))
        if item_id in ids or split not in ("reference", "heldout") or label not in ("NORMAL", "ANOMALY"):
            raise ValueError("Invalid item identity, split or label")
        if split == "reference" and label != "NORMAL":
            raise ValueError("Reference examples must be normal")
        if groups.setdefault(group, split) != split:
            raise ValueError("Object group crosses splits")
        ids.add(item_id)
        file = (root / safe_relative(row["path"])).resolve()
        if not file.is_relative_to(root) or not file.is_file():
            raise ValueError("Invalid descriptor path")
        with file.open("rb") as stream:
            raw = stream.read(MAX_JSON_BYTES + 1)
        bytes_loaded += len(raw)
        if bytes_loaded > MAX_CORPUS_BYTES:
            raise ValueError("Descriptor corpus exceeds size limit")
        digest = hashlib.sha256(raw).hexdigest()
        if len(raw) > MAX_JSON_BYTES or digest != row["sha256"] or digest in seen_digests:
            raise ValueError("Invalid or repeated descriptor artifact")
        seen_digests.add(digest)
        examples.append(Example(item_id, group, split, label, np.asarray(strict_json(raw), dtype=np.float32)))
    return examples


def evaluate(path: Path, *, threshold: float) -> dict:
    """Evaluate a caller-supplied threshold without fitting on held-out examples."""
    if not math.isfinite(threshold) or not 0 <= threshold <= 2:
        raise ValueError("Invalid frozen threshold")
    examples = load_manifest(path)
    reference = [item.descriptors for item in examples if item.split == "reference"]
    heldout = [item for item in examples if item.split == "heldout"]
    if not reference or {item.label for item in heldout} != {"NORMAL", "ANOMALY"}:
        raise ValueError("Require normal reference and both held-out labels")
    if any(descriptors.ndim != 2 for descriptors in reference) or sum(len(x) for x in reference) > 16384:
        raise ValueError("Invalid normal reference memory")
    memory = np.concatenate(reference)
    nearest_normal_distance(memory, memory[:1])
    counts = {"true_positive": 0, "false_positive": 0, "true_negative": 0, "false_negative": 0, "unavailable": 0}
    results = []
    for item in heldout:
        try:
            score = float(nearest_normal_distance(memory, item.descriptors).max())
        except ValueError:
            score = None
        if score is None:
            counts["unavailable"] += 1
        else:
            actual = item.label == "ANOMALY"
            flagged = score >= threshold
            count_key = ("true_" if actual == flagged else "false_") + ("positive" if flagged else "negative")
            counts[count_key] += 1
        results.append({"item_id": item.item_id, "label": item.label, "score": score})
    return {"frozen_threshold": threshold, "attempted": len(heldout), "counts": counts, "results": results}
