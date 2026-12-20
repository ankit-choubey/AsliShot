# V5 portable raw-depth evidence

Added Kotlin and Python parity for confidence-gated, timestamp-bound raw D_16 summaries. Six vectors cover unsigned millimeters, zero/weak samples, empty ROI, low coverage, reprojected or misaligned samples and stale frames. Local suite 152 passed and one hosted-only C2PA test skipped. The actual C2PA signed and unsigned fixture test passed in hosted run 50629663181. The Android ARCore namespace and acquisition remain Devraj-owned; device parity and real measured distances are pending.

Cumulative code revision `713fbc67d15a8b84803129ccb4cde757f1517e37` passed [hosted run 50629926050](https://github.com/ankit-choubey/AsliShot/actions/runs/50629926050), including Kotlin shared depth cases, Python replay parity and the separate pinned C2PA signed/unsigned fixture step. Baseline main and Android refs still match `ed89c7d` and `7482ae7`. No device captures, live provider requests or deployment performed.
