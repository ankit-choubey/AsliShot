import numpy as np
import pytest

from aslishot_lab.v5.anomaly import nearest_normal_distance


def test_nearest_normal_distance_and_input_order():
    normal = [[1, 0, 0], [0, 2, 0]]
    query = [[0, 0, 1], [0, 3, 0], [-1, 0, 0], [1, 1, 0]]
    assert nearest_normal_distance(normal, query) == pytest.approx([1, 0, 1, 1 - 2**-.5])


def test_blocks_preserve_best_neighbor():
    normal = np.tile([1, 0], (1025, 1))
    normal[-1] = [0, 1]
    query = np.tile([0, 1], (129, 1))
    assert nearest_normal_distance(normal, query) == pytest.approx(np.zeros(129))


@pytest.mark.parametrize("normal,query", [
    ([[0, 0]], [[1, 1]]), ([[float("nan"), 0]], [[1, 1]]),
    ([], [[1, 1]]), ([[1, 1]], [[1, 1, 1]]),
])
def test_invalid_descriptors(normal, query):
    with pytest.raises(ValueError):
        nearest_normal_distance(normal, query)
