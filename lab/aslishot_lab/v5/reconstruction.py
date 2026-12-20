"""Sparse reconstruction from calibrated, undistorted observations and known poses."""
from dataclasses import dataclass
import math

import numpy as np


@dataclass(frozen=True)
class CameraView:
    view_id: str
    intrinsics: np.ndarray
    rotation: np.ndarray
    translation: np.ndarray
    pixel: tuple[float, float]


@dataclass(frozen=True)
class PointMeasurement:
    xyz: tuple[float, float, float] | None
    reason: str
    reprojection_px: tuple[tuple[str, float], ...] = ()
    parallax_deg: float | None = None
    scale: str = "RELATIVE"


def _camera(view: CameraView):
    k, rotation, translation, pixel = (
        np.asarray(values, dtype=float)
        for values in (view.intrinsics, view.rotation, view.translation, view.pixel)
    )
    if (
        k.shape != (3, 3) or rotation.shape != (3, 3)
        or translation.shape != (3,) or pixel.shape != (2,)
        or not all(np.isfinite(array).all() for array in (k, rotation, translation, pixel))
        or not np.allclose(k[2], (0, 0, 1), atol=1e-8)
        or not np.allclose(np.tril(k, -1), 0, atol=1e-8)
        or k[0, 0] <= 0 or k[1, 1] <= 0
        or not np.allclose(rotation.T @ rotation, np.eye(3), atol=1e-6)
        or not np.isclose(np.linalg.det(rotation), 1, atol=1e-6)
    ):
        raise ValueError("Invalid camera or image observation")
    normalized = np.linalg.solve(k, (*pixel, 1))
    return k, np.column_stack((rotation, translation)), pixel, normalized, -rotation.T @ translation


def triangulate(
    views: tuple[CameraView, ...], *, min_parallax_deg: float, max_reprojection_px: float,
) -> PointMeasurement:
    """Fit from the first two observations and independently check subsequent views.

    Camera extrinsics map world points into each camera. World scale is relative
    to the supplied translations. Pixel observations must already be undistorted.
    """
    if (
        not math.isfinite(min_parallax_deg) or not 0 < min_parallax_deg < 90
        or not math.isfinite(max_reprojection_px) or max_reprojection_px <= 0
    ):
        raise ValueError("Invalid geometry thresholds")
    if len(views) < 3 or len({view.view_id for view in views}) != len(views) or any(not v.view_id for v in views):
        return PointMeasurement(None, "INDEPENDENT_VIEW_REQUIRED")
    try:
        cameras = [_camera(view) for view in views]
        rows = []
        for _, projection, _, pixel, _ in cameras[:2]:
            rows.extend((pixel[0] * projection[2] - projection[0], pixel[1] * projection[2] - projection[1]))
        _, singular, basis = np.linalg.svd(rows)
        homogeneous = basis[-1]
        if singular[-2] <= 1e-10 or abs(homogeneous[3]) <= 1e-10:
            return PointMeasurement(None, "DEGENERATE_GEOMETRY")
        point = homogeneous[:3] / homogeneous[3]
        if not np.isfinite(point).all():
            return PointMeasurement(None, "DEGENERATE_GEOMETRY")
        first, second = (point - camera[4] for camera in cameras[:2])
        norms = np.linalg.norm(first) * np.linalg.norm(second)
        if norms == 0 or not math.isfinite(norms):
            return PointMeasurement(None, "DEGENERATE_GEOMETRY")
        parallax = math.degrees(math.acos(np.clip(first @ second / norms, -1, 1)))
        if min(parallax, 180 - parallax) < min_parallax_deg:
            return PointMeasurement(None, "LOW_PARALLAX", parallax_deg=parallax)
        errors = []
        for view, (k, projection, pixel, _, _) in zip(views, cameras):
            observed = projection[:, :3] @ point + projection[:, 3]
            if observed[2] <= 0:
                return PointMeasurement(None, "NONPOSITIVE_DEPTH", parallax_deg=parallax)
            projected = k @ observed
            error = float(np.linalg.norm(projected[:2] / projected[2] - pixel))
            if not math.isfinite(error):
                return PointMeasurement(None, "DEGENERATE_GEOMETRY", parallax_deg=parallax)
            errors.append((view.view_id, error))
        if any(error > max_reprojection_px for _, error in errors):
            return PointMeasurement(None, "REPROJECTION_ERROR", tuple(errors), parallax)
        return PointMeasurement(tuple(float(x) for x in point), "MEASURED", tuple(errors), parallax)
    except (ValueError, np.linalg.LinAlgError):
        return PointMeasurement(None, "INVALID_CAMERA_GEOMETRY")


def measured_spatial_map(
    tracks: dict[str, tuple[CameraView, ...]], *, min_parallax_deg: float, max_reprojection_px: float,
) -> list[dict]:
    """Emit one sample per supplied track with its source pixels and validity reason."""
    if len(tracks) > 2048:
        raise ValueError("Too many spatial samples")
    samples = []
    for track_id, views in tracks.items():
        if not isinstance(track_id, str) or not 0 < len(track_id) <= 128 or len(views) > 8:
            raise ValueError("Invalid spatial track")
        measurement = triangulate(views, min_parallax_deg=min_parallax_deg, max_reprojection_px=max_reprojection_px)
        sources = []
        for view in views:
            pixel = np.asarray(view.pixel)
            if pixel.shape == (2,) and np.issubdtype(pixel.dtype, np.number) and np.isfinite(pixel).all():
                sources.append({"view_id": view.view_id, "pixel": [float(x) for x in pixel]})
        samples.append({
            "track_id": track_id, "sources": sources, "xyz": measurement.xyz, "reason": measurement.reason,
            "scale": measurement.scale, "reprojection_px": dict(measurement.reprojection_px),
        })
    return samples
