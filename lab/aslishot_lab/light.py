"""Claim-local controlled light response from registered, stable slot medians."""
import numpy as np


def slot_median(images: list[np.ndarray], valid_masks: list[np.ndarray]) -> tuple[np.ndarray, np.ndarray]:
    if len(images) < 2 or len(images) != len(valid_masks):
        raise ValueError("at least two paired images required")
    values = np.asarray(images, dtype=np.float32)
    masks = np.asarray(valid_masks, dtype=bool)
    if values.ndim != 3 or values.shape != masks.shape:
        raise ValueError("slot shape mismatch")
    return np.median(values, axis=0), masks.all(axis=0)


def light_maps(slot_images, states, mask, registration_masks=None, eps=8.0):
    values = np.asarray(slot_images, dtype=np.float64)
    bits = np.asarray(states)
    region = np.asarray(mask, dtype=bool)
    if values.ndim != 3 or values.shape[1:] != region.shape or bits.shape != (len(values),):
        raise ValueError("light input shape mismatch")
    if not np.isin(bits, (0, 1)).all() or (bits == 0).sum() < 2 or (bits == 1).sum() < 2:
        return None, "INSUFFICIENT_STABLE_SLOTS"
    transitions = np.diff(bits.astype(int))
    if not (np.any(transitions == 1) and np.any(transitions == -1)):
        return None, "INSUFFICIENT_TRANSITIONS"
    valid = region & np.isfinite(values).all(axis=0) & (values.min(axis=0) > 10) & (values.max(axis=0) < 250)
    if registration_masks is not None:
        registration = np.asarray(registration_masks, dtype=bool)
        if registration.shape != values.shape:
            raise ValueError("registration shape mismatch")
        valid &= registration.all(axis=0)
    count = int(valid.sum())
    if count < 12:
        return None, "INSUFFICIENT_PIXELS"
    off = np.median(values[bits == 0], axis=0)
    on = np.median(values[bits == 1], axis=0)
    difference = on - off
    ratio = difference / np.maximum(off, eps)
    brightness = np.median(values[:, valid], axis=1)
    off_brightness = brightness[bits == 0]
    on_brightness = brightness[bits == 1]
    baseline = float(np.median(off_brightness))
    delta = float(np.median(on_brightness) - baseline)
    noise = float(1.4826 * np.median(np.abs(off_brightness - baseline)))
    correlation = None if np.std(brightness) < 1e-6 else float(np.corrcoef(brightness, bits)[0, 1])
    if correlation is not None:
        correlation = max(-1.0, min(1.0, correlation))
    transition_changes = np.diff(brightness)[transitions != 0] * transitions[transitions != 0]
    metrics = {"coverage": count / max(int(region.sum()), 1), "correlation": correlation,
               "delta_code": delta, "relative_change": delta / max(baseline, eps),
               "pixel_relative_median": float(np.median(ratio[valid])), "noise_code": noise,
               "snr_proxy": abs(delta) / max(noise, 1.0), "valid_pixels": count,
               "transition_count": int(len(transition_changes)),
               "transition_positive_fraction": float(np.mean(transition_changes > 0))}
    return {"metrics": metrics, "difference": np.where(valid, difference, np.nan),
            "ratio": np.where(valid, ratio, np.nan), "valid_mask": valid}, None


def compare_reference(claim_result, reference_result):
    if claim_result is None or reference_result is None:
        return {"state": "INCONCLUSIVE", "reason": "NO_VALID_COMPARABLE_REFERENCE"}
    claim = claim_result["metrics"]
    reference = reference_result["metrics"]
    return {"state": "MEASURED_DESCRIPTION", "relative_response_delta": claim["pixel_relative_median"] - reference["pixel_relative_median"],
            "claim_coverage": claim["coverage"], "reference_coverage": reference["coverage"]}
