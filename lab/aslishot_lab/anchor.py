"""Explicit tracking continuity and original linkage."""
from .schema import timestamp_ns


def anchor_status(session: dict, frame_ids: list[str], claim_retention: list[float], minimum_retention=.4):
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
    if photo["frame_timestamp_ns"] != frames[frame_ids[0]]["timestamp_ns"]:
        return "ORIGINAL_LINK_UNPROVEN"
    times = [timestamp_ns(frames[frame_id]["timestamp_ns"]) for frame_id in frame_ids]
    if any(b<=a or b-a>500_000_000 for a,b in zip(times,times[1:])):
        return "FRAME_GAP"
    if any(reason in {"LENS_SWITCH","CAMERA_REBIND","OBJECT_SWAP","OCCLUSION"} for reason in session["session_errors"]):
        return "CAPTURE_INTERRUPTED"
    if len(frame_ids)<2 or min(claim_retention,default=0)<minimum_retention:
        return "TRACK_LOST"
    return None
