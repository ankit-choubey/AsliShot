import json

import pytest

from scripts.prepare_kaggle_v5_benchmark import prepare


def test_stage_pins_private_remote_execution(tmp_path):
    path = tmp_path/"job"
    prepare(path, "owner/diagnostic", "a"*40, "pretrained")
    metadata = json.loads((path/"kernel-metadata.json").read_text())
    assert metadata["is_private"] is True and metadata["enable_gpu"] is False
    script = (path/"run_v5.py").read_text()
    compile(script, "run_v5.py", "exec")
    assert "a"*40 in script and "MODE = 'pretrained'" in script
    with pytest.raises(ValueError, match="exact source"):
        prepare(tmp_path/"invalid", "owner/diagnostic", "main", "initial")
