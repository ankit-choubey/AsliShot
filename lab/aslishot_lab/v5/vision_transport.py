"""Explicit opt-in HTTPS exchange for the draft V5 vision contract."""
import base64
import json
import math
import urllib.error
import urllib.request
from urllib.parse import urlsplit

from .vision import IDEMPOTENCY_KEY, MAX_RESPONSE_BYTES, Request


class _RejectRedirects(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


class HttpsVisionExchange:
    """Server-side option for a configured V5 endpoint. No upstream is selected automatically."""

    def __init__(self, endpoint: str, token: str, timeout_seconds: float):
        url = urlsplit(endpoint)
        if url.scheme != "https" or not url.hostname or url.username or url.password or url.query or url.fragment:
            raise ValueError("Expected a configured HTTPS endpoint")
        if not token or any(not 33 <= ord(char) <= 126 for char in token):
            raise ValueError("Invalid provider credential")
        if not math.isfinite(timeout_seconds) or not 0 < timeout_seconds <= 120:
            raise ValueError("Invalid provider timeout")
        self._endpoint = endpoint
        self._token = token
        self._timeout = timeout_seconds
        self._opener = urllib.request.build_opener(_RejectRedirects())

    def __call__(self, request: Request) -> tuple[int, bytes]:
        if request.remote_consent is not True:
            raise OSError("Remote processing requires consent")
        if sum(len(view.image) for view in request.views) > 8 * 1024 * 1024:
            return 415, b""
        data = json.dumps({
            "schema_version": 5,
            "claim_id": request.claim_id,
            "prompt_version": request.prompt_version,
            "complaint_category": request.category,
            "complaint": request.complaint,
            "remote_consent": True,
            "reference_sha256": request.reference_sha256,
            "views": [{
                "id": view.view_id, "sha256": view.sha256, "media_type": view.media_type,
                "image_base64": base64.b64encode(view.image).decode("ascii"),
            } for view in request.views],
        }).encode("utf-8")
        headers = {"Authorization": f"Bearer {self._token}", "Content-Type": "application/json", "Accept": "application/json"}
        if request.idempotency_key is not None:
            if not IDEMPOTENCY_KEY.fullmatch(request.idempotency_key):
                raise OSError("Invalid idempotency key")
            headers["Idempotency-Key"] = request.idempotency_key
        req = urllib.request.Request(
            self._endpoint,
            data=data,
            headers=headers,
            method="POST",
        )
        try:
            with self._opener.open(req, timeout=self._timeout) as response:
                return response.status, response.read(MAX_RESPONSE_BYTES + 1)
        except urllib.error.HTTPError as error:
            error.close()
            return error.code, b""
        except urllib.error.URLError as error:
            if isinstance(error.reason, TimeoutError):
                raise TimeoutError("Provider request timed out") from None
            raise OSError("Provider request failed") from None
