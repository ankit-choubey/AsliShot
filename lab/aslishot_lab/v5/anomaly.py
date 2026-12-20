"""Normal-reference patch baseline using bounded nearest cosine distance."""
import numpy as np


def _unit_rows(values) -> np.ndarray:
    rows = np.asarray(values, dtype=np.float32)
    if rows.ndim != 2 or not 0 < rows.shape[0] <= 16384 or not 0 < rows.shape[1] <= 2048:
        raise ValueError("Unsupported descriptor array shape")
    if not np.isfinite(rows).all():
        raise ValueError("Nonfinite descriptor")
    scale = np.max(np.abs(rows), axis=1, keepdims=True)
    if np.any(scale == 0):
        raise ValueError("Zero descriptor")
    rows = rows / scale
    return rows / np.linalg.norm(rows, axis=1, keepdims=True)


def nearest_normal_distance(normal_descriptors, inspected_descriptors) -> np.ndarray:
    """Return one uncalibrated distance per inspected patch in input order."""
    normal = _unit_rows(normal_descriptors)
    inspected = _unit_rows(inspected_descriptors)
    if normal.shape[1] != inspected.shape[1]:
        raise ValueError("Descriptor dimensions differ")
    scores = np.empty(len(inspected), dtype=np.float32)
    for start in range(0, len(inspected), 128):
        batch = inspected[start:start + 128]
        best = np.full(len(batch), -1, dtype=np.float32)
        for begin in range(0, len(normal), 1024):
            similarities = np.einsum("id,jd->ij", batch, normal[begin:begin + 1024], optimize=False)
            best = np.maximum(best, similarities.max(axis=1))
        scores[start:start + len(batch)] = 1 - np.clip(best, -1, 1)
    return scores
