"""Reference-plane residuals, scoped to selected object and claim."""
import numpy as np
from .tracking import homography, spread


def project(src, matrix):
    homogeneous = np.column_stack((src, np.ones(len(src)))) @ np.asarray(matrix).T
    if not np.isfinite(homogeneous).all() or np.any(np.abs(homogeneous[:,2]) < 1e-9):
        return None
    return homogeneous[:,:2] / homogeneous[:,2,None]


def geometry_summary(src, dst, matrix, threshold_px=2.0):
    src, dst = np.asarray(src, float), np.asarray(dst, float)
    if src.shape != dst.shape or src.ndim != 2 or src.shape[1] != 2 or not len(src):
        return None
    projected = project(src, matrix)
    if projected is None:
        return None
    residual = np.linalg.norm(projected - dst, axis=1)
    flow = np.linalg.norm(dst-src, axis=1)
    if not np.isfinite(residual).all() or not np.isfinite(flow).all():
        return None
    med = float(np.median(flow))
    median = float(np.median(residual))
    return {"n": len(src), "median_residual_px": median, "p90_residual_px": float(np.quantile(residual,.9)),
            "within_threshold_fraction": float((residual <= threshold_px).mean()), "median_flow_px": med,
            "normalized_residual": median / max(med, 1e-6)}


def validation_positions(count, fold):
    """At the 20-point minimum retain 12 fit and eight held-out points."""
    if 20 <= count < 24:
        return (np.arange(8) * count // 8 + fold) % count
    return np.arange(fold, count, 3)


def affine_reference(src, dst, minimum=12, threshold_px=2.0):
    """Fit a bounded local affine reference with the same inlier requirement."""
    src, dst = np.asarray(src, float), np.asarray(dst, float)
    if len(src) < minimum or not spread(src) or not spread(dst):
        return None, None

    def fit(a, b):
        center = a.mean(axis=0)
        centered = a - center
        design = centered.T @ centered
        if np.linalg.det(design) <= 1e-9:
            return None
        linear = np.linalg.solve(design, centered.T @ (b - b.mean(axis=0))).T
        matrix = np.eye(3)
        matrix[:2,:2] = linear
        matrix[:2,2] = b.mean(axis=0) - linear @ center
        return matrix if np.isfinite(matrix).all() and abs(np.linalg.det(linear)) > 1e-9 else None

    matrix = fit(src, dst)
    if matrix is None:
        return None, None
    inliers = np.linalg.norm(project(src, matrix) - dst, axis=1) <= threshold_px
    if inliers.mean() < .8 or not spread(src[inliers]):
        return None, None
    matrix = fit(src[inliers], dst[inliers])
    if matrix is None:
        return None, None
    return matrix, np.linalg.norm(project(src, matrix) - dst, axis=1) <= threshold_px


def _compare_model(ref_fit0, ref_fit1, ref_val0, ref_val1, claim0, claim1,
                   min_flow, threshold_px, estimator, model):
    matrix, ok = estimator(ref_fit0, ref_fit1, minimum=12, threshold_px=threshold_px)
    if matrix is None or ok.mean() < .8 or not spread(np.asarray(ref_fit0)[ok]):
        return {"state": "INCONCLUSIVE", "reason": "UNRELIABLE_REFERENCE_PLANE"}
    reference = geometry_summary(ref_val0, ref_val1, matrix, threshold_px)
    claim = geometry_summary(claim0, claim1, matrix, threshold_px)
    if not reference or not claim or min(reference["median_flow_px"], claim["median_flow_px"]) < min_flow:
        return {"state": "INCONCLUSIVE", "reason": "INADEQUATE_GEOMETRY"}
    if reference["median_residual_px"] > threshold_px:
        return {"state": "INCONCLUSIVE", "reason": "HELDOUT_REFERENCE_ERROR", "reference": reference}
    if model == "LOCAL_AFFINE" and reference["p90_residual_px"] > threshold_px:
        return {"state": "INCONCLUSIVE", "reason": "HELDOUT_REFERENCE_ERROR", "reference": reference}
    src = np.concatenate((ref_fit0, ref_val0))
    dst = np.concatenate((ref_fit1, ref_val1))
    order = np.lexsort((src[:,0], src[:,1]))
    primary = project(claim0, matrix)
    for fold in (0, 2):
        positions = validation_positions(len(order), fold)
        heldout = order[positions]
        refit = np.delete(order, positions)
        alternate, inliers = estimator(src[refit], dst[refit], minimum=12, threshold_px=threshold_px)
        if alternate is None or inliers.mean() < .8 or not spread(src[refit][inliers]):
            return {"state": "INCONCLUSIVE", "reason": "REFERENCE_PROJECTION_UNSTABLE", "reference": reference}
        alternate_validation = geometry_summary(src[heldout], dst[heldout], alternate, threshold_px)
        alternate_claim = project(claim0, alternate)
        if (alternate_validation is None or alternate_validation["median_residual_px"] > threshold_px
                or (model == "LOCAL_AFFINE" and alternate_validation["p90_residual_px"] > threshold_px)
                or alternate_claim is None or np.median(np.linalg.norm(alternate_claim-primary, axis=1)) > threshold_px):
            return {"state": "INCONCLUSIVE", "reason": "REFERENCE_PROJECTION_UNSTABLE", "reference": reference}
    return {"state": "MEASURED_DESCRIPTION", "reference": reference, "claim": claim,
            "reference_projection_model": model,
            "median_residual_delta_px": claim["median_residual_px"] - reference["median_residual_px"],
            "normalized_delta": claim["normalized_residual"] - reference["normalized_residual"]}


def compare_local_geometry(ref_fit0, ref_fit1, ref_val0, ref_val1, claim0, claim1, min_flow=12., threshold_px=2.):
    if len(ref_val0) < 8 or len(claim0) < 12:
        return {"state": "INCONCLUSIVE", "reason": "TOO_FEW_HELDOUT_POINTS"}
    if not spread(ref_fit0) or not spread(ref_val0) or not spread(claim0):
        return {"state": "INCONCLUSIVE", "reason": "INSUFFICIENT_SPREAD"}
    args = (ref_fit0, ref_fit1, ref_val0, ref_val1, claim0, claim1, min_flow, threshold_px)
    primary = _compare_model(*args, homography, "HOMOGRAPHY")
    if primary.get("reason") != "REFERENCE_PROJECTION_UNSTABLE":
        return primary

    # An affine approximation has fewer degrees of freedom, but is appropriate
    # only in a limited neighborhood of the reference, with independently
    # held-out validation and stable predictions at the actual claim points.
    reference = np.concatenate((ref_fit0, ref_val0))
    radius = np.linalg.norm(np.ptp(reference, axis=0))
    if np.max(np.linalg.norm(claim0-reference.mean(axis=0), axis=1)) > 2*radius:
        return primary
    alternate = _compare_model(*args, affine_reference, "LOCAL_AFFINE")
    return alternate if alternate["state"] == "MEASURED_DESCRIPTION" else primary


def split_reference(src, dst):
    """Deterministic spatial interleave; never fit using held-out reference points."""
    src, dst = np.asarray(src), np.asarray(dst)
    order = np.lexsort((src[:,0], src[:,1]))
    positions = validation_positions(len(order), 1)
    validation = order[positions]
    fit = np.delete(order, positions)
    return src[fit], dst[fit], src[validation], dst[validation]
