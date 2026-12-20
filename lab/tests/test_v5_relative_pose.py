import numpy as np
import pytest

from aslishot_lab.v5.relative_pose import estimate_relative_pose


K = np.array([[600.,0,320],[0,600,240],[0,0,1]])


def project(points):
    pixels = points @ K.T
    return pixels[:,:2] / pixels[:,2,None]


def test_recovers_translation_direction_with_outliers():
    rng = np.random.default_rng(14)
    points = rng.uniform([-1,-1,3],[1,1,8], size=(100,3))
    a = project(points)
    b = project(points + [-.75,0,0])
    b[:8] = b[8:16]
    result = estimate_relative_pose(a,b,K)
    assert result.reason == "RELATIVE_POSE"
    assert result.rotation == pytest.approx(np.eye(3), abs=.01)
    assert result.translation_direction == pytest.approx([-1,0,0], abs=.015)
    assert len(result.inlier_indices) >= 90
    assert len(set(result.inlier_indices) & set(range(8))) <= 1


def test_planar_and_static_cases_abstain():
    rng = np.random.default_rng(14)
    points = rng.uniform([-1,-1,4],[1,1,4], size=(60,3))
    a = project(points)
    assert estimate_relative_pose(a, project(points+[-.8,0,0]),K).rotation is None
    assert estimate_relative_pose(a, a,K).rotation is None
    assert estimate_relative_pose(a[:10],a[:10],K).reason == "INSUFFICIENT_TRACKS"
