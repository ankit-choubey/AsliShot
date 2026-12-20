import csv
import copy
import pytest
from aslishot_lab.calibration import read_manifest, calibrate, high_threshold, freeze_reviewed_config
from aslishot_lab.parity import compare
from aslishot_lab.schema import ROOT, read_json


def test_group_leakage_and_insufficient_calibration(tmp_path):
    path=tmp_path/"manifest.csv"
    row={"session_id":"one","object_group":"obj","split":"calibration","presentation":"REAL","lighting":"room","material":"paper","operator":"A","path":"capture","session_sha256":"0"*64}
    with path.open("w",newline="") as file:
        writer=csv.DictWriter(file,fieldnames=row.keys());writer.writeheader();writer.writerow(row);writer.writerow({**row,"session_id":"two","split":"heldout","session_sha256":"1"*64})
    with pytest.raises(ValueError,match="crosses splits"):read_manifest(path)
    with path.open("w",newline="") as file:
        writer=csv.DictWriter(file,fieldnames=row.keys()); writer.writeheader()
    report=calibrate(path,ROOT/"config/thresholds.v4.dev.json",tmp_path/"report")
    assert report["status"]=="INSUFFICIENT_CALIBRATION_DATA"
    assert report["summary"]["all"]["total"]==0


def test_parity_exact_states_and_numeric_tolerance():
    o=read_json(ROOT/"fixtures/observation.json"); o["metrics"]={"relative_change":.3,"median_residual_px":3.0}
    result={"source":"REPLAY_LAB","outcome":"INCONCLUSIVE","observations":[o]}
    other=copy.deepcopy(result); other["observations"][0]["metrics"]["median_residual_px"]=3.1
    config=read_json(ROOT/"config/thresholds.v4.dev.json")
    assert compare(result,other,config)["status"]=="PASS"
    other["observations"][0]["state"]="SUPPORTED"
    assert compare(result,other,config)["status"]=="FAIL"


def test_threshold_candidate_requires_adequate_counts():
    assert high_threshold([0,1],[0,1]) is None
    candidate=high_threshold([0]*20+[1]*20,[0]*20+[1]*20)
    assert candidate["threshold"]==1 and candidate["calibration_tpr"]==1 and candidate["calibration_fpr"]==0
    assert high_threshold([0]*40,[0]*20+[1]*20) is None


def test_parity_requires_same_input_digest_and_metric_units():
    import copy
    config=read_json(ROOT/"config/thresholds.v4.dev.json")
    observation=read_json(ROOT/"fixtures/observation.json")
    native={"config_sha256":"a"*64,"session_sha256":"b"*64,"result":{"source":"LIVE_CAMERA","outcome":"INCONCLUSIVE","observations":[observation]}}
    reference=copy.deepcopy(native)
    reference["result"]["source"]="REPLAY_LAB";reference["result"]["input_source"]="LIVE_CAMERA"
    assert compare(native,reference,config,expected_config_sha256="a"*64)["status"]=="PASS"
    native["session_sha256"]="c"*64
    assert compare(native,reference,config,expected_config_sha256="a"*64)["status"]=="FAIL"
    native["session_sha256"]="b"*64
    native["result"]["observations"][0]["units"]["track_retention"]="pixel"
    assert compare(native,reference,config,expected_config_sha256="a"*64)["status"]=="FAIL"


def test_failed_exports_retained_and_not_counted_as_measurable():
    from aslishot_lab.calibration import sufficient, summarize
    rows=[]
    for i in range(40):
        rows.append({"object_group":str(i//8),"presentation":["REAL","PHONE_SCREEN","LAPTOP_SCREEN","PRINT"][i%4],"status":"MEASURED","outcome":"INCONCLUSIVE","observations":[{"state":"SUPPORTED","kind":"LIGHT_RESPONSE","scope_region_id":"CLAIM"}]})
    rows.append({**rows[0],"status":"INVALID_EXPORT","observations":[]})
    assert sufficient(rows)
    assert summarize(rows)["all"]["total"]==41
    assert summarize(rows)["all"]["invalid"]==1
    assert not sufficient(rows[1:])


def test_device_parity_cli_checks_outcome_across_live_and_replay(tmp_path, capsys):
    import hashlib
    import json
    from aslishot_lab.cli import main

    config_path = ROOT / "config/thresholds.v4.dev.json"
    observation = read_json(ROOT / "fixtures/observation.json")
    native = {
        "config_sha256": hashlib.sha256(config_path.read_bytes()).hexdigest(),
        "session_sha256": "a" * 64,
        "result": {
            "source": "LIVE_CAMERA",
            "outcome": "INCONCLUSIVE",
            "reason_codes": ["LIVE_POLICY_REASON"],
            "observations": [observation],
        },
    }
    reference = copy.deepcopy(native)
    reference["result"].update(source="REPLAY_LAB", input_source="LIVE_CAMERA", reason_codes=["REPLAY_POLICY_REASON"])
    native_path = tmp_path / "native-run.json"
    reference_path = tmp_path / "run.json"
    reference_path.write_text(json.dumps(reference))
    args = ["parity", "--android", str(native_path), "--python", str(reference_path), "--config", str(config_path)]

    native_path.write_text(json.dumps(native))
    assert main(args) == 0
    assert json.loads(capsys.readouterr().out)["status"] == "PASS"

    native["result"]["outcome"] = "CHECKS_PASSED"
    native_path.write_text(json.dumps(native))
    assert main(args) == 1
    assert json.loads(capsys.readouterr().out)["differences"] == [{
        "id": "session",
        "field": "outcome",
        "android": "CHECKS_PASSED",
        "python": "INCONCLUSIVE",
    }]
