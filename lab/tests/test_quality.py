import numpy as np
import pytest

from aslishot_lab.quality import quality_metrics, quality_reasons
from aslishot_lab.schema import ROOT, read_json


def test_quality_known_math():
    y = np.indices((8, 8)).sum(axis=0) % 2 * 40 + 100
    mask = np.ones(y.shape, np.uint8) * 255
    result = quality_metrics(y.astype(np.uint8), mask)
    assert result["laplacian_variance"] == 25600
    assert result["valid_fraction"] == 1


def test_quality_invalid():
    mask = np.full((32, 32), 255, np.uint8)
    config = read_json(ROOT / "config/thresholds.v4.dev.json")
    assert quality_metrics(mask, mask)["valid"] is False
    assert quality_metrics(mask, np.zeros_like(mask))["reason"] == "EMPTY_REGION"
    assert "BLUR" in quality_reasons(quality_metrics(np.full_like(mask, 80), mask), config)
    with pytest.raises(ValueError):
        quality_metrics(mask.astype(float), mask)
