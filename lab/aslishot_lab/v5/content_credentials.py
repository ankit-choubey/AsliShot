"""Optional offline C2PA verification using a pinned upstream reader."""
from dataclasses import dataclass
from importlib.metadata import PackageNotFoundError, version
from pathlib import Path

SDK_VERSION = "0.39.2"
_MAX_MEDIA_BYTES = 32 * 1024 * 1024
_MAX_ANCHORS_BYTES = 1024 * 1024


@dataclass(frozen=True)
class Credentials:
    status: str
    trust: str = "NOT_CHECKED"
    reason: str | None = None


def inspect(path: Path, *, trust_anchors: Path | None = None) -> Credentials:
    try:
        if not path.is_file() or not 0 < path.stat().st_size <= _MAX_MEDIA_BYTES:
            return Credentials("UNAVAILABLE", reason="MEDIA_UNAVAILABLE_OR_TOO_LARGE")
        if version("c2pa-python") != SDK_VERSION:
            return Credentials("UNAVAILABLE", reason="UNSUPPORTED_READER_VERSION")
        import c2pa
    except (OSError, PackageNotFoundError, ImportError):
        return Credentials("UNAVAILABLE", reason="READER_OR_MEDIA_UNAVAILABLE")

    settings = {
        "verify": {
            "remote_manifest_fetch": False,
            "ocsp_fetch": False,
            "ocsp_fetch_should_override": False,
            "verify_trust": trust_anchors is not None,
        },
    }
    if trust_anchors is not None:
        try:
            with trust_anchors.open("rb") as stream:
                pem = stream.read(_MAX_ANCHORS_BYTES + 1)
            if not 0 < len(pem) <= _MAX_ANCHORS_BYTES or b"-----BEGIN CERTIFICATE-----" not in pem:
                return Credentials("UNAVAILABLE", reason="INVALID_TRUST_ANCHORS")
            settings["trust"] = {"trust_anchors": pem.decode("ascii")}
        except (OSError, UnicodeError):
            return Credentials("UNAVAILABLE", reason="INVALID_TRUST_ANCHORS")
    try:
        with c2pa.Context.from_dict(settings) as context:
            with c2pa.Reader(str(path), context=context) as reader:
                state = reader.get_validation_state()
    except c2pa.C2paError.ManifestNotFound:
        return Credentials("NO_EMBEDDED_CREDENTIALS")
    except (c2pa.C2paError, OSError, ValueError):
        return Credentials("UNAVAILABLE", reason="READER_COULD_NOT_VERIFY")
    if state == "Trusted" and trust_anchors is not None:
        return Credentials("VALID", "TRUSTED_UNDER_SUPPLIED_ANCHORS")
    if state in ("Trusted", "Valid"):
        return Credentials("VALID", "NOT_TRUSTED" if trust_anchors is not None else "NOT_CHECKED")
    if state == "Invalid":
        return Credentials("INVALID", reason="SDK_REPORTED_INVALID")
    return Credentials("UNAVAILABLE", reason="VALIDATION_STATE_UNAVAILABLE")
