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
