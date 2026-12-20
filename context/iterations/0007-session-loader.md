# Iteration 0007 — ML1 bounded session ingestion

Baseline 41379f7 pushed; hosted ML0 CI success run 50335380344. Implemented safe relative path, symlink rejection, exact timestamp and slot identity checks, metadata validation, lossless grayscale PNG dimensions, binary masks and ROI separation, sensor CSV validation and deterministic digest of consumed export inputs, probe-session CLI. `cd lab && .venv/bin/python -m pytest -q`: 7 passed in 0.38s. Synthetic export only; real recorder export blocked on Devraj. CLI reports replay provenance. Next: complete quality and core numerical algorithm tests.

Commit 52038ed pushed successfully (41379f7..52038ed).
