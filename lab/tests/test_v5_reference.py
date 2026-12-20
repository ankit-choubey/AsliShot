import hashlib
import json

import pytest

from aslishot_lab.v5.reference import PartObservation, Reference
from aslishot_lab.v5.vision import Association, Component, Visibility


def load(**extra):
    raw = json.dumps({"version": "v1", "sku": "TRIPOD-01", "expected_parts": ["head"], **extra}).encode()
    return Reference.load(raw, hashlib.sha256(raw).hexdigest())


def test_digest_bound_reference_and_sku():
    reference = load()
    assert reference.compare_sku("TRIPOD-01") == Association.CONSISTENT
    assert reference.compare_sku("TRIPOD-02") == Association.POSSIBLE_MISMATCH
    assert reference.compare_sku(None) == Association.UNKNOWN
    assert reference.compare_sku(" unreadable ") == Association.UNKNOWN
    with pytest.raises(ValueError, match="digest mismatch"):
        Reference.load(b"{}", "0"*64)


def test_missing_component_requires_visible_aligned_attachment():
    reference = load()
    observation = PartObservation.NOT_VISIBLE_IN_EXPECTED_LOCATION
    for visibility in (Visibility.PARTIAL, Visibility.NOT_VISIBLE, Visibility.UNKNOWN):
        assert reference.compare_part("head", observation, visibility, True) == Component.UNKNOWN
    assert reference.compare_part("head", observation, Visibility.ADEQUATE, False) == Component.UNKNOWN
    assert reference.compare_part("head", observation, Visibility.ADEQUATE, True) == Component.POSSIBLY_MISSING
    assert reference.compare_part("head", PartObservation.OCCLUDED, Visibility.PARTIAL, False) == Component.OCCLUDED
    assert reference.compare_part("head", PartObservation.PRESENT, Visibility.ADEQUATE, True) == Component.PRESENT
    assert reference.compare_part("unknown", observation, Visibility.ADEQUATE, True) == Component.NOT_EXPECTED


@pytest.mark.parametrize("fields", [{"sku": ""}, {"expected_parts": ["head", "head"]}, {"unexpected": True}])
def test_invalid_reference(fields):
    with pytest.raises(ValueError):
        load(**fields)
