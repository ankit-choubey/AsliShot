import json
from dataclasses import replace

import pytest

from aslishot_lab.v5.vision import Association, Capabilities, Component, Damage, Request, Status, View, VisionProvider


CAPABILITIES = Capabilities(frozenset({"image/jpeg"}), 1, 100, True)
REQUEST = Request("claim-1", "prompt-1", "DAMAGE", "Broken cup", (View("front", b"fixture", "image/jpeg"),))


def payload(request=REQUEST, **updates):
    return {
        "schema_version": 5, "claim_id": request.claim_id, "prompt_version": request.prompt_version,
        "model_revision": "model-1", "reference_sha256": request.reference_sha256,
        "views": [{"id": view.view_id, "sha256": view.sha256} for view in request.views],
        "visibility": "ADEQUATE", "damage": "INDICATED", "association": "POSSIBLE_MISMATCH",
        "component": "POSSIBLY_MISSING", "description": "Visible crack.", **updates,
    }


def provider(body, status=200, **kwargs):
    return VisionProvider(CAPABILITIES, "model-1", lambda _: (status, body), **kwargs)


def test_scoped_success_and_wrong_item():
    result = provider(json.dumps(payload()).encode()).inspect(REQUEST)
    assert result.status == Status.RESULT
    assert result.inspection.damage == Damage.INDICATED
    assert result.inspection.association == Association.UNKNOWN
    wrong_item = replace(REQUEST, category="WRONG_ITEM")
    assert provider(json.dumps(payload(wrong_item)).encode()).inspect(wrong_item).inspection.association == Association.POSSIBLE_MISMATCH


def test_partial_visibility_downgrades_scoped_negatives():
    body = json.dumps(payload(visibility="PARTIAL", damage="NO_VISIBLE_DAMAGE")).encode()
    result = provider(body).inspect(REQUEST)
    assert result.inspection.damage == Damage.UNCERTAIN
    assert result.inspection.component == Component.UNKNOWN


@pytest.mark.parametrize("body", [
    b"{", b'"text only"', b"x" * 32769,
    json.dumps(payload(model_revision="other")).encode(),
    json.dumps(payload(claim_id="other")).encode(),
    json.dumps(payload(views=[{"id": "front", "sha256": "0"*64}])).encode(),
    json.dumps(payload(visibility="maybe")).encode(),
    json.dumps(payload(extra=True)).encode(),
    b'{"claim_id":"other",' + json.dumps(payload()).encode()[1:],
])
def test_rejects_invalid_or_unbound_responses(body):
    assert provider(body).inspect(REQUEST).status == Status.INVALID_OUTPUT


@pytest.mark.parametrize("status,expected", [
    (401, Status.AUTH_FAILED), (403, Status.AUTH_FAILED), (429, Status.RATE_LIMITED),
    (415, Status.UNSUPPORTED_MODALITY), (504, Status.TIMEOUT), (500, Status.UNAVAILABLE),
])
def test_transport_status(status, expected):
    assert provider(b"", status).inspect(REQUEST).status == expected


def test_no_remote_call_before_consent_or_for_disallowed_inputs():
    calls = []
    remote = VisionProvider(CAPABILITIES, "model-1", lambda request: calls.append(request) or (200, b"",), remote=True)
    assert remote.inspect(REQUEST).status == Status.UNAVAILABLE
    approved = replace(REQUEST, remote_consent=True)
    assert remote.inspect(replace(approved, views=REQUEST.views + (View("side", b"side", "image/jpeg"),))).status == Status.UNSUPPORTED_MODALITY
    assert remote.inspect(replace(approved, views=(View("front", b"x"*101, "image/jpeg"),))).status == Status.UNSUPPORTED_MODALITY
    assert not calls
    assert remote.inspect(approved).status == Status.INVALID_OUTPUT
    assert calls == [approved]


def test_transport_timeout():
    def timeout(_):
        raise TimeoutError
    assert VisionProvider(CAPABILITIES, "model-1", timeout).inspect(REQUEST).status == Status.TIMEOUT
