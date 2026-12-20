# AsliShot V4 — AI engine continuation and engineering handoff

This is the entry point for Ankit, Devraj, or a replacement coding agent who needs to understand, maintain, debug or extend the Round 2 AI engine. The canonical files are in the repository root. The older copied material elsewhere in this local `ml-handoff/` directory is historical. Always resolve current status from the root files and the release manifest.

## 1. Project idea and intended product

AsliShot V4 (Physical Witness) is an offline Android evidence-capture system for disputed product condition. The user captures the original item, confirms the object and disputed region, and performs a guided illumination and sideways movement challenge. The phone measures observable properties of those regions and exports a signed evidence package. A separate verifier checks the package under a trusted public key.

The central engineering concept is to combine several measurements with explicit prerequisites: tracked region continuity, registered torch-on/off brightness change, sensor and image motion agreement, object-wide plane compatibility and local residual relative to a comparable reference surface. These observations may support a specific measurement proposition. Definitive authenticity, damage cause and fraud conclusions require physical validation and separately validated corroboration. The development policy (policy-v1) returns INCONCLUSIVE for the overall outcome while still returning useful per-observation measurements.

The application is entirely offline at runtime. There is no Python server, cloud inference, runtime model download or current custom neural-network training. MagicTouch is a pretrained tap-guided object segmenter with an explicit manual selection fallback. Its mask requires user confirmation, and the disputed claim/reference regions are user-selected. The system provides scoped physical evidence and descriptive measurements.

## 2. Team, repository and operating rules

| Item | Current arrangement |
|---|---|
| Canonical local root | `/Users/theankit/Documents/AK/Projects/AsliShot` |
| Git repository | [ankit-choubey/AsliShot](https://github.com/ankit-choubey/AsliShot.git) |
| AI branch | [feature/ai-engine](https://github.com/ankit-choubey/AsliShot/tree/feature/ai-engine) |
| Base | `main` at 86e31d1c043447dd43276642f758354f32082b08 when AI work began |
| Ankit | Owns complete non-Android algorithms, portable Kotlin, Python reference, numerical methods, model acquisition, calibration/evaluation, test tools, evidence verification, QA analysis and handoff |
| Devraj | Owns Android application, hardware capture and sensor/torch binding, runtime and assets packaging, Android signing, device builds/QA and integration |
| Contract agreement | Devraj agreed to the standalone Kotlin module and V4 capture/export schema; no recorder or signer export yet |
| Workflow | Ankit authorized verified commits and pushes on feature/ai-engine. Main protection deferred; never write directly to main or Devraj's branch. |
| Compute | Lightweight local tests on Mac; larger builds on focused GitHub Actions; approved private free Kaggle CPU for data/model diagnostic work. No paid compute, public publication of private material or custom training without separate approval. |
| Recording | Ankit confirmed current event rules prevent recordings. No recording from Ankit required now. Defer physical capture until allowed. |

Before editing, run `git status --short --branch`, inspect `git log -5 --oneline`, and read root [AGENTS.md](../AGENTS.md), [STATUS.md](../context/STATUS.md) and decisions [0001](../context/decisions/0001-two-person-delivery.md), [0002](../context/decisions/0002-ml0-boundary-and-toolchain.md), [0003](../context/decisions/0003-implementation-authorization.md). The latest two-person ownership decision supersedes older team assignments. Do not run heavy computation on the Mac, disclose credentials, commit raw user captures, model binaries or logs containing secrets. The public repository uses a single focused hosted workflow.

## 3. Architecture and module map

```text
Android (Devraj)
  CameraX/Camera2, torch, sensor sampling, user-confirmed masks
       -> V4 typed CaptureSession + frozen FrameSource + actual sensor samples
       -> Engine(OpenCvBackend).analyze(session, source, thresholds)
       -> observations + reason codes + descriptive metrics + overall outcome
       -> ReceiptBuilder / manifest digests -> Android Keystore P-256 signature
       -> evidence ZIP
Python reference lab (Ankit)
  strict offline export loader -> equivalent numerical analysis
       -> compare native result with Python result -> calibration / evaluation
  independent evidence ZIP verifier -> integrity and supplied-key result
```

| Location | Purpose |
|---|---|
| [Master specification](../AsliShot_V4_Master_Implementation_Blueprint.md) | Complete scientific/product design; intended feature scope |
| [Public Data Audit](../AsliShot_V4_Public_Data_Feasibility_Audit.md) | Initial data feasibility and limitations |
| [Team docs](../team-docs/START-HERE.md) | 01–10 architecture, UX, data, integration, ownership and release workflow |
| [contracts/](../contracts/README.md) | V4 JSON schemas for capture sessions, observations, receipt, evidence manifest, config, model manifest |
| [config/thresholds.v4.dev.json](../config/thresholds.v4.dev.json) | Versioned descriptive development config; no calibrated physical outcome |
| [engine-core/](../engine-core/README.md) | Full portable Kotlin/JVM numerical implementation, wire validation and policy |
| engine-core/opencv-adapter/ | Reusable OpenCV native adapter; actual desktop OpenCV tests, Android runtime provided by Devraj |
| [lab/](../lab/README.md) | Python 3.12 reference, CLI, strict loading, verification, calibration and parity tools |
| [models/](../models/README.md) | Exact pretrained MagicTouch asset manifest, licensing and offline provisioning |
| [fixtures/](../fixtures/README.md) | Tiny V4 schemas, synthetic examples, golden outputs, manifest template |
| datasets/physical/ | Local ignored capture slots and manifest for future allowed real exports |
| runs/ | Local ignored generated replay, Kaggle job input/output, sanitized results; no public raw images |
| [reports/](../reports/PUBLIC_DATA_VALIDATION.md) | Release hashes, measured results, failure and limitations, physical QA and demo guidance |
| [context/](../context/STATUS.md) | Persistent project memory, chronological decisions/iterations and handoffs |
| [.github/workflows/ai-engine.yml](../.github/workflows/ai-engine.yml) | Focused hosted tests for Python and Kotlin/OpenCV |

### Implementation map

Python files are in `lab/aslishot_lab/`. Kotlin source files are in `engine-core/src/main/kotlin/com/aslishot/engine/`.

| Feature | Python | Kotlin |
|---|---|---|
| Typed data, schema, safe path/hash loading | schema.py, io.py | Contracts.kt, EvidenceDigests.kt |
| Session orchestration and observations | analysis.py | Engine.kt |
| Blur, dark/glare fraction, valid coverage | quality.py | Quality.kt |
| Corners, brightness-normalized LK tracking, FB rejection, sequence retention and RANSAC | tracking.py | Geometry.kt Tracking and OpenCvBackend |
| Controlled light registration, slot medians, response and local comparison | light.py | Light.kt |
| Pose/motion and gyro integration, acceleration timing | motion.py | Motion.kt |
| Original exposure / claim continuity | anchor.py | OriginalLink.kt and Engine.kt |
| Object plane and local reference residual | geometry.py | Geometry.kt |
| Tap/confirmed ROI and manual selection | model_assets.py provisioning/runtime diagnostic | Segmentation.kt |
| Conservative outcome and recovery | policy.py | Policy.kt |
| Independent package signature/hash verifier | verify.py | EvidenceDigests.kt and ReceiptBuilder/Contracts.kt for production |
| Calibration, heldout evaluation and native parity | calibration.py, parity.py, cli.py | Typed analysis result and digest fields |

Devraj does not need to reimplement numerical algorithms. The module takes typed frozen inputs; device capture, binding and packaging are Android tasks.

## 4. Milestone status and scope

| Milestone | Status and evidence |
|---|---|
| ML0 | Repository, approved workflow, shared interfaces and tooling implemented and verified |
| ML1 | Strict capture/contract loader, safe file resolution, timestamps, masks and session hashes tested |
| ML2 | Python and Kotlin quality, tracking, light, motion, geometry, original continuity and recovery tested using math and full synthetic sessions; public-image diagnostics |
| ML3 | Physical feasibility tools ready; actual recording and phone-specific commissioning blocked |
| ML4 | Typed policy, descriptive response/plane/timing bands and bounded recovery implemented; physical outcome intentionally disabled pending validation |
| ML5 | Exact MagicTouch asset SHA and CPU runtime verified; segmentation and manual ROI contract implemented; Android runtime loading pending |
| ML6 | P-256 signature/manifest/payload verifier tested with signed and tampered fixtures; real Keystore package pending |
| ML7 | Disjoint calibration/evaluation, freeze and parity tools implemented and tested; actual calibration/heldout blocked by missing permitted device data |
| ML8 | Integration-ready portable source and documentation, release manifest and checksums, evidence and Devraj guide delivered |

Optional passive AI/image-edit classification, passive recapture, duplicate retrieval, OCR/barcode, history, ARCore, local LLM and retailer SDK remain deferred from Round 2. No training or extra detector was authorized.

## 5. Current algorithm evolution and measured scores

The full technical evidence and exact JSON outputs are in [PUBLIC_DATA_VALIDATION.md](../reports/PUBLIC_DATA_VALIDATION.md), [ML_EXECUTION_REPORT.md](../reports/ML_EXECUTION_REPORT.md) and [DEMO_EVIDENCE.md](../reports/DEMO_EVIDENCE.md). Public-data and synthetic diagnostic scores quantify their documented test domains. Target-phone accuracy is pending.

### Public images and pretrained model

- Kaggle MagicTouch exact 30,525,312-byte asset verified. Model SHA-256 `38431bc66b883404e8397f74c3579404315b9b52b04a46c6346fe906a7309b03`. Runtime MediaPipe 1.4.0 CPU inference worked; prior runtime API error was fixed and preserved in the report.
- V1 13 selected license-qualified COCO images: mean mask IoU 0.7532 and 10/13 ≥0.5. V3 31 selected images (overlapping earlier sample): mean 0.7459, median 0.8610, 24/31 ≥0.5, 20/31 ≥0.75. These different samples cannot be compared as independent model improvements. Real mask variability requires confirmation/manual ROI.
- V3 31/31 controlled blur checks decreased Laplacian variance, 31/31 known +24 Y-code perturbations correctly measured, 31/31 estimated homographies, 4454/4600 known-warp tracks retained, mean scene EPE 0.1035 px.
- Actual Middlebury flow v2/v3: 2983/3053 eligible retained (97.71%); 2804/2983 within 2 px (94.00%); weighted mean EPE 0.5519 px. Failed points remain in counts.
- Five real multi-illumination pairs gave median Y-code differences +28, +58, -17, +30 and +22. One exposure differs. Repeating a pair is only a diagnostic proxy for controlled illumination; no actual randomized torch timing captured.

### Full session known geometry

Synthetic planar and recessed fixtures create 13 original/torch frames and nine motion frames, with explicit generated gyro and missing acceleration. Known reference/claim flow 24/24 and 24/18 px respectively. Actual Python residual delta 0.0034 px and 5.9988 px versus expected 0 and 6 px. Both remain overall INCONCLUSIVE. Wrong requested direction and missing gyro make local geometry inconclusive. The Kotlin tests check the same generated images and expected residuals. No invented live sensor data.

### Geometry evolution

V1 local geometry fitted a reference homography and tested held-out reference points. V6 public sequential stereo diagnostic showed an actual issue: 549/563 eligible point tracks retained, 528/549 within 2 px, yet six measurable local residual-delta errors averaged 3.79 px (1.23–7.55 px); two of eight scene pairs unavailable. Reference extrapolation can amplify small point errors.

V2 added independent held-out refits and projection agreement at the claim. V7 repeated the far/largest-disparity pairs: all six sequential comparisons rejected as unstable, two no pair. V8 selected nearest nonoverlapping comparable reference patches; 4/8 total scenes measured with errors 0.069, 0.191, 0.172 and 0.615 px (mean 0.262 px), two projection-instability abstentions and two unavailable reference pairs. Same eight scenes, different diagnostic region selection, so report coverage and error separately.

V3 adds bounded local affine fallback after unstable homography. Affine requires sufficiently nearby claim points, >=80% fit inliers, independently validated median and p90 residuals, and stable predictions across two additional held-out reference refits. Stable homography results are preserved. The method emits `reference_projection_model` (HOMOGRAPHY or LOCAL_AFFINE) and `geometry_comparison-v3`. The original threshold config and policy remain. This is an approximate descriptive local measurement, never a calibrated dent label. Far noisy reference still abstains. V4 fixes deterministic 20–23-reference-point partitioning to preserve at least 12 fit and eight held-out points, and exposes bounded reference/motion retry suggestions. The final checkpoint below has the v9 and v10 real-data results and exact native verification.

## 6. Reproduce, inspect, and debug safely

From the canonical root:

```sh
git status --short --branch
git log -5 --oneline
git fetch origin
shasum -a 256 -c reports/AI_ENGINE_SHA256SUMS
python3.12 -m venv lab/.venv
lab/.venv/bin/python -m pip install -r lab/requirements.lock
cd lab
.venv/bin/python -m pytest -q
```

Use fresh empty output directories for fixture generation. The following commands from lab/ are lightweight:

```sh
.venv/bin/python -m scripts.create_motion_fixture --scenario planar --out ../runs/agent-planar
.venv/bin/python -m scripts.create_motion_fixture --scenario recessed --out ../runs/agent-recessed
.venv/bin/python -m aslishot_lab.cli probe-session ../runs/agent-planar
.venv/bin/python -m aslishot_lab.cli replay --session ../runs/agent-planar --config ../config/thresholds.v4.dev.json --out ../runs/agent-planar-result
.venv/bin/python -m aslishot_lab.cli replay --session ../runs/agent-recessed --config ../config/thresholds.v4.dev.json --out ../runs/agent-recessed-result
```

Actual export investigation, when available and permitted:

```sh
.venv/bin/python -m aslishot_lab.cli probe-session /private/session
.venv/bin/python -m aslishot_lab.cli replay --session /private/session --config ../config/thresholds.v4.dev.json --out ../runs/actual-reference
.venv/bin/python -m aslishot_lab.cli parity --android /private/native-run.json --python ../runs/actual-reference/run.json --config ../config/thresholds.v4.dev.json
.venv/bin/python -m aslishot_lab.cli verify --zip /private/evidence.zip --trusted-key /private/devraj-public.pem --expected-claim claim-id
```

The replay CLI writes `run.json` (see `lab/aslishot_lab/cli.py`). Keep original path, exported bytes, session hash and config hash. Compare method/state/reasons as well as metrics tolerances. Hosted Gradle command is `gradle -p engine-core test --no-daemon`; delegate full builds to the existing GitHub workflow on the Mac restrictions. The workflow generates motion replay fixtures on its runner before the Gradle test.

For Kaggle, use the private existing kernel `theankitchoubey/aslishot-public-diagnostic`, CPU, no external input uploads, Internet only for approved public files. `lab/scripts/public_benchmark.py` and `lab/scripts/public_stereo_geometry.py` are the runners; result reports contain pinned source/runtime/download hashes. Download only authorized research data using official URLs and record all failed/no-measurement cases. Use `kaggle kernels status` and `kaggle kernels output` without printing credentials. Bulk research runs belong there, never on the Mac. Don't change deployment thresholds from public diagnostic stress cases.

### Bug-fixing playbook

1. Reproduce with the exact release/config/model, a minimal anonymized fixture or actual permitted export, and inspect the violated observation/reason code. Preserve original bytes and failure.
2. Identify the layer: invalid sensor/frame metadata, masks/quality, lost registration, torch slot bounds, original linkage, motion prerequisites, geometry reference validity, receipt binding, or model/runtime.
3. Read the relevant Python and Kotlin implementation and tests together. Preserve wire version, data units, source labels and behavior for existing callers. Do not add Android-specific logic to the portable engine.
4. Add one targeted regression if needed; implement the fix in both languages and bump method semantics if changed. Preserve prerequisite, missing-data and policy safeguards when improving coverage.
5. Run small local tests, then the authorized hosted workflow. Verify results, exact source and out-of-band hashes. A build success does not establish physical accuracy.
6. Write one meaningful iteration checkpoint in root context/iterations, update STATUS and handoff with real evidence and blockers, commit and push the authorized feature branch. Never rewrite history, force push or overwrite the Android branch.
7. Regenerate release source hashes for the verified revision and update the release manifest, golden outputs if semantics changed, and Devraj's immutable source reference. Preserve prior evidence reports. If needed, rollback by consuming the previous known-good source revision in an owned integration branch; don't destroy working code.

## 7. Devraj integration and remaining real-device work

Authoritative instructions: [DEVRAJ-INTEGRATION.md](../context/handoffs/DEVRAJ-INTEGRATION.md). Consume the exact source revision in [AI_ENGINE_RELEASE.json](../reports/AI_ENGINE_RELEASE.json). Use `includeBuild("../engine-core")` and the two agreed Maven coordinates. JDK 17, Kotlin 2.1.21, Gradle 8.12.1, kotlinx serialization 1.8.1, Android OpenCV 4.12.0 and MediaPipe 1.4.0 are the pinned/approved integration targets. The hosted desktop OpenCV test uses OpenPnP 4.9.0-0, and Python OpenCV 4.12.0.88.

- Provide upright unmodified Y buffers to analysis, RGB to the interactive segmenter, and explicit binary masks. Source frames and sensor samples must be immutable and properly timestamped. Device metadata, true actual torch states and exposure/focus must come from device APIs.
- Package the verified MagicTouch asset at build time and validate model hash. Use manual rectangle fallback if unready; require user confirmation.
- Run the engine on the analysis worker. Keep offline operation, capture lifecycle safety, one recovery attempt, and descriptive metric/reason display. Source REPLAY_LAB is visible on generated demo/test sessions. Real capture must stay LIVE_CAMERA.
- Use ReceiptBuilder, exact config/manifest, exact JPEG and payload digests, Android Keystore P-256 signature with verified external public key, and independently verify signed package. Report freshness/attestation only if separately established.
- For geometry, select textured and comparably planar reference close to claim, avoid distant extrapolation, display projection model and residual only if supported; unstable or insufficient geometry must produce the explicit reason.
- When recording is permitted, Devraj runs commissioning, captures representative device cases, exports matching native result and actual signed package. The AI agent analyzes exact data and fixes owned engine bugs. Follow [PHYSICAL_QA_PROTOCOL.md](../reports/PHYSICAL_QA_PROTOCOL.md) and [MINIMUM_PHONE_CAPTURE_GUIDE.md](../reports/MINIMUM_PHONE_CAPTURE_GUIDE.md) for G0/G0b/G1 and separately designed G2/G3 calibration/heldout. Those gates must be met to claim validated physical outcome.
- Verify actual APK install, no INTERNET permission, offline model load, capture cancellation/background/timeout torch off, sensors timebase, linkage, recovery, tamper rejection and stability/performance on actual supported phones. Devraj owns device integration and test operation.

The AI code and algorithms, numerical guardrails, offline reference, assets, test tools, diagnostics and integration guide are implemented. There are zero actual phone exports, signed app packages, device tests or calibration/heldout sessions at this checkpoint. Current policy intentionally returns INCONCLUSIVE; production claim-level accuracy remains NOT_MEASURED. Ankit currently needs zero manual recordings. There is no legitimate way to assert complete device or physical validation prior to real permitted data. The next agent should avoid unnecessary redesign, preserve the working core, and use real integration failures and measured evidence to target further improvements.

## 8. Final verified checkpoint


**Verified source revision** `920035cd9afcb61e75dd396ca61677277286d589` on feature/ai-engine. [Source](https://github.com/ankit-choubey/AsliShot/commit/920035cd9afcb61e75dd396ca61677277286d589) and [hosted CI 50356145453](https://github.com/ankit-choubey/AsliShot/actions/runs/50356145453). CI logs confirm Kotlin JVM/actual desktop OpenCV Gradle BUILD SUCCESSFUL (1m11s) and 49 Python tests passed (3.28s). Local Python suite 49 passed (1.38s). Exact release identity and 87 file checksums are in [AI_ENGINE_RELEASE.json](../reports/AI_ENGINE_RELEASE.json) and [AI_ENGINE_SHA256SUMS](../reports/AI_ENGINE_SHA256SUMS). Both were refreshed and checked against the immutable source.

### Latest real-data improvement

| Scene | Previous V8 geometry | V11 measurement or recovery | Absolute residual-delta error (px) |
|---|---|---|---:|
| Aloe | Supported | Homography | 0.069 |
| Bowling1 | Supported | Homography | 0.191 |
| Cloth1 | Supported | Homography | 0.172 |
| Cloth3 | Supported | Homography | 0.615 |
| Rocks1 | Unstable | Local affine approximation | 1.250 |
| Wood1 | Unstable | Same claim, alternate near reference | 0.069 |
| Monopoly | No comparable patch | Candidate region found; unstable reference | unavailable |
| Plastic | No comparable patch | Candidate region found; insufficient retained points | unavailable |

Real stereo development coverage rose from **4/8 (50%) to 6/8 (75%)** with two recovered cases and the original four numerical outputs maintained. Six measured error values average 0.3943 px; max 1.2505 px. All six are within 2 px of the disparity-derived descriptive residual. The four-case V8 mean was 0.262 px; these have different coverage, so comparison of mean error alone would mislead. V11 kept both unavailable cases, with bounded alternative-region diagnostics attempted and none yielding supported measurements. Original claim remains fixed for reference retry. Distinct claim regions are standalone diagnostics; no substitution of live dispute region. There is no justified way to force a reliable value when captured correspondence evidence is insufficient. Bounded reference/motion recovery suggestions are implemented so the Android UI can offer the existing single retry.

See [V9 result](../reports/public-diagnostic-v9-affine-stereo.json), [V10 result](../reports/public-diagnostic-v10-reference-retry.json) and [V11 result](../reports/public-diagnostic-v11-coverage-audit.json), with complete source/download provenance in each. [Public validation report](../reports/PUBLIC_DATA_VALIDATION.md) covers all versions from the original diagnostic through latest recovery. The current runner [public_stereo_geometry.py](../lab/scripts/public_stereo_geometry.py) executes on approved private free Kaggle CPU, with the exact source pinned.

### Definition of done

For Ankit's currently executable Round 2 engineering work, reusable algorithms, portable Kotlin module, Python reference, assets and checksum verification, end-to-end replay, numerical regressions, public-data diagnostics, independent verifier, calibration/evaluation and parity tools, release artifacts and integration/continuation handoffs are complete and verified at their documented test levels. Devraj consumes them and integrates Android. No further manual recording by Ankit is currently required. Device-level acceptance and evidence-based physical calibration require actual permitted Android inputs; those milestones remain blocked and the overall production decision remains INCONCLUSIVE. Any later agent must use actual permitted data to complete that validation and fix observed issues, maintaining the existing scientific and offline architecture.

## 9. What Ankit must obtain from Devraj after integration

Send Devraj the checklist below. Request actual permitted captures only, including failed attempts. Transfer everything privately. Ankit can start the agent with one reproducible failing export immediately; the full calibration batch can arrive later.

| Required item | Exact contents |
|---|---|
| Build identification | Android Git commit, AI engine commit, APK SHA-256, device model/OS, camera ID, OpenCV and MediaPipe versions, exact build/config identity |
| One complete exported session folder per attempt | Original unmodified `session.json`, exact linked `main.jpg`, every upright lossless Y frame and every binary object/claim/reference/background mask referenced in the session JSON. Keep original relative paths and bytes. |
| Sensor and camera metadata | CSV files referenced by session JSON, actual gyro rad/s, acceleration m/s² and source, accuracy, timestamps, actual torch commands/reported states, exposure, ISO, focus, frame arrival/gap and motion prompt metadata. Missing channels remain explicitly unavailable. |
| Android analysis | `native-run.json` containing `config_sha256`, `session_sha256`, and exact `result` from the same frozen inputs. Include the exact config snapshot and model manifest if present. |
| Bug reproduction | Short description of expected versus observed behavior, exact steps/actions and attempt IDs, failure timestamp, relevant filtered Logcat/exception stack, screenshot or screen recording only if permitted, actual latency/memory/FPS/thermal metrics if relevant. |
| Signed evidence | At least one actual app-generated evidence ZIP containing receipt.json, main.jpg, config_snapshot.json, manifest.json, manifest.sig, plus listed payloads and model_manifest.json when applicable. Separately transfer signer public key PEM through a trusted channel. Keep private key in Android Keystore. |
| Physical QA/calibration data | Private manifest copied from fixtures/physical-manifest-template.csv with actual labels, object group, split, relative session path, digest and all attempts; use G0/G0b/G1 and disjoint G2/G3 protocol. Include device commissioning, airplane-mode install and cancellation/torch cleanup, 30-run stability and measured performance logs. |

Store each export in a private local directory such as `datasets/physical/commissioning/<session-id>/`, `datasets/physical/feasibility/<session-id>/`, `datasets/physical/calibration/<session-id>/`, or `datasets/physical/heldout/<session-id>/`. Keep the manifest relative paths consistent with its directory. Store bug logs and signed packages in ignored `runs/device-received/` or another private directory. Give the agent the absolute paths. Do not upload raw captures, private logs, credentials or keys to public Git. The exact schema, signature procedure and sample counts remain in [Devraj integration](../context/handoffs/DEVRAJ-INTEGRATION.md) and [physical QA protocol](../reports/PHYSICAL_QA_PROTOCOL.md). For preliminary parity provide five independent actual sessions; final parity requires at least ten. The protocol specifies G0 and G1 feasibility and separate G2/G3 object-group evaluation. Actual permitted data is required; no recording is requested from Ankit during the current restriction.

### Copy-paste prompt for the next agent when Devraj's files arrive

Replace the bracketed path with the actual private export/log directory. If only some files have arrived, provide those and let the agent identify the specific missing items.

```text
Take over as AsliShot V4's lead AI/ML engineering agent.

Repository: ~/Documents/AK/Projects/AsliShot
Branch: feature/ai-engine
Devraj's private files: [absolute path to received exports, logs and/or dataset]

Read ml-handoff/ASLISHOT_AI_ENGINE_CONTINUATION.md, especially section 9,
root AGENTS.md, context/STATUS.md, context/handoffs/DEVRAJ-INTEGRATION.md,
reports/PHYSICAL_QA_PROTOCOL.md and the verified release manifest.

I have received actual Android integration evidence from Devraj.
Take end-to-end ownership of the non-Android investigation and validation.

1. Inspect repository and received files, verify source/config/model/session
   identities, schema, completeness, provenance and exact input hashes.
2. Reproduce the observed behavior using the Python reference and native
   result on identical inputs. Run probe-session, replay, parity and
   independent signed ZIP verification where applicable.
3. Identify the root cause using actual evidence. Fix owned algorithm,
   numerical, contract or verification bugs in the reusable Python/Kotlin
   implementation. Preserve working core behavior, offline operation,
   safety gates, agreed interfaces and existing callers.
4. If an issue is in Android capture, timestamps, bindings, runtime, signer
   or packaging, give Devraj exact diagnostic evidence, file-level
   integration guidance and required retest inputs. Continue independent
   AI work while waiting. Do not modify his Android branch without
   authorization.
5. Where sufficient physical data exists, verify commissioning/feasibility,
   validate group-disjoint manifests, run calibration on G2, review/freeze
   the config and evaluate G3 once. Report actual denominators, error,
   coverage, abstention and failure cases. Preserve an independent heldout
   set, and enable any new physical outcome only after required validation
   and joint review. Do not fabricate results or use replay as live proof.
6. Run focused regression tests and hosted Python/Kotlin CI, verify parity,
   preserve source/config/model hashes, and repeat fixes until verifiable
   issues are resolved. Use approved free private Kaggle for heavy
   processing. Avoid heavy Mac computation and unnecessary redesign.
7. Commit and push each meaningful verified increment to feature/ai-engine;
   update context/STATUS.md, iterations, release checksums and both handoffs.
   Keep private evidence and credentials out of Git.
8. Deliver a concise report of each issue, cause, fix, actual test results,
   benchmark changes, exact revision for Devraj, and specific remaining
   device/data blockers. Ask me only when essential information or
   authorization is unavailable. Continue independently wherever possible.

My role is to supply the received inputs and approve significant changes
when needed. Handle routine debugging, implementation, evaluation and
verification yourself. If Devraj must perform an additional on-device
step, provide a ready-to-forward precise checklist and continue all
independent work.
```

Ankit's immediate action is simply to receive the files, put them in private storage and give the prompt with their path. Once actual device evidence is received, the agent handles the non-Android analysis, fixes and evaluation. Devraj runs device-dependent retests and supplies fresh evidence when needed. Completion of physical accuracy gates depends on sufficient permitted actual data and joint review.
