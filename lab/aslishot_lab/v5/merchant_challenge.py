"""Merchant challenge binding for existing signed V4 evidence archives."""
from contextlib import closing
from dataclasses import dataclass
import hashlib
import json
from pathlib import Path
import re
import secrets
import sqlite3
import time
from typing import Callable

from ..verify import verify_archive

_ID = re.compile(r"[A-Za-z0-9][A-Za-z0-9._:-]{0,127}")
_SHA = re.compile(r"[a-f0-9]{64}")


@dataclass(frozen=True)
class Challenge:
    request: bytes
    sha256: str
    expires_utc_seconds: int


class MerchantChallenges:
    """The authenticated host chooses tenant, claim and enrolled signer identity."""

    def __init__(self, path: Path, *, clock: Callable[[], float] = time.time):
        self.path = path
        self.clock = clock
        with closing(sqlite3.connect(path)) as db:
            db.executescript("""
                CREATE TABLE IF NOT EXISTS merchant_challenges (
                    digest TEXT PRIMARY KEY,
                    tenant TEXT NOT NULL,
                    claim TEXT NOT NULL,
                    signer TEXT NOT NULL,
                    expires INTEGER NOT NULL,
                    used INTEGER NOT NULL DEFAULT 0
                );
                CREATE INDEX IF NOT EXISTS merchant_challenges_expiry ON merchant_challenges(expires);
            """)

    def issue(self, tenant: str, claim: str, signer_key_id: str, *, ttl_seconds: int = 300) -> Challenge:
        if (
            not _ID.fullmatch(tenant) or not _ID.fullmatch(claim) or not _SHA.fullmatch(signer_key_id)
            or type(ttl_seconds) is not int or not 1 <= ttl_seconds <= 86400
        ):
            raise ValueError("Invalid merchant challenge settings")
        now = int(self.clock())
        expiry = now + ttl_seconds
        raw = json.dumps({
            "claim_id": claim, "challenge_version": 1, "nonce": secrets.token_urlsafe(32),
            "signer_key_id": signer_key_id, "expires_utc_seconds": expiry,
        }, sort_keys=True, separators=(",", ":")).encode("utf-8")
        digest = hashlib.sha256(raw).hexdigest()
        with closing(sqlite3.connect(self.path)) as db, db:
            db.execute("DELETE FROM merchant_challenges WHERE expires <= ?", (now,))
            db.execute("INSERT INTO merchant_challenges (digest, tenant, claim, signer, expires) VALUES (?, ?, ?, ?, ?)",
                       (digest, tenant, claim, signer_key_id, expiry))
        return Challenge(raw, digest, expiry)

    def verify_response(self, tenant: str, digest: str, archive: Path, public_key: bytes) -> dict:
        if not _ID.fullmatch(tenant) or not _SHA.fullmatch(digest):
            raise ValueError("Invalid merchant challenge lookup")
        with closing(sqlite3.connect(self.path)) as db:
            row = db.execute("""
                SELECT claim, signer, expires, used FROM merchant_challenges WHERE digest = ? AND tenant = ?
            """, (digest, tenant)).fetchone()
        if row is None:
            return {"challenge_status": "UNKNOWN"}
        claim, signer, expiry, used = row
        if used:
            return {"challenge_status": "ALREADY_CONSUMED"}
        if expiry <= int(self.clock()):
            return {"challenge_status": "EXPIRED"}
        report = verify_archive(archive, public_key, expected_claim=claim, expected_request_sha256=digest)
        if report["integrity"] != "VALID_UNDER_SUPPLIED_KEY":
            return {"challenge_status": "REJECTED", "reason": "ARCHIVE_VALIDATION_FAILED", "verification": report}
        if report.get("signer_key_id") != signer:
            return {"challenge_status": "REJECTED", "reason": "SIGNER_NOT_ENROLLED", "verification": report}
        with closing(sqlite3.connect(self.path)) as db, db:
            changed = db.execute("""
                UPDATE merchant_challenges SET used = 1
                WHERE digest = ? AND tenant = ? AND used = 0 AND expires > ?
            """, (digest, tenant, int(self.clock()))).rowcount
        return {"challenge_status": "RESPONSE_BOUND_AND_CONSUMED" if changed == 1 else "EXPIRED_OR_CONSUMED",
                "verification": report}
