import json

import numpy as np
import pytest
from PIL import Image

from aslishot_lab.io import load_session
from aslishot_lab.schema import ROOT, read_json


@pytest.fixture
def export(tmp_path):
    meta = read_json(ROOT / "fixtures/partial-session.json")
    meta["frames"] = [{"frame_id": "f0", "path": "f0.png", "timestamp_ns": "9223372036854775806",
        "arrival_elapsed_ns": None, "phase": "MAIN", "pose": 0, "slot": None, "actual_torch": None,
        "settled": False, "exposure_ns": None, "iso": None, "ae_locked": None, "awb_locked": None,
        "focus_diopters": None, "flash_state": None, "metadata_match": "MISSING", "rotation_deg": 0, "reasons": ["FIXTURE"]}]
    meta["region_set"] = {"anchor_frame_id": "f0", "object_mask": "object.png", "claim_mask": "claim.png",
                           "reference_mask": "ref.png", "background_mask": None, "user_confirmed": True,
                           "reference_comparability": "REVIEWED", "coordinate_space": "ANALYSIS_UPRIGHT"}
    shape = (64, 64)
    obj = np.full(shape, 255, np.uint8)
    cl = np.zeros(shape, np.uint8); cl[:, :32] = 255
    ref = 255 - cl
    for name, arr in (("f0", obj), ("object", obj), ("claim", cl), ("ref", ref)):
        Image.fromarray(arr).save(tmp_path / f"{name}.png")
    def save(): (tmp_path / "session.json").write_text(json.dumps(meta))
    save()
    return tmp_path, meta, save


def test_load_export(export):
    root, _, _ = export
    loaded = load_session(root)
    assert loaded.frame(loaded.metadata["frames"][0]).shape == (64, 64)
    assert set(loaded.masks) == {"object", "claim", "reference"}
    assert len(loaded.input_sha256) == 64


def test_reject_corrupt_metadata_and_masks(export):
    root, meta, save = export
    meta["frames"][0]["rotation_deg"] = 90; save()
    with pytest.raises(ValueError, match="upright"):
        load_session(root)
    meta["frames"][0]["rotation_deg"] = 0; save()
    Image.fromarray(np.ones((64,64), dtype=np.uint8)).save(root / "claim.png")
    with pytest.raises(ValueError, match="binary"):
        load_session(root)


def test_reject_symlink(export):
    root, _, _ = export
    (root / "f0.png").unlink()
    (root / "f0.png").symlink_to(root / "object.png")
    with pytest.raises(ValueError, match="symlink"):
        load_session(root)
