import pytest
from jsonschema import ValidationError

from aslishot_lab.schema import ROOT, read_json, strict_json, timestamp_ns, safe_relative, validate, validate_graph


def test_shared_fixtures():
    validate("session", read_json(ROOT / "fixtures/partial-session.json"))
    validate("observation", read_json(ROOT / "fixtures/observation.json"))
    validate("receipt", read_json(ROOT / "fixtures/receipt.json"))
    validate("model-manifest", read_json(ROOT / "fixtures/model-manifest.json"))
    config = read_json(ROOT / "config/thresholds.v4.dev.json")
    validate("thresholds", config)
    assert config["calibration_run_id"] is None
    assert config["max_extra_captures"] == 1


def test_malformed_contracts():
    sample = read_json(ROOT / "fixtures/partial-session.json")
    for field, value in (("source", "FAKE"), ("session_id", "invalid"), ("attempt", -1)):
        with pytest.raises(ValidationError):
            validate("session", {**sample, field: value})
    for raw in (b'{"a":1,"a":2}', b'{"a":NaN}'):
        with pytest.raises(ValueError):
            strict_json(raw)
    assert timestamp_ns("9223372036854775807") == 2**63-1
    for value in ("9223372036854775808", "001", "-1", 12):
        with pytest.raises(ValueError):
            timestamp_ns(value)
    for value in ("/etc/passwd", "../secret", "frames//a", "a\\b"):
        with pytest.raises(ValueError):
            safe_relative(value)


def test_dependency_integrity():
    anchor = read_json(ROOT / "fixtures/observation.json")
    validate_graph([anchor])
    with pytest.raises(ValueError):
        validate_graph([anchor, anchor])
    dependent = {**anchor, "id": "obs-light", "depends_on": [anchor["id"]], "state": "SUPPORTED"}
    with pytest.raises(ValueError):
        validate_graph([anchor, dependent])
    with pytest.raises(ValueError):
        validate_graph([dependent])


def test_strict_overflow_and_slot_configuration():
    with pytest.raises(ValueError,match="nonfinite"):
        strict_json(b'{"x":1e999}')
    with pytest.raises(ValueError):safe_relative("frames/name\n.png")
    config=read_json(ROOT/"config/thresholds.v4.dev.json")
    with pytest.raises(ValidationError):validate("thresholds",{**config,"min_on_slots":1})
