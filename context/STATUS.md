# AsliShot — implementation status

**Updated**: 18 December 2026 (IST), pre-handoff review.
**Owners**: Ankit (all non-Android algorithms, portable Kotlin/Python, models, evaluation, verifier, handoff); Devraj (Android app, capture/runtime bindings, signer, device builds/tests and integration). Decision 0001 supersedes older staffing; decision 0003 records approved branch/commit/push and lean CI policy.
**Actual repository**: public `https://github.com/ankit-choubey/AsliShot.git`, base `main` at `86e31d1c043447dd43276642f758354f32082b08`; owned `feature/ai-engine`. Main protection deferred by Ankit; no main writes.
**Last known-good engine source**: `920035cd9afcb61e75dd396ca61677277286d589`, push verified; hosted CI run [50356145453](https://github.com/ankit-choubey/AsliShot/actions/runs/50356145453) SUCCESS, Kotlin/JVM actual desktop OpenCV, 49 Python tests, shared light, motion replay, stability/affine/minimum partition/recovery regressions. Source hashes in `reports/AI_ENGINE_RELEASE.json`.
**Active milestone**: ML8 portable integration handoff READY_FOR_INTEGRATION (fixture level). ML3 and ML7 actual physical work BLOCKED pending Devraj's recorder/signer; Android validation NOT_RUN. No actual phone or field accuracy claim.

## Readiness

| Module/gate | State | Evidence / remaining dependency |
|---|---|---|
| ML0 GitHub/env/contracts | IMPLEMENTED_AND_TESTED | Authenticated repo and verified pushes, agreed shared schema/module, Python 3.12 lock, scoped hosted compile/test |
| ML1 loader | IMPLEMENTED_AND_TESTED (fixture) | Strict V4 export, safe paths, masks, timestamps, sensor units, digest; real export pending |
| ML2 quality, tracking, light, geometry, motion, anchor | IMPLEMENTED_AND_TESTED (math/fixture) | Python and Kotlin code, actual desktop OpenCV primitive adapter and shared synthetic session parity |
| ML3 feasibility | BLOCKED | No Devraj phone exports (user confirmed); G0/G0b/G1 actual measurements needed |
| ML4 policy/recovery | IMPLEMENTED_AND_TESTED (fixture) | Always INCONCLUSIVE for development/replay, one retry, explicit missing reasons; actual calibrated presentation policy deferred pending evidence |
| ML5 pretrained segmentation and package | IMPLEMENTED_AND_TESTED (asset CPU remote/JVM fixtures) | MagicTouch .task exact bytes SHA verified, MediaPipe 1.4.0 synthetic inference success, Android asset load pending |
| ML6 independent verifier | IMPLEMENTED_AND_TESTED (synthetic ZIP) | Exact manifest signature/payload/binding validation, tamper tests; actual app ZIP pending |
| ML7 calibration/heldout/parity tooling | IMPLEMENTED_AND_TESTED (tool fixtures); actual data BLOCKED | Group-disjoint manifest, threshold exploration, reviewed freeze, heldout evaluation and parity CLI; no real data/results |
| ML8 release and integration handoff | READY_FOR_INTEGRATION (fixture) | Devraj guide, source checksum release, test evidence and capture protocol |
| Android device builds, live parity, offline/stability | NOT_RUN | Devraj actual app, recorder, signer and phone validation |
| Training, passive detector, LLM, ARCore, SDK and other optional V4 modules | NOT_STARTED | Round 2 optional/deferred, no custom training |

## Actual evidence index

- Local Python 3.12, `pip check` passed, 38 pytest tests passed; hosted final CI 38 Python tests + Kotlin Gradle BUILD SUCCESSFUL, actual native JVM OpenCV adapter and shared synthetic parity.
- Synthetic fixture generated and probe/replay ran: 13 frames, three regions, light delta 24 Y code values, correlation ~1, relative change .2926829268292683, anchor retention 1, geometry/motion unknown, INCONCLUSIVE. `fixtures/synthetic-light-expected.json`.
- Kaggle private free CPU version 1 verified 30,525,312 bytes exact asset hash, version 2 runtime API error documented, corrected version 3 MediaPipe 1.4.0 synthetic mask inference and repeated output passed. Reports preserve actual failure/success; no model weights on Mac/Git. This is remote CPU proof, not mobile performance.
- Independent P-256 signature/ZIP tests use ephemeral synthetic evidence and detect modified and invalid cases; no actual app package, attestation or freshness proof.
- `reports/AI_ENGINE_RELEASE.json` and 84 file checksums; `reports/ML_EXECUTION_REPORT.md`, `reports/PHYSICAL_QA_PROTOCOL.md`, `reports/DEMO_EVIDENCE.md`; exact source and CI links in `context/handoffs/DEVRAJ-INTEGRATION.md`.
- 0 real recorder exports, 0 G0–G3 actual sessions, 0 app-signed packages, 0 actual Android builds/device tests, 0 training jobs. Actual phone metrics and physical accuracy NOT_MEASURED.

## Remaining blockers / next actions

| Owner | Gate |
|---|---|
| Devraj | Integrate approved source/composite and actual OpenCV/MediaPipe Android runtimes, bind frozen frame/sensor source and camera/export, verify model and no INTERNET permission; actual app build and offline device QA. Confirm collaborator access. |
| Devraj + Ankit | G0/G0b/G1 actual captures, private consented export and original linkage; five preliminary / >=10 final native parity; app-signed package for independent verifier. |
| Ankit | Review real exports; diagnose owned engine issues; G2/G3 disjoint groups and frozen config review; evaluate actual results with denominators and limitations. Only enable physical/presentation outcomes after separately validated evidence. |
| Ankit + Devraj | Review integration PR, actual device stability, signed release and submission artifacts. Devraj merges actual app integration. |

## Iteration history

All development checkpoints are in `iterations/0000`–`0024`; authorization in `decisions/0003-implementation-authorization.md`; review and final integration handoff in `handoffs/`. Final source commit is pushed and CI verified; this handoff documentation is the final local deliverable before the current integration wait. Resume from actual device data when Devraj's app is ready.

## Pre-handoff review

Reviewed source `f900786aa1844f3bb96b8a7cf0314e24f449499b` pushed and verified remotely. Regression local suite 38 passed; GitHub run 50345658444 SUCCESS (38 hosted Python tests, Kotlin/OpenCV build and parity). Review fixes tracked in 0020–0023, including prompted motion/torch bounds, original JPEG link, typed validation, fingerprint/receipt helpers, frozen config and evidence parity. Physical and device blockers remain the same.

## Public diagnostic validation extension

User approved research/remote diagnostics to minimize manual capture. Private CPU Kaggle v1 verified actual MagicTouch inference on 13 individually selected CC-BY COCO images, controlled quality/light/warp diagnostics and 5 real Middlebury illumination pairs. v2 corrected flow download and verified 8 scenes (2,983/3,053 eligible tracks retained, 2,804/2,983 within 2px). v3 expanded exact-version sample COMPLETE: 31 images, exact reference NumPy/OpenCV, 31/31 quality/known light/warp homography tests, 31 MagicTouch masks (mean IoU .7459, 24/31 ≥.5), 8 public GT flow pairs reproduced. No physical acceptance evidence or threshold changes. `reports/PUBLIC_DATA_VALIDATION.md` and `reports/MINIMUM_PHONE_CAPTURE_GUIDE.md` document sources, actual results and exact minimum operator plan.

## No-recording phase and full-session replay extension

Ankit confirmed event recording is presently prohibited. Additional documented public datasets: ADVIO, Scoop, MVTec 3D-AD and MSDD; no complete V4-compatible physical session identified. Existing Kaggle results remain actual public-image evidence; do not splice real unrelated sensors onto photos. Implemented two explicitly synthetic V4 replay generators using known 24/24 and 24/18 px reference/claim displacement, controlled light, simulated zero rotation, absent accelerometer. Actual local Python known-residual tests passed (0.0034 and 5.9988 px delta); full Python suite 40 passed in 1.02s. Added hosted Kotlin independent residual checks on same generated files; CI pending. No physical policy threshold change, no real capture, no Android proof. See the no-recording extension in `reports/PUBLIC_DATA_VALIDATION.md`. Ankit's recording task deferred until permitted; Devraj integrates and tests live path when allowed.

## Real stereo diagnostic and reference stability

Private Kaggle v4 HTTP 403 aggregate archive; v5/v6 actual per-scene files evaluated. Eight scenes, six comparable reference/claim pairs chosen by a ground-truth oracle. Sequential track retention 549/563 and 528/549 within 2 px; mean local residual-delta error 3.79 px, highlighting reference projection uncertainty. Added geometry-comparison-v2 numerical stability gate in Python and Kotlin, with explicit inconclusive reason on unstable projections and method version bump. Actual local 43 tests pass, including wrong direction, missing gyro and noisy reference regression. Hosted baseline replay CI 50352236388 SUCCESS; updated engine CI and repeat real stereo diagnostic pending. See reports/PUBLIC_DATA_VALIDATION.md, iteration 0028. No physical calibration or device claims.

Final guarded revision `6c7b06a075165a26200ba3eb728540614107fe98`, hosted run 50353265064 SUCCESS (43 Python, actual desktop OpenCV Kotlin regression tests). Kaggle v7 largest-disparity pairs: 6 unstable, 2 no comparable reference. V8 nearby pair diagnostic: 4/8 measured, absolute residual-delta errors 0.069/0.191/0.172/0.615 px versus published disparity; two unstable and two no comparable pairs. No physical classification or target-phone accuracy claim. Updated release hashes and exact source handoff; see report/runner. No Ankit recordings now.

## Local affine recovery extension

User requested improving remaining unavailable public cases and complete agent continuation handoff. Added geometry-comparison-v3 bounded local affine reference fallback after unstable homography; independent validation, minimum inliers, locality and stability gates preserved. Explicit projection model metric. Local 44 tests passed; hosted and public repeat pending; source and final handoff will be updated after actual results. See iteration 0029.

## Final geometry recovery checkpoint

V3 verified source 58de5cce56ce6928e4896cdc86ddc017c110a9fc (CI 50355194569 SUCCESS), v9 public coverage 5/8. V4 verified source 920035cd9afcb61e75dd396ca61677277286d589 (CI 50356145453 SUCCESS, 49 Python tests and actual desktop OpenCV Kotlin). V10/v11 at same source: six of eight scenes measurable with fixed claim including alternate reference retry, errors .069/.191/.172/.615/1.250/.069 px, mean .394; previous four unchanged, two additional reliable numerical measurements. Two scenes remain explicitly unavailable due insufficient/unstable correspondence despite bounded research alternatives. No physical accuracy or threshold changes. Minimum 20-point split now supports 12 fit/eight heldout; typed projection model and bounded recovery guidance are supplied to Android. Canonical updated source hashes and Devraj handoff, plus comprehensive [agent continuation](../ml-handoff/ASLISHOT_AI_ENGINE_CONTINUATION.md), ready. Actual permitted device capture/signer/QA and calibrated physical outcome remain open.

## Future device-evidence handoff

The continuation guide section 9 now gives Devraj's exact private session/build/sensor/native-result/signature/QA export checklist, storage paths and a ready-to-paste agent prompt for end-to-end diagnosis, fixes, parity, calibration and release. No new physical evidence or source change in this documentation iteration.

## V5 R0 preflight

Fetched and audited the three remote refs. The Android ref still contains the older match-only review and positive physical headline. Ankit moved review of the three-field Android implementation to final integration. Independent portable work can proceed. Candidate review still requires Devraj’s pushed SHA and an agreed integration base. This independent increment permits the pretrained offline vision LLM, adds an offline identity verifier for pinned Gemma and imdet files, and supplies the V5 acceptance handoff. Local Python suite passed 51 tests with synthetic artifact checks. [Hosted CI](https://github.com/ankit-choubey/AsliShot/actions/runs/50617784206) passed Kotlin/OpenCV, Python and native fixture parity for implementation commit `e29c7bf`. See [V5 integration](handoffs/DEVRAJ-INTEGRATION-V5.md) and [audit record](iterations/0031-v5-r0-preflight.md).

V5 independent receipt regression adds six synthetic cases covering advisory payload compatibility, tampering and exact config binding. Local suite passed 57 tests. The V5 handoff includes baseline and candidate verification steps. Device results remain pending final integration.

V5 independent parity check now verifies the bound native and replay engine outcomes across capture source modes. Local suite passed 58 tests. The V5 handoff includes per-APK export parity commands. Actual Android results await final integration.

## V5 independent execution

Isolated proposed V5 additions on feature/ai-engine: Kotlin/Python semantic targets and recovery, draft scoped vision provider and validation, mock-tested explicit HTTPS exchange, digest-bound catalog reference comparison, known-pose sparse reconstruction and measured spatial map prototypes, and frozen-threshold anomaly descriptor evaluator. Added a mock-tested WSGI inspection route with caller-supplied tenant authorization. Local Python 134 tests passed with RuntimeWarning as error. See V5 handoff and iterations 0034–0040 for integration gates. Current release wiring and actual phone/Reskill tests are Devraj tasks. Real anomaly/model benchmarks, robust pose estimation, C2PA, SDK and production backend are pending.

V5 cumulative implementation commit `ebbd4df` passed [hosted Kotlin/OpenCV and Python fixture CI](https://github.com/ankit-choubey/AsliShot/actions/runs/50620391513). Final handoff includes a copyable candidate verification task for Devraj. Synthetic/mock checks remain distinct from the actual APK, vision model, dataset and device acceptance gates.

V5 public benchmarks and Android comparison tooling are tracked in [V5 benchmark report](../reports/V5_PUBLIC_BENCHMARK.md). Actual ONNX and pretrained anomaly runs produced mixed results. The V5 handoff specifies the exact private artifacts Devraj supplies and the analysis Ankit-side automation performs. Public diagnostics do not change device acceptance status.

V5 Kaggle v15 completed all 96 held-out image cases. Ensemble macro AUROC .7487 versus handcrafted global .6510, with mixed category results and weak localization. Regional imdet improved the controlled insert AUROC .425 to .629, with poor whole-image false-positive behavior at the diagnostic .5 threshold. No device promotion from these scores. Latest Devraj source 7482ae7 was reviewed read-only; headline, claim scoping and device acceptance gaps are documented in the V5 handoff.

Further V5 independent work adds tenant-scoped request retry and quotas, an optional upstream C2PA verifier, merchant request binding with atomic challenge consumption, and a portable raw-depth reference. Synthetic, mock and hosted provenance results are documented in iterations 0042–0045. The V5 handoff now lists exact physical planes, tenant/provider configuration, signed package, candidate APK and held-out data required for launch qualification.

Cumulative V5 code at `713fbc6` passed [hosted CI](https://github.com/ankit-choubey/AsliShot/actions/runs/50629926050), including Kotlin and Python raw-depth vectors and the upstream C2PA signed-fixture check. The remaining qualification table in the V5 handoff distinguishes real device evidence, merchant/operator configuration and new labeled data.
