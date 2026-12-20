from dataclasses import replace

import numpy as np
import pytest

from aslishot_lab.v5.reconstruction import CameraView, triangulate


K = np.array([[500, 0, 320], [0, 500, 240], [0, 0, 1]])
POINT = np.array([0.3, -0.2, 4.])


def view(name, center, point=POINT, rotation=None):
    rotation = np.eye(3) if rotation is None else rotation
    translation = -rotation @ np.array(center)
    projected = K @ (rotation @ point + translation)
    return CameraView(name, K, rotation, translation, tuple(projected[:2] / projected[2]))


def solve(*views):
    return triangulate(views, min_parallax_deg=1, max_reprojection_px=0.5)


def test_known_point_and_independent_rotated_view():
    rotation = np.array([[0., -1, 0], [1, 0, 0], [0, 0, 1]])
    result = solve(view("a", [0, 0, 0]), view("b", [0.5, 0, 0]), view("c", [0, .5, 0], rotation=rotation))
    assert result.reason == "MEASURED"
    assert result.xyz == pytest.approx(POINT)
    assert result.scale == "RELATIVE"
    assert max(error for _, error in result.reprojection_px) < 1e-8


def test_wrong_heldout_track_abstains():
    first, second, third = (view(name, [x, 0, 0]) for name, x in zip("abc", [0, .5, 1]))
    result = solve(first, second, replace(third, pixel=(0, 0)))
    assert result.xyz is None and result.reason == "REPROJECTION_ERROR"


def test_small_baseline_and_pure_rotation_abstain():
    first = view("a", [0, 0, 0])
    third = view("c", [0, .5, 0])
    assert solve(first, view("b", [.001, 0, 0]), third).reason == "LOW_PARALLAX"
    assert solve(first, replace(first, view_id="b"), third).reason == "DEGENERATE_GEOMETRY"


def test_missing_independent_view_and_bad_rotation():
    first, second, third = (view(name, [x, 0, 0]) for name, x in zip("abc", [0, .5, 1]))
    assert solve(first, second).reason == "INDEPENDENT_VIEW_REQUIRED"
    assert solve(first, second, replace(third, view_id="a")).reason == "INDEPENDENT_VIEW_REQUIRED"
    assert solve(first, second, replace(third, rotation=np.zeros((3, 3)))).reason == "INVALID_CAMERA_GEOMETRY"


def test_behind_camera_abstains():
    views = [view(name, [x, 0, 0], point=-POINT) for name, x in zip("abc", [0, .5, 1])]
    result = solve(*views)
    assert result.xyz is None and result.reason == "NONPOSITIVE_DEPTH"


def test_spatial_map_keeps_sources_and_unavailable_sample():
    from aslishot_lab.v5.reconstruction import measured_spatial_map

    cameras = tuple(view(name, [x, 0, 0]) for name, x in zip("abc", [0, .5, 1]))
    known, unavailable = measured_spatial_map(
        {"known": cameras, "unknown": cameras[:1]}, min_parallax_deg=1, max_reprojection_px=.5,
    )
    assert known["xyz"] == pytest.approx(POINT)
    assert [source["view_id"] for source in known["sources"]] == ["a", "b", "c"]
    assert unavailable["xyz"] is None and unavailable["reason"] == "INDEPENDENT_VIEW_REQUIRED"
