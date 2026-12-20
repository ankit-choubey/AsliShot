"""Transactional request replay and per-tenant quota for an optional V5 host."""
from contextlib import closing, contextmanager
from dataclasses import dataclass
from pathlib import Path
import sqlite3


@dataclass(frozen=True)
class Reservation:
    state: str
    status: int | None = None
    body: bytes | None = None


class InspectionStore:
    """Use a private local SQLite file shared by the processes of one host."""

    def __init__(self, path: Path, *, window_seconds: int = 60, retention_seconds: int = 3600):
        if not 0 < window_seconds <= retention_seconds:
            raise ValueError("Invalid inspection retention or quota window")
        self.path = path
        self.window_seconds = window_seconds
        self.retention_seconds = retention_seconds
        with closing(sqlite3.connect(path)) as db:
            db.executescript("""
                CREATE TABLE IF NOT EXISTS inspections (
                    tenant TEXT NOT NULL,
                    key TEXT NOT NULL,
                    fingerprint TEXT NOT NULL,
                    created INTEGER NOT NULL,
                    status INTEGER,
                    body BLOB,
                    PRIMARY KEY (tenant, key)
                );
                CREATE INDEX IF NOT EXISTS inspections_tenant_time ON inspections (tenant, created);
                CREATE INDEX IF NOT EXISTS inspections_time ON inspections (created);
            """)

    @contextmanager
    def _write(self):
        with closing(sqlite3.connect(self.path, timeout=5)) as db, db:
            db.execute("BEGIN IMMEDIATE")
            yield db

    def reserve(self, tenant: str, key: str, fingerprint: str, quota: int, now: int) -> Reservation:
        with self._write() as db:
            db.execute("DELETE FROM inspections WHERE created <= ?", (now - self.retention_seconds,))
            row = db.execute(
                "SELECT fingerprint, status, body FROM inspections WHERE tenant = ? AND key = ?", (tenant, key),
            ).fetchone()
            if row:
                previous, status, body = row
                if previous != fingerprint:
                    return Reservation("CONFLICT")
                return Reservation("IN_PROGRESS") if status is None else Reservation("REPLAY", status, body)
            count = db.execute(
                "SELECT count(*) FROM inspections WHERE tenant = ? AND created > ?",
                (tenant, now - self.window_seconds),
            ).fetchone()[0]
            if count >= quota:
                return Reservation("RATE_LIMITED")
            db.execute(
                "INSERT INTO inspections (tenant, key, fingerprint, created) VALUES (?, ?, ?, ?)",
                (tenant, key, fingerprint, now),
            )
            return Reservation("NEW")

    def complete(self, tenant: str, key: str, fingerprint: str, reserved_at: int, status: int, body: bytes) -> None:
        with self._write() as db:
            updated = db.execute("""
                UPDATE inspections SET status = ?, body = ?
                WHERE tenant = ? AND key = ? AND fingerprint = ? AND created = ? AND status IS NULL
            """, (status, body, tenant, key, fingerprint, reserved_at))
            if updated.rowcount != 1:
                raise ValueError("Inspection reservation is unavailable")
