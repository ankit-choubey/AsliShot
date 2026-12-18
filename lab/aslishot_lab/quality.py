"""Quality metrics in unsigned Y code units, per region."""
import cv2
import numpy as np


def quality_metrics(y: np.ndarray, mask: np.ndarray) -> dict:
    if y.ndim != 2 or y.dtype != np.uint8 or y.shape != mask.shape:
        raise ValueError("expected 8-bit Y and matching mask")
    region = mask > 0
    count = int(region.sum())
    if not count:
        return {"valid": False, "pixels": 0, "glare_fraction":0.0,"dark_fraction":0.0,"valid_fraction":0.0,"laplacian_variance":None,"reason": "EMPTY_REGION"}
    inner = cv2.erode(region.astype(np.uint8), np.ones((3, 3), np.uint8),
                      borderType=cv2.BORDER_CONSTANT, borderValue=1).astype(bool)
    valid = inner & (y > 10) & (y < 250)
    laplacian = cv2.Laplacian(y, cv2.CV_64F, ksize=1, borderType=cv2.BORDER_REFLECT_101)
    return {"valid": bool(valid.any()), "pixels": count,
            "glare_fraction": float((y[region] >= 250).mean()),
            "dark_fraction": float((y[region] <= 10).mean()),
            "valid_fraction": float(valid.sum() / count),
            "laplacian_variance": float(laplacian[valid].var()) if valid.any() else None}


def quality_reasons(metrics: dict, config: dict) -> list[str]:
    if not metrics["valid"]:
        return [metrics.get("reason", "NO_VALID_PIXELS")]
    reasons = []
    if metrics["pixels"] < config["min_roi_pixels"]:
        reasons.append("ROI_TOO_SMALL")
    if metrics["glare_fraction"] > config["max_glare_fraction"]:
        reasons.append("GLARE")
    if metrics["dark_fraction"] > config["max_dark_fraction"]:
        reasons.append("DARK")
    if metrics["valid_fraction"] < config["min_valid_fraction"]:
        reasons.append("LOW_VALID_COVERAGE")
    if metrics["laplacian_variance"] < config["blur_laplacian_min"]:
        reasons.append("BLUR")
    return reasons
