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
