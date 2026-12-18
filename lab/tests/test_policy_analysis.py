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
    import numpy as np
    from PIL import Image
    meta = read_json(ROOT / "fixtures/partial-session.json")
    config = read_json(ROOT / "config/thresholds.v4.dev.json")
    meta["frame_size"] = {"width":192,"height":192}
    meta["device"]["timestamp_source"]="REALTIME"
    meta["session_errors"]=[]
    meta["region_set"]={"anchor_frame_id":"f0","object_mask":"obj.png","claim_mask":"claim.png","reference_mask":"ref.png","background_mask":None,"user_confirmed":True,"reference_comparability":"REVIEWED","coordinate_space":"ANALYSIS_UPRIGHT"}
    base=np.random.default_rng(42).integers(65,100,(192,192),dtype=np.uint8)
    full=np.full_like(base,255); claim=np.zeros_like(base); claim[:,:96]=255; ref=255-claim
    for name,image in (("obj",full),("claim",claim),("ref",ref)):
        Image.fromarray(image).save(tmp_path/f"{name}.png")
    Image.fromarray(base).save(tmp_path/"main.jpg")
    meta["main_photo"]={"path":"main.jpg","source":"REPLAY_LAB","frame_timestamp_ns":"1000000000","analysis_frame_id":"f0","continuity_status":"LINKED"}
    meta["pose_count"]=1
    for i in range(13):
        state=bool((i-1)//2%2) if i else False
        slot=(i-1)//2 if i else None
        when=1_000_000_000+i*50_000_000
        frame={"frame_id":f"f{i}","path":f"f{i}.png","timestamp_ns":str(when),"arrival_elapsed_ns":str(when),"phase":"MAIN" if i==0 else "POSE1_ON" if state else "POSE1_OFF","pose":1 if i else 0,"slot":slot,"actual_torch":state,"settled":True,"exposure_ns":"10000000","iso":100,"ae_locked":True,"awb_locked":True,"focus_diopters":1.0,"flash_state":"READY","metadata_match":"EXACT","rotation_deg":0,"reasons":[]}
        meta["frames"].append(frame)
        Image.fromarray(base+(24 if state else 0)).save(tmp_path/frame["path"])
        if i and i%2==1:
            meta["torch_events"].append({"pose":1,"slot":slot,"requested":state,"command_elapsed_ns":str(when-10_000_000),"future_completed_elapsed_ns":str(when-1_000_000),"reported_state":state,"first_stable_frame_id":frame["frame_id"],"clock_basis":"REALTIME","status":"OBSERVED"})
    (tmp_path/"session.json").write_text(json.dumps(meta))
    result=analyze_session(load_session(tmp_path),config)
    by_id={obs["id"]:obs for obs in result["observations"]}
    assert by_id["light-object"]["metrics"].get("delta_code",0)>20, by_id["light-object"]
    assert by_id["light-claim"]["state"]=="SUPPORTED"
    assert result["outcome"]=="INCONCLUSIVE"
