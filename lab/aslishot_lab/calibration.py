"""Object-group-separated physical calibration and held-out reporting.

With no independently validated corroboration, frozen thresholds remain descriptive.
Never enables a presentation outcome automatically.
"""
import csv
import hashlib
import json
import math
from collections import defaultdict
from pathlib import Path
from statistics import median

from .analysis import analyze_session
from .io import load_session
from .schema import read_json, safe_relative, validate
from jsonschema import ValidationError

REQUIRED = {"session_id","object_group","split","presentation","lighting","material","operator","path","session_sha256"}
PRESENTATIONS={"REAL","PHONE_SCREEN","LAPTOP_SCREEN","PRINT","VIDEO"}
MIN_SESSIONS=40
MIN_GROUPS=5


def read_manifest(path: Path):
    with path.open(encoding="utf-8",newline="") as file:
        reader=csv.DictReader(file)
        if not reader.fieldnames or not REQUIRED<=set(reader.fieldnames):raise ValueError("physical manifest missing required columns")
        rows=list(reader)
    groups={}; sessions=set(); digests=set()
    for row in rows:
        if any(not row.get(k) for k in REQUIRED):raise ValueError("missing physical manifest value")
        if row["split"] not in {"commissioning","feasibility","calibration","heldout"} or row["presentation"] not in PRESENTATIONS:raise ValueError("invalid split or presentation")
        if row["session_id"] in sessions or row["session_sha256"] in digests:raise ValueError("duplicate session id or content")
        if len(row["session_sha256"])!=64 or any(c not in "0123456789abcdef" for c in row["session_sha256"]):raise ValueError("invalid session digest")
        sessions.add(row["session_id"]); digests.add(row["session_sha256"])
        group=row["object_group"]
        if group in groups and groups[group]!=row["split"]:raise ValueError("object group crosses splits")
        groups[group]=row["split"]
        safe_relative(row["path"])
    return rows


def replay_group(manifest:Path,rows:list[dict],config:dict,split:str):
    selected=[r for r in rows if r["split"]==split]
    results=[]
    for row in selected:
        record={k:row[k] for k in REQUIRED if k!="path"}
        try:
            root=manifest.parent.resolve()
            relative=safe_relative(row["path"])
            folder=root.joinpath(*relative.parts).resolve(strict=True)
            if not folder.is_relative_to(root):raise ValueError("session path escapes manifest root")
            session=load_session(folder)
            if session.input_sha256!=row["session_sha256"] or session.metadata["session_id"]!=row["session_id"] or session.metadata["source"]!="LIVE_CAMERA":raise ValueError("session identity, digest or provenance mismatch")
            result=analyze_session(session,config)
            observations=result["observations"]
            invalid=any(o["id"] in ("engine-invalid","session") and o["state"]=="INCONCLUSIVE" for o in observations)
            record.update(status="INVALID_EXPORT" if invalid else "MEASURED",outcome=result["outcome"],observations=observations)
        except (OSError,ValueError,ValidationError) as error:
            # Preserve acquisition failures in denominator. Record type, not raw paths or private metadata.
            record.update(status="INVALID_EXPORT",outcome="INCONCLUSIVE",observations=[],error_type=type(error).__name__)
        results.append(record)
    return results


def measurable(row):
    return row["status"]=="MEASURED" and any(o["state"]=="SUPPORTED" and o["kind"] in ("LIGHT_RESPONSE","GEOMETRY_COMPARISON") and o["scope_region_id"]=="CLAIM" for o in row["observations"])


def sufficient(rows):
    eligible=[r for r in rows if measurable(r)]
    return len(eligible)>=MIN_SESSIONS and len({r["object_group"] for r in eligible})>=MIN_GROUPS and {r["presentation"] for r in eligible}>={"REAL","PHONE_SCREEN","LAPTOP_SCREEN","PRINT"}


def summarize(rows):
    strata=defaultdict(lambda:{"total":0,"passed":0,"flagged":0,"inconclusive":0,"invalid":0,"measurable":0})
    all_results={"total":0,"passed":0,"flagged":0,"inconclusive":0,"invalid":0,"measurable":0}
    for row in rows:
        for counters in (strata[row["presentation"]],all_results):
            counters["total"]+=1
            counters["passed"]+=row["outcome"]=="CHECKS_PASSED"
            counters["flagged"]+=row["outcome"]=="POSSIBLE_RECAPTURE"
            counters["inconclusive"]+=row["outcome"]=="INCONCLUSIVE"
            counters["invalid"]+=row["status"]!="MEASURED"
            counters["measurable"]+=measurable(row)
    return {"all":all_results,"by_presentation":dict(strata),"object_groups":len({r["object_group"] for r in rows}),"physical_decision_metrics":"NOT_MEASURED_POLICY_DISABLED"}


def feature_distributions(rows):
    strata=defaultdict(list)
    for row in rows:
        for obs in row["observations"]:
            if obs["state"]!="SUPPORTED":continue
            for key,value in obs["metrics"].items():
                if type(value) in (int,float) and math.isfinite(value):strata[(row["presentation"],obs["id"],key)].append(value)
    return [{"presentation":presentation,"observation":obs,"metric":metric,"n":len(values),"min":min(values),"median":median(values),"max":max(values)} for (presentation,obs,metric),values in sorted(strata.items())]


def high_threshold(scores, labels, max_fpr=.05):
    """Exploratory high-side candidate; never enables a presentation decision."""
    if len(scores)!=len(labels) or any(not math.isfinite(value) for value in scores) or any(label not in (0,1) for label in labels):
        raise ValueError("invalid calibration feature data")
    negatives=sum(label==0 for label in labels); positives=sum(label==1 for label in labels)
    if min(negatives,positives)<20:return None
    candidates=[]
    for threshold in sorted(set(scores)):
        fp=sum(score>=threshold and label==0 for score,label in zip(scores,labels))
        tp=sum(score>=threshold and label==1 for score,label in zip(scores,labels))
        if fp/negatives<=max_fpr and tp>0:candidates.append((tp/positives,-fp/negatives,threshold))
    if not candidates:return None
    tpr,negative_fpr,threshold=max(candidates)
    return {"threshold":threshold,"calibration_tpr":tpr,"calibration_fpr":-negative_fpr,"positives":positives,"negatives":negatives}


def exploratory_candidates(rows):
    results={}
    for observation,metric in (("light-claim","relative_change"),("geometry-object","median_residual_px")):
        scores=[]; labels=[]
        for row in rows:
            if row["presentation"] not in {"REAL","PHONE_SCREEN","LAPTOP_SCREEN"}:continue
            feature=next((obs["metrics"].get(metric) for obs in row["observations"] if obs["id"]==observation and obs["state"]=="SUPPORTED"),None)
            if type(feature) in (float,int) and math.isfinite(feature):
                scores.append(-feature); labels.append(int(row["presentation"]!="REAL"))
        candidate=high_threshold(scores,labels)
        if candidate is not None:candidate={**candidate,"direction":"LOW_SIDE","threshold":-candidate["threshold"]}
        results[f"{observation}.{metric}"]=candidate
    return results


def _digest(path):return hashlib.sha256(path.read_bytes()).hexdigest()


def freeze_reviewed_config(candidate:Path,calibration_report:Path,out:Path):
    """Record a reviewed config after calibration; requires exact report and never enables physical outputs."""
    report=read_json(calibration_report); config=read_json(candidate); validate("thresholds",config)
    if report.get("status")!="CANDIDATE_REVIEW_REQUIRED" or report.get("split")!="calibration":raise ValueError("insufficient calibration report")
    if config["calibration_run_id"] is not None:raise ValueError("candidate must be unfrozen")
    config["calibration_run_id"]=_digest(calibration_report)
    validate("thresholds",config)
    record_path=out.with_name(out.name+".freeze.json")
    if record_path.exists():raise FileExistsError("freeze record already exists")
    with out.open("x",encoding="utf-8") as file:json.dump(config,file,indent=2,allow_nan=False);file.write("\n")
    record={"status":"FROZEN_DESCRIPTIVE_CONFIG","config_sha256":_digest(out),"calibration_report_sha256":config["calibration_run_id"]}
    with record_path.open("x",encoding="utf-8") as file:json.dump(record,file,indent=2);file.write("\n")
    return record



def calibrate(manifest:Path,config_path:Path,out:Path):
    rows=read_manifest(manifest); config=read_json(config_path); validate("thresholds",config)
    if config["calibration_run_id"] is not None:raise ValueError("starting config must be development config")
    selected=[r for r in rows if r["split"]=="calibration"]
    results=replay_group(manifest,rows,config,"calibration")
    summary=summarize(results)
    enough=sufficient(results)
    # Candidate thresholds are not sufficient for a validated presentation decision. Preserve a reviewable report; no fabricated freeze.
    report={"status":"CANDIDATE_REVIEW_REQUIRED" if enough else "INSUFFICIENT_CALIBRATION_DATA","manifest_sha256":_digest(manifest),"starting_config_sha256":_digest(config_path),"split":"calibration","summary":summary,"distributions":feature_distributions(results),"exploratory_candidates":exploratory_candidates(results),"calibration_groups":sorted({r["object_group"] for r in selected}),"calibration_session_ids":sorted(r["session_id"] for r in selected),"calibration_session_sha256":sorted(r["session_sha256"] for r in selected),"results":results,"policy":"DESCRIPTIVE_ONLY"}
    out.mkdir(parents=True,exist_ok=False); (out/"run.json").write_text(json.dumps(report,indent=2,allow_nan=False)+"\n")
    return report


def evaluate(manifest:Path,config_path:Path,calibration_report:Path,out:Path):
    report=read_json(calibration_report); rows=read_manifest(manifest); config=read_json(config_path); validate("thresholds",config)
    if report.get("split")!="calibration" or report.get("status")!="CANDIDATE_REVIEW_REQUIRED":raise ValueError("no sufficient calibration report")
    if config["calibration_run_id"]!=_digest(calibration_report):raise ValueError("config must identify exact reviewed calibration report digest")
    freeze=read_json(config_path.with_name(config_path.name+".freeze.json"))
    if freeze.get("status")!="FROZEN_DESCRIPTIVE_CONFIG" or freeze.get("config_sha256")!=_digest(config_path) or freeze.get("calibration_report_sha256")!=_digest(calibration_report):raise ValueError("frozen configuration or freeze record changed")
    selected=[r for r in rows if r["split"]=="heldout"]
    if {r["session_id"] for r in selected}&set(report["calibration_session_ids"]) or {r["object_group"] for r in selected}&set(report["calibration_groups"]) or {r["session_sha256"] for r in selected}&set(report["calibration_session_sha256"]):raise ValueError("heldout includes calibration content")
    results=replay_group(manifest,rows,config,"heldout")
    summary=summarize(results)
    output={"status":"MEASURED_DESCRIPTIVE" if sufficient(results) else "INSUFFICIENT_HELDOUT_DATA","split":"heldout","config_sha256":_digest(config_path),"manifest_sha256":_digest(manifest),"calibration_report_sha256":_digest(calibration_report),"summary":summary,"distributions":feature_distributions(results),"results":results,"policy":"DESCRIPTIVE_ONLY"}
    out.mkdir(parents=True,exist_ok=False); (out/"run.json").write_text(json.dumps(output,indent=2,allow_nan=False)+"\n")
    return output
