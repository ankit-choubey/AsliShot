"""Verified, build-time asset retrieval. This module intentionally uses only stdlib."""
import hashlib
import json
import os
import tempfile
import urllib.request
import zipfile
from pathlib import Path
from urllib.parse import urlsplit


def allowed_url(url: str) -> bool:
    parsed = urlsplit(url)
    host = (parsed.hostname or "").lower()
    return parsed.scheme == "https" and parsed.username is None and parsed.password is None and (
        host == "huggingface.co" or host.endswith(".huggingface.co") or host == "hf.co" or host.endswith(".hf.co"))


class CheckedRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        if not allowed_url(newurl):
            raise ValueError("asset redirected outside allowed HTTPS hosts")
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def verify_asset(path: Path, asset: dict) -> dict:
    if path.stat().st_size != asset["bytes"]:
        raise ValueError("asset byte size mismatch")
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1 << 20), b""):
            digest.update(block)
    actual = digest.hexdigest()
    if actual != asset["sha256"]:
        raise ValueError("asset digest mismatch")
    return {"asset_id":asset["asset_id"],"bytes":path.stat().st_size,"sha256":actual,"status":"VERIFIED"}


def provision(asset: dict, destination: Path, *, allow_network: bool = True) -> Path:
    filename = asset["filename"]
    if not filename or Path(filename).name != filename or any(c in filename for c in ("\\", ":", "\0")):
        raise ValueError("invalid asset filename")
    if not 0 < asset["bytes"] <= 64*1024*1024 or len(asset["sha256"]) != 64:
        raise ValueError("invalid asset manifest")
    destination.mkdir(parents=True, exist_ok=True)
    target = destination / filename
    if target.is_symlink():
        raise ValueError("asset path must not be a symlink")
    if target.exists():
        verify_asset(target, asset)
        return target
    if not allow_network:
        raise FileNotFoundError("verified cached asset is required in offline mode")
    if not allowed_url(asset["source_url"]):
        raise ValueError("unapproved asset source")
    if asset["revision"] not in asset["source_url"]:
        raise ValueError("unpinned asset source")
    opener = urllib.request.build_opener(CheckedRedirect())
    temporary = None
    try:
        with tempfile.NamedTemporaryFile(dir=destination, delete=False) as output:
            temporary = Path(output.name)
            with opener.open(urllib.request.Request(asset["source_url"],headers={"User-Agent":"AsliShot-asset-provision/1"}),timeout=30) as response:
                if not allowed_url(response.geturl()):
                    raise ValueError("unexpected final asset host")
                declared = response.headers.get("Content-Length")
                if declared is not None and int(declared) != asset["bytes"]:
                    raise ValueError("server asset size mismatch")
                total = 0
                while block := response.read(1 << 20):
                    total += len(block)
                    if total > asset["bytes"]:
                        raise ValueError("asset exceeds declared size")
                    output.write(block)
            output.flush(); os.fsync(output.fileno())
        verify_asset(temporary,asset)
        os.replace(temporary,target)
        return target
    finally:
        if temporary is not None:
            temporary.unlink(missing_ok=True)


def inspect_magictouch(path: Path) -> dict:
    expected={"interactive_segmentation_encoder.int8.tflite","interactive_segmentation_decoder.int8.tflite","manifest.pb","metadata.pb"}
    with zipfile.ZipFile(path) as bundle:
        members=bundle.infolist()
        if len(members)!=len(expected) or {m.filename for m in members}!=expected:
            raise ValueError("unexpected MagicTouch bundle member list")
        if sum(m.file_size for m in members)>64*1024*1024:
            raise ValueError("model bundle expands beyond limit")
        details={}
        for member in members:
            with bundle.open(member) as stream:
                digest=hashlib.sha256(); first=stream.read(8); digest.update(first)
                if member.filename.endswith(".tflite") and first[4:8]!=b"TFL3":
                    raise ValueError("invalid TFLite flatbuffer identifier")
                while block:=stream.read(1<<20): digest.update(block)
                details[member.filename]={"bytes":member.file_size,"sha256":digest.hexdigest()}
    return details
