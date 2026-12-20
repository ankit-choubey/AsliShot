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
    def build(filename="evidence.zip", *, mutate=None, modify_manifest=None, bad_sig=False, duplicate=False, signed_extras=None, config_override=None, bind_config=True, request_bytes=None):
        payload = {**files, **(signed_extras or {})}
        if config_override is not None:
            payload["config_snapshot.json"] = config_override
            if bind_config:
                updated_receipt = {**receipt, "config_sha256": sha(config_override)}
                payload["receipt.json"] = encode(updated_receipt)
        if request_bytes is not None:
            payload["request.json"] = request_bytes
        current = {**manifest, "files": [
            {"path": path, "size": len(data), "sha256": sha(data)}
            for path, data in sorted(payload.items())
        ]}
        if request_bytes is not None:
            current["request_sha256"] = sha(request_bytes)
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


@pytest.mark.parametrize("review", [
    None,
    {"complaint": "broken item", "match": "NO", "seen": "Synthetic observation", "model": "fixture"},
    {"complaint": "broken item", "damage": "YES", "match": "NO", "same": "UNCLEAR",
     "seen": "Synthetic observation", "model": "fixture"},
], ids=["without-review", "legacy-review", "three-field-fixture"])
def test_optional_review_preserves_signed_v4_receipt(evidence, review):
    pem, build = evidence
    extras = {"case_summary.txt": b"Synthetic advisory summary"}
    if review is not None:
        extras["ai_review.json"] = encode(review)
    archive = build(signed_extras=extras)
    result = verify_archive(archive, pem, expected_claim="fixture-demo")
    assert result["integrity"] == "VALID_UNDER_SUPPLIED_KEY"
    assert result["files_verified"] == 3 + len(extras)
    with zipfile.ZipFile(archive) as package:
        assert json.loads(package.read("receipt.json"))["outcome"] == "INCONCLUSIVE"


def test_signed_optional_review_is_covered_by_payload_hash(evidence):
    pem, build = evidence
    archive = build(
        signed_extras={"ai_review.json": encode({"match": "NO"})},
        mutate=lambda payload: payload.update({"ai_review.json": encode({"match": "YES"})}),
    )
    assert verify_archive(archive, pem)["reason"] == "PAYLOAD_HASH_MISMATCH"


@pytest.mark.parametrize("bind_config", [True, False], ids=["correct-digest", "stale-digest"])
def test_same_config_version_still_requires_exact_config_digest(evidence, bind_config):
    pem, build = evidence
    config = read_json(ROOT/"config/thresholds.v4.dev.json")
    config["max_rotation_deg_start"] = 30.0
    config["geometry_nonplanar_residual_px"] = 1.0
    result = verify_archive(build(config_override=encode(config), bind_config=bind_config), pem)
    if bind_config:
        assert result["integrity"] == "VALID_UNDER_SUPPLIED_KEY"
    else:
        assert result["reason"] == "CONFIG_MISMATCH"


def test_tenant_challenge_binds_signed_response_and_consumes_once(evidence, tmp_path):
    from concurrent.futures import ThreadPoolExecutor
    from aslishot_lab.v5.merchant_challenge import MerchantChallenges

    pem, build = evidence
    key = serialization.load_pem_public_key(pem)
    kid = sha(key.public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo))
    now = [100]
    ledger = MerchantChallenges(tmp_path/"challenges.sqlite", clock=lambda: now[0])
    challenge = ledger.issue("tenant-a", "fixture-demo", kid, ttl_seconds=30)
    archive = build(request_bytes=challenge.request)
    assert ledger.verify_response("tenant-b", challenge.sha256, archive, pem)["challenge_status"] == "UNKNOWN"
    unbound = build("unbound.zip")
    assert ledger.verify_response("tenant-a", challenge.sha256, unbound, pem)["challenge_status"] == "REJECTED"
    with ThreadPoolExecutor() as pool:
        results = list(pool.map(lambda _: ledger.verify_response("tenant-a", challenge.sha256, archive, pem), range(2)))
    successes = [r for r in results if r["challenge_status"] == "RESPONSE_BOUND_AND_CONSUMED"]
    assert len(successes) == 1
    assert successes[0]["verification"]["freshness"] == "NOT_CHECKED"
    assert ledger.verify_response("tenant-a", challenge.sha256, archive, pem)["challenge_status"] == "ALREADY_CONSUMED"

    expired = ledger.issue("tenant-a", "fixture-demo", kid, ttl_seconds=30)
    now[0] += 30
    assert ledger.verify_response("tenant-a", expired.sha256, archive, pem)["challenge_status"] == "EXPIRED"
    wrong_signer = ledger.issue("tenant-a", "fixture-demo", "a"*64)
    wrong_archive = build("wrong-signer.zip", request_bytes=wrong_signer.request)
    assert ledger.verify_response("tenant-a", wrong_signer.sha256, wrong_archive, pem)["challenge_status"] == "REJECTED"
