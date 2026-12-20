import numpy as np
import pytest
from aslishot_lab.io import SensorSample
from aslishot_lab.motion import rotation_degrees, direction_check, timing_summary
from aslishot_lab.anchor import anchor_status
from aslishot_lab.schema import ROOT, read_json


def test_direction_and_rotation():
    samples = [SensorSample(i*100_000_000,0,0,0.1,3,"GYROSCOPE") for i in range(11)]
    rotation = rotation_degrees(samples,0,1_000_000_000)
    assert rotation == pytest.approx(5.72957795)
    points = np.zeros((12,2))
    moved = points+[15,0]
    assert direction_check(points,moved,"LEFT",rotation)["reason"] == "ROTATION_EXCESSIVE"
    assert direction_check(points,moved,"LEFT",0)["state"] == "MATCHES"
    assert direction_check(points,moved,"RIGHT",0)["state"] == "MISMATCH"
    assert direction_check(points,moved,"LEFT",None)["reason"] == "ROTATION_UNKNOWN"
    assert timing_summary([0,1,2,3],[1,2,3],[],"UNKNOWN")["reason"] == "UNKNOWN_TIMEBASE"


def test_anchor_missing():
    session = read_json(ROOT / "fixtures/partial-session.json")
    assert anchor_status(session,[],[]) == "REGIONS_UNCONFIRMED"
