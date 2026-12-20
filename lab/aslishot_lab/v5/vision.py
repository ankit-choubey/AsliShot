"""Transport-neutral V5 vision provider and validation for the advisory path."""
import hashlib
import re
from dataclasses import dataclass
from enum import Enum
from typing import Callable

from jsonschema import ValidationError

from ..schema import strict_json, validate

MAX_RESPONSE_BYTES = 32 * 1024
ID = re.compile(r"[A-Za-z0-9][A-Za-z0-9._:-]{0,127}")
DIGEST = re.compile(r"[0-9a-f]{64}")
IDEMPOTENCY_KEY = re.compile(r"[A-Za-z0-9._:-]{1,128}")


class Status(str, Enum):
    AVAILABLE = "AVAILABLE"
    UNAVAILABLE = "UNAVAILABLE"
    AUTH_FAILED = "AUTH_FAILED"
    RATE_LIMITED = "RATE_LIMITED"
    TIMEOUT = "TIMEOUT"
    UNSUPPORTED_MODALITY = "UNSUPPORTED_MODALITY"
    INVALID_OUTPUT = "INVALID_OUTPUT"
    RESULT = "RESULT"


class Visibility(str, Enum):
    ADEQUATE = "ADEQUATE"
    PARTIAL = "PARTIAL"
    NOT_VISIBLE = "NOT_VISIBLE"
    UNKNOWN = "UNKNOWN"


class Damage(str, Enum):
    INDICATED = "INDICATED"
    NO_VISIBLE_DAMAGE = "NO_VISIBLE_DAMAGE"
    UNCERTAIN = "UNCERTAIN"
    NOT_MEASURED = "NOT_MEASURED"


class Association(str, Enum):
    CONSISTENT = "CONSISTENT"
    POSSIBLE_MISMATCH = "POSSIBLE_MISMATCH"
    UNKNOWN = "UNKNOWN"


class Component(str, Enum):
    PRESENT = "PRESENT"
    POSSIBLY_MISSING = "POSSIBLY_MISSING"
    OCCLUDED = "OCCLUDED"
    NOT_EXPECTED = "NOT_EXPECTED"
    UNKNOWN = "UNKNOWN"


@dataclass(frozen=True)
class View:
    view_id: str
    image: bytes
    media_type: str

    @property
    def sha256(self) -> str:
        return hashlib.sha256(self.image).hexdigest()


@dataclass(frozen=True)
class Request:
    claim_id: str
    prompt_version: str
    category: str
    complaint: str
    views: tuple[View, ...]
    remote_consent: bool = False
    reference_sha256: str | None = None
    idempotency_key: str | None = None


@dataclass(frozen=True)
class Capabilities:
    supported_media_types: frozenset[str]
    max_views: int
    max_total_bytes: int
    strict_schema: bool
    available: bool = True


@dataclass(frozen=True)
class Inspection:
    visibility: Visibility
    damage: Damage
    association: Association
    component: Component
    description: str


@dataclass(frozen=True)
class Result:
    status: Status
    inspection: Inspection | None = None


_HTTP_STATUS = {
    401: Status.AUTH_FAILED, 403: Status.AUTH_FAILED,
    408: Status.TIMEOUT, 415: Status.UNSUPPORTED_MODALITY,
    422: Status.INVALID_OUTPUT, 429: Status.RATE_LIMITED, 504: Status.TIMEOUT,
}


class VisionProvider:
    """The injected adapter serializes the request and owns platform I/O and timeouts."""

    def __init__(
        self, capabilities: Capabilities, model_revision: str,
        exchange: Callable[[Request], tuple[int, bytes]], *, remote: bool = False,
    ):
        if not ID.fullmatch(model_revision):
            raise ValueError("Invalid model revision")
        self.capabilities = capabilities
        self.model_revision = model_revision
        self._exchange = exchange
        self._remote = remote

    def probe(self) -> tuple[Status, Capabilities]:
        return (Status.AVAILABLE if self.capabilities.available else Status.UNAVAILABLE, self.capabilities)

    def inspect(self, request: Request) -> Result:
        capabilities = self.capabilities
        if not capabilities.available or (self._remote and request.remote_consent is not True):
            return Result(Status.UNAVAILABLE)
        ids = [view.view_id for view in request.views]
        if (
            not ID.fullmatch(request.claim_id) or not ID.fullmatch(request.prompt_version)
            or request.category not in ("DAMAGE", "WRONG_ITEM", "OTHER")
            or not 0 < len(request.complaint.strip()) <= 1000 or len(request.complaint) > 1000
            or any(not ID.fullmatch(view_id) for view_id in ids) or len(ids) != len(set(ids))
            or not 1 <= len(ids) <= 8
            or (request.reference_sha256 is not None and not DIGEST.fullmatch(request.reference_sha256))
            or (request.idempotency_key is not None and not IDEMPOTENCY_KEY.fullmatch(request.idempotency_key))
        ):
            return Result(Status.INVALID_OUTPUT)
        if (
            len(ids) > capabilities.max_views
            or any(not view.image or view.media_type not in capabilities.supported_media_types for view in request.views)
            or sum(len(view.image) for view in request.views) > capabilities.max_total_bytes
        ):
            return Result(Status.UNSUPPORTED_MODALITY)
        try:
            status, body = self._exchange(request)
        except TimeoutError:
            return Result(Status.TIMEOUT)
        except OSError:
            return Result(Status.UNAVAILABLE)
        if status != 200:
            return Result(_HTTP_STATUS.get(status, Status.UNAVAILABLE))
        try:
            return Result(Status.RESULT, self._decode(body, request))
        except (ValueError, TypeError, KeyError, ValidationError):
            return Result(Status.INVALID_OUTPUT)

    def _decode(self, body: bytes, request: Request) -> Inspection:
        if not isinstance(body, bytes) or len(body) > MAX_RESPONSE_BYTES:
            raise ValueError("Invalid response size")
        payload = strict_json(body)
        validate("v5/vision-inspection", payload)
        expected = {
            "schema_version": 5,
            "claim_id": request.claim_id,
            "prompt_version": request.prompt_version,
            "model_revision": self.model_revision,
            "views": [{"id": view.view_id, "sha256": view.sha256} for view in request.views],
            "reference_sha256": request.reference_sha256,
        }
        if type(payload["schema_version"]) is not int or any(payload[name] != value for name, value in expected.items()):
            raise ValueError("Response identity differs from the inspected input")
        description = payload["description"]
        if not isinstance(description, str) or not description.strip() or len(description) > 500:
            raise ValueError("Invalid description")
        visibility = Visibility(payload["visibility"])
        damage = Damage(payload["damage"])
        association = Association(payload["association"])
        component = Component(payload["component"])
        if visibility != Visibility.ADEQUATE and damage == Damage.NO_VISIBLE_DAMAGE:
            damage = Damage.UNCERTAIN
        if visibility != Visibility.ADEQUATE and component == Component.POSSIBLY_MISSING:
            component = Component.UNKNOWN
        if request.category != "WRONG_ITEM":
            association = Association.UNKNOWN
        return Inspection(visibility, damage, association, component, description)
