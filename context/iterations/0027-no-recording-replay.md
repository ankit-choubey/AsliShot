# 0027 — No-recording regression extension

Baseline: 801f7268d56327537b8ed323888aec9de9dfd09d, feature/ai-engine, clean and tracking origin. Ankit confirmed current event rules prohibit recording. Primary-source research documented in reports/PUBLIC_DATA_VALIDATION.md (ADVIO, TUM VI, Scoop, MVTec 3D-AD, MSDD). No exact V4 session found. New assets are generated synthetic fixtures only; no downloaded datasets, new Kaggle job, custom training, or threshold changes.

Implementation: deterministic planar and recessed-motion sessions, explicit provenance, real engine analysis and regression assertions. First fixture test failed schema UUID version; corrected with fixed valid v4 fixture IDs. Two scenario tests passed, full local Python test suite 40 passed in 1.02s. Measured residual deltas 0.0033911027 and 5.9988199120 px. Both anchored, light and motion measured, timing inconclusive due absent acceleration, policy inconclusive. Hosted desktop Kotlin comparison added for same PNGs and generated sensor CSV. Native extended test pending hosted CI. Device validation and physical accuracy remain unavailable.

Commands (from lab): `.venv/bin/python -m pytest -q tests/test_motion_replay.py`; `.venv/bin/python -m pytest -q`. Push authorized to feature/ai-engine; source revision/CI status to be recorded after push. No direct main changes.

Pushed source/checkpoint `c36fff45362b54cb34698fb22de3ee876c8b5536`; remote ref confirmed. Hosted run 50351599555 failed compiling new test because the metric is nullable; corrected explicit presence assertion. Production source unchanged. Private Kaggle v4 attempted official Middlebury aggregate stereo archive; HTTP 403, zero scenes evaluated. Retry uses separately documented per-scene files, no alternate unlicensed source.
