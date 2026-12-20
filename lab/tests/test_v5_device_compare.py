from copy import deepcopy

import pytest

from scripts.compare_v5_device import compare


BUILD = {"source_sha": "a"*40, "apk_sha256": "a"*64, "config_sha256": "b"*64, "gemma_sha256": "c"*64}
EMPTY = {"session_id": "attempt-1", "damage": None, "same": None, "match": "NO", "physical_label": None,
         "blanket_clearance": False, "elapsed_ms": None}


def cases():
    return {
        "baseline_build": BUILD, "candidate_build": dict(BUILD, apk_sha256="d"*64),
        "cases": [
            {"case_id": "broken", "mode": "LIVE", "truth": "DAMAGE", "baseline": dict(EMPTY, blanket_clearance=True),
             "candidate": dict(EMPTY, damage="YES", elapsed_ms=8)},
            {"case_id": "wrong", "mode": "SAVED", "truth": "WRONG_ITEM", "baseline": dict(EMPTY, same="YES"),
             "candidate": dict(EMPTY, same="NO", damage="YES")},
        ],
    }


def test_pairs_keep_legacy_unavailable_and_use_relevant_axis():
    result = compare(cases())["summary"]
    assert result["LIVE"]["baseline"]["unavailable"] == 1
    assert result["LIVE"]["baseline"]["blanket_clearance_on_damage_or_wrong_item"] == 1
    assert result["LIVE"]["candidate"]["correct"] == 1
    assert result["LIVE"]["candidate"]["median_elapsed_ms"] == 8
    assert result["SAVED"]["baseline"]["incorrect"] == 1
    assert result["SAVED"]["candidate"]["correct"] == 1


def test_duplicate_scenario_and_invalid_timing_rejected():
    data = deepcopy(cases())
    data["cases"].append(data["cases"][0])
    with pytest.raises(ValueError, match="case ID"):
        compare(data)
    data = deepcopy(cases())
    data["cases"][0]["candidate"]["elapsed_ms"] = -1
    with pytest.raises(ValueError, match="timing"):
        compare(data)
