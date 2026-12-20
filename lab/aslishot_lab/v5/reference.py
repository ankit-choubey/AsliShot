"""Versioned, digest-bound merchant reference comparison for advisory review."""
import hashlib
from dataclasses import dataclass
from enum import Enum
import re

from ..schema import strict_json
from .vision import Association, Component, Visibility

IDENTIFIER = re.compile(r"[A-Za-z0-9][A-Za-z0-9._:/-]{0,127}")
DIGEST = re.compile(r"[0-9a-f]{64}")
MAX_REFERENCE_BYTES = 64 * 1024


class PartObservation(str, Enum):
    PRESENT = "PRESENT"
    NOT_VISIBLE_IN_EXPECTED_LOCATION = "NOT_VISIBLE_IN_EXPECTED_LOCATION"
    OCCLUDED = "OCCLUDED"
    UNKNOWN = "UNKNOWN"


@dataclass(frozen=True)
class Reference:
    version: str
    sku: str
    expected_parts: frozenset[str]
    sha256: str

    @classmethod
    def load(cls, raw: bytes, expected_sha256: str) -> "Reference":
        if len(raw) > MAX_REFERENCE_BYTES or not DIGEST.fullmatch(expected_sha256):
            raise ValueError("Invalid reference size or digest")
        digest = hashlib.sha256(raw).hexdigest()
        if digest != expected_sha256:
            raise ValueError("Reference digest mismatch")
        data = strict_json(raw)
        if not isinstance(data, dict) or set(data) != {"version", "sku", "expected_parts"}:
            raise ValueError("Unexpected reference fields")
        version, sku, parts = data["version"], data["sku"], data["expected_parts"]
        if (
            any(not isinstance(value, str) or not IDENTIFIER.fullmatch(value) for value in (version, sku))
            or not isinstance(parts, list) or len(parts) > 128
            or any(not isinstance(part, str) or not IDENTIFIER.fullmatch(part) for part in parts)
            or len(set(parts)) != len(parts)
        ):
            raise ValueError("Invalid reference identifiers")
        return cls(version, sku, frozenset(parts), digest)

    def compare_sku(self, observed_sku: str | None) -> Association:
        if observed_sku is None or not IDENTIFIER.fullmatch(observed_sku):
            return Association.UNKNOWN
        return Association.CONSISTENT if self.sku == observed_sku else Association.POSSIBLE_MISMATCH

    def compare_part(
        self, identifier: str, observation: PartObservation, visibility: Visibility, aligned: bool,
    ) -> Component:
        if identifier not in self.expected_parts:
            return Component.NOT_EXPECTED
        if observation == PartObservation.OCCLUDED:
            return Component.OCCLUDED
        if visibility != Visibility.ADEQUATE or not aligned:
            return Component.UNKNOWN
        if observation == PartObservation.PRESENT:
            return Component.PRESENT
        if observation == PartObservation.NOT_VISIBLE_IN_EXPECTED_LOCATION:
            return Component.POSSIBLY_MISSING
        return Component.UNKNOWN
