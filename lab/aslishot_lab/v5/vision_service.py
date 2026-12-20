"""WSGI prototype for the V5 inspection route using an injected, tenant-scoped provider."""
import base64
from dataclasses import asdict, dataclass
import hashlib
from http import HTTPStatus
import json
import re
import sqlite3
import time
from typing import Callable

from ..schema import strict_json
from .inspection_store import InspectionStore
from .vision import IDEMPOTENCY_KEY, MAX_RESPONSE_BYTES, Request, Status, View, VisionProvider

MAX_HTTP_BODY = 12 * 1024 * 1024
_STATUS = {
    Status.UNAVAILABLE: HTTPStatus.SERVICE_UNAVAILABLE,
    Status.AUTH_FAILED: HTTPStatus.BAD_GATEWAY,
    Status.RATE_LIMITED: HTTPStatus.TOO_MANY_REQUESTS,
    Status.TIMEOUT: HTTPStatus.GATEWAY_TIMEOUT,
    Status.UNSUPPORTED_MODALITY: HTTPStatus.UNSUPPORTED_MEDIA_TYPE,
    Status.INVALID_OUTPUT: HTTPStatus.BAD_GATEWAY,
}


@dataclass(frozen=True)
class TenantAccess:
    tenant_id: str
    provider: VisionProvider
    quota: int

    def __post_init__(self):
        if not re.fullmatch(r"[A-Za-z0-9._-]{1,128}", self.tenant_id) or self.quota <= 0:
            raise ValueError("Invalid tenant access settings")


def _decode(raw: bytes) -> Request:
    document = strict_json(raw, max_bytes=MAX_HTTP_BODY)
    expected = {"schema_version", "claim_id", "prompt_version", "complaint_category",
                "complaint", "remote_consent", "reference_sha256", "views"}
    if (
        not isinstance(document, dict) or set(document) != expected
        or type(document["schema_version"]) is not int or document["schema_version"] != 5
        or document["remote_consent"] is not True
        or any(not isinstance(document[key], str) for key in ("claim_id", "prompt_version", "complaint_category", "complaint"))
        or (document["reference_sha256"] is not None and not isinstance(document["reference_sha256"], str))
    ):
        raise ValueError("Invalid request fields")
    rows = document["views"]
    if not isinstance(rows, list) or not 1 <= len(rows) <= 8:
        raise ValueError("Invalid view list")
    views = []
    for row in rows:
        if (
            not isinstance(row, dict) or set(row) != {"id", "media_type", "sha256", "image_base64"}
            or any(not isinstance(value, str) for value in row.values())
        ):
            raise ValueError("Invalid view fields")
        view = View(row["id"], base64.b64decode(row["image_base64"], validate=True), row["media_type"])
        if view.sha256 != row["sha256"]:
            raise ValueError("View digest mismatch")
        views.append(view)
    return Request(
        document["claim_id"], document["prompt_version"], document["complaint_category"],
        document["complaint"], tuple(views), True, document["reference_sha256"],
    )


def create_app(
    authorize: Callable[[str], TenantAccess | VisionProvider | None],
    *, max_body_bytes: int = MAX_HTTP_BODY, store: InspectionStore | None = None,
    clock: Callable[[], float] = time.time,
):
    """Authorization selects tenant and server quota. The store reserves and replays requests."""
    if not 0 < max_body_bytes <= MAX_HTTP_BODY:
        raise ValueError("Invalid body limit")

    def app(environ, start_response):
        def send(status: HTTPStatus, body: bytes):
            start_response(f"{status.value} {status.phrase}", [
                ("Content-Type", "application/json"),
                ("Content-Length", str(len(body))),
                ("Cache-Control", "no-store"),
            ])
            return [body]

        def respond(status: HTTPStatus, payload: dict):
            return send(status, json.dumps(payload, allow_nan=False).encode("utf-8"))

        method, path = environ.get("REQUEST_METHOD"), environ.get("PATH_INFO")
        if path == "/health" and method == "GET":
            return respond(HTTPStatus.OK, {"status": "OK"})
        if path != "/v5/inspection":
            return respond(HTTPStatus.NOT_FOUND, {"status": "NOT_FOUND"})
        if method != "POST":
            return respond(HTTPStatus.METHOD_NOT_ALLOWED, {"status": "METHOD_NOT_ALLOWED"})
        authorization = environ.get("HTTP_AUTHORIZATION", "")
        if not authorization.startswith("Bearer ") or not 7 < len(authorization) <= 4096:
            return respond(HTTPStatus.UNAUTHORIZED, {"status": "AUTH_FAILED"})
        access = authorize(authorization[7:])
        if access is None:
            return respond(HTTPStatus.UNAUTHORIZED, {"status": "AUTH_FAILED"})
        tenant = access if isinstance(access, TenantAccess) else None
        if (tenant is None) != (store is None):
            return respond(HTTPStatus.SERVICE_UNAVAILABLE, {"status": "UNAVAILABLE"})
        provider = access if tenant is None else tenant.provider
        key = environ.get("HTTP_IDEMPOTENCY_KEY", "")
        if tenant is not None and not IDEMPOTENCY_KEY.fullmatch(key):
            return respond(HTTPStatus.BAD_REQUEST, {"status": "INVALID_IDEMPOTENCY_KEY"})
        if environ.get("CONTENT_TYPE", "").split(";", 1)[0].strip().lower() != "application/json":
            return respond(HTTPStatus.UNSUPPORTED_MEDIA_TYPE, {"status": "UNSUPPORTED_MODALITY"})
        try:
            length = int(environ.get("CONTENT_LENGTH", ""))
            if not 0 < length <= max_body_bytes:
                return respond(HTTPStatus.REQUEST_ENTITY_TOO_LARGE, {"status": "INVALID_REQUEST"})
            raw = environ["wsgi.input"].read(length)
            if len(raw) != length:
                raise ValueError("Truncated request")
            request = _decode(raw)
        except (ValueError, KeyError, OSError, RecursionError):
            return respond(HTTPStatus.BAD_REQUEST, {"status": "INVALID_REQUEST"})

        fingerprint = hashlib.sha256(raw).hexdigest()
        reserved_at = int(clock())
        if tenant is not None:
            try:
                reservation = store.reserve(tenant.tenant_id, key, fingerprint, tenant.quota, reserved_at)
            except sqlite3.Error:
                return respond(HTTPStatus.SERVICE_UNAVAILABLE, {"status": "UNAVAILABLE"})
            if reservation.state == "REPLAY":
                return send(HTTPStatus(reservation.status), reservation.body)
            if reservation.state in ("CONFLICT", "IN_PROGRESS"):
                return respond(HTTPStatus.CONFLICT, {"status": reservation.state})
            if reservation.state == "RATE_LIMITED":
                return respond(HTTPStatus.TOO_MANY_REQUESTS, {"status": "RATE_LIMITED"})

        try:
            result = provider.inspect(request)
            if result.status != Status.RESULT or result.inspection is None:
                status = _STATUS.get(result.status, HTTPStatus.BAD_GATEWAY)
                payload = {"status": result.status.value}
            else:
                status = HTTPStatus.OK
                payload = {
                    "schema_version": 5, "claim_id": request.claim_id, "prompt_version": request.prompt_version,
                    "model_revision": provider.model_revision,
                    "views": [{"id": view.view_id, "sha256": view.sha256} for view in request.views],
                    "reference_sha256": request.reference_sha256,
                    **asdict(result.inspection),
                }
            body = json.dumps(payload, allow_nan=False).encode("utf-8")
            if len(body) > MAX_RESPONSE_BYTES:
                raise ValueError("Provider response exceeds limit")
        except Exception:
            status = HTTPStatus.BAD_GATEWAY
            body = b'{"status":"INVALID_OUTPUT"}'
        if tenant is not None:
            try:
                store.complete(tenant.tenant_id, key, fingerprint, reserved_at, status.value, body)
            except (sqlite3.Error, ValueError):
                return respond(HTTPStatus.SERVICE_UNAVAILABLE, {"status": "UNAVAILABLE"})
        return send(status, body)

    return app
