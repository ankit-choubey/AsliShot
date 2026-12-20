# AsliShot Android app (Round 2)

Native Kotlin + Jetpack Compose app that runs Ankit's AI engine on the phone, fully offline.
Built on top of the engine. Model setup and AI details: [docs/AI_IN_THE_APP.md](../docs/AI_IN_THE_APP.md).

## Open and run on Windows (Android Studio)

1. Unzip the project and open the **`android`** folder in Android Studio (File → Open → `AsliShot/android`).
2. Let Gradle sync. It downloads the libraries the first time (internet needed on the laptop, not on the phone).
   - Gradle 8.13 and Android Gradle Plugin 8.11.1 come from the wrapper; Android Studio's bundled JDK (17 or 21) works.
   - If Android Studio offers to upgrade AGP or Kotlin, **decline**: the app and engine both use Kotlin 2.2.21.
3. Plug in the phone (Developer options → USB debugging on) and press **Run ▶** on the `app` configuration.
4. The segmentation model is optional for the build. If `app/src/main/assets/interactive_segmentation.task`
   is missing, the app still works and asks the user to draw a box around the item.
   To include it, from the `lab/` folder run:
   `python -m scripts.provision_models --destination ../android/app/src/main/assets`
   (Ankit's script downloads the pinned file and checks its SHA-256. The file is git-ignored.)

Command line (any OS): `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` (Windows: `gradlew.bat ...`).

## What the app does

| Screen | What happens |
|---|---|
| Home | Start an inspection, see saved evidence, open Device check or Lab tools |
| Before you start | Explains camera, torch, motion sensors and privacy; the torch test can be switched off |
| Capture | ~6 s: hold still (random 6-slot torch pattern), then slide the phone LEFT or RIGHT as the arrow says |
| Mark the photo | Tap the item (MediaPipe outline) or draw a box; draw a box on the damage; optionally on a clean area |
| Capture result | Ankit's engine runs on the phone; every measurement is shown as Measured / Not measured with the reason |
| Evidence | Signed package, integrity check, real extra views, share package and public key, delete |
| Device check | Real camera/sensor/engine facts (hardware level, clock source, torch, AE/AWB lock, model, signer) |
| Lab tools | Optional raw session export for the Python lab (frames, masks, sensors, `native-run.json`) |

The development config always gives **INCONCLUSIVE / "additional review recommended"**. That is Ankit's
policy-v1 until physical calibration is finished; the app never shows "fraud", "fake" or a percentage.

## Code map (`app/src/main/java/com/aslishot/app/`)

| Package | Owner role | Contents |
|---|---|---|
| `capture/` | Android | CameraX binding + Camera2 metadata, torch pattern, sensor recorder, capture timeline, YUV → upright Y, session assembly, region masks |
| `segmentation/` | Android | MediaPipe 1.4.0 InteractiveSegmenter runtime + model SHA-256 check |
| `evidence/` | Android | Keystore P-256 signer, signed ZIP packager, in-app verifier, 8-bit gray PNG writer, claim storage |
| `lab/` | Android | Raw session exporter matching `lab/aslishot_lab/io.py` |
| `ui/` | Android | Theme (teal/amber, Inter font), screens, view model, plain-language texts |
| engine | **Ankit** | `../engine-core/src/main/kotlin` and `../engine-core/opencv-adapter/src/main/kotlin`, compiled from source via `sourceSets` (not copied) |

Config and model manifest bytes are copied unchanged from `../config` and `../models` into the APK at build time.

## Added on 20 Dec 2026

Capture log (torch, tilt, turn, sensor files), an experimental verdict, an upload check, a return-request card
with an on-device AI complaint check, and a shareable case summary. 44 app unit tests and 16 engine tests
passed; the app was tried on an OPPO Reno 12 Pro. The debug APK is now about 400 MB with the detector model;
the language model is installed separately.

## Tests that were run (19 Dec 2026, Arch Linux, Android SDK 36)

| Check | Result |
|---|---|
| `assembleDebug` | BUILD SUCCESSFUL |
| Unit tests (`testDebugUnitTest`) | 12 / 12 passed: YUV rotation/stride/crop, PNG format, torch patterns, session validity, engine call, signed package, tamper detection, lab export |
| Android lint | 0 errors (remaining warnings are newer-version notices for pins that must match the engine) |
| Merged manifest | Only `CAMERA` (plus AndroidX's internal receiver permission); **no INTERNET** |
| 16 KB page alignment | All arm64 native libraries 16 KB aligned; `zipalign -c -P 16` passed |
| Ankit's Python verifier on an app-built package | `VALID_UNDER_SUPPLIED_KEY`; one changed byte → `PAYLOAD_HASH_MISMATCH` |
| Ankit's Python `probe-session` / `replay` on an app export | `VALID` / `SUCCESS`; session SHA-256 identical in Kotlin and Python |
| Ankit's Python test suite | 49 passed |

**Not tested then:** a real phone. The emulator has no real torch, so the light test
and physical measurements need the device. Use `reports/MINIMUM_PHONE_CAPTURE_GUIDE.md` for that.

## Verify a package on a laptop

1. In the app: Evidence → **Share evidence package** and **Share verification key**.
2. From `lab/`: `python -m aslishot_lab.cli verify --zip evidence.zip --trusted-key aslishot-public-key.pem`

## Known limits

- Demo signer: the key is created on the phone (StrongBox/TEE when available). Production trust needs a registered key and attestation.
- Regions are marked on the first captured frame (after capture), so the frames stay continuous for the engine.
- `screenOrientation="portrait"`; Android 16+ may still rotate on tablets. A rotation during capture cancels it safely.
- APK size: about 90 MB for a phone (arm64-v8a); the debug APK also includes x86_64 for the emulator.
