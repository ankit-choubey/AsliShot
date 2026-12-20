import cv2
import numpy as np
import pytest
from aslishot_lab.tracking import corners, track_pair, homography
from aslishot_lab.geometry import compare_local_geometry, split_reference


def test_tracking_translation():
    rng = np.random.default_rng(42)
    image = rng.integers(0, 256, (128, 128), dtype=np.uint8)
    moved = cv2.warpAffine(image, np.float32([[1,0,15],[0,1,0]]), (128,128))
    p = corners(image, np.full_like(image, 255))
    q, valid = track_pair(image, moved, p)
    assert valid.sum() > 20
    assert np.median((q-p)[valid], axis=0) == pytest.approx([15,0], abs=.2)
    assert len(track_pair(image,moved,[])[1]) == 0


def test_local_reference_residual():
    points = np.float32([(x,y) for x in range(20,100,15) for y in range(20,100,15)])
    shift = np.float32([15,0])
    fit0, fit1, val0, val1 = split_reference(points, points+shift)
    claim = points[:18] + 100
    for change in (0,3):
        result = compare_local_geometry(fit0,fit1,val0,val1,claim,claim+shift+[0,change])
        assert result["median_residual_delta_px"] == pytest.approx(change, abs=1e-4)
    line = np.float32([(x,0) for x in range(12)])
    assert homography(line,line)[0] is None


def test_pre_motion_displacement_is_not_counted():
    from aslishot_lab.tracking import continuous_tracks
    from aslishot_lab.motion import direction_check
    rng=np.random.default_rng(9)
    image=rng.integers(0,256,(128,128),dtype=np.uint8)
    images=[cv2.warpAffine(image,np.float32([[1,0,dx],[0,1,0]]),(128,128)) for dx in (0,5,10,15,15)]
    points=corners(image,np.full_like(image,255))
    src,dst,retention,_=continuous_tracks(images,points,measurement_start=3)
    assert len(src)>12 and min(retention)>.4
    assert np.median(dst-src,axis=0)==pytest.approx([0,0],abs=.1)
    assert direction_check(src,dst,"LEFT",0)["reason"]=="INSUFFICIENT_LATERAL_MOTION"


def test_unstable_reference_projection_abstains():
    reference = np.float32([(x, y) for x in range(20, 65, 8) for y in range(20, 65, 8)])
    indices = np.arange(len(reference))
    moved = reference + [20, 0] + np.column_stack((.3*np.sin(indices*.7), .3*np.cos(indices*1.3)))
    claim = reference + 150
    result = compare_local_geometry(*split_reference(reference, moved), claim, claim + [20, 0])
    assert result["reason"] == "REFERENCE_PROJECTION_UNSTABLE"
    assert "median_residual_delta_px" not in result


def test_nearby_affine_fallback_preserves_known_plane_and_relief():
    reference = np.float32([(x,y) for x in range(20,65,8) for y in range(20,65,8)])
    indices = np.arange(len(reference))
    moved = reference + [20,0] + .5*np.column_stack((np.sin(indices*.7),np.cos(indices*1.3)))
    claim = reference + [75,0]
    for relief in (0,5):
        result = compare_local_geometry(*split_reference(reference,moved),claim,claim+[20,relief])
        assert result["reference_projection_model"] == "LOCAL_AFFINE"
        assert result["median_residual_delta_px"] == pytest.approx(relief,abs=1)


@pytest.mark.parametrize("count", [20,21,22,23])
def test_minimum_reference_points_have_independent_validation(count):
    reference = np.float32([(x,y) for x in range(20,100,15) for y in range(20,80,15)])[:count]
    fit0, fit1, val0, val1 = split_reference(reference,reference+[20,0])
    assert len(val0) == 8
    assert len(fit0) >= 12
    assert not set(map(tuple,fit0)) & set(map(tuple,val0))
    claim = reference[:16] + [75,0]
    result = compare_local_geometry(fit0,fit1,val0,val1,claim,claim+[20,4])
    assert result["median_residual_delta_px"] == pytest.approx(4,abs=.001)
