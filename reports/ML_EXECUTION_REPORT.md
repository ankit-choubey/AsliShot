# AsliShot V4 — AI engine execution report

**Initial release level:** READY_FOR_INTEGRATION (portable engine and synthetic fixture proof). The pre-handoff review below supersedes the initial source revision and test count. Actual Android validation and physical experiment gates remain blocked because no recorder/signer exports are available from Devraj yet, as confirmed by Ankit on 18 Dec 2026. This is an integration release, not a device or product validation.

## Reproducibility and provenance

Repository `ankit-choubey/AsliShot`, branch `feature/ai-engine`, original docs-only base `86e31d1`, verified engine source `e2a9ff6aaa2a254392432c146cdf86033bf53e17`. Sixteen source/development commits delivered through this revision. The initial release checked 83 files; the current release manifest and checksum list track the reviewed revision below. From repo root: `shasum -a 256 -c reports/AI_ENGINE_SHA256SUMS` (macOS) or `sha256sum -c reports/AI_ENGINE_SHA256SUMS` (Linux). Hosted CI checked out the exact source and ran the standalone engine and isolated Python requirements. No paid job, large local download, Android build, app-file edits or neural training occurred. Main remains unchanged; main protection setup deferred per Ankit. One focused hosted workflow.

## Verification evidence

| Verification | Actual result and evidence |
|---|---|
| Local Python 3.12 lock and dependency check | `lab/.venv/bin/python -m pip check`: no broken requirements. Initial release pytest: **31 passed in 0.46 s** on local fixture tests. |
| Hosted Kotlin + OpenCV JVM | `gradle -p engine-core test --no-daemon`: BUILD SUCCESSFUL in 1m 21s at final source; `:opencv-adapter:test` executed, ten declared Kotlin test methods covering wire contract, quality/light/geometry/motion, segmentation, engine, actual OpenCV and shared-session fixture. |
| Hosted Python and native parity | `ASLISHOT_NATIVE_FIXTURE=../engine-core/opencv-adapter/build/fixture-analysis.json`, `python -m pytest -q`: **31 passed in 0.80 s**. Actual shared synthetic session native OpenCV output compared with Python using exact observation IDs/states/reasons and tolerances. [CI run 50341564821](https://github.com/ankit-choubey/AsliShot/actions/runs/50341564821) at `e2a9ff6`; job 155295203913. |
| Reference CLI probe/replay | Real command execution on generated synthetic fixture: VALID, 13 frames, 3 regions, zero sensors, REPLAY_LAB; input digest `88976627108397e5202226f4c0fdfc15f38fb838ae6b83dcb02c5382032508b4`. Replay SUCCESS, outcome INCONCLUSIVE. `fixtures/synthetic-light-expected.json` contains measured reference results. |
| Quality math | 8x8 textured checkerboard expected Laplacian variance 25600, coverage 1; empty/saturated/blurred cases rejected. |
| Light math | 6 equal-weight synthetic slots with OFF=80 and ON=104: relative change 0.30, correlation 1, noise 0; insufficient transitions, missing registration and clipped cases rejected. |
| Local geometry math | Known synthetic 15 px motion, zero and 3 px claim residual deviations; collinear invalid input rejected. No dent classification claim. |
| Motion math | Synthetic 0.1 rad/s over 1 second: rotation ≈5.72957795 degrees. Rotation guard, opposite horizontal flow and unknown clock tested. |
| Independent verifier | Ephemeral P-256 controlled synthetic valid ZIP accepted under supplied key; altered original, missing/extra/unsafe/nested entries, duplicate names, wrong/invalid key and signature, claim/request mismatch rejected. Freshness and attestation are NOT_CHECKED/NOT_ATTESTED. No app-signed ZIP tested. |
| MagicTouch asset verification | Private free Kaggle CPU version 1 COMPLETE, 30,525,312 bytes, exact upstream SHA-256 `38431bc66b883404e8397f74c3579404315b9b52b04a46c6346fe906a7309b03`. Bundle member hashes stored in `magictouch-asset-verification.json`. No model downloaded to Mac. |
| MagicTouch remote inference | Version 2 ERROR due incorrect Python stroke names (`AttributeError` documented in failure report); corrected official API names. Private free CPU version 3 COMPLETE, MediaPipe 1.4.0, 128×128 RGB synthetic input, 128×128×1 mask, confidence range [0,1], repeat max abs difference 0.0, mask SHA-256 `7b2251aa5893f650262f5f5ab9b0ea2ed27781c5040f24eb2befbe30028983ee`. Actual result `magictouch-runtime-smoke.json`. No accuracy or Android timing claim. |
| Public repository file audit at source revision | 133 tracked files, none >10 MiB, no model binaries, raw dataset/runs/exports or known key extensions, no common private-key/token pattern matches. Existing macOS metadata is from original repository. Release checksums checked locally; no credentials printed. |

## Shared synthetic session observations (known-math, not physical evidence)

| Check | Actual reference output |
|---|---|
| Claim light coverage | 1.0 (18,432 valid pixels) |
| Claim ON/OFF delta | 24 Y code units |
| Claim relative response | 0.2926829268292683 |
| Claim correlation | 0.9999999999999998 |
| OFF-slot robust noise | 0.0 |
| Claim/reference relative response delta | 0.0 |
| Anchor retention | 1.0 |
| Motion and local geometry | INCONCLUSIVE (no actual motion/sensors in fixture) |
| Outcome | INCONCLUSIVE; replay requires live evidence |

A preceding integration fixture initially lost LK points when brightness varied between torch states. Histogram equalization of correspondence images fixed the failure; raw Y measurements and thresholds were preserved. Real device exposure, geometry and motion still require commissioning. The Kaggle timing of 40.605s includes dependency installation, model retrieval and repeated inference; it is not reported as model latency.

## Milestone readiness

| Milestone | Status |
|---|---|
| ML0 | COMPLETE: approved shared contract, branch, reproducible tools, hosted compile and schema fixture proof |
| ML1 | IMPLEMENTED_AND_TESTED with synthetic V4 export; real recorder export not available |
| ML2 | IMPLEMENTED_AND_TESTED at numerical and synthetic session level in Python and Kotlin; desktop actual OpenCV binding tested |
| ML3 | BLOCKED: no target-phone G0/G0b/G1 real exports |
| ML4 | IMPLEMENTED_AND_TESTED: conservative development/replay outcomes, one-step recovery, no unsupported physical pass or recapture |
| ML5 | IMPLEMENTED_AND_TESTED model bytes, remote CPU task inference, manual/component fixture, native module and source parity; Android integration pending |
| ML6 | IMPLEMENTED_AND_TESTED synthetic signed archive verification; real Keystore ZIP pending |
| ML7 | IMPLEMENTED_AND_TESTED tooling and group-leakage/threshold fixtures; real calibration and heldout BLOCKED |
| ML8 | Integration source, checksums, CLI and Devraj handoff delivered; device validation and final physical release pending actual Android evidence |

**Physical counts:** 0 actual Devraj sessions, 0 actual G0–G3 recordings, 0 real signed app packages, 0 actual Android builds or device tests, 0 custom training jobs. Therefore observed field sensitivity, false flags, abstentions, Android inference/capture latency, memory and attack resistance are NOT_MEASURED. There is no fabricated denominator, accuracy, or result.

## Remaining gates and limitations

- Devraj integrates the exact source, provisioned asset and approved config, verifies the actual Android runtime dependencies and exports untouched recordings and signed ZIP. See `context/handoffs/DEVRAJ-INTEGRATION.md`.
- Device analysis is descriptive and fail-safe. Initial original linkage required exact association; reviewed source adds bounded image-verified distinct-exposure linkage. Unknown remains unavailable. Pose 1 only; optional second pose deferred. Physical policy is conservatively disabled pending actual independent validation/corroboration. No training or optional passive detector needed.
- Ankit reviews G0/G0b/G1 measurements, prepares separated G2/G3 calibration and evaluation from real exports, validates against native session parity and updates policy only when supported by actual evidence. No public dataset substitutes live torch, exposure and IMU records. Exact data/evaluation plan in `PHYSICAL_QA_PROTOCOL.md`.
- Actual Android offline manifest, asset load, sensor/torch lifecycle, receipt/tamper, 30-run stability, latency/RAM/thermal and app release owned by Devraj. Both owners review actual results before release sign-off. Optional V4 modules are explicitly deferred in README.

## Pre-handoff review — reviewed source

Reviewed all engine/lab source, contracts, asset provisioning, evaluator, verifier, CI and integration instructions. Fixed prompted motion window, torch command cutoff, insufficient anchor tracking, distinctly timed original JPEG linkage using actual image evidence, native session/sensor validation, evidence receipt retry ID collisions, exact export hashing and parity, frozen config records, invalid capture accounting, recovery capability allowlist, development-only measurement bands and JSON/metric consistency. See iterations 0020–0023. The previous run proof remains historical. Reviewed source `f900786aa1844f3bb96b8a7cf0314e24f449499b`; 84 exact source-file checksums verified; local **38 passed in 0.75s**, pip check clean; final [CI run 50345658444](https://github.com/ankit-choubey/AsliShot/actions/runs/50345658444) SUCCESS: Gradle BUILD SUCCESSFUL in 1m19s, actual OpenCV adapter test, shared parity, 38 hosted Python tests passed in 1.87s. The prior private Kaggle asset/runtime proof remains applicable because model bytes and runtime pins did not change.

Remaining gates: real Android integration and runtime binding; G0/G0b/G1 exports; actual signed ZIP; >=10 real-session parity; G2/G3 capture/holdout and validated decision criteria; offline/stability/device profiling and submission evidence. No actual phone, attack resistance or accuracy claim. Devraj has the exact algorithm source, receipt builder, file digest, input validation and model verification helpers. Ankit coordinates access, props and capture schedule, then reviews real evidence and submission. No new credentials, training dataset, GPU or paid services needed.
