# Decision 0001 — two-person delivery and quality-based Git policy

Date: 18 December 2026 (IST)
Source: Ankit's revised instructions after decision 0000.
Status: ACTIVE for role and planning rules; exact actual repo/base/branch/engine module and routine remote push authorization pending ML0 confirmation.

Supersedes staffing/ownership and Git workflow of decision 0000. Preserve prior context as historical.

- Ankit owns everything outside the Android app: complete AI/CV engine (Python reference and executable isolated Kotlin-compatible numerical implementation), model/data acquisition, versioned contracts and artifacts, QA design/evaluation/data, independent verifier, CI for owned engine, documentation, presentation and submission coordination. Devraj owns entire Android app, platform-specific bindings, app/camera/torch/sensor/signing, app builds/device QA, actual integration and reviewed merge.
- No third QA owner. Ankit defines protocol and reviews evaluation; Devraj operates recorder/device and returns real raw logs/results, Ankit can capture sessions with actual device. Freeze/disjoint test data and cross-review; do not claim third-party independent QA.
- Proposed feature/ai-engine and feature/android-app. Ankit's branch should be self-contained and merge-ready, with full implementation and executable integration guide; shared schema/module boundary jointly agreed. Integration-ready does not mean device-validated.
- Replace 120-push quota with 25–40 estimated meaningful commits (not quota). Commit/push each cohesive tested change to approved own branch, promptly after evidence. Standing scope once confirmed; CI/push/cloud waits do not stall unblocked independent tasks. Preserve local commits if network denied; record failures/pending. No main direct pushes, force or unsafe overlap.
- Retain no-training Round 2 scope and Kaggle-only heavy workloads. Optional Colab fallback, no default API/HF key requirement. Official public models may be fetched via approved network on remote runner, pin/hash/license; never runtime download. Actual device evidence required for physical claim/performance.
- Ankit provides final release guide, reproducibility tests, actual metrics and risk/limitation/presentation evidence to Devraj. Keep original V4 docs unchanged and follow 09/10/AGENTS.
