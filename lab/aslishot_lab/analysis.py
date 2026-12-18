"""Reference assembly of complete capture-session observations."""
import cv2
import numpy as np

from .anchor import anchor_status, verify_original_image_link
from .geometry import compare_local_geometry, geometry_summary, split_reference
from .light import light_maps, slot_median, compare_reference
from .motion import direction_check, rotation_degrees, timing_summary
from .policy import decide
from .quality import quality_metrics, quality_reasons
from .schema import timestamp_ns, validate_graph, validate
from .tracking import corners, track_pair, continuous_tracks, homography, spread, warp_to_anchor


def metric_unit(key):
    if key.endswith("_px"):return "pixel"
    if key.endswith("_deg"):return "degree"
    if key.endswith("_ms"):return "millisecond"
    if key.endswith("_code"):return "Y_code"
    if key=="laplacian_variance":return "Y_code_squared"
    if key in {"pixels","valid_pixels","n","reference_n","claim_n","transition_count"}:return "count"
    if key in {"original_link_method","response_band","plane_band","timing_band","reference_projection_model"}:return "category"
    if any(text in key for text in ("fraction","coverage","relative","normalized","retention")):return "fraction"
    return "unitless"


def _observation(session, config, key, kind, scope, proposition, metrics=None, reasons=None, dependencies=(), captures=(), supported=False):
    metrics = metrics or {}
    units = {k:metric_unit(k) for k in metrics}
    return {"id":key,"kind":kind,"proposition":proposition,"scope_region_id":scope.upper(),"source_session_id":session.metadata["session_id"],
            "capture_ids":list(dict.fromkeys(captures)),"state":"SUPPORTED" if supported else "INCONCLUSIVE","metrics":metrics,"units":units,
            "reason_codes":list(reasons or ["MEASUREMENT_COLLECTED"]),"depends_on":list(dependencies),"config_version":config["config_version"],
            "method_version":f"{kind.lower()}-v{4 if kind == 'GEOMETRY_COMPARISON' else 1}","limitations":["Descriptive evidence; no assertion of damage cause or presentation identity."]}


def _stable_slots(session, config, frames, images, anchor, points):
    meta=session.metadata
    if meta["device"]["timestamp_source"] != "REALTIME":
        return [], [], [], [], "UNKNOWN_TIMEBASE"
    by_id={f["frame_id"]:f for f in frames}
    events=sorted((e for e in meta["torch_events"] if e["pose"]==1),key=lambda e:e["slot"])
    commands=[timestamp_ns(e["command_elapsed_ns"]) for e in events]
    if any(b<=a for a,b in zip(commands,commands[1:])):
        return [], [], [], [], "TORCH_EVENT_ORDER_INVALID"
    prompt=meta.get("motion_request")
    prompt_time=timestamp_ns(prompt["prompt_elapsed_ns"]) if prompt else None
    accepted=[]
    for index,event in enumerate(events):
        stable=by_id.get(event["first_stable_frame_id"])
        if event["status"]!="OBSERVED" or event["clock_basis"]!="REALTIME" or event["reported_state"] is None or event["reported_state"]!=event["requested"] or not stable or event["future_completed_elapsed_ns"] is None:
            continue
        earliest=max(timestamp_ns(stable["timestamp_ns"]),timestamp_ns(event["future_completed_elapsed_ns"]))
        if stable["pose"]!=event["pose"] or stable["slot"]!=event["slot"]:
            continue
        bounds=[commands[index+1]] if index+1<len(commands) else []
        if prompt_time is not None: bounds.append(prompt_time)
        cutoff=min(bounds) if bounds else None
        phase="POSE1_ON" if event["reported_state"] else "POSE1_OFF"
        group=[f for f in frames if f["pose"]==event["pose"] and f["slot"]==event["slot"] and f["phase"]==phase and f["settled"] and f["actual_torch"]==event["reported_state"] and f["metadata_match"]=="EXACT" and timestamp_ns(f["timestamp_ns"])>=earliest and (cutoff is None or timestamp_ns(f["timestamp_ns"])<cutoff) and f["iso"] is not None and f["iso"]>0 and f["exposure_ns"] is not None and timestamp_ns(f["exposure_ns"])>0 and f["focus_diopters"] is not None]
        if len(group)>=config["min_stable_frames_per_slot"]:
            accepted.append((event,group))
    if not accepted:
        return [], [], [], [], "NO_OBSERVED_STABLE_SLOTS"
    all_frames=[f for _, group in accepted for f in group]
    iso=np.median([f["iso"] for f in all_frames]); exposure=np.median([timestamp_ns(f["exposure_ns"]) for f in all_frames]); focus=np.median([f["focus_diopters"] for f in all_frames])
    values=[]; states=[]; masks=[]; used=[]
    if len(points)<config["min_object_corners"] or not spread(points):
        return [], [], [], [], "INSUFFICIENT_REGISTRATION_POINTS"
    for event, group in accepted:
        aligned=[]; validity=[]; selected=[]
        for frame in group:
            if abs(frame["iso"]-iso)/iso>config["max_iso_relative_drift"] or abs(timestamp_ns(frame["exposure_ns"])-exposure)/exposure>config["max_exposure_relative_drift"] or abs(frame["focus_diopters"]-focus)>.1:
                continue
            image=images[frame["frame_id"]]
            target, ok=track_pair(anchor,image,points,config["lk_fb_max_px"])
            if ok.sum()<config["min_object_corners"] or not spread(points[ok]):
                continue
            if np.median(np.linalg.norm(target[ok]-points[ok],axis=1))>5:
                continue
            matrix,inliers=homography(points[ok],target[ok],threshold_px=config["ransac_threshold_px"])
            if matrix is None or inliers.mean()<.8 or not spread(points[ok][inliers]):
                continue
            result, valid=warp_to_anchor(image,matrix)
            aligned.append(result); validity.append(valid); selected.append(frame["frame_id"])
        if len(aligned)>=config["min_stable_frames_per_slot"]:
            value,valid=slot_median(aligned,validity)
            values.append(value); masks.append(valid); states.append(event["reported_state"]); used.extend(selected)
    if sum(states)<config["min_on_slots"] or len(states)-sum(states)<config["min_off_slots"]:
        return [], [], [], [], "INSUFFICIENT_STABLE_SLOTS"
    return values, states, masks, used, None


def analyze_session(session,config):
    validate("thresholds",config)
    try:
        return _analyze_session(session,config)
    except (cv2.error,OSError,ValueError,np.linalg.LinAlgError):
        observation=_observation(session,config,"engine-invalid","SESSION","session","valid input and available engine",reasons=["SESSION_OR_CV_UNAVAILABLE"])
        return {"source":"REPLAY_LAB","input_source":session.metadata["source"],"session_id":session.metadata["session_id"],"observations":[observation],**decide("REPLAY_LAB",[observation],config)}


def _analyze_session(session, config):
    meta=session.metadata
    observations=[]
    def add(*args,**kwargs):
        obs=_observation(session,config,*args,**kwargs); observations.append(obs); return obs["state"]=="SUPPORTED"
    def finish():
        validate_graph(observations)
        return {"source":"REPLAY_LAB","input_source":meta["source"],"session_id":meta["session_id"],"observations":observations,
                **decide("REPLAY_LAB",observations,config)}
    if meta["config_version"]!=config["config_version"]:
        add("session","SESSION","session","session configuration matches",reasons=["CONFIG_MISMATCH"]); return finish()
    regions=meta["region_set"]
    if not regions or not regions["user_confirmed"]:
        add("anchor","DAMAGE_ANCHOR","claim","disputed-region continuity",reasons=["REGIONS_UNCONFIRMED"]); return finish()
    frames=meta["frames"]; anchor_index=next(i for i,f in enumerate(frames) if f["frame_id"]==regions["anchor_frame_id"])
    frames=frames[anchor_index:]
    if session.shape[0]*session.shape[1]>config["analysis_width"]*config["analysis_height"] or len(frames)*session.shape[0]*session.shape[1]>128*1024*1024:
        add("session","SESSION","session","bounded frame memory",reasons=["FRAME_BUDGET_EXCEEDED"]); return finish()
    images={f["frame_id"]:session.frame(f) for f in frames}
    anchor=images[regions["anchor_frame_id"]]
    quality={}
    for scope, mask in session.masks.items():
        metrics=quality_metrics(anchor,mask); reasons=quality_reasons(metrics,config)
        numeric={k:v for k,v in metrics.items() if k not in ("valid","reason")}
        quality[scope]=add(f"quality-{scope}","QUALITY",scope,"region quality prerequisites",numeric,reasons,captures=[regions["anchor_frame_id"]],supported=not reasons)
    points={scope:corners(anchor,mask) for scope,mask in session.masks.items() if scope!="background"}
    motion_indices=[i for i,f in enumerate(frames) if f["phase"]=="MOTION"]
    prompt=meta.get("motion_request")
    prompt_time=timestamp_ns(prompt["prompt_elapsed_ns"]) if prompt and meta["device"]["timestamp_source"]=="REALTIME" else None
    motion_indices=[i for i in motion_indices if prompt_time is not None and timestamp_ns(frames[i]["timestamp_ns"])>=prompt_time]
    motion_window=len(motion_indices)>=2 and motion_indices==list(range(motion_indices[0],motion_indices[-1]+1))
    last=motion_indices[-1] if motion_window else len(frames)-1
    motion_start=motion_indices[0] if motion_window else 0
    sequence=frames[:last+1]; sequence_images=[images[f["frame_id"]] for f in sequence]
    tracks={scope:continuous_tracks(sequence_images,p,config["lk_fb_max_px"],motion_start) for scope,p in points.items()}
    seq_ids=[f["frame_id"] for f in sequence]
    image_link=verify_original_image_link(session,anchor,points,config)
    anchor_reason=anchor_status(meta,seq_ids,tracks["claim"][2],config["track_retention_min"],image_link_verified=image_link)
    claim_points=points["claim"]
    _,final_claim_points,_,_=tracks["claim"]
    if len(claim_points)<config["min_claim_corners"] or len(final_claim_points)<config["min_claim_corners"] or not spread(claim_points) or not spread(final_claim_points):
        anchor_reason=anchor_reason or "ANCHOR_INSUFFICIENT_POINTS"
    if not quality.get("claim"):
        anchor_reason=anchor_reason or "QUALITY_INVALID"
    anchor_metrics={"track_retention":min(tracks["claim"][2],default=0)}
    if image_link:anchor_metrics["original_link_method"]="IMAGE_VERIFIED"
    anchored=add("anchor","DAMAGE_ANCHOR","claim","continuous disputed region linked to original",anchor_metrics,[anchor_reason] if anchor_reason else None,["quality-claim"],seq_ids,not anchor_reason)
    try:
        values,states,valid,used,slot_reason=_stable_slots(session,config,frames,images,anchor,points["object"])
    except (cv2.error, np.linalg.LinAlgError):
        values,states,valid,used,slot_reason=[],[],[],[],"REGISTRATION_FAILED"
    light_results={}
    for scope,mask in session.masks.items():
        reasons=[]; light_result=None
        if slot_reason: reasons.append(slot_reason)
        else:
            light_result,reason=light_maps(values,states,mask,valid)
            if reason: reasons.append(reason)
        metrics=light_result["metrics"] if light_result else {}
        if light_result:
            corr=metrics["correlation"]
            metrics["response_band"]="RESPONDS_DEV" if corr is not None and corr>=config["torch_corr_min"] and metrics["relative_change"]>=config["torch_rel_change_min"] and metrics["snr_proxy"]>=config["torch_min_snr_start"] else "WEAK_OR_AMBIGUOUS_DEV"
            if metrics["coverage"]<config["min_valid_fraction"]: reasons.append("LOW_VALID_COVERAGE")
            if metrics["valid_pixels"]<config["min_roi_pixels"]: reasons.append("ROI_TOO_SMALL")
        if not quality.get(scope): reasons.append("QUALITY_INVALID")
        if scope=="claim" and not anchored: reasons.append("ANCHOR_UNPROVEN")
        if light_result and reasons:metrics["response_band"]="UNAVAILABLE"
        deps=[f"quality-{scope}"]+(["anchor"] if scope=="claim" else [])
        ok=add(f"light-{scope}","LIGHT_RESPONSE",scope,"registered controlled illumination measurement",metrics,reasons,deps,used,not reasons)
        light_results[scope]=light_result if ok else None
    comparison=compare_reference(light_results.get("claim"),light_results.get("reference") if regions["reference_comparability"]=="REVIEWED" else None)
    if "light-reference" in {o["id"] for o in observations}:
        deps=["light-claim","light-reference"]
        reason=comparison.pop("reason",None); comparison.pop("state",None)
        add("light-local","LIGHT_COMPARISON","claim","claim response relative to comparable reference",comparison,[reason] if reason else None,deps,used,reason is None)
    else:
        add("light-local","LIGHT_COMPARISON","claim","claim response relative to comparable reference",reasons=["NO_VALID_COMPARABLE_REFERENCE"])
    rotation=None
    if motion_window and meta["device"]["timestamp_source"]=="REALTIME":
        rotation=rotation_degrees(session.sensors["gyro"],timestamp_ns(frames[motion_start]["timestamp_ns"]),timestamp_ns(frames[last]["timestamp_ns"]))
    obj0,obj1,_,flow_energy=tracks["object"]
    direction=direction_check(obj0,obj1,meta["motion_request"]["direction"] if meta["motion_request"] else None,rotation,config["min_flow_px"],config["max_rotation_deg_start"])
    state=direction.pop("state"); reason=direction.pop("reason",None)
    valid_motion=bool(motion_window and state=="MATCHES" and anchored and quality.get("object"))
    add("motion","MOTION","session","requested lateral image movement with limited measured rotation",direction,[reason or ("MOTION_MISMATCH" if state=="MISMATCH" else "MOTION_UNPROVEN")] if not valid_motion else None,["anchor","quality-object"],seq_ids,valid_motion)
    timing={"state":"NOT_MEASURABLE","reason":"INSUFFICIENT_TIMING_SAMPLES"}
    if motion_window:
        start=motion_start
        times=[timestamp_ns(f["timestamp_ns"]) for f in sequence[start:]]
        flows=flow_energy[start:]
        if len(times)==len(flows)+1 and all(value is not None for value in flows):
            velocity=[value/((b-a)/1e9) for value,a,b in zip(flows,times,times[1:])]
            timing=timing_summary(times,velocity,session.sensors["accel"],meta["device"]["timestamp_source"])
    timing_state=timing.pop("state"); timing_reason=timing.pop("reason",None)
    if timing_reason is None:timing["timing_band"]="MATCHES_DEV" if timing["energy_correlation"]>=config["motion_energy_corr_min"] and timing["onset_difference_ms"]<=config["motion_onset_tolerance_ms"] else "WEAK_OR_MISMATCH_DEV"
    if not valid_motion and timing_reason is None:timing_reason="MOTION_UNPROVEN"
    add("motion-timing","MOTION_TIMING","session","sensor and vision motion energy timing measurement",timing,[timing_reason] if timing_reason else None,["motion"],seq_ids,valid_motion and timing_state=="MEASURED_DESCRIPTION")
    if valid_motion and len(obj0)>=config["min_object_corners"] and spread(obj0):
        matrix,inliers=homography(obj0,obj1,threshold_px=config["ransac_threshold_px"])
        geometry=geometry_summary(obj0,obj1,matrix,config["ransac_threshold_px"]) if matrix is not None else None
        if geometry:
            geometry["ransac_inlier_fraction"]=float(inliers.mean())
            residual=geometry["median_residual_px"]; fraction=geometry["ransac_inlier_fraction"]
            geometry["plane_band"]="PLANAR_COMPATIBLE_DEV" if residual<=config["geometry_planar_residual_px"] and fraction>=config["geometry_planar_inlier_min"] else "NONPLANAR_COMPATIBLE_DEV" if residual>=config["geometry_nonplanar_residual_px"] and fraction<=config["geometry_nonplanar_inlier_max"] else "AMBIGUOUS_DEV"
    else: geometry=None
    add("geometry-object","GEOMETRY","object","object-wide plane compatibility measurement",geometry,["INADEQUATE_GEOMETRY"] if geometry is None else None,["motion"],seq_ids,geometry is not None)
    local=None
    if valid_motion and regions["reference_comparability"]=="REVIEWED" and quality.get("reference") and "reference" in tracks:
        ref0,ref1,_,_=tracks["reference"]; cl0,cl1,_,_=tracks["claim"]
        if len(ref0)>=config["min_ref_corners"] and len(cl0)>=config["min_claim_corners"]:
            local=compare_local_geometry(*split_reference(ref0,ref1),cl0,cl1,config["min_flow_px"],config["ransac_threshold_px"])
    metrics={}; reason="NO_VALID_COMPARABLE_REFERENCE"
    if local:
        reason=local.get("reason")
        for key in ("reference","claim"):
            if key in local: metrics.update({f"{key}_{k}":v for k,v in local[key].items()})
        for key in ("median_residual_delta_px","normalized_delta","reference_projection_model"):
            if key in local: metrics[key]=local[key]
    deps=["motion"]+(["quality-reference"] if "reference" in quality else [])
    add("geometry-local","GEOMETRY_COMPARISON","claim","held-out local reference residual comparison",metrics,[reason] if reason else None,deps,seq_ids,reason is None)
    return finish()
