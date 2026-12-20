# 09 — Two-person ownership, complete AI engine and execution
**AsliShot V4 Round 2 execution addendum · 18 December 2026 (IST) · revised two-person plan**

## 1. Audit, scope and conflict resolutions
The 13 supplied attachments contain 12 unique documents (duplicate START-HERE). Keep the original V4 blueprint, public-data feasibility audit and team docs 01–08 unchanged as specification/evidence. This addendum plus 10 supersede inconsistent staffing, resource/workflow and acceptance shorthand. No code, actual app, dataset, model download, Kaggle job or Git project was verified during planning.

| Finding | Resolution |
|---|---|
| Original A/B/C roles and previous three-person addendum | A/Android = Devraj; all ML, evaluation design, data, product, documentation, submission and other non-app work = Ankit. No third teammate. |
| Devraj cannot be expected to translate all scientific work himself | Ankit delivers verified Python reference **and executable app-independent Kotlin/JVM/native-ready engine** code, typed interfaces, model artifact and tests. Devraj owns device/runtime adapters and integration, Android project infrastructure and APK. Jointly freeze boundary at ML0; do not presume arbitrary Python code converts directly to Kotlin. |
| 03/05 preliminary 5+ sessions vs V4 §7.7 final parity | 5+ preliminary; 10+ independent real exported sessions final. Python/CI tests do not establish phone parity. |
| 03 abbreviated POSSIBLE_RECAPTURE condition | Use stricter V4 §9.1: frozen valid calibration, claim-local evidence, separately validated corroboration, signal opportunity/material context, no conflicting valid context; manual review only. No positive physical decisions from dev-only thresholds. |
| Retry counts | Round 2 one retry; full V4 two later. |
| Pretrained detector audit | No custom training, large public dataset, LLM or passive classifier on Round 2 path; Detectra's 2/10 flagged AI examples was exploratory, not device/population accuracy. |
| G0/G0b/G1 vs calibration/evaluation | G0/G0b and G1 (15) feasibility; G2/G3 target 80 EACH (minimum target 40 EACH) actual object-group separate sessions; if insufficient, measurements and unvalidated status only. |
| Library versions/device uncertainty | Test resolved compatible runtime and pinned dependencies; don't assume exact candidate versions or device features. |
| Schedule elapsed and source filenames | Rebaseline I0–I7 based on actual code/devices and confirmed deadlines. Keep one START-HERE in team-docs, master canonical filename without (1). |

## 2. Exact responsibility: two people
| Workstream | Ankit (all non-app) | Devraj (Android owner) |
|---|---|---|
| Product/hackathon scope, requirements, timeline, presentation, mentor/organizer, submission coordination | **Owns** | Supplies Android evidence/APK |
| Data contracts, numeric semantics, missing data, config | Writes schemas/spec/fixtures and proposes stable port interface; approves | Reviews; implements camera/export and app adapter to contract |
| Python reference package, CLI, CV/torch/geometry/IMU/policy, validation, independent verifier | **Owns** | Consumes exact outputs; reviews app compatibility |
| Engine Kotlin numerical code, port tests and build-ready deliverable | **Owns** isolated engine source/package and cross-language test vectors; no app lifecycle | Owns platform/runtime binding (e.g., OpenCV Java/JNI/MediaPipe), Android build/packaging/integration and device proof |
| Pretrained model procurement, license, manifest, preprocessing, expected outputs, checksums, versioned provisioning | **Owns** | Registers/loads exact asset, device runtime, offline test and manual fallback |
| Data design, physical objects/presentations, labels, split, QA matrix, calibration/holdout, benchmark evidence | **Owns**; captures on available phone with working recorder, analyzes exports | Delivers recorder, operates app/phone when needed, sends raw exports and QA/device logs |
| Android UI, CameraX actual frames, torch events, IMU, lifecycle, signing/Keystore, Gradle/manifest, APK | Does NOT edit | **Owns** |
| CI | Owns Python, portable engine/JVM tests + release consistency checks | Owns Android native build/instrumentation and release checks |
| Git/merge | Owns feature/ai-engine commits/pushes, PR, release handoff; reviews integration | Owns feature/android-app or actual branch, reviews AI PR, merges after agreed gates, app release |
| QA and acceptance | Owns reproducibility, test design and result review, calibration/holdout separation, independent Python verification | Owns actual-phone verification, integration, regression/hardware tests; supplies results |
| Evidence/presentation | **Owns** charts, report, demo script, proof matrix, risks/limitations; no manufactured claims | Provides screenshots, phone recordings, diagnostics, release artifact |

No independent third-party QA personnel. Two-person cross-check with blinded/separate object groups and immutable holdout is the agreed substitute; neither claims outsider validation.

### 2.1 What "complete in itself" means
Ankit's deliverable is NOT a notebook, pseudocode, a model URL, or just algorithm equations. It is a versioned, usable engine with module boundaries agreed in ML0:
- Off-device reference lab: schemas, CLI, numeric implementation, pytest, tiny reproducible fixtures, replay/calibration/eval/parity and independent verify.
- Native-ready engine: isolated portable Kotlin/JVM source or agreed Android-compatible engine module (proposed engine-core/, actual path selected after repo inspection), typed data classes/interfaces, deterministic policy, quality/light/geometry/motion/anchor logic, numeric tests, packaging/build instructions. Include runnable numerical tests and implementation of algorithms; avoid Android app files. For CV/segmentation operations requiring native libraries, define exact injectable platform interface, implement pure logic invoking it and deliver tested reference/native-compatible components where possible; Devraj implements only actual Android binding/runtime adapter and validates on device. Do not disguise unimplemented numerical paths as complete. Agree Kotlin/OpenCV version/API, manifest and module build ownership before coding.
- Assets: only required pretrained MediaPipe interactive segmenter, with pinned exact revision/source, digest/size/license/task interface. Include verified offline provisioning workflow and golden test. Optional passive research is isolated and disabled by default.
- App-specific boundary: CaptureSession records from Devraj → engine analyze() computes Observation/Outcome; signer uses exact evidence bytes; none of the UI decides physics. No network capture or external Python service.
- Verification: Python and compatible engine parity on fixtures via CI; real-phone parity after Devraj's recorder. Aim READY_FOR_INTEGRATION before real-device validation; do not claim device validation prematurely. If phone data is unavailable, release an explicitly experimental measurement engine with safe INCONCLUSIVE fallback and an actionable blocker, not false completed validation.
- Handoff: precise files, config/model hashes, compatibility, commands, all error/fallback modes and real result evidence, plus integration guide tailored for Devraj's coding agent. Ankit fills every item using actual evidence; Devraj does not need ML expertise or repeat research.

## 3. Compute, toolchain and acquisition
| Task | Place |
|---|---|
| Source edit/docs, tiny synthetic/schema tests, light smoke | Local Ankit CPU; Python 3.12 isolated venv, minimal NumPy, one compatible OpenCV wheel, Pillow, jsonschema, pytest, cryptography; exact lock, no big optional installs |
| Kotlin/JVM engine compile/testing and larger CI | Hosted GitHub Actions or approved CI; Devraj reviews toolchain agreement; avoid Gradle/Android build on Ankit's laptop |
| Larger public-data/model acquisition, replay, calibration, evaluation, plots, optional research/export | Private authorized Kaggle CPU; GPU only if useful/available; no huge downloads on laptop |
| Any future optional neural training | Explicit separate approval, authorized Kaggle GPU with pinned data/budget/seed/checkpoints; NOT Round 2 required |
| Live capture, device model loading, CPU/GPU latency, RAM/thermal/fps, permission/torch lifecycle/signing and stability | Actual Android app/device only; Devraj operates, Ankit reviews raw evidence |
| Offline deployed inference and active analyses | Kotlin/OpenCV/MediaPipe approved runtime on actual phone only; no cloud fallback |
| Asset provisioning | Ankit prepares download/verification script and permitted private release/cache; Devraj fetches before app build, packages and validates actual bytes in assets |
| Dataset/model bytes | Rights-cleared approved store/private Kaggle or team-accessible release artifact; Git manifests, small allowed fixtures, sanitized reports only |

See 10-CODEX-SETUP-AND-RELEASE.md for account setup, secure acquisition, remote workflow, Git/CI and release checklist. Use local tiny tests only, no installation/download/remote jobs without approved scope. OpenCV numerical work mainly CPU.

## 4. Ankit milestones (ML0–ML9)
Each milestone has a meaningful testable increment; not a push quota. Inspect real repo and use canonical existing V4 paths instead of duplicating code.

| Gate | Dependency | Ankit deliverable | Done when / Devraj dependency |
|---|---|---|---|
| ML0 repo + contracts (I0) | actual Git repo, accounts + consent | Pin branches/CI; review contracts/session.schema.json, observation.schema.json, receipt.schema.json, thresholds.schema.json; agree engine-core module/API/config/model and adapter boundary; lab/pyproject.toml, requirements.in+lock, tiny fixtures; test plan, .gitignore/guard | Both review contract; Python scaffold + fixture schema green; native module build approach proven or blocked; no claim existing app works |
| ML1 ingestion/export (I1) | frozen schema | schema.py/io.py/cli.py validate identifiers, safe paths, shape/masks, orientation, clocks, metadata, sensor units, source; reasoned rejection; fixture exporter/parser, sample payload + docs | malformed/missing tests, real export load when Devraj recorder exists; run.json args/hashes/status |
| ML2 numerical core (I1–I2) | ML1 | quality.py, tracking.py, light.py stable actual ON/OFF aligned+OFF-OFF noise and per-ROI; geometry.py ref fit/heldout residual + object-wide; motion.py timebase/rotation and direction; damage anchor, robust missing data. Implement Python & Kotlin-compatible engine twins behind typed interface; tests/golden outputs | known-math and degeneracy tests, real probe needed for physical feasibility; runnable engine tests CI evidence |
| ML3 physical feasibility (I2) | recorder actual G0/G0b/G1 | Design session plan, collect/label actual captures with Devraj device assistance, replay per-region signals/plots, analyze exposure/registration/weak signals | real 15 sessions incl failures; feasibility only; no fake physical session data |
| ML4 evidence policy (I3–I4) | validated observation contract | Python & engine policy, dev config, one retry, dependency/reason propagation, no unvalidated positive conclusions. Tests bad anchor/quality, missing torch/ref, background response, flat real object, timebase conflict/replay | truth-table agreement; golden typed output and JSON examples; freeze dev-only safety |
| ML5 pretrained segmentation + engine package (I4) | ML1–4 runtime interface | Official MagicTouch asset review/hash/license, exact preprocessing/transform and mask semantics; working verification/provision script, native-ready engine source/package/CI, golden parity CLI, typed runtime adapter contract | asset/fixture smoke, native-compatible CI + fallback; Devraj device-loads asset; actual 5+ preliminary, 10+ final parity |
| ML6 independent verifier (I5, parallel after contract) | exact package/signature schema | verify.py; safe archives, exact manifest/file hashes/signature trusted public key, integrity/trust/freshness separate; manipulate test zip; CI | valid/mutated/missing/extra/unsafe/unsupported key tests; actual app-produced zip checked after Devraj signer |
| ML7 calibration/evaluation (I6) | valid G1 + recorded actual sessions | calibration.py, metrics.py, CLI calibrate/eval; immutable grouped split, frozen G2 config/hash/run, evaluate distinct G3 once in QA mode; Kaggle at scale; results + limitations, device parity review | target 80 each/min target 40 each; explicit actual counts; exact labels, false flags, pass/abstain, stratum metrics; if insufficient stay dev-only INCONCLUSIVE |
| ML8 release & presentation (I7) | all unblocked evidence gates | clean checkout CI, pinned exact engine/config/asset versions, verified provision script, manifests/hash, integration guide, execution report, actual result charts/tables/screens/demo, final PR to Devraj, known blockers | Devraj can reproduce from branch with no research guesses; Android proof comes from integration and offline tests; no claim of final validation until then |
| ML9 future optional | core stable, permission/time | separately timeboxed pretrained classifier comparison or training only if warranted; licensed data, frozen hold-out, budgeted Kaggle, export/runtime tests | independent experiment, never automatically changes policy; NOT Round 2 critical path |

### 4.1 Data and benchmarks
- G0: actual device probe, 10 torch transitions x 2 lights, verify state/exposure/fps/clock. G0b: 3D textured item, flat real package, glossy display, cancel, poor light; actual smoke only.
- G1: 5 objects x real/glossy screen/print = 15 sessions. All attempts retained; not accuracy benchmark.
- G2/G3: each target 10 different objects x 4 presentations x 2 lights = 80 sessions per group (min target 40 each). Separate by object, not frame/presentation; preserve failures/retries and metadata; freeze G2 config before blinded/disjoint G3. New untouched holdout if thresholds change.
- Public imagery/datasets are optional diagnostic/math benchmarking, not a surrogate for camera torch/IMU evidence. No public data can label claim causation. Synthetic fixtures generated deterministically only verify math.
- Report actual exact numerator/denominator, real incorrectly flagged, screen flagged, real pass, print not passed, per-stratum INCONCLUSIVE, meaningful precision/recall only with appropriate labels; abstentions distinct. Zero observed errors ≠ guarantee. No supported statistic if sample absent.
- Final parity: exact state/reason, same config, correlation ±0.01, residual ±0.2 px, relative change ±0.01; extra tolerances predeclared. >=10 actual independent exported sessions, 5+ preliminary.
- Actual device tests: clean airplane-mode install, torch off on cancel/background, metadata/error cases, native load/asset hash, tamper/signature, latency/RAM/fps/thermal, 30-run stability. Devraj owns execution; Ankit checks raw logs and reports results. Never call Kaggle timings mobile timings.

### 4.2 Machine-readable output specification
- CaptureSession: ANALYSIS_UPRIGHT masks and coordinates, sensor/timebase units, observed torch and exposure metadata, explicit null/missing reasons, source LIVE_CAMERA vs SOURCE_REPLAY_LAB. Preserve contract version and trace actual measurements to frame IDs.
- Observation: id, proposition, kind, state, scope_region_id, source_session_id, capture refs, measurements+units, reason codes/dependencies, config/method/model versions, limitations. No NaN/Infinity, no composite authenticity score. Deterministic Outcome/recovery.
- Numeric spec: Y 8-bit code units, RGB only required model input, slot weighting/registration and valid pixel, masks/interpolation, residual px and normalized residual, gyro rad/s, accel m/s², clock alignment; document thresholds/eps, rounding, precision and fallback.
- Model manifest: source, revision, exact filename, SHA-256, byte count, license/attribution and shipping rights, runtime/task version/ops, verified I/O layout/dtype/names/shape/API, pre/postprocess, transforms, mapping, CPU fallback/missing assets. Prefer official task API not guessed tensors. No raw training checkpoints or runtime URL.
- Release manifest: source commit, interface schema/config/model hashes, script lock/versions, fixture version, CI link and actual command results, artifact location & digest, support/fallback, known open issues. Stable compatibility contract across branches.

## 5. Integration and presentation protocol
1. Both approve contract and module boundary before implementing shared files. Devraj starts app/recorder in parallel, initially returning explicit INCONCLUSIVE/NOT_IMPLEMENTED, not fake scores.
2. Ankit produces executable reference and isolated native-ready numerical engine, golden fixture outputs, versioned assets/config and integration instructions. Run local tiny tests/remote CI. Ankit fixes any research/core bugs, not Devraj.
3. Ankit pushes meaningful verified changes to feature/ai-engine and opens reviewed integration PR when READY_FOR_INTEGRATION. Devraj reviews exact revision, consumes module, config/asset checksums, binds hardware/runtime, builds app; avoid leaving translation/research tasks to him.
4. Devraj sends device exports, app build commit, native outputs and Android logs. Ankit independently compares against Python reference and reports parity. Both fix owned root causes; if fixture ambiguity ask schema review. Never tune threshold solely to make parity pass.
5. Ankit freezes config and holds separate G3 test; Devraj runs device tests and captures per agreed labels, Ankit checks discrepancies and signs research/evaluation; Devraj signs device/app release. If blocked, expose experimental fallback, state exact missing gate.
6. Ankit creates reports/ML_EXECUTION_REPORT.md + reports/DEMO_EVIDENCE.md, actual plots/metrics/run IDs, model/license/size, stage estimates vs measured, actual screenshots/video references, feature/gate status, limitations/failures, commit/CI links and presentation/demo narrative. Distinguish algorithm vs neural model; no fake claims. Devraj provides phone recording and APK proof. Ankit coordinates final presentation and submission.
7. Fill context/handoffs/DEVRAJ-INTEGRATION.md with exact branch/commit/module files, dependency pins, assets/provision steps, typed API/adapter wire-up, tests/golden output, achieved results/limitations, exact Android device tests and rollback; Devraj's LLM can follow without ML research. Do not call final work complete if mandatory gate blocked. Two-stage handoff: integration-ready release then device-validated revision after real evidence.

## 6. Parallel workflow
After ML0, Ankit can concurrently prepare independent loader fixtures, math/test vectors, policy, verifier, public model manifest, CI, reports (only if inputs stable and no conflicting edits). Devraj starts app/recorder/adapter. CI/push waits or Kaggle jobs cannot block independent work; no overlapping pushes, shared-file races, multiple expensive local processes or parallel tuning. Block only affected gate on missing cloud rights, actual data/device, schema, numerical agreement, license or dependency. Record failure and next owner in context.

Use 10 for explicit setup and Git/release policy; use context/STATUS and iteration/decision/handoff files. Never mark a feature tested without exact proof.
