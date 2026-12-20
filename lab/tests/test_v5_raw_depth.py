import struct

import pytest

from aslishot_lab.schema import ROOT, read_json
from aslishot_lab.v5.raw_depth import DepthSummary, summarize


@pytest.mark.parametrize("case", read_json(ROOT / "fixtures/v5/raw-depth.json"))
def test_shared_depth_vectors(case):
    depth = struct.pack("<4H", 600, 33000, 0, 900)
    confidence = bytes((255, 200, 255, 10))
    result = summarize(
        2, 2, depth, confidence, bytes(case["mask"]),
        case["frame"], case["depth"], case["confidence"], case["prior"], 100, 2, case["coverage"],
    )
    assert result == DepthSummary(case["reason"], case["target"], case["accepted"], case["median"])
