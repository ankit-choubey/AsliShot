import pytest

from aslishot_lab.schema import ROOT, read_json
from aslishot_lab.v5.recovery import ClaimCategory, EvidenceGap, NextAction, next_action


@pytest.mark.parametrize("case", read_json(ROOT / "fixtures/v5/recovery.json"))
def test_recovery_vectors(case):
    args = {key: value for key, value in case.items() if key != "expected"}
    args["category"] = ClaimCategory(args["category"])
    args["gap"] = EvidenceGap(args["gap"])
    for key in ("available_actions", "completed_actions"):
        args[key] = {NextAction(action) for action in args[key]}
    assert next_action(**args) == NextAction(case["expected"])
