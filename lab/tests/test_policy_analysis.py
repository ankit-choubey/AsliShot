import json
from aslishot_lab.analysis import analyze_session
from aslishot_lab.io import load_session
from aslishot_lab.policy import decide, recovery
from aslishot_lab.schema import ROOT, read_json


def test_partial_and_replay(tmp_path):
    session = read_json(ROOT / "fixtures/partial-session.json")
    session["source"] = "LIVE_CAMERA"
    (tmp_path / "session.json").write_text(json.dumps(session))
    config = read_json(ROOT / "config/thresholds.v4.dev.json")
    result=analyze_session(load_session(tmp_path),config)
    assert result["source"]=="REPLAY_LAB"
    assert result["outcome"]=="INCONCLUSIVE"
    assert result["observations"][0]["reason_codes"]==["REGIONS_UNCONFIRMED"]
    assert decide("LIVE_CAMERA",[],config)["outcome"]=="INCONCLUSIVE"
    assert recovery(result["observations"],0,config,user_allows=True,elapsed_s=0,budget_s=30)=="RETAKE_CLAIM_REGION"
    assert recovery(result["observations"],1,config,user_allows=True,elapsed_s=0,budget_s=30) is None


def test_complete_synthetic_light_export(tmp_path):
    import os
    from pathlib import Path
    from scripts.create_fixture import create_fixture
    from aslishot_lab.parity import compare
    config=read_json(ROOT/"config/thresholds.v4.dev.json")
    create_fixture(tmp_path)
    result=analyze_session(load_session(tmp_path),config)
    by_id={obs["id"]:obs for obs in result["observations"]}
    assert by_id["light-object"]["metrics"].get("delta_code",0)>20, by_id["light-object"]
    assert by_id["light-claim"]["state"]=="SUPPORTED"
    assert result["outcome"]=="INCONCLUSIVE"
    golden=ROOT/"fixtures/synthetic-light-expected.json"
    if golden.exists():
        parity=compare(read_json(golden),result,config)
        assert parity["status"]=="PASS", parity
    if native_path:=os.environ.get("ASLISHOT_NATIVE_FIXTURE"):
        parity=compare(read_json(Path(native_path)),result,config)
        assert parity["status"]=="PASS", parity


def test_torch_frame_after_next_command_is_excluded(tmp_path):
    from scripts.create_fixture import create_fixture
    create_fixture(tmp_path)
    path=tmp_path/"session.json"
    meta=json.loads(path.read_text())
    meta["torch_events"][1]["command_elapsed_ns"]=meta["frames"][2]["timestamp_ns"]
    meta["torch_events"][1]["future_completed_elapsed_ns"]=str(int(meta["frames"][2]["timestamp_ns"])+1)
    path.write_text(json.dumps(meta))
    config=read_json(ROOT/"config/thresholds.v4.dev.json")
    result=analyze_session(load_session(tmp_path),config)
    obs=next(o for o in result["observations"] if o["id"]=="light-object")
    assert "f1" not in obs["capture_ids"] and "f2" not in obs["capture_ids"]
    assert obs["state"]=="SUPPORTED"


def test_original_link_uses_real_image_for_distinct_exposure(tmp_path):
    import numpy as np
    from PIL import Image
    from scripts.create_fixture import create_fixture
    create_fixture(tmp_path)
    path=tmp_path/"session.json"
    meta=json.loads(path.read_text())
    meta["main_photo"]["frame_timestamp_ns"]="1010000000"
    meta["transforms"]={"main_to_analysis":[1,0,0,0,1,0,0,0,1]}
    path.write_text(json.dumps(meta))
    config=read_json(ROOT/"config/thresholds.v4.dev.json")
    def anchor():
        return next(o for o in analyze_session(load_session(tmp_path),config)["observations"] if o["id"]=="anchor")
    assert anchor()["metrics"].get("original_link_method")=="IMAGE_VERIFIED"
    assert anchor()["state"]=="SUPPORTED"
    Image.fromarray(np.full((192,192),80,dtype=np.uint8)).save(tmp_path/"main.jpg")
    assert anchor()["state"]=="INCONCLUSIVE"
    assert "ORIGINAL_LINK_UNPROVEN" in anchor()["reason_codes"]


def test_recovery_respects_available_actions():
    config=read_json(ROOT/"config/thresholds.v4.dev.json")
    observations=[{"state":"INCONCLUSIVE","reason_codes":["TRACK_LOST"]}]
    assert recovery(observations,0,config,user_allows=True,elapsed_s=1,budget_s=30,allowed_actions=set()) is None
    assert recovery(observations,-1,config,user_allows=True,elapsed_s=1,budget_s=30) is None


def test_geometry_recovery_returns_bounded_reference_retry():
    config=read_json(ROOT/"config/thresholds.v4.dev.json")
    observations=[{"state":"INCONCLUSIVE","reason_codes":["REFERENCE_PROJECTION_UNSTABLE"]}]
    assert recovery(observations,0,config,user_allows=True,elapsed_s=1,budget_s=30)=="SELECT_REFERENCE"
    assert recovery(observations,1,config,user_allows=True,elapsed_s=1,budget_s=30) is None
    assert recovery(observations,0,config,user_allows=True,elapsed_s=28,budget_s=30) is None
