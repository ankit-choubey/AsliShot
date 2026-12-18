"""Reference-plane residuals, scoped to selected object and claim."""
import numpy as np
from .tracking import homography, spread


def geometry_summary(src, dst, matrix, threshold_px=2.0):
    src, dst = np.asarray(src, float), np.asarray(dst, float)
    if src.shape != dst.shape or src.ndim != 2 or src.shape[1] != 2 or not len(src):
        return None
    homogeneous = np.column_stack((src, np.ones(len(src)))) @ np.asarray(matrix).T
    if not np.isfinite(homogeneous).all() or np.any(np.abs(homogeneous[:,2]) < 1e-9):
        return None
    residual = np.linalg.norm(homogeneous[:,:2] / homogeneous[:,2,None] - dst, axis=1)
    flow = np.linalg.norm(dst-src, axis=1)
    if not np.isfinite(residual).all() or not np.isfinite(flow).all():
        return None
    med = float(np.median(flow))
    median = float(np.median(residual))
    return {"n": len(src), "median_residual_px": median, "p90_residual_px": float(np.quantile(residual,.9)),
            "within_threshold_fraction": float((residual <= threshold_px).mean()), "median_flow_px": med,
            "normalized_residual": median / max(med, 1e-6)}


def compare_local_geometry(ref_fit0, ref_fit1, ref_val0, ref_val1, claim0, claim1, min_flow=12., threshold_px=2.):
    if len(ref_val0) < 8 or len(claim0) < 12:
        return {"state": "INCONCLUSIVE", "reason": "TOO_FEW_HELDOUT_POINTS"}
    if not spread(ref_fit0) or not spread(ref_val0) or not spread(claim0):
        return {"state": "INCONCLUSIVE", "reason": "INSUFFICIENT_SPREAD"}
    matrix, ok = homography(ref_fit0, ref_fit1, minimum=12, threshold_px=threshold_px)
    if matrix is None or ok.mean() < .8 or not spread(np.asarray(ref_fit0)[ok]):
        return {"state": "INCONCLUSIVE", "reason": "UNRELIABLE_REFERENCE_PLANE"}
    reference = geometry_summary(ref_val0, ref_val1, matrix, threshold_px)
    claim = geometry_summary(claim0, claim1, matrix, threshold_px)
    if not reference or not claim or min(reference["median_flow_px"], claim["median_flow_px"]) < min_flow:
        return {"state": "INCONCLUSIVE", "reason": "INADEQUATE_GEOMETRY"}
    if reference["median_residual_px"] > threshold_px:
        return {"state": "INCONCLUSIVE", "reason": "HELDOUT_REFERENCE_ERROR", "reference": reference}
    return {"state": "MEASURED_DESCRIPTION", "reference": reference, "claim": claim,
            "median_residual_delta_px": claim["median_residual_px"] - reference["median_residual_px"],
            "normalized_delta": claim["normalized_residual"] - reference["normalized_residual"]}


def split_reference(src, dst):
    """Deterministic spatial interleave; never fit using held-out reference points."""
    src, dst = np.asarray(src), np.asarray(dst)
    order = np.lexsort((src[:,0], src[:,1]))
    validation = order[1::3]
    fit = np.delete(order, np.arange(1,len(order),3))
    return src[fit], dst[fit], src[validation], dst[validation]
