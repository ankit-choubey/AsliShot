import numpy as np
from PIL import Image
import pytest

from aslishot_lab.v5.regional_forensics import Region, fake_score, imdet_input, region_plan


def test_regions_preserve_original_coordinates():
    regions = region_plan(120, 80)
    assert regions[0].box == (20, 0, 100, 80)
    assert regions[-1].box == (80, 40, 120, 80)
    assert len(region_plan(63, 63)) == 1
    assert region_plan(31, 100) == ()


def test_model_input_and_fake_index():
    image = Image.new("RGB", (80, 64), (255, 0, 128))
    tensor = imdet_input(image, region_plan(*image.size)[0])
    assert tensor.shape == (3, 256, 256) and tensor.dtype == np.float32 and tensor.flags.c_contiguous
    assert tensor[:, 0, 0] == pytest.approx([1, 0, 128/255])
    assert fake_score([1000, 0]) == 1
    assert fake_score([0, 1000]) == 0
    assert fake_score([1e308, -1e308]) == 1
    assert fake_score([-1e308, 1e308]) == 0
    with pytest.raises(ValueError, match="inside"):
        imdet_input(image, Region("invalid", (-1, 0, 31, 32)))
    with pytest.raises(ValueError):
        fake_score([float("nan"), 0])
