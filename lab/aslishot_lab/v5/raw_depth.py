"""Portable ARCore raw depth diagnostics on a caller-aligned native raster."""
from dataclasses import dataclass

import numpy as np


@dataclass(frozen=True)
class DepthSummary:
    reason: str
    target_pixels: int = 0
    accepted_pixels: int = 0
    median_mm: float | None = None


def summarize(
    width: int, height: int, depth_le: bytes, confidence: bytes, target: bytes,
    frame_ns: int, depth_ns: int, confidence_ns: int, previous_depth_ns: int | None,
    min_confidence: int, min_samples: int, min_coverage: float,
) -> DepthSummary:
    count = width * height
    if width <= 0 or height <= 0 or count > 1_048_576:
        raise ValueError("Invalid depth raster size")
    if len(depth_le) != 2*count or len(confidence) != count or len(target) != count:
        raise ValueError("Depth raster size mismatch")
    if not (1 <= min_confidence <= 255 and min_samples > 0 and 0 < min_coverage <= 1):
        raise ValueError("Invalid depth thresholds")
    if (
        frame_ns <= 0 or frame_ns != depth_ns or depth_ns != confidence_ns
        or (previous_depth_ns is not None and depth_ns <= previous_depth_ns)
    ):
        return DepthSummary("DEPTH_NOT_FRESH_OR_ALIGNED")
    mask = np.frombuffer(target, dtype=np.uint8)
    if np.any((mask != 0) & (mask != 255)):
        raise ValueError("Target mask must be binary")
    inside = mask != 0
    target_pixels = int(inside.sum())
    if not target_pixels:
        return DepthSummary("EMPTY_TARGET")
    depth = np.frombuffer(depth_le, dtype="<u2")
    selected = depth[inside & (depth != 0) & (np.frombuffer(confidence, dtype=np.uint8) >= min_confidence)]
    accepted = len(selected)
    if accepted < min_samples or accepted/target_pixels < min_coverage:
        return DepthSummary("INSUFFICIENT_DEPTH", target_pixels, accepted)
    return DepthSummary("DEPTH_MEASURED", target_pixels, accepted, float(np.median(selected)))
