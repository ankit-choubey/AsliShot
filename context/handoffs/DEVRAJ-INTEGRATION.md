# Devraj — single integration handoff for the Android coding agent

**Status:** DRAFT / NOT_READY_FOR_INTEGRATION
**Ankit:** non-Android engine, artifacts, data/eval and evidence. **Devraj:** Android owner/integration/device.
This is a fill-on-execution document, not a claim of working software. Do not merge from a draft or leave any mandatory section with unknown critical values for READY_FOR_INTEGRATION. Record exact missing device evidence separately.

## 1. Entry point
- Correct repo, approved base, AI branch (proposed feature/ai-engine), exact release commit SHA, version/PR URL:
- Verified remote branch and applicable CI link/status:
- Engine module path + build/runtime environment:
- Compatibility and contract version:
- Android branch / agreed integration point:
- Release/checksum manifest and exact authorized artifact location:

## 2. Quick-start reproducible steps
1. Check out exact approved source commit/PR in an isolated integration branch/worktree; inspect diff, preserve existing app.
2. [Ankit fills actual clean checkout prerequisites + commands, environment and install/build/fixture tests.]
3. [Ankit fills actual verified offline asset provisioning steps and exact paths/hash validation.]
4. [Ankit fills actual Kotlin engine module import/dependency and invocation/adapter mapping, no guessing.]
5. [Ankit fills actual example session and expected Observation/Outcome, reason codes, units and versions.]
6. [Devraj builds app, loads assets, performs fresh airplane-mode test and returns actual logs/exports.]
7. [Ankit runs exact parity/eval CLI on Devraj output, records result and fixes owned issues.]
Every required command must be executable in stated repo/runtime, with output reproduced. Do not use a general instruction as a replacement for actual steps.

## 3. Deliverables
| Component / exact relative path | Version/hash | Tested command + actual artifact | Owner / readiness |
|---|---|---|---|
| Python reference and CLI | PENDING | NOT_RUN | Ankit |
| Isolated native-ready engine with implemented algorithms | PENDING | NOT_RUN | Ankit |
| Schemas, API, sample payload | PENDING | NOT_RUN | Ankit + Devraj review |
| Config/thresholds + method version | PENDING | NOT_RUN | Ankit |
| Pretrained asset manifest/provision script/model license | PENDING | NOT_RUN | Ankit; Devraj device load |
| Golden vectors & tests, parity CLI | PENDING | NOT_RUN | Ankit |
| Independent verifier | PENDING | NOT_RUN | Ankit; Devraj app evidence |
| CI and reproducibility instructions | PENDING | NOT_RUN | Ankit |
| Actual execution report/demo evidence/plots and limitations | PENDING | NOT_RUN | Ankit; Devraj supplies app proof |

## 4. Engine API and adapter instructions (Ankit fills)
- Actual module/API: capture input, expected fields and units, masks/orientation/timebase, model/config verification, call sequence/threading/latency budget, typed output and JSON sample, reason codes/null and failure behavior.
- Production numerical and deterministic policy code paths, source test vectors; specify exact native CV/runtime adapter methods/input/output, how Devraj binds actual OpenCV/MediaPipe/task API. Ankit provides working numerical implementation, no TODO or research tasks. Devraj owns camera/torch/IMU/export, native platform binding, lifecycle, worker, signer/UI/permissions, app build.
- Model asset: source/revision, exact file+checksum+size, license, retrieval/provision steps and build path, supported runtime, normalization/preprocessing/mask mapping, offline availability, manual fallback.
- Ordered integration changes (exact app module files only after Devraj's repo inspection; ask Devraj rather than guess paths):
- Known compatibility and rollback: approved previous config/asset hash, previous release, degraded fallback.

## 5. Actual verification and achievements
| Gate | Status | Actual run/test ID/command | Evidence link, version and result |
|---|---|---|---|
| Python/fixture/CI math | NOT_RUN | | |
| Isolated engine CI + fixture parity | NOT_RUN | | |
| Model asset retrieval, checksum and golden test | NOT_RUN | | |
| Native device asset load/offline fallback | NOT_RUN | | |
| Real G0/G0b/G1 feasibility | NOT_RUN | | |
| Actual device parity 5+ preliminary / >=10 final | NOT_RUN | | |
| G2 calibration and distinct heldout G3 | NOT_RUN | | |
| Tampered actual signed zip and invalid cases | NOT_RUN | | |
| Device offline/cancel/background/stability/performance | NOT_RUN | | |
- Results with numerator/denominator, abstention, subgroup, limitations and run/config hashes:
- Presentation: reports/ML_EXECUTION_REPORT.md and reports/DEMO_EVIDENCE.md once generated; actual screenshot/video/run links.
- Blocked/deferred components (state, reason, owner, next fix, safe fallback):

## 6. Two-stage acceptance and merge
- Ankit signs READY_FOR_INTEGRATION only after applicable source/module/fixture/CI/version/asset tests and clear instructions pass; no claim of hardware readiness before actual phone proof.
- Devraj reviews source SHA, adds platform adapters and actual Android project integration, runs app/device tests, returns logs, app SHA, actual sessions/native observations. Fix app issues on own branch, don't alter model/config without coordinated decision.
- Ankit compares real data, parity and separate calibration/test (no retune on holdout), signs evaluation if gates pass, explicitly labels unvalidated if not. Devraj signs app integration/device readiness. Only then use DEVICE_VALIDATED when actual gate evidence supports it.
- Both review PR; Devraj merges into agreed app/integration branch. No force/main merge by Ankit's Codex. If actual architecture needs changed contract, joint small PR before integration.
