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
    import numpy as np
    from PIL import Image
    from aslishot_lab.parity import compare
    meta=read_json(ROOT/"fixtures/synthetic-light-session.json")
    config=read_json(ROOT/"config/thresholds.v4.dev.json")
    y,x=np.indices((192,192))
    base=(65+(x*73+y*151+(x*y*13)%256)%35).astype(np.uint8)
    full=np.full_like(base,255); claim=np.zeros_like(base); claim[:,:96]=255; ref=255-claim
    for name,image in (("obj",full),("claim",claim),("ref",ref)):
        Image.fromarray(image).save(tmp_path/f"{name}.png")
    Image.fromarray(base).save(tmp_path/"main.jpg")
    for frame in meta["frames"]:
        Image.fromarray(base+(24 if frame["actual_torch"] else 0)).save(tmp_path/frame["path"])
    (tmp_path/"session.json").write_text(json.dumps(meta))
    result=analyze_session(load_session(tmp_path),config)
    by_id={obs["id"]:obs for obs in result["observations"]}
    assert by_id["light-object"]["metrics"].get("delta_code",0)>20, by_id["light-object"]
    assert by_id["light-claim"]["state"]=="SUPPORTED"
    assert result["outcome"]=="INCONCLUSIVE"
    if native_path:=os.environ.get("ASLISHOT_NATIVE_FIXTURE"):
        parity=compare(read_json(Path(native_path)),result,config)
        assert parity["status"]=="PASS", parity
