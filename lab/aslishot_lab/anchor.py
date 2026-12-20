"""Explicit tracking continuity and original linkage."""
import cv2
import numpy as np

from .schema import timestamp_ns
from .tracking import homography, spread, track_pair, warp_to_anchor


def anchor_status(session: dict, frame_ids: list[str], claim_retention: list[float], minimum_retention=.4, *, image_link_verified=False):
    regions = session.get("region_set")
    photo = session.get("main_photo")
    if not regions or not regions["user_confirmed"]:
        return "REGIONS_UNCONFIRMED"
    if not photo or photo["continuity_status"] != "LINKED" or photo["analysis_frame_id"] != regions["anchor_frame_id"]:
        return "ORIGINAL_LINK_UNPROVEN"
    if not frame_ids or frame_ids[0] != regions["anchor_frame_id"] or len(claim_retention) != len(frame_ids)-1:
        return "ANCHOR_SEQUENCE_INCOMPLETE"
    frames = {frame["frame_id"]:frame for frame in session["frames"]}
    if not frame_ids or any(frame_id not in frames for frame_id in frame_ids):
        return "ANCHOR_SEQUENCE_INCOMPLETE"
    if photo["frame_timestamp_ns"] != frames[frame_ids[0]]["timestamp_ns"] and not image_link_verified:
        return "ORIGINAL_LINK_UNPROVEN"
    times = [timestamp_ns(frames[frame_id]["timestamp_ns"]) for frame_id in frame_ids]
    if any(b<=a or b-a>500_000_000 for a,b in zip(times,times[1:])):
        return "FRAME_GAP"
    if any(reason in {"LENS_SWITCH","CAMERA_REBIND","OBJECT_SWAP","OCCLUSION"} for reason in session["session_errors"]):
        return "CAPTURE_INTERRUPTED"
    if len(frame_ids)<2 or min(claim_retention,default=0)<minimum_retention:
        return "TRACK_LOST"
    return None


def verify_original_image_link(session, anchor, points, config):
    """Bounded distinct-exposure linkage with an actual known coordinate transform."""
    meta=session.metadata
    photo=meta.get("main_photo")
    regions=meta.get("region_set")
    if not photo or not regions or photo["continuity_status"]!="LINKED" or photo["analysis_frame_id"]!=regions["anchor_frame_id"]:
        return False
    frame=next(f for f in meta["frames"] if f["frame_id"]==regions["anchor_frame_id"])
    if photo["frame_timestamp_ns"] is None or meta["device"]["timestamp_source"]!="REALTIME":
        return False
    difference=abs(timestamp_ns(photo["frame_timestamp_ns"])-timestamp_ns(frame["timestamp_ns"]))
    if difference==0 or difference>150_000_000:
        return False
    transform=meta.get("transforms",{}).get("main_to_analysis")
    if transform is None:
        return False
    try:
        image,width,height=session.main_gray()
        sy,sx=image.shape[0]/height,image.shape[1]/width
        sample_scale=np.array([[sx,0,(sx-1)/2],[0,sy,(sy-1)/2],[0,0,1]],float)
        anchor_to_sample=sample_scale @ np.linalg.inv(np.asarray(transform,float).reshape(3,3))
        if not np.isfinite(anchor_to_sample).all():
            return False
        aligned,valid=warp_to_anchor(image,anchor_to_sample,anchor.shape)
        for scope,minimum in (("object",config["min_object_corners"]),("claim",config["min_claim_corners"])):
            source=np.asarray(points[scope])
            if len(source)<minimum or not spread(source):return False
            target,ok=track_pair(anchor,aligned,source,config["lk_fb_max_px"])
            start=source[ok]; end=target[ok]
            if not len(start):return False
            start_idx=np.floor(start).astype(int); end_idx=np.floor(end).astype(int)
            inside=valid[start_idx[:,1],start_idx[:,0]] & valid[end_idx[:,1],end_idx[:,0]]
            start,end=start[inside],end[inside]
            if len(start)<minimum or len(start)/len(source)<config["track_retention_min"] or not spread(start):return False
            if np.mean(np.linalg.norm(end-start,axis=1)<=3.0)<.8:return False
            _,inliers=homography(start,end,threshold_px=config["ransac_threshold_px"])
            if inliers is None or inliers.mean()<.8:return False
        return True
    except (ValueError,OSError,cv2.error,np.linalg.LinAlgError):
        return False
