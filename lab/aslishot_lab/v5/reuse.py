"""Exact and perceptual candidate search in caller-authorized tenant history."""
from dataclasses import dataclass
import re

_DIGEST = re.compile(r"[0-9a-f]{64}")
_MASK = (1 << 64) - 1


@dataclass(frozen=True)
class HistoricalImage:
    tenant_id: str
    evidence_id: str
    sha256: str
    difference_hash: int


@dataclass(frozen=True)
class ReuseCandidate:
    evidence_id: str
    exact: bool
    distance: int


def candidates(tenant_id, sha256, difference_hash, history, max_distance, limit=5):
    if not tenant_id.strip() or not _DIGEST.fullmatch(sha256):
        raise ValueError("Invalid tenant or digest")
    if not 0 <= max_distance <= 64 or not 1 <= limit <= 100:
        raise ValueError("Invalid candidate search bounds")
    matches = []
    for item in history:
        if item.tenant_id != tenant_id or not item.evidence_id.strip() or not _DIGEST.fullmatch(item.sha256):
            continue
        exact = item.sha256 == sha256
        distance = ((item.difference_hash ^ difference_hash) & _MASK).bit_count()
        if exact or distance <= max_distance:
            matches.append(ReuseCandidate(item.evidence_id, exact, distance))
    unique = {}
    for match in sorted(matches, key=lambda x: (not x.exact, x.distance, x.evidence_id)):
        unique.setdefault(match.evidence_id, match)
    return list(unique.values())[:limit]
