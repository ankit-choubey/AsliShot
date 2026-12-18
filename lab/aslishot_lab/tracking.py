"""OpenCV primitives and sequential track continuity."""
import cv2
import numpy as np


def corners(image, mask, maximum=400):
    points = cv2.goodFeaturesToTrack(image, maxCorners=maximum, qualityLevel=.01,
                                    minDistance=6, blockSize=7, mask=(mask > 0).astype(np.uint8))
    return np.empty((0, 2), np.float32) if points is None else points.reshape(-1, 2)


def track_pair(first, second, points, fb_max=1.5):
    p = np.asarray(points, np.float32).reshape(-1, 2)
    if len(p) == 0:
        return p, np.zeros(0, bool)
    # Normalize brightness only for correspondence estimation; physical Y remains untouched.
    first, second = cv2.equalizeHist(first), cv2.equalizeHist(second)
    options = {"winSize": (21, 21), "maxLevel": 3,
               "criteria": (cv2.TERM_CRITERIA_EPS | cv2.TERM_CRITERIA_COUNT, 30, .01)}
    q, status, _ = cv2.calcOpticalFlowPyrLK(first, second, p[:, None, :], None, **options)
    if q is None or status is None:
        return np.full_like(p, np.nan), np.zeros(len(p), bool)
    q = q.reshape(-1, 2)
    back, reverse, _ = cv2.calcOpticalFlowPyrLK(second, first, np.where(np.isfinite(q), q, 0)[:, None, :], None, **options)
    if back is None or reverse is None:
        return q, np.zeros(len(p), bool)
    back = back.reshape(-1, 2)
    h, w = second.shape
    valid = (status.ravel() != 0) & (reverse.ravel() != 0) & np.isfinite(q).all(axis=1)
    valid &= np.isfinite(back).all(axis=1) & (np.linalg.norm(back-p, axis=1) <= fb_max)
    valid &= (q[:,0] >= 0) & (q[:,0] < w) & (q[:,1] >= 0) & (q[:,1] < h)
    return q, valid


def homography(src, dst, minimum=12, threshold_px=2.0):
    src, dst = np.asarray(src, np.float32), np.asarray(dst, np.float32)
    if src.shape != dst.shape or src.ndim != 2 or src.shape[1] != 2 or len(src) < minimum:
        return None, None
    if not np.isfinite(src).all() or not np.isfinite(dst).all():
        return None, None
    if not spread(src) or not spread(dst):
        return None, None
    cv2.setRNGSeed(42)
    matrix, inliers = cv2.findHomography(src, dst, cv2.RANSAC, threshold_px)
    if matrix is None or inliers is None or not np.isfinite(matrix).all() or np.linalg.matrix_rank(matrix) < 3 or abs(matrix[2,2]) < 1e-9:
        return None, None
    return matrix/matrix[2,2], inliers.ravel().astype(bool)


def spread(points, minimum_span=6.0):
    points = np.asarray(points, dtype=float)
    if len(points) < 3 or not np.isfinite(points).all():
        return False
    centered = points - points.mean(axis=0)
    singular = np.linalg.svd(centered, compute_uv=False)
    return bool(singular[1] / np.sqrt(len(points)) >= minimum_span / 3 and np.min(np.ptp(points, axis=0)) >= minimum_span)


def warp_to_anchor(image, anchor_to_image, target_shape=None):
    h, w = target_shape if target_shape is not None else image.shape
    flags=cv2.INTER_LINEAR | cv2.WARP_INVERSE_MAP
    aligned = cv2.warpPerspective(image, anchor_to_image, (w,h), flags=flags)
    # Linear interpolation of all-valid mask excludes fractional pixels at the border.
    valid = cv2.warpPerspective(np.full_like(image,255), anchor_to_image, (w,h), flags=flags) == 255
    return aligned, valid


def continuous_tracks(images, initial_points, fb_max=1.5, measurement_start=0):
    """Preserve anchor continuity while measuring displacement from the requested phase."""
    if not images or not 0 <= measurement_start < len(images):
        raise ValueError("invalid tracking measurement start")
    initial = np.asarray(initial_points, np.float32).reshape(-1, 2)
    baseline = initial.copy()
    current = initial.copy()
    retention = []
    flow_energy = []
    for index, (first, second) in enumerate(zip(images, images[1:])):
        previous = current
        if index == measurement_start:
            baseline = previous.copy()
        current, valid = track_pair(first, second, previous, fb_max)
        flow_energy.append(float(np.median(np.linalg.norm(current[valid]-previous[valid],axis=1))) if valid.any() else None)
        baseline = baseline[valid]
        current = current[valid]
        retention.append(len(current)/max(len(initial),1))
    if measurement_start == len(images)-1:
        baseline = current.copy()
    return baseline, current, retention, flow_energy
