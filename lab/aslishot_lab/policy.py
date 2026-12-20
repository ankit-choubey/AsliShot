"""Conservative Round 2 outcome and one-step recovery."""
import math


def decide(source: str, observations: list[dict], config: dict, *, calibration_validated=False,
           required_ids: tuple[str, ...] = ("anchor", "quality-claim", "light-claim", "geometry-local", "motion"),
           integrity_valid=False) -> dict:
    by_id = {obs["id"]: obs for obs in observations}
    if source != "LIVE_CAMERA":
        return {"outcome": "INCONCLUSIVE", "reason_codes": ["LIVE_EVIDENCE_REQUIRED"]}
    if not calibration_validated or config["calibration_run_id"] is None:
        return {"outcome": "INCONCLUSIVE", "reason_codes": ["DEVELOPMENT_OR_UNVALIDATED_CALIBRATION"]}
    if not integrity_valid:
        return {"outcome": "INCONCLUSIVE", "reason_codes": ["INTEGRITY_UNVERIFIED"]}
    if any(by_id.get(key, {}).get("state") != "SUPPORTED" for key in required_ids):
        return {"outcome": "INCONCLUSIVE", "reason_codes": ["REQUIRED_OBSERVATION_UNAVAILABLE"]}
    # Physical presentation classification stays disabled without separately validated corroboration.
    # A future calibrated implementation must demonstrate the actual policy before enabling passes.
    return {"outcome": "INCONCLUSIVE", "reason_codes": ["PRESENTATION_POLICY_NOT_VALIDATED"]}


def recovery(observations: list[dict], attempt: int, config: dict, *, user_allows: bool, elapsed_s: float, budget_s: float, allowed_actions: set[str] | None = None) -> str | None:
    if not user_allows or attempt<0 or not math.isfinite(elapsed_s) or not math.isfinite(budget_s) or elapsed_s<0 or budget_s<=0 or attempt >= min(config["max_extra_captures"], 1) or elapsed_s >= budget_s:
        return None
    reasons = {reason for obs in observations for reason in obs["reason_codes"] if obs["state"] == "INCONCLUSIVE"}
    for codes, action, seconds in (
        ({"REGIONS_UNCONFIRMED", "ORIGINAL_LINK_UNPROVEN", "TRACK_LOST", "FRAME_GAP", "ANCHOR_INSUFFICIENT_POINTS"}, "RETAKE_CLAIM_REGION", 5),
        ({"BLUR", "LOW_VALID_COVERAGE"}, "HOLD_STEADY", 3),
        ({"ROI_TOO_SMALL"}, "MOVE_CLOSER", 4),
        ({"GLARE"}, "CHANGE_ANGLE", 4),
        ({"NO_VALID_COMPARABLE_REFERENCE", "REFERENCE_PROJECTION_UNSTABLE", "UNRELIABLE_REFERENCE_PLANE", "HELDOUT_REFERENCE_ERROR", "INSUFFICIENT_SPREAD", "TOO_FEW_HELDOUT_POINTS"}, "SELECT_REFERENCE", 4),
        ({"ROTATION_EXCESSIVE", "INSUFFICIENT_LATERAL_MOTION", "INADEQUATE_GEOMETRY", "MOTION_MISMATCH"}, "MOVE_SIDEWAYS", 4),
    ):
        if (allowed_actions is None or action in allowed_actions) and reasons & codes and elapsed_s + seconds <= budget_s:
            return action
    return None
