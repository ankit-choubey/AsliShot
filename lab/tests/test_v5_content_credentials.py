import os
from pathlib import Path

from PIL import Image
import pytest

from aslishot_lab.v5 import content_credentials as credentials


def test_missing_media_and_unsupported_sdk(tmp_path, monkeypatch):
    photo = tmp_path/"photo.jpg"
    assert credentials.inspect(photo).status == "UNAVAILABLE"
    photo.write_bytes(b"fixture")
    monkeypatch.setattr(credentials, "version", lambda _: "unapproved")
    assert credentials.inspect(photo).reason == "UNSUPPORTED_READER_VERSION"


def test_actual_signed_and_unsigned_fixture(tmp_path):
    filename = os.getenv("ASLISHOT_C2PA_FIXTURE")
    if filename is None:
        pytest.skip("Pinned signed fixture is supplied by hosted CI")
    signed = credentials.inspect(Path(filename))
    assert signed == credentials.Credentials("VALID", "NOT_CHECKED"), signed
    unsigned = tmp_path/"unsigned.jpg"
    Image.new("RGB", (16,16), "white").save(unsigned)
    assert credentials.inspect(unsigned).status == "NO_EMBEDDED_CREDENTIALS"
    wrong_anchor = tmp_path/"anchors.pem"
    wrong_anchor.write_text("not a certificate")
    assert credentials.inspect(Path(filename), trust_anchors=wrong_anchor).reason == "INVALID_TRUST_ANCHORS"
