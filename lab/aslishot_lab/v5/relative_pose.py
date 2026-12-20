"""Calibrated two-view pose proposal with conservative geometry rejection."""
from dataclasses import dataclass

import cv2
import numpy as np


@dataclass(frozen=True)
class PoseProposal:
    reason: str
    rotation: np.ndarray | None = None
    translation_direction: np.ndarray | None = None
    inlier_indices: tuple[int, ...] = ()


def estimate_relative_pose(
    first, second, intrinsics, *, threshold_px: float = 1.0, min_parallax_deg: float = 1.0,
    min_inliers: int = 20,
) -> PoseProposal:
    """Estimate second-camera-from-first pose from undistorted pixel tracks."""
    a, b, k = (np.asarray(value, dtype=np.float64) for value in (first, second, intrinsics))
    if (
        a.ndim != 2 or a.shape[1] != 2 or b.shape != a.shape or k.shape != (3,3)
        or not all(np.isfinite(value).all() for value in (a,b,k))
        or not np.allclose(k[2], (0,0,1)) or not np.allclose(np.tril(k,-1), 0)
        or min(k[0,0], k[1,1]) <= 0
        or not np.isfinite(threshold_px) or threshold_px <= 0
        or not np.isfinite(min_parallax_deg) or not 0 < min_parallax_deg < 90
        or not 8 <= min_inliers <= 2048 or len(a) > 2048
    ):
        raise ValueError("Invalid pose inputs")
    if len(a) < min_inliers or any(len(np.unique(points, axis=0)) < min_inliers for points in (a,b)):
        return PoseProposal("INSUFFICIENT_TRACKS")

    try:
        essential, mask = cv2.findEssentialMat(a, b, k, method=cv2.RANSAC, prob=.999, threshold=threshold_px)
        if essential is None or essential.shape != (3,3) or mask is None:
            return PoseProposal("AMBIGUOUS_ESSENTIAL")
        essential_count = np.count_nonzero(mask)
        if essential_count < min_inliers:
            return PoseProposal("INSUFFICIENT_INLIERS")
        _, planar_mask = cv2.findHomography(a,b,cv2.RANSAC,threshold_px)
        if planar_mask is not None and np.count_nonzero(planar_mask) >= .9*essential_count:
            return PoseProposal("PLANAR_OR_ROTATIONAL")
        count, rotation, translation, valid = cv2.recoverPose(essential, a, b, k, mask=mask.copy())
        if count < min_inliers or count < .75*essential_count:
            return PoseProposal("INSUFFICIENT_CHEIRALITY")
        indices = np.flatnonzero(valid.ravel())
        rays = []
        for points in (a[indices], b[indices]):
            direction = np.linalg.solve(k, np.column_stack((points,np.ones(len(points)))).T).T
            rays.append(direction / np.linalg.norm(direction,axis=1,keepdims=True))
        dots = np.sum(rays[0] * (rays[1] @ rotation), axis=1)
        angles = np.degrees(np.arccos(np.clip(dots,-1,1)))
        if np.median(angles) < min_parallax_deg:
            return PoseProposal("LOW_PARALLAX")
        return PoseProposal("RELATIVE_POSE", rotation, translation.ravel(), tuple(int(i) for i in indices))
    except (cv2.error, np.linalg.LinAlgError):
        return PoseProposal("POSE_UNAVAILABLE")
