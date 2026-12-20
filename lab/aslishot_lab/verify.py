"""Independent V4 evidence ZIP verifier, using an externally supplied P-256 public key."""
import hashlib
import stat
import zipfile
from pathlib import Path

from cryptography.exceptions import InvalidSignature
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from jsonschema import ValidationError

from .schema import safe_relative, strict_json, validate, validate_graph

MAX_ARCHIVE=64*1024*1024
MAX_TOTAL=128*1024*1024
MAX_ENTRY=32*1024*1024
MAX_ENTRIES=200
MAX_MANIFEST=256*1024


class VerificationError(ValueError):
    pass


def require(condition, reason):
    if not condition:
        raise VerificationError(reason)


def _read(z, name, cap):
    info=z.getinfo(name)
    require(info.file_size<=cap,"ENTRY_LIMIT")
    with z.open(info) as stream:
        data=stream.read(cap+1)
    require(len(data)<=cap,"ENTRY_LIMIT")
    return data


def _entry_hash(z, name):
    total=0; digest=hashlib.sha256()
    with z.open(name) as stream:
        for block in iter(lambda:stream.read(1<<20),b""):
            total+=len(block)
            require(total<=MAX_ENTRY,"ENTRY_LIMIT")
            digest.update(block)
    return total,digest.hexdigest()


def _verify(archive: Path, public_key: bytes, expected_claim: str | None, expected_request_sha256: str | None) -> dict:
    require(archive.is_file() and archive.stat().st_size<=MAX_ARCHIVE,"ARCHIVE_LIMIT")
    require(len(public_key)<=8192,"PUBLIC_KEY_LIMIT")
    try:
        key=serialization.load_pem_public_key(public_key)
    except (ValueError,TypeError) as exc:
        raise VerificationError("INVALID_PUBLIC_KEY") from exc
    require(isinstance(key,ec.EllipticCurvePublicKey) and isinstance(key.curve,ec.SECP256R1),"UNSUPPORTED_KEY")
    spki=key.public_bytes(serialization.Encoding.DER,serialization.PublicFormat.SubjectPublicKeyInfo)
    key_id=hashlib.sha256(spki).hexdigest()
    with zipfile.ZipFile(archive) as z:
        infos=z.infolist(); names=[i.filename for i in infos]
        require(len(infos)<=MAX_ENTRIES and sum(i.file_size for i in infos)<=MAX_TOTAL,"ARCHIVE_LIMIT")
        require(len(names)==len(set(names)),"DUPLICATE_ENTRIES")
        mandatory={"manifest.json","manifest.sig","receipt.json","main.jpg","config_snapshot.json"}
        require(mandatory<=set(names),"MISSING_REQUIRED_ENTRY")
        for info in infos:
            try: safe_relative(info.filename)
            except ValueError as exc: raise VerificationError("UNSAFE_PATH") from exc
            mode=(info.external_attr>>16)&0o170000
            require(not info.is_dir() and mode in (0,stat.S_IFREG) and not info.flag_bits&1,"UNSAFE_ENTRY")
            require(info.file_size<=MAX_ENTRY and (info.file_size<=1024*1024 or info.file_size/max(info.compress_size,1)<=100),"ENTRY_LIMIT")
            require(not info.filename.lower().endswith((".zip",".jar",".apk")),"NESTED_ARCHIVE")
        manifest_raw=_read(z,"manifest.json",MAX_MANIFEST)
        signature=_read(z,"manifest.sig",128)
        try:
            key.verify(signature,manifest_raw,ec.ECDSA(hashes.SHA256()))
        except InvalidSignature as exc:
            raise VerificationError("INVALID_SIGNATURE") from exc
        manifest=strict_json(manifest_raw); validate("evidence-manifest",manifest)
        require(manifest["signer_key_id"]==key_id,"WRONG_SIGNER")
        files=manifest["files"]; declared=[e["path"] for e in files]
        require(len(declared)==len(set(declared)) and set(declared)==set(names)-{"manifest.json","manifest.sig"},"FILE_LIST_MISMATCH")
        for record in files:
            size,digest=_entry_hash(z,record["path"])
            require(size==record["size"] and digest==record["sha256"],"PAYLOAD_HASH_MISMATCH")
        receipt=strict_json(_read(z,"receipt.json",MAX_MANIFEST)); validate("receipt",receipt)
        validate_graph(receipt["observations"])
        require(receipt["signer_key_id"]==key_id,"RECEIPT_SIGNER_MISMATCH")
        require(receipt["claim_id"]==manifest["claim_id"] and receipt["receipt_id"]==manifest["receipt_id"],"RECEIPT_BINDING_MISMATCH")
        require(receipt["config_version"]==manifest["config_version"] and receipt["policy_version"]==manifest["policy_version"],"VERSION_MISMATCH")
        require(manifest["capture_source"] in receipt["source_mix"],"SOURCE_MISMATCH")
        require(all(o["source_session_id"] in receipt["session_ids"] and o["config_version"]==receipt["config_version"] for o in receipt["observations"]),"OBSERVATION_BINDING_MISMATCH")
        config_raw=_read(z,"config_snapshot.json",MAX_MANIFEST)
        config=strict_json(config_raw); validate("thresholds",config)
        require(hashlib.sha256(config_raw).hexdigest()==receipt["config_sha256"] and config["config_version"]==receipt["config_version"],"CONFIG_MISMATCH")
        require(receipt["policy_version"]=="policy-v1","UNSUPPORTED_POLICY_VERSION")
        require(receipt["outcome"]=="INCONCLUSIVE","UNVALIDATED_PHYSICAL_OUTCOME")
        model_hash=receipt["model_manifest_sha256"]
        if model_hash is not None:
            require("model_manifest.json" in names,"MISSING_MODEL_MANIFEST")
            model=_read(z,"model_manifest.json",MAX_MANIFEST); validate("model-manifest",strict_json(model))
            require(hashlib.sha256(model).hexdigest()==model_hash,"MODEL_MANIFEST_MISMATCH")
        else:
            require("model_manifest.json" not in names,"UNBOUND_MODEL_MANIFEST")
        request_hash=manifest["request_sha256"]
        if request_hash is not None:
            require("request.json" in names,"MISSING_REQUEST")
            request=_read(z,"request.json",MAX_MANIFEST)
            require(hashlib.sha256(request).hexdigest()==request_hash,"REQUEST_HASH_MISMATCH")
            require(strict_json(request).get("claim_id")==manifest["claim_id"],"REQUEST_CLAIM_MISMATCH")
        else:
            require("request.json" not in names,"UNBOUND_REQUEST")
        if expected_claim is not None: require(manifest["claim_id"]==expected_claim,"EXPECTED_CLAIM_MISMATCH")
        if expected_request_sha256 is not None: require(request_hash==expected_request_sha256,"EXPECTED_REQUEST_MISMATCH")
        return {"integrity":"VALID_UNDER_SUPPLIED_KEY","key_binding":"SUPPLIED_P256_KEY_MATCHED","trust":"NOT_ATTESTED","freshness":"NOT_CHECKED",
                "request_binding":"MATCHED_EXPECTED_REQUEST" if expected_request_sha256 else "INTERNAL_ONLY", "claim_id":manifest["claim_id"],"receipt_id":manifest["receipt_id"],"files_verified":len(files),"signer_key_id":key_id}


def verify_archive(archive: Path, public_key: bytes, *, expected_claim=None, expected_request_sha256=None) -> dict:
    try:
        return _verify(archive,public_key,expected_claim,expected_request_sha256)
    except VerificationError as error:
        reason=str(error)
    except (ValidationError,ValueError,TypeError,KeyError,AttributeError):
        reason="INVALID_JSON_OR_CONTRACT"
    except (zipfile.BadZipFile,OSError,RuntimeError,NotImplementedError):
        reason="INVALID_ARCHIVE"
    return {"integrity":"INVALID","reason":reason,"trust":"NOT_CHECKED","freshness":"NOT_CHECKED","request_binding":"NOT_CHECKED"}
