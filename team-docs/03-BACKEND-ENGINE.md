# 03 — "Backend": on-device engine, evidence and the Python lab

**Important:** AsliShot has **no server** in Round 2. The offline build has no INTERNET permission (V4 rule 4). "Backend" here means:
1. the **on-device engine** (Kotlin, inside the app): capture control, analysis, decision, evidence;
2. the **off-device tools** (Python on a laptop): replay, calibration, independent verification.

Owners: Developer A for capture and evidence; Developer B for analysis, decision and the Python lab.

## 1. Engine modules (Kotlin packages from V4 §3)
| ID | Package / component | Owner | Input | Output | Failure behaviour |
|---|---|---|---|---|---|
| BE1 | `lab/DeviceProbe` | A | Context, camera | `CapabilityProfile` | Unknown per feature, never assumed |
| BE2 | `capture/CameraController` | A | Lifecycle | Preview, 640×480 Y frames with timestamps and metadata, full JPEG | Error state with reason |
| BE3 | `capture/CaptureOrchestrator` | A | User events, `ClaimRequest` (fixed demo request) | `CaptureSession` | CANCELLED / partial with reason; torch off in `finally` |
| BE3a | `capture/TorchController` | A | Random 6-slot pattern | Torch event log (sent, completed, reported state) | Timeout → torch UNAVAILABLE |
| BE3b | `capture/SensorRecorder` | A | Gyro, linear accel | CSV-style sample lists | Missing sensor → motion NOT_MEASURABLE |
| BE4 | `lab/SessionExporter` | A | `CaptureSession` | Folder: PNG Y frames, `session.json`, sensor CSVs, masks | Never marks replay as live |
| BE5 | `analysis/QualityGate` | B | Frames + regions | `QualityMetrics` per region | Reason codes |
| BE6 | `segmentation/Segmenter` | B | RGB frame + tap point | Object mask; manual box fallback | Unconfirmed → unavailable |
| BE7 | `policy/RecoveryAdvice` | B | Failed checks | One allowed action + reason (V4 §9.2 enum) | None → finish |
| BE8a | `analysis/LightAnalyzer` | B | Stable slot frames, torch log, regions | `LightObservation` per region | INCONCLUSIVE on weak/invalid |
| BE8b | `analysis/GeometryAnalyzer` | B | Tracked points, regions, gyro | `GeometryObservation` | INCONCLUSIVE if rotation-only or too few points |
| BE8c | `analysis/MotionAnalyzer` | B | Flow, gyro/accel, requested direction | `MotionObservation` | NOT_MEASURABLE |
| BE8d | `policy/DecisionPolicy` | B | All observations | Outcome + reasons (V4 §9.1 table) | INCONCLUSIVE by default |
| BE9 | `evidence/PackageWriter`, `Signer`, `Verifier` | A | Session, observations, outcome | Signed `evidence.zip` (V4 §10.1, reduced file list) | Unsigned is shown as unsigned |
| BE10 | `history/DuplicateIndex` | B | Original bytes | SHA-256 + pHash candidates | No history → NOT_MEASURED (COULD) |
| BE11 | `identity/LabelReader` | A | Label photo | ML Kit barcode/text fields | UNKNOWN (COULD) |

`forensics/` (Detectra), `planner/` LLM, `sdk/`, ARCore and contract signing are **not built in Round 2**; create the empty packages only if needed and list them as NOT_STARTED.

## 2. The decision policy (Round 2 version of V4 §9.1)
Apply top to bottom; first match wins. Every outcome comes with reasons.

| # | Condition | Outcome |
|---|---|---|
| 1 | Package or signature invalid | INCONCLUSIVE + integrity failure shown separately |
| 2 | Damage region not confirmed, or main photo not linked to the session | INCONCLUSIVE (offer retake) |
| 3 | Quality failed for the damage region after the one retry | INCONCLUSIVE |
| 4 | Geometry FLAT (with enough sideways motion) **and** light LOW_EFFECT_VALID (with good signal opportunity) **and** thresholds come from a frozen calibration | POSSIBLE_RECAPTURE (manual review only) |
| 5 | Light RESPONDS in damage region **and** geometry NON_PLANAR or local deviation measured **and** motion MATCHES **and** quality valid | CHECKS_PASSED (for these checks only) |
| 6 | Flat geometry with light response (print or real flat item) | INCONCLUSIVE |
| 7 | Torch unavailable/skipped, motion not measurable, no reference, or anything missing | INCONCLUSIVE |

There is **no pass when torch is unavailable** (V4 removed that row). A background response never supports the damage region.

**Until thresholds are frozen from our own calibration group, row 4 is switched off:** the session ends as INCONCLUSIVE with the reason "presentation indicators observed; review recommended" (17 Dec audit §1, §4).

**Within-session baselines (audit §4 steps 3–4):**
- Light: estimate noise from the OFF slots of the same session (OFF vs OFF), and report the ON/OFF change relative to that noise.
- Geometry: fit the plane on part of the clean reference area and measure the error on the held-out part of the same reference; compare the damage area against that, not against a fixed global number.
- These make each session its own control, so no external dataset is needed. Thresholds on top of them still need our calibration.

## 3. Configuration
- One file `config/thresholds.v4.dev.json` with the values from V4 §7.1 as starting points.
- Loaded by both Kotlin and Python. Its SHA-256 goes into every receipt.
- Only B changes it, only from a calibration run, with the run ID written in `calibration_run_id`.

## 4. Storage layout on the phone (app-private)
```
files/
  claims/<claim_id>/
    session.json            (engine record)
    main.jpg                (exact original bytes)
    views/view_01.jpg …
    regions/object.png, claim.png, reference.png
    signals/torch_events.json, light_metrics.json, geometry_metrics.json, motion_metrics.json
    receipt.json
    manifest.json, manifest.sig
  exports/<session_id>/      (Lab raw sessions for adb pull)
```
Zip for sharing is created on demand from `claims/<claim_id>/` and shared through FileProvider.

## 5. Signing (V4 §10.1, Round 2 scope)
- EC P-256 key in Android Keystore, try StrongBox, record the security level honestly.
- `manifest.json` lists every file with size and SHA-256; sign the **exact bytes** of `manifest.json` with SHA256withECDSA.
- Key ID = SHA-256 of the public key; export the public key in the package and in the app ("Copy public key") so the Python verifier can be given it as the trusted key.
- Offline demo key is a **demo signer**; the README says trust needs a registered key in production.

## 6. Python lab (Developer B) — `lab/aslishot_lab/`
Use V4 §7, §10.2 and §14 reference functions as the starting point.

| ID | Module | Job | Done when |
|---|---|---|---|
| PY1 | `schema.py`, `io.py` | Load exported sessions, validate fields | Loads a real Reno export |
| PY2 | `quality.py`, `tracking.py` | V4 §7.1–7.2 | Unit tests pass |
| PY3 | `light.py` | Per-region torch response (V4 §7.3) | Plots ON/OFF vs brightness on real sessions |
| PY4 | `geometry.py`, `motion.py` | V4 §7.4–7.5 | Residuals and direction on real sessions |
| PY5 | `policy.py` | Same table as §2 above | Truth-table tests pass |
| PY6 | `calibration.py`, `metrics.py` | Choose thresholds on calibration group; report test group | Frozen config + results CSV |
| PY7 | `verify.py` | Independent zip/signature verifier (V4 §10.2) | Valid package passes, one changed byte fails |
| PY8 | `cli.py` | `replay`, `calibrate`, `eval-physical`, `verify`, `parity` (V4 §14.1) | Commands write `run.json` |

## 7. Parity (V4 §7.7)
Kotlin and Python must give the **same states** on at least 10 exported real sessions with the same config. Tolerances: correlation ±0.01, residual ±0.2 px, relative change ±0.01. Mismatch → check strides, rotation and versions; never edit thresholds to hide it.
