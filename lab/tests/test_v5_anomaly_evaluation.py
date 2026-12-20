import hashlib
import json

import pytest

from aslishot_lab.v5.anomaly_evaluation import evaluate


def manifest(tmp_path, leak=False):
    examples = []
    for item_id, group, split, label, data in [
        ("ref", "g1", "reference", "NORMAL", [[1, 0]]),
        ("normal", "g1" if leak else "g2", "heldout", "NORMAL", [[2, 0]]),
        ("defect", "g3", "heldout", "ANOMALY", [[0, 1]]),
        ("invalid", "g4", "heldout", "ANOMALY", [[0, 0]]),
    ]:
        raw = json.dumps(data).encode()
        name = item_id + ".json"
        (tmp_path / name).write_bytes(raw)
        examples.append({
            "item_id": item_id, "group": group, "split": split, "label": label,
            "path": name, "sha256": hashlib.sha256(raw).hexdigest(), "source": "synthetic fixture",
        })
    path = tmp_path / "manifest.json"
    path.write_text(json.dumps({"extractor": "fixture", "revision": "v1", "license": "test data", "examples": examples}))
    return path


def test_locked_threshold_holds_abstentions_in_denominator(tmp_path):
    result = evaluate(manifest(tmp_path), threshold=.5)
    assert result["attempted"] == 3
    assert result["counts"] == {
        "true_positive": 1, "false_positive": 0, "true_negative": 1, "false_negative": 0, "unavailable": 1,
    }


def test_reject_group_leak_and_tampering(tmp_path):
    with pytest.raises(ValueError, match="crosses splits"):
        evaluate(manifest(tmp_path, leak=True), threshold=.5)
    path = manifest(tmp_path)
    (tmp_path / "normal.json").write_text("[[0, 2]]")
    with pytest.raises(ValueError, match="descriptor artifact"):
        evaluate(path, threshold=.5)
