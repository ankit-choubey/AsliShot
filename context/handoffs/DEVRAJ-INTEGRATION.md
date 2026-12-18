# Devraj — AsliShot V4 Android integration handoff

**Status:** READY_FOR_INTEGRATION at portable engine / synthetic fixture level, hosted verification passed, actual Android device validation pending. Ankit confirmed on 18 Dec 2026 that no Devraj recorder/signer exports are available yet. Physical feasibility, calibration, heldout metrics, on-phone parity and APK/device stability are therefore blocked. Development outcome is always INCONCLUSIVE. All implemented algorithms and Kotlin sources are supplied; Devraj owns Android runtime bindings, device capture/signer, packaging and testing.

## 1. Start here

- Repository: https://github.com/ankit-choubey/AsliShot.git
- Branch: `feature/ai-engine`. Immutable engine source revision to integrate: `920035cd9afcb61e75dd396ca61677277286d589`. This reference recovery revision supersedes the prior reviewed source. The subsequent documentation commit contains this guide and release evidence.
- Module `engine-core/`, Maven coordinates `com.aslishot:aslishot-engine-core:0.1.0`; complete OpenCV binding `engine-core/opencv-adapter/`, `com.aslishot:opencv-adapter:0.1.0`.
- Kotlin 2.1.21, kotlinx.serialization JSON 1.8.1, JDK 17, compatible Gradle 8.12.1. Hosted OpenCV adapter test uses OpenPnP 4.9.0-0 (desktop only). Reference Python 3.12 with OpenCV 4.12.0.88, proposed Android artifact `org.opencv:opencv:4.12.0`; MediaPipe Android `com.google.mediapipe:tasks-vision:1.4.0`.
- Wire version 4. Schemas in `contracts/`, development config in `config/thresholds.v4.dev.json`, model identity in `models/manifest.json`. Source hashes in `reports/AI_ENGINE_RELEASE.json` and `reports/AI_ENGINE_SHA256SUMS`; verify from root with `shasum -a 256 -c reports/AI_ENGINE_SHA256SUMS`. The exact bytes of config and manifest must be preserved.
- Verification and limitations in `reports/ML_EXECUTION_REPORT.md`; physical protocol `reports/PHYSICAL_QA_PROTOCOL.md`.

## 2. Reproduce the engine before integration

In a clean checkout of the AI branch (use an integration branch in the Android repo; preserve the app changes):

```sh
git fetch origin
# Review and integrate the exact AI source revision into your owned integration branch.
python3.12 -m venv lab/.venv
lab/.venv/bin/python -m pip install -r lab/requirements.lock
cd lab
.venv/bin/python -m pip check
.venv/bin/python -m pytest -q
.venv/bin/python -m scripts.create_fixture --out ../runs/synthetic-fixture
.venv/bin/python -m aslishot_lab.cli probe-session ../runs/synthetic-fixture
.venv/bin/python -m aslishot_lab.cli replay --session ../runs/synthetic-fixture --config ../config/thresholds.v4.dev.json --out ../runs/synthetic-reference
```

Hosted JDK 17 and Gradle 8.12.1 (or developer's approved development machine):

```sh
gradle -p engine-core test --no-daemon
cd lab
ASLISHOT_NATIVE_FIXTURE=../engine-core/opencv-adapter/build/fixture-analysis.json .venv/bin/python -m pytest -q
```

The second invocation compares the actual native JVM OpenCV analysis of the shared artificial session against Python. `fixtures/synthetic-light-expected.json` is the reference observation payload. Expected values for the full synthetic session: 13 Y frames, claim `delta_code=24`, `relative_change≈0.2926829268292683`, correlation ≈1, 18,432 valid pixels, coverage 1.0, claim/reference response delta 0.0, anchor track retention 1.0, motion and geometry unavailable, outcome INCONCLUSIVE. This is a synthetic known-math result. A separate constant baseline 80/ON 104 unit fixture expects 0.30.

## 3. Android Gradle integration

Devraj owns all Android files. If Android is at `android/` and AI source at sibling `engine-core/`, add the composite build to Android `settings.gradle.kts`:

```kotlin
includeBuild("../engine-core")
```

In the app dependency block:

```kotlin
implementation("com.aslishot:aslishot-engine-core:0.1.0")
implementation("com.aslishot:opencv-adapter:0.1.0")
implementation("org.opencv:opencv:4.12.0")
implementation("com.google.mediapipe:tasks-vision:1.4.0")
```

Use your approved Android toolchain with Java/Kotlin runtime compatibility for JDK 17; confirm dependency resolution on your actual Gradle build. The OpenPnP desktop native dependency is compile-only/test-only in the adapter and must never be packaged into the APK. Android supplies OpenCV itself. Initialize its Android native library once; if initialization fails, invoke the engine without a backend for explicit CV_BACKEND_UNAVAILABLE. `OpenCvBackend` contains the complete Java-API primitive binding (Shi-Tomasi, forward-back LK normalization, RANSAC, warp and validity); Devraj need not implement these mathematics. Do not change threshold constants to force parity. Check arm64 ABI and native library alignment on the actual target. No INTERNET permission or model runtime download.

## 4. Capture input and analysis API

Capture side produces a frozen `CaptureSession` DTO or strict V4 JSON. All fields and enums are in `engine-core/src/main/kotlin/com/aslishot/engine/Contracts.kt` and the schemas. Use `Wire.json.decodeFromString<CaptureSession>(sessionJson)` and `Wire.json.decodeFromString<Thresholds>(configJson)`. If parsing or asset verification fails, return a reasoned INCONCLUSIVE app state. No fabricated metadata.

- All timestamps transported as decimal strings and converted by `Wire.timestamp`. Sensor timebase must actually be REALTIME for timing association. Unknown timestamp source disables timing-specific evidence.
- Capture copy applies row/pixel stride, crop and rotation to contiguous canonical upright Y bytes; exported frame `rotation_deg=0` after applying orientation; retain raw-to-analysis and preview transforms. Mask 0/255 exactly same width/height, claim inside object, reference disjoint inside object, background outside object. Separate object selection, exact disputed region and comparable reference, all user confirmed.
- `main_photo` stores exact original JPEG/source and actual linkage. Exact original-to-anchor frame ID/time is supported. For separate exposures within 150 ms in REALTIME, supply actual `transforms["main_to_analysis"]` (row-major 3×3 homography from original upright pixel coordinates) and `FrameSource.readMainGray` returning `MainImage(GrayImage(sampledSize, uprightGrayBytes), originalUprightWidth, originalUprightHeight)` decoded from the exact original JPEG. Engine maps and verifies sufficient local/object matches. No transform, unknown clock, different image or unsupported registration stays ORIGINAL_LINK_UNPROVEN; do not fabricate linkage.
- Actual torch events contain requested state, command/future-completion timestamps, reported state, first stable frame and observed status. Frame actual state, exact metadata match, stable flag, ISO/exposure and known focus must be populated only when available. Pose 1 uses stable repeated transitions and registration; pose 2 is not part of the current numerical path. Capture safe cancel/timeout cleanup is app-owned.
- Gyro rad/s, acceleration m/s². `FrameSource.readSensors` returns actual ordered samples with accuracy and source; use `GYROSCOPE` and `LINEAR_ACCELERATION` where available. Gravity-containing `ACCELEROMETER` is recorded separately. Missing samples or unknown clocks abstain.

The interface is small. A simple live in-memory adapter supplies the exact already-frozen frame, mask and sensor buffers (or an approved decoder of lossless export); no CV or scoring in Android UI:

```kotlin
import com.aslishot.engine.*
import com.aslishot.engine.opencv.OpenCvBackend
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

val session = Wire.json.decodeFromString<CaptureSession>(sessionJson)
Wire.validateSession(session)
val config = Wire.json.decodeFromString<Thresholds>(configJson)
val source = object : FrameSource {
    override fun readGray(relativePath: String): GrayImage =
        frozenYFrames.getValue(Wire.safePath(relativePath))
    override fun readMask(relativePath: String): GrayImage =
        frozenMasks.getValue(Wire.safePath(relativePath))
    override fun readSensors(relativePath: String): List<SensorSample> =
        frozenSensorLists[Wire.safePath(relativePath)].orEmpty()
    override fun readMainGray(relativePath: String): MainImage? =
        decodedOriginalGray[Wire.safePath(relativePath)]
}
// On the analysis worker after capture stops and torch is off; not on CameraX callback.
val result = Engine(OpenCvBackend()).analyze(session, source, config)
val observationJson = Wire.json.encodeToString(result)
val recovery = Policy.recovery(result.observations, session.attempt, config,
    userAllows = true, elapsedSeconds = elapsedSeconds, budgetSeconds = 30.0, allowedActions = safeAvailableActions)
```

`frozenYFrames` and `frozenMasks` are `Map<String, GrayImage>` where `GrayImage(Size(width,height), bytes)` is unsigned Y or binary mask. Copy/close ImageProxy on capture thread; analysis owns frozen buffers and must not mutate them. `frozenSensorLists` maps CSV-relative paths to `List<SensorSample>`. If a path is unavailable, report unavailable; no dummy frame. `Engine` returns typed observation IDs, scope, state, units, reason codes, source refs, config and method versions, outcome and source. A SUPPORTED observation means its specific measurement was collected; development `response_band`, `plane_band`, `timing_band` are descriptive, uncalibrated hints only. Policy v1 always returns INCONCLUSIVE outcome. UI displays neutral result and permits normal submission.

### Model selection and manual fallback

Pin `interactive_segmentation.task` at revision `61de3ef0dcf18e1ad21636bb206439dff5cf516d`, 30,525,312 bytes, SHA-256 `38431bc66b883404e8397f74c3579404315b9b52b04a46c6346fe906a7309b03`. Official asset source in `models/manifest.json`; license declaration Apache-2.0, include `models/LICENSE-MAGICTOUCH.txt` and attribution. Kaggle CPU byte/inference checks verified (`reports/magictouch-*.json`). The older 6 MB MagicTouch TFLite is a different model/API and must not be substituted.

On approved build/provision machine, from `lab/`:

```sh
.venv/bin/python -m scripts.provision_models --destination ../android/app/src/main/assets
.venv/bin/python -m scripts.provision_models --destination ../android/app/src/main/assets --offline
```

Use the provided verification routine before the Android build; include the exact verified model manifest separately as an app asset. Verify byte count and SHA-256 again on device before loading. Never auto-download. If missing, corrupt or incompatible, use `Segmentation.manualRectangle` with visible confirmation. Manual selection and failure are recorded separately. `Segmentation.fromTap` expects canonical upright RGB (`RgbImage(Size(w,h), rgbBytes)`) and pixel tap inside image. It normalizes coordinates, calls `SegmentationRuntime`, validates finite [0,1] confidence, resizes mask if required, extracts only the four-connected foreground component containing the tap and always requests explicit user confirmation. It performs no semantic damage localization. Claim and reference are separately marked by user.

The Android-specific runtime adapter can use Google's documented MediaPipe API. Create an `InteractiveSegmenter` from `BaseOptions.builder().setModelAssetPath("interactive_segmentation.task")` with CPU default and `InteractiveSegmenterOptions.builder().setBaseOptions(...)`. On the worker, convert the provided upright RGB data into an Android RGB bitmap, use `BitmapImageBuilder(bitmap).build()`, `setImage(mpImage)`, build one `Stroke` with `Stroke.BrushMode.POSITIVE`, `NormalizedKeypoint.create(normalizedX, normalizedY)` and `setCompleted(true)`, call `segment(listOf(stroke))`. Use `ByteBufferExtractor.extract(mask).asFloatBuffer()` to copy the row-major confidence array and return `ConfidenceMask(Size(mask.width,mask.height), floats)`. Validate dimensions and sample count; close `MPImage`, mask and segmenter resources according to runtime lifetime. Source API: https://developers.google.com/edge/mediapipe/solutions/vision/interactive_segmenter . Test actual Android library, asset load, valid tap result and manual fallback in airplane mode. On remote CPU the synthetic 128×128 RGB rectangle produced 128×128×1 mask in [0,1], repeat difference zero; no real-image IoU or phone latency is claimed.

## 5. Evidence package and independent verifier

Use `ReceiptBuilder.build(receiptId, sessions, results, configSha256, signerKeyId)` for one or two actual attempts. It validates membership and namespaces observation/dependency IDs by session so retries cannot collide. Use `EvidenceDigests.sha256` for exact config and SPKI bytes, `EvidenceDigests.manifestFiles(paths, openStream)` for sorted payload records, and `EvidenceDigests.verifyAsset(assetStream, 30525312L, expectedHash)` for native model verification. Use `Receipt` and `EvidenceManifest` wire DTOs in `Contracts.kt`. Set configVersion from the actual engine config, configSha256 from exact provisioned config bytes, modelManifestSha256 from exact verified manifest bytes if present, `policy_version="policy-v1"`, source mix and actual observation array. Signer key ID = SHA-256 DER SubjectPublicKeyInfo. Preserve engine outcome/reason and limitations. Do not transform SUPPORTED measurement state into a fraud conclusion.

Package mandatory `receipt.json`, exact `main.jpg`, exact `config_snapshot.json`, `manifest.json`, `manifest.sig`. Retain linked views, masks and signal logs as available; list exact payload file names, byte counts, SHA-256 in `EvidenceManifest.files` sorted by path. If receipt model hash present, include `model_manifest.json`; when a request is provided bind its actual exact SHA and claim. Exclude `manifest.json`/`manifest.sig` from payload hash list. Write exact UTF-8 manifest bytes once, sign these bytes using Android Keystore P-256 ECDSA with `SHA256withECDSA` (DER signature), no double hash. Export public key PEM via a separate trusted transfer for verification; never export private key, never infer trust from a key bundled in ZIP. Use demo signer labeling and separate attestation/freshness. If signing unavailable, clearly unsigned; verifier will reject as missing signature.

From `lab/`:

```sh
.venv/bin/python -m aslishot_lab.cli verify --zip /private/evidence.zip --trusted-key /private/devraj-public.pem --expected-claim claim-id
```

Valid archive outputs `VALID_UNDER_SUPPLIED_KEY`, `NOT_ATTESTED`, `NOT_CHECKED` freshness. Mutation, missing/extra/unsafe entries, wrong key, signature or binding returns INVALID and nonzero exit. Ankit's tests use ephemeral P-256 keys and synthetic bytes, no actual Keystore proof. Devraj supplies one real signed ZIP and separately transferred public key after integration.

## 6. Device capture and acceptance

When event rules permit Devraj to operate the app, use `reports/MINIMUM_PHONE_CAPTURE_GUIDE.md` for the operator’s exact 15-session feasibility plan, commissioning/probe and reuse of qualifying exports. Ankit's recordings are currently deferred. See `reports/PHYSICAL_QA_PROTOCOL.md` for exact recorder data, G0 (10 transitions each of 2 lights), G0b (five commissioning cases), G1 (15 real/screen/print sessions), G2/G3 distinct object groups (target 80 each, minimum target 40 each). Record all attempts including failures, no private bytes in public Git. Export `native-run.json` as wrapper `{ "config_sha256": "<exact config hash>", "session_sha256": "<exact exported input digest>", "result": <AnalysisResult JSON> }`. Compute the latter using `EvidenceDigests.sessionSha256(session) { relativePath -> openExactExportedFile(relativePath) }` after exporting exact bytes (including session.json). Use the same frozen session for engine analysis. Python `replay` writes equivalent wrapper with provenance and hashes. Run `probe-session`, then `replay`, then `parity` commands from protocol with actual same config; 5 independent sessions preliminary, >=10 final. Compare ID/state/reason exact, correlation ±0.01, residual ±0.2px, relative change ±0.01 and documented metrics tolerance. Sender cannot satisfy physical obligations using replay. Actual G2/G3 calibration and heldout required before claiming validated physical outcomes. Presentation classification remains disabled in this revision even after descriptive config freeze; enable only after proper corroboration and evaluation reviewed by both owners.

Device proof: clean offline install, model hash/load, no INTERNET permission, cancel/background/timeout torch off, sensor timing, original linkage, unavailable state, one retry, valid signed ZIP and tamper rejection, 30-run stability, actual latency/FPS/RAM/thermal. Return app SHA, OS/device and native OpenCV/runtime versions, raw consented exports and actual logs privately. Ankit will compare, diagnose and fix owned engine issues. Both sign off and Devraj merges reviewed AI code into app branch.

## 7. Verification and rollback

- Python/Kotlin known-math and real desktop OpenCV adapter synthetic tests passed; shared synthetic fixture parity passed in hosted CI run 50356145453 (49 Python tests and Gradle BUILD SUCCESSFUL; planar/recessed and unstable-reference native regressions passed). Actual commands/run links in `reports/ML_EXECUTION_REPORT.md`.
- Kaggle verified model bytes and runtime inference, then recovered from an initial runtime API naming error. No model weights or raw data committed; no custom training performed.
- No real-phone export, package, physical calibration/heldout, Android build, device performance or offline proof presently available. Device readiness explicitly pending.
- On integration failure use same config/model SHA, retain original files, record exact failing input/revision/native logs, revert adapter/app changes to prior known good integration revision or use manual ROI + INCONCLUSIVE; never assume a changed asset/version is equivalent. For engine errors fix source and re-run hosted plus real parity. No force-push/direct main changes.

## 8. No-recording phase and full-session replay

Ankit confirmed recordings are prohibited for the current phase. Defer all real operator recordings until permitted. The no-recording extension in `reports/PUBLIC_DATA_VALIDATION.md` documents public-source suitability, actual existing Kaggle results, and exact commands for two reproducible V4 motion files. Both are marked REPLAY_LAB and generated locally, with analytically known geometry. Use them for integration smoke tests and demonstrate them only as replay. The generated plan includes an absent accelerometer channel, which must produce explicit inconclusive timing. No app workaround or algorithm to simulate live readings is needed. On any subsequent allowed live capture, use actual Android observations, never substitute these generated files or values. Physical outcome calibration and target-device proof remain open.

Geometry comparison method version is now geometry_comparison-v4. Show the claim/reference residual only when supported, and handle REFERENCE_PROJECTION_UNSTABLE as inconclusive. Choose a comparably textured reference region close to the claim and with enough distributed points, since distant extrapolation may be unreliable. User-facing results can show measured pixel residual, observed light response and motion quality with their limitations. Keep all evidence and reason codes from the actual engine result; do not map residual to a definitive dent label.

The geometry model is included in the categorical metric `reference_projection_model` (HOMOGRAPHY or LOCAL_AFFINE, when supported). The engine attempts bounded local affine recovery only after unstable homography, requiring coverage, independent validation and stable predictions. The 20-point reference contract preserves at least 12 fit and eight held-out samples. Existing Policy.recovery now suggests SELECT_REFERENCE for invalid/unstable reference geometry and MOVE_SIDEWAYS for inadequate/mismatched motion within the authorized one-retry budget. Present this guidance with explicit region confirmation; the live claim region must stay anchored unless the operator intentionally starts a documented new attempt.

For future AI agent maintenance, use [ASLISHOT_AI_ENGINE_CONTINUATION.md](../../ml-handoff/ASLISHOT_AI_ENGINE_CONTINUATION.md).
