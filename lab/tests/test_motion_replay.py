"""Exercise the complete V4 session path with independently known depth disparity."""
import pytest

from aslishot_lab.analysis import analyze_session
from aslishot_lab.io import load_session
from aslishot_lab.schema import ROOT, read_json
from scripts.create_motion_fixture import create_motion_fixture


@pytest.mark.parametrize("recessed", [False, True])
def test_full_motion_replay(tmp_path, recessed):
    create_motion_fixture(tmp_path, recessed)
    config = read_json(ROOT / "config/thresholds.v4.dev.json")
    result = analyze_session(load_session(tmp_path), config)
    observations = {observation["id"]: observation for observation in result["observations"]}
    for name in ("anchor", "light-claim", "motion", "geometry-local"):
        assert observations[name]["state"] == "SUPPORTED", observations[name]
    residual = observations["geometry-local"]["metrics"]["median_residual_delta_px"]
    assert residual == pytest.approx(6 if recessed else 0, abs=1.0)
    assert observations["motion-timing"]["state"] == "INCONCLUSIVE"
    assert result["outcome"] == "INCONCLUSIVE"
    assert result["source"] == "REPLAY_LAB"


@pytest.mark.parametrize(
    ("change", "reason"),
    [("wrong_direction", "MOTION_MISMATCH"), ("missing_gyro", "ROTATION_UNKNOWN")],
)
def test_motion_replay_rejects_unproven_movement(tmp_path, change, reason):
    import json

    create_motion_fixture(tmp_path, recessed=True)
    metadata_path = tmp_path / "session.json"
    metadata = read_json(metadata_path)
    if change == "wrong_direction":
        metadata["motion_request"]["direction"] = "RIGHT"
    else:
        metadata["gyro_path"] = None
    metadata_path.write_text(json.dumps(metadata))
    config = read_json(ROOT / "config/thresholds.v4.dev.json")
    result = analyze_session(load_session(tmp_path), config)
    observations = {observation["id"]: observation for observation in result["observations"]}
    assert observations["motion"]["state"] == "INCONCLUSIVE"
    assert reason in observations["motion"]["reason_codes"]
    assert observations["geometry-local"]["state"] == "INCONCLUSIVE"
    assert result["outcome"] == "INCONCLUSIVE"
