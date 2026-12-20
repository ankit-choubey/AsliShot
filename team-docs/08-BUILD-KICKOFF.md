# 08 — Build kickoff and error-prevention rules

Start: 18 Dec 2026. This is the checklist to go from documents to a working, reviewable repository without avoidable errors. It follows V4 §0 and §17 and the Round 2 cut in `01`–`07`.

## 1. Before anyone writes code (lead, about 1 hour)
| # | Step | Done when |
|---|---|---|
| K1 | Create the GitHub repository and folder tree from V4 §3; add V4 master, the audit and `team-docs/` | Both developers can clone |
| K2 | Add `.gitignore`, `.editorconfig`, short `AGENTS.md` pointing to V4 + `team-docs/README.md` (see `06` §1) | Committed on `main` |
| K3 | Main protection setup deferred by Ankit; use reviewed PRs, no direct main pushes | Current team workflow in 09/10 |
| K4 | Fill names in `team-docs/README.md` (roles A, B, lead) | No `[name]` left |
| K5 | Ask the mentor the open questions from V4 §17: props, how much Round 2 code may be carried into the final, model packs, a second phone | Answers written in `reports/status.md` |
| K6 | Charge the Reno, enable Developer options + USB debugging, check `adb devices` from each developer laptop | Phone listed |

## 2. Developer machine setup (each developer)
| Tool | Version rule | Check |
|---|---|---|
| Android Studio | Latest **stable** channel; use its bundled JDK | Opens a new Compose project |
| Gradle / Android Gradle plugin / Kotlin | Whatever the new-project template creates; do not hand-edit versions | `./gradlew --version` recorded in PR #1 |
| Android SDK | compileSdk/targetSdk from the template (36 or newer); minSdk 29 | Builds |
| Python (Developer B, lead) | **3.12**, separate `lab/.venv` | `python --version` |
| adb | From Android SDK platform-tools | `adb devices` shows the Reno |

Library versions checked on 16–17 Dec 2026 (use these or newer stable): CameraX 1.7.0, OpenCV `org.opencv:opencv` 5.1.0, MediaPipe `tasks-vision` 1.4.0, Compose BOM 2026.12.00, kotlinx-serialization 1.13.0, ONNX Runtime Android 1.32.0, ML Kit text-recognition 16.0.1, ML Kit barcode-scanning 17.3.0. Put **all** of them in `gradle/libs.versions.toml` in PR #1 (see `06` §6), even if used later.

## 3. PR #1 — skeleton and contracts (Developer A, review: B + lead)
Contents, in this order:
1. New Android project in `android/` (Compose, package `com.aslishot`, single `app` module, arm64-v8a only).
2. All dependencies in the version catalog; manifest with **CAMERA only** (no INTERNET).
3. Empty packages from V4 §3 (`common`, `capture`, `segmentation`, `analysis`, `policy`, `evidence`, `lab`, `ui`, plus empty `forensics`, `identity`, `history`, `planner`, `sdk` marked NOT_STARTED).
4. Contracts from `05` §2: JSON schemas in `contracts/` and matching Kotlin data classes and interfaces in `common/`.
5. Stub analyzers that always return INCONCLUSIVE with reason `NOT_IMPLEMENTED`.
6. `config/thresholds.v4.dev.json` copied from V4 §7.1, `calibration_run_id: null`.
7. CI workflow (§5 below).
8. `README.md` with the feature status table (every V4 capability from §1.3, all NOT_STARTED).

Merge only when CI is green and the app opens on the Reno.

## 4. PR #2 — Python lab skeleton (Developer B, review: A + lead)
`lab/pyproject.toml`, `requirements.in` + locked `requirements.lock` (Python 3.12), `aslishot_lab/` modules from V4 §3 with the V4 reference functions **copied in deliberately** (not executed from Markdown), and pytest tests from V4 §14.2 for quality, light, tracking, geometry, policy and verify. Merge when `pytest` passes in CI.

## 5. Continuous integration (CI) — the main "error-free" guard
Historical full-project CI proposal. Current AI-engine CI is focused on hosted checks needed for portable Kotlin compilation and fixture parity; Devraj owns Android CI. The following are integration targets:
| Job | Runs | Must pass |
|---|---|---|
| Android | `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` | Yes |
| Python | `pip install -r lab/requirements.lock` then `pytest -q` in `lab/` | Yes |
| Guards | Fail if `android.permission.INTERNET` appears in the merged manifest; fail if any file > 10 MB is added; fail if `config/thresholds*.json` changes without a `calibration_run_id` | Yes |

CI cannot test the camera. Camera changes also need the device check in §6.

## 6. Device check before merging anything that touches capture
Run on the Reno, in airplane mode:
1. Fresh install of the debug APK.
2. Device check screen shows real values (no blanks or defaults).
3. Run 3 captures; press Cancel during the torch step once; leave the app during capture once.
4. **Torch must be off** after every path.
5. Export one Lab session and load it with the Python loader.
6. Write the result (pass/fail, phone OS version) in the PR description.

## 7. Known traps and how to avoid them
| Trap | Rule |
|---|---|
| Frame copy errors (row stride, pixel stride, crop, rotation) | One tested helper for Y-plane copy; unit test with synthetic strides; look at exported PNGs |
| Camera stalls | Close every `ImageProxy` in `finally`; no heavy work in the analysis callback |
| Torch left on | Turn off in `finally` with `NonCancellable`; test cancel and lifecycle stop |
| Assuming torch state from the schedule | Log command time, completion time and reported state (V4 §6.2) |
| Wrong coordinates | Store regions in analysis-frame upright coordinates; unit-test preview → analysis mapping |
| OpenCV not loaded | Initialise OpenCV once at app start and fail visibly if it does not load |
| Model file missing on device | Check assets and SHA-256 at start; show "model unavailable" instead of crashing |
| Keystore errors on some phones | Try StrongBox, fall back to TEE, record the actual level; never crash capture because signing failed (show "unsigned") |
| Sharing files | One FileProvider authority, read-only grant, only on Share |
| Threshold drift | Only B edits thresholds, only with a calibration run ID (CI guard) |
| Native libraries on newer phones | Android 15+ supports 16 KB memory pages; native libraries must be 16 KB aligned or they fail to load. Check the release APK with `zipalign -c -P 16 -v 4 app-release.apk` or Android Studio's APK Analyzer before the final on the iQOO 16 |
| Agent-made changes | Review every AI-generated diff; reject edits outside the author's folders (`06` §8) |

## 8. Definition of "error-free enough" for Round 2
- CI green on `main`.
- 30 consecutive captures on the Reno without a crash or a torch left on (V4 §16.1).
- Airplane-mode clean install works.
- Every outcome shown in the demo video is the app's real output.
- README status table is honest (V4 §18.1).
