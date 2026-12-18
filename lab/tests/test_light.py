import numpy as np
import pytest

from aslishot_lab.light import light_maps, compare_reference, slot_median


def test_light_witness_and_off_noise():
    mask = np.ones((16, 16), bool)
    states = [0, 1, 0, 1, 0, 1]
    images = np.array([np.full(mask.shape, 80 + 24 * state) for state in states])
    result, reason = light_maps(images, states, mask)
    assert reason is None
    assert result["metrics"]["relative_change"] == pytest.approx(.3)
    assert result["metrics"]["correlation"] == pytest.approx(1)
    assert result["metrics"]["noise_code"] == 0
    assert result["metrics"]["transition_positive_fraction"] == 1
    assert compare_reference(result, result)["relative_response_delta"] == 0
    assert compare_reference(result, None)["state"] == "INCONCLUSIVE"
    constant, _ = light_maps(np.full_like(images, 80), states, mask)
    assert constant["metrics"]["correlation"] is None


def test_light_invalid_states_and_registration():
    mask = np.ones((8, 8), bool)
    images = np.full((4, 8, 8), 80)
    assert light_maps(images, [0, 0, 0, 1], mask)[1] == "INSUFFICIENT_STABLE_SLOTS"
    assert light_maps(images, [0, 0, 1, 1], mask)[1] == "INSUFFICIENT_TRANSITIONS"
    assert light_maps(np.full_like(images, 255), [0, 1, 0, 1], mask)[1] == "INSUFFICIENT_PIXELS"
    assert light_maps(images, [0, 1, 0, 1], mask, np.zeros_like(images))[1] == "INSUFFICIENT_PIXELS"
    values, valid = slot_median([images[0], images[0]+1], [mask, mask])
    assert values[0, 0] == 80.5 and valid.all()
