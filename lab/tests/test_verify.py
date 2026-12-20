import hashlib
import json
import zipfile
import pytest
from cryptography.hazmat.primitives import hashes,serialization
from cryptography.hazmat.primitives.asymmetric import ec,rsa
from aslishot_lab.schema import ROOT,read_json
from aslishot_lab.verify import verify_archive


def sha(data): return hashlib.sha256(data).hexdigest()
def encode(data): return json.dumps(data,sort_keys=True,separators=(",",":")).encode()

@pytest.fixture
def evidence(tmp_path):
    key=ec.generate_private_key(ec.SECP256R1())
    pem=key.public_key().public_bytes(serialization.Encoding.PEM,serialization.PublicFormat.SubjectPublicKeyInfo)
    spki=key.public_key().public_bytes(serialization.Encoding.DER,serialization.PublicFormat.SubjectPublicKeyInfo)
    config=(ROOT/"config/thresholds.v4.dev.json").read_bytes()
    receipt=read_json(ROOT/"fixtures/receipt.json"); receipt["signer_key_id"]=sha(spki)
    files={"receipt.json":encode(receipt),"main.jpg":b"illustrative synthetic original bytes","config_snapshot.json":config}
    manifest={"format":"asli-shot-evidence/4","claim_id":receipt["claim_id"],"receipt_id":receipt["receipt_id"],"signer_key_id":sha(spki),"request_sha256":None,"config_version":receipt["config_version"],"policy_version":receipt["policy_version"],"capture_source":"REPLAY_LAB"}
    def build(filename="evidence.zip", *, mutate=None, modify_manifest=None, bad_sig=False, duplicate=False):
        payload=files.copy(); current={**manifest,"files":[{"path":p,"size":len(b),"sha256":sha(b)} for p,b in sorted(files.items())]}
        if modify_manifest: modify_manifest(current)
        raw=encode(current); sig=key.sign(raw,ec.ECDSA(hashes.SHA256()))
        if mutate: mutate(payload)
        path=tmp_path/filename
        with zipfile.ZipFile(path,"w") as z:
            for p,b in payload.items():z.writestr(p,b)
            z.writestr("manifest.json",raw); z.writestr("manifest.sig",b"bad" if bad_sig else sig)
            if duplicate:z.writestr("main.jpg",b"duplicated")
        return path
    return pem,build


def test_verified_with_separate_trust_and_freshness(evidence):
    pem,build=evidence
    result=verify_archive(build(),pem,expected_claim="fixture-demo")
    assert result["integrity"]=="VALID_UNDER_SUPPLIED_KEY"
    assert result["freshness"]=="NOT_CHECKED" and result["trust"]=="NOT_ATTESTED"
    assert result["files_verified"]==3

@pytest.mark.parametrize("mutation,reason",[
    (lambda p:p.update({"main.jpg":b"changed"}),"PAYLOAD_HASH_MISMATCH"),
    (lambda p:p.pop("main.jpg"),"MISSING_REQUIRED_ENTRY"),
    (lambda p:p.update({"extra.txt":b"extra"}),"FILE_LIST_MISMATCH"),
    (lambda p:p.update({"../escape":b"bad"}),"UNSAFE_PATH"),
    (lambda p:p.update({"/absolute":b"bad"}),"UNSAFE_PATH"),
    (lambda p:p.update({"nested.zip":b"bad"}),"NESTED_ARCHIVE"),
])
def test_tamper(evidence,mutation,reason):
    pem,build=evidence
    result=verify_archive(build(mutate=mutation),pem)
    assert result["integrity"]=="INVALID" and result["reason"]==reason


def test_wrong_key_signature_and_binding(evidence):
    pem,build=evidence
    wrong=ec.generate_private_key(ec.SECP256R1()).public_key().public_bytes(serialization.Encoding.PEM,serialization.PublicFormat.SubjectPublicKeyInfo)
    assert verify_archive(build(),wrong)["reason"]=="INVALID_SIGNATURE"
    assert verify_archive(build(bad_sig=True),pem)["reason"]=="INVALID_SIGNATURE"
    assert verify_archive(build(),pem,expected_claim="other")["reason"]=="EXPECTED_CLAIM_MISMATCH"
    assert verify_archive(build(),pem,expected_request_sha256="0"*64)["reason"]=="EXPECTED_REQUEST_MISMATCH"
    assert verify_archive(build(),b"invalid")["reason"]=="INVALID_PUBLIC_KEY"


def test_duplicate_manifest_file_list(evidence):
    pem,build=evidence
    with pytest.warns(UserWarning): path=build(duplicate=True)
    assert verify_archive(path,pem)["reason"]=="DUPLICATE_ENTRIES"
    assert verify_archive(build(modify_manifest=lambda m:m["files"].append(m["files"][0])),pem)["reason"]=="FILE_LIST_MISMATCH"
