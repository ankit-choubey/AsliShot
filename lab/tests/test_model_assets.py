import hashlib
import pytest
from aslishot_lab.model_assets import allowed_url, provision, verify_asset
from aslishot_lab.schema import ROOT, read_json, validate


def test_offline_provision_and_mismatch(tmp_path):
    data=b"tiny synthetic fixture"
    asset={"asset_id":"fixture","filename":"fixture.bin","bytes":len(data),"sha256":hashlib.sha256(data).hexdigest()}
    with pytest.raises(FileNotFoundError): provision(asset,tmp_path,allow_network=False)
    path=tmp_path/asset["filename"]
    path.write_bytes(data)
    assert provision(asset,tmp_path,allow_network=False)==path
    assert verify_asset(path,asset)["status"]=="VERIFIED"
    path.write_bytes(b"x"*len(data))
    with pytest.raises(ValueError,match="digest"): provision(asset,tmp_path,allow_network=False)
    assert not allowed_url("https://huggingface.co.evil.example/model")
    assert not allowed_url("http://huggingface.co/file")


def test_model_manifest_contract():
    validate("model-manifest",read_json(ROOT/"models/manifest.json"))


def test_vision_model_cli_checks_exact_content(tmp_path, monkeypatch, capsys):
    import json
    from scripts import verify_vision_model

    data = b"fixture"
    (tmp_path / "models").mkdir()
    asset = {"asset_id": "fixture", "bytes": len(data), "sha256": hashlib.sha256(data).hexdigest()}
    (tmp_path / "models/vision-identities.json").write_text(json.dumps({"fixture": asset}))
    monkeypatch.setattr(verify_vision_model, "ROOT", tmp_path)
    path = tmp_path / "artifact.bin"

    with pytest.raises(SystemExit) as missing:
        verify_vision_model.main(["fixture", str(path)])
    assert missing.value.code == 1

    path.write_bytes(b"short")
    with pytest.raises(SystemExit) as short:
        verify_vision_model.main(["fixture", str(path)])
    assert short.value.code == 1
    assert "size mismatch" in capsys.readouterr().err

    path.write_bytes(data)
    assert verify_vision_model.main(["fixture", str(path)]) == 0
    assert json.loads(capsys.readouterr().out)["status"] == "VERIFIED"

    path.write_bytes(b"changed")
    with pytest.raises(SystemExit) as corrupted:
        verify_vision_model.main(["fixture", str(path)])
    assert corrupted.value.code == 1
    assert "digest mismatch" in capsys.readouterr().err


def test_vision_identity_manifest_pins_both_assets():
    identities = read_json(ROOT / "models/vision-identities.json")
    assert set(identities) == {"gemma-e2b", "imdet-pe-small"}
    for model, asset in identities.items():
        assert asset["asset_id"] == model
        assert asset["bytes"] > 0
        assert len(bytes.fromhex(asset["sha256"])) == 32
        assert len(bytes.fromhex(asset["revision"])) == 20
        assert f"/resolve/{asset['revision']}/" in asset["source_url"]
        assert allowed_url(asset["source_url"])
