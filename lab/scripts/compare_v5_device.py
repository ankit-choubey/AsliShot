"""Summarize the same labeled scenarios for two Android builds."""
import argparse
import json
import math
from pathlib import Path
import re
import statistics

from aslishot_lab.schema import read_json

_SHA = re.compile("[0-9a-f]{64}")
_BUILD = {"source_sha", "apk_sha256", "config_sha256", "gemma_sha256"}
_CASE = {"case_id", "mode", "truth", "baseline", "candidate"}
_RESULT = {"session_id", "damage", "same", "match", "physical_label", "blanket_clearance", "elapsed_ms"}
_TRUTH = {"DAMAGE", "INTACT", "WRONG_ITEM", "SAME_ITEM"}
_ANSWER = {"YES", "NO", "UNCLEAR", None}


def _validate_build(build):
    if not isinstance(build, dict) or set(build) != _BUILD:
        raise ValueError("Invalid build identity")
    for key, value in build.items():
        pattern = re.compile("[0-9a-f]{40}") if key == "source_sha" else _SHA
        if not isinstance(value, str) or not pattern.fullmatch(value):
            raise ValueError(f"Invalid build {key}")


def _validate_result(result):
    if not isinstance(result, dict) or set(result) != _RESULT:
        raise ValueError("Invalid case result")
    if not isinstance(result["session_id"], str) or not result["session_id"].strip():
        raise ValueError("Missing session identity")
    if any(result[key] not in _ANSWER for key in ("damage", "same", "match")):
        raise ValueError("Unknown advisory answer")
    if result["physical_label"] is not None and not isinstance(result["physical_label"], str):
        raise ValueError("Invalid physical label")
    if type(result["blanket_clearance"]) is not bool:
        raise ValueError("Record observed headline classification")
    elapsed = result["elapsed_ms"]
    if elapsed is not None and (type(elapsed) not in (int, float) or not math.isfinite(elapsed) or elapsed < 0):
        raise ValueError("Invalid timing")


def compare(document):
    if not isinstance(document, dict) or set(document) != {"baseline_build", "candidate_build", "cases"}:
        raise ValueError("Invalid device comparison document")
    for side in ("baseline", "candidate"):
        _validate_build(document[f"{side}_build"])
    cases = document["cases"]
    if not isinstance(cases, list) or not cases:
        raise ValueError("Require labeled case pairs")
    ids = set()
    for case in cases:
        if not isinstance(case, dict) or set(case) != _CASE:
            raise ValueError("Invalid case pair")
        case_id = case["case_id"]
        if not isinstance(case_id, str) or not case_id.strip() or case_id in ids:
            raise ValueError("Duplicate or invalid case ID")
        ids.add(case_id)
        if case["mode"] not in ("SAVED", "LIVE") or case["truth"] not in _TRUTH:
            raise ValueError("Invalid case mode or ground truth")
        for side in ("baseline", "candidate"):
            _validate_result(case[side])

    summaries = {}
    for mode in ("SAVED", "LIVE"):
        subset = [case for case in cases if case["mode"] == mode]
        if not subset:
            continue
        sides = {}
        for side in ("baseline", "candidate"):
            counts = {"cases": len(subset), "correct": 0, "incorrect": 0, "unavailable": 0,
                      "blanket_clearance": 0, "blanket_clearance_on_damage_or_wrong_item": 0}
            times = []
            for case in subset:
                result = case[side]
                truth = case["truth"]
                field = "damage" if truth in ("DAMAGE", "INTACT") else "same"
                answer = result[field]
                expected = "YES" if truth in ("DAMAGE", "SAME_ITEM") else "NO"
                if answer is None or answer == "UNCLEAR":
                    counts["unavailable"] += 1
                else:
                    counts["correct" if answer == expected else "incorrect"] += 1
                if result["blanket_clearance"]:
                    counts["blanket_clearance"] += 1
                    if truth in ("DAMAGE", "WRONG_ITEM"):
                        counts["blanket_clearance_on_damage_or_wrong_item"] += 1
                if result["elapsed_ms"] is not None:
                    times.append(result["elapsed_ms"])
            counts["timed_cases"] = len(times)
            counts["median_elapsed_ms"] = statistics.median(times) if times else None
            sides[side] = counts
        summaries[mode] = sides
    return {"baseline_build": document["baseline_build"], "candidate_build": document["candidate_build"],
            "summary": summaries}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("case_pairs", type=Path)
    args = parser.parse_args()
    try:
        print(json.dumps(compare(read_json(args.case_pairs)), indent=2, allow_nan=False))
    except (OSError, ValueError, TypeError) as error:
        parser.exit(1, f"Invalid device comparison input: {error}\n")


if __name__ == "__main__":
    main()
