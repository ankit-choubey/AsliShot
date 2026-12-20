"""Deterministic V5 guidance driven by verified evidence gaps."""
from enum import Enum


class ClaimCategory(str, Enum):
    DAMAGE = "DAMAGE"
    WRONG_ITEM = "WRONG_ITEM"
    OTHER = "OTHER"


class NextAction(str, Enum):
    OVERVIEW = "OVERVIEW"
    DAMAGE_CLOSEUP = "DAMAGE_CLOSEUP"
    ATTACHMENT_POINT = "ATTACHMENT_POINT"
    SEAL_OR_BOUNDARY = "SEAL_OR_BOUNDARY"
    LABEL = "LABEL"
    ALTERNATE_ANGLE = "ALTERNATE_ANGLE"
    MOVE_SIDEWAYS = "MOVE_SIDEWAYS"
    HOLD_STEADY = "HOLD_STEADY"
    MOVE_CLOSER = "MOVE_CLOSER"
    SELECT_REFERENCE = "SELECT_REFERENCE"
    COMPARE_EXPECTED_PART = "COMPARE_EXPECTED_PART"
    MANUAL_REVIEW = "MANUAL_REVIEW"
    FINISH = "FINISH"


class EvidenceGap(str, Enum):
    NONE = "NONE"
    OVERVIEW = "OVERVIEW"
    DETAIL = "DETAIL"
    ATTACHMENT = "ATTACHMENT"
    BOUNDARY = "BOUNDARY"
    LABEL = "LABEL"
    ANGLE = "ANGLE"
    MOTION = "MOTION"
    BLUR = "BLUR"
    SCALE = "SCALE"
    REFERENCE = "REFERENCE"
    EXPECTED_PART = "EXPECTED_PART"


_ACTIONS = {
    EvidenceGap.OVERVIEW: NextAction.OVERVIEW,
    EvidenceGap.DETAIL: NextAction.DAMAGE_CLOSEUP,
    EvidenceGap.ATTACHMENT: NextAction.ATTACHMENT_POINT,
    EvidenceGap.BOUNDARY: NextAction.SEAL_OR_BOUNDARY,
    EvidenceGap.LABEL: NextAction.LABEL,
    EvidenceGap.ANGLE: NextAction.ALTERNATE_ANGLE,
    EvidenceGap.MOTION: NextAction.MOVE_SIDEWAYS,
    EvidenceGap.BLUR: NextAction.HOLD_STEADY,
    EvidenceGap.SCALE: NextAction.MOVE_CLOSER,
    EvidenceGap.REFERENCE: NextAction.SELECT_REFERENCE,
    EvidenceGap.EXPECTED_PART: NextAction.COMPARE_EXPECTED_PART,
}
_DAMAGE_ACTIONS = {
    NextAction.DAMAGE_CLOSEUP, NextAction.ATTACHMENT_POINT, NextAction.SEAL_OR_BOUNDARY,
    NextAction.COMPARE_EXPECTED_PART,
}


def next_action(
    *, category: ClaimCategory, gap: EvidenceGap, integrity_invalid: bool, product_mismatch: bool,
    capture_consented: bool, safe_to_capture: bool, remaining_attempts: int, remaining_millis: int,
    available_actions: set[NextAction], completed_actions: set[NextAction],
) -> NextAction:
    """Return one suggestion. The caller owns the capture lifecycle and budget accounting."""
    if integrity_invalid or product_mismatch:
        return NextAction.MANUAL_REVIEW
    if gap == EvidenceGap.NONE:
        return NextAction.FINISH
    if not capture_consented or not safe_to_capture or remaining_attempts <= 0 or remaining_millis <= 0:
        return NextAction.MANUAL_REVIEW
    action = _ACTIONS.get(gap)
    if action is None or action not in available_actions or action in completed_actions:
        return NextAction.MANUAL_REVIEW
    if category != ClaimCategory.DAMAGE and action in _DAMAGE_ACTIONS:
        return NextAction.MANUAL_REVIEW
    return action
