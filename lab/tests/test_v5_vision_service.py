import base64
import hashlib
import io
import json
from wsgiref.util import setup_testing_defaults

from aslishot_lab.v5.vision import Capabilities, VisionProvider
from aslishot_lab.v5.vision_service import create_app


def invoke(app, body=b"", *, token="fixture-token", method="POST", path="/v5/inspection", length=None, key=None):
    environ = {}
    setup_testing_defaults(environ)
    environ.update(REQUEST_METHOD=method, PATH_INFO=path, HTTP_AUTHORIZATION="Bearer " + token,
                   CONTENT_TYPE="application/json", CONTENT_LENGTH=str(len(body) if length is None else length))
    if key is not None:
        environ["HTTP_IDEMPOTENCY_KEY"] = key
    environ["wsgi.input"] = io.BytesIO(body)
    statuses = []

    def start_response(status, headers):
        statuses.append(int(status.split()[0]))
        assert ("Cache-Control", "no-store") in headers
    return (json.loads(b"".join(app(environ, start_response))), statuses[0])


def request(**updates):
    image = b"synthetic test bytes"
    return json.dumps({
        "schema_version": 5, "claim_id": "fixture", "prompt_version": "prompt", "complaint_category": "DAMAGE",
        "complaint": "Test", "remote_consent": True, "reference_sha256": None,
        "views": [{"id": "front", "sha256": hashlib.sha256(image).hexdigest(), "media_type": "image/jpeg",
                   "image_base64": base64.b64encode(image).decode()}], **updates,
    }).encode()


def mock_provider(exchange):
    provider = VisionProvider(Capabilities(frozenset({"image/jpeg"}), 1, 100, True), "model-1", exchange)
    return create_app(lambda token: provider if token == "fixture-token" else None, max_body_bytes=1024)


def test_service_mock_success_and_health():
    def reply(req):
        return 200, json.dumps({
            "schema_version": 5, "claim_id": req.claim_id, "prompt_version": req.prompt_version,
            "model_revision": "model-1", "reference_sha256": None,
            "views": [{"id": v.view_id, "sha256": v.sha256} for v in req.views],
            "visibility": "PARTIAL", "damage": "NO_VISIBLE_DAMAGE", "component": "UNKNOWN",
            "association": "UNKNOWN", "description": "Fixture",
        }).encode()
    app = mock_provider(reply)
    assert invoke(app, method="GET", path="/health") == ({"status": "OK"}, 200)
    data, status = invoke(app, request())
    assert status == 200 and data["damage"] == "UNCERTAIN" and data["model_revision"] == "model-1"


def test_auth_consent_hash_and_limits_checked_before_provider():
    calls = []
    app = mock_provider(lambda req: calls.append(req) or (429, b""))
    assert invoke(app, request(), token="other")[1] == 401
    assert invoke(app, request(remote_consent=False))[1] == 400
    assert invoke(app, request(), length=1025)[1] == 413
    assert invoke(app, request(), length=len(request())+1)[1] == 400
    data = json.loads(request())
    data["views"][0]["sha256"] = "0" * 64
    assert invoke(app, json.dumps(data).encode())[1] == 400
    assert not calls
    assert invoke(app, request()) == ({"status": "RATE_LIMITED"}, 429)
    assert len(calls) == 1


def test_tenant_retry_replay_persistence_and_conflict(tmp_path):
    from aslishot_lab.v5.inspection_store import InspectionStore
    from aslishot_lab.v5.vision_service import TenantAccess

    path = tmp_path / "private.sqlite"
    calls = []
    now = [100]
    provider = VisionProvider(
        Capabilities(frozenset({"image/jpeg"}), 1, 100, True), "model-1",
        lambda req: calls.append(req) or (429, b""),
    )

    def make():
        return create_app(
            lambda token: TenantAccess(token, provider, 1) if token in {"a", "b"} else None,
            store=InspectionStore(path, window_seconds=10, retention_seconds=40), clock=lambda: now[0],
        )

    app = make()
    assert invoke(app, request(), token="a")[1] == 400
    assert invoke(app, request(), token="a", key="key") == ({"status": "RATE_LIMITED"}, 429)
    assert invoke(make(), request(), token="a", key="key")[1] == 429
    assert invoke(app, request(complaint="Different"), token="a", key="key") == ({"status": "CONFLICT"}, 409)
    assert invoke(app, request(), token="a", key="next")[1] == 429
    assert len(calls) == 1
    assert invoke(app, request(), token="b", key="key")[1] == 429
    assert len(calls) == 2
    now[0] += 11
    assert invoke(app, request(), token="a", key="next")[1] == 429
    assert len(calls) == 3


def test_concurrent_retry_calls_provider_once(tmp_path):
    from concurrent.futures import ThreadPoolExecutor
    import threading

    from aslishot_lab.v5.inspection_store import InspectionStore
    from aslishot_lab.v5.vision_service import TenantAccess

    entered, release = threading.Event(), threading.Event()
    calls = []

    def exchange(req):
        calls.append(req)
        entered.set()
        assert release.wait(3)
        return 429, b""

    provider = VisionProvider(Capabilities(frozenset({"image/jpeg"}), 1, 100, True), "model-1", exchange)
    app = create_app(lambda _: TenantAccess("tenant", provider, 1), store=InspectionStore(tmp_path/"private.sqlite"))
    with ThreadPoolExecutor() as pool:
        future = pool.submit(invoke, app, request(), key="key")
        try:
            assert entered.wait(3)
            assert invoke(app, request(), key="key") == ({"status": "IN_PROGRESS"}, 409)
            assert invoke(app, request(), key="different")[1] == 429
        finally:
            release.set()
        assert future.result(timeout=3)[1] == 429
    assert len(calls) == 1
