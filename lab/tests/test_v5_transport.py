from dataclasses import replace
import io
import json
from urllib.error import HTTPError, URLError

import pytest

from aslishot_lab.v5.vision import MAX_RESPONSE_BYTES, Request, View
from aslishot_lab.v5.vision_transport import HttpsVisionExchange, _RejectRedirects


REQUEST = Request("claim", "prompt", "DAMAGE", "Fixture", (View("front", b"data", "image/jpeg"),))


def test_encoded_request_cap_and_consent(monkeypatch):
    exchange = HttpsVisionExchange("https://fixture.invalid/v5/inspection", "synthetic", 5)
    calls = []

    def open_request(request, *, timeout):
        calls.append(request)
        assert timeout == 5
        assert request.get_method() == "POST"
        assert request.get_header("Authorization") == "Bearer synthetic"
        assert request.get_header("Idempotency-key") == "same-attempt"
        body = json.loads(request.data)
        assert body["remote_consent"] is True
        assert body["views"][0]["image_base64"] == "ZGF0YQ=="
        assert body["views"][0]["sha256"] == REQUEST.views[0].sha256
        response = io.BytesIO(b"x" * (MAX_RESPONSE_BYTES + 10))
        response.status = 200
        return response

    monkeypatch.setattr(exchange._opener, "open", open_request)
    with pytest.raises(OSError, match="consent"):
        exchange(REQUEST)
    assert not calls
    status, body = exchange(replace(REQUEST, remote_consent=True, idempotency_key="same-attempt"))
    assert status == 200 and len(body) == MAX_RESPONSE_BYTES + 1


@pytest.mark.parametrize("url", ["http://fixture.invalid", "https://user@fixture.invalid", "https://fixture.invalid?token=a"])
def test_requires_explicit_https_endpoint(url):
    with pytest.raises(ValueError):
        HttpsVisionExchange(url, "synthetic", 5)


def test_redirect_rejected_and_timeout_classified(monkeypatch):
    exchange = HttpsVisionExchange("https://fixture.invalid/v5/inspection", "synthetic", 5)
    assert _RejectRedirects().redirect_request(None, None, 302, "", {}, "https://other.invalid") is None

    def redirect(*_args, **_kwargs):
        raise HTTPError("https://fixture.invalid", 302, "Moved", {}, io.BytesIO())
    monkeypatch.setattr(exchange._opener, "open", redirect)
    assert exchange(replace(REQUEST, remote_consent=True)) == (302, b"")

    def timeout(*_args, **_kwargs):
        raise URLError(TimeoutError())
    monkeypatch.setattr(exchange._opener, "open", timeout)
    with pytest.raises(TimeoutError):
        exchange(replace(REQUEST, remote_consent=True))
