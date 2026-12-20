import pytest
from PIL import Image

from aslishot_lab.schema import ROOT, read_json
from aslishot_lab.v5.semantic_crop import original_box, upright_crop


@pytest.mark.parametrize("case", read_json(ROOT / "fixtures/v5/semantic-crop.json"))
def test_shared_crop_vectors(case):
    args = case["box"], case["analysis"], case["original"], case["rotation"]
    if case["expected"] is None:
        with pytest.raises(ValueError):
            original_box(*args)
    else:
        assert original_box(*args) == tuple(case["expected"])


def test_upright_crop_preserves_original_pixels():
    original = Image.new("L", (12, 6))
    original.putdata(range(72))
    upright = original.transpose(Image.Transpose.ROTATE_270)
    expected = upright.crop((0, 3, 3, 9))
    result = upright_crop(original, (0, 1, 1, 3), (2, 4), 90)
    assert result.size == (3, 6)
    assert result.tobytes() == expected.tobytes()
