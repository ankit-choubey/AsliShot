# 05 — How everything connects

This is the glue between `02-FRONTEND.md` (A), `03-BACKEND-ENGINE.md` (A + B) and `04-ML-AND-DATA.md` (B + lead). Freeze the contracts in §2 **first** (P0), so A and B can work in parallel without waiting for each other.

## 1. End-to-end flow
```
 USER          UI (Compose, A)           ENGINE (Kotlin)                         FILES / TOOLS
  │ tap New      │                          │                                       │
  ├────────────► Consent ─► Select ───────► CaptureOrchestrator (A)                 │
  │ tap object   │   Tap(x,y)              ├─► Segmenter (B) → object mask          │
  │ mark damage  │   ConfirmRegions        ├─► regions saved (analysis coords)      │
  │ Start        │                          ├─► CameraController (A): main.jpg       │
  │ hold still   │   CaptureState.Light     ├─► TorchController (A) + frames         │
  │ move ◄─/─►   │   CaptureState.Motion    ├─► SensorRecorder (A) + frames         │
  │              │   CaptureState.Analyze   ├─► CaptureSession (frozen)             │
  │              │                          ├─► Quality/Light/Geometry/Motion (B)   │
  │              │                          ├─► DecisionPolicy (B) → outcome        │
  │              │   Recovery(reason)? ◄────┤   (one retry max)                     │
  │              │                          ├─► PackageWriter + Signer (A) ───────► claims/<id>/ + manifest.sig
  │              │   Finished(receiptId) ◄──┤                                       │
  │ Share        │   Result ─► Review ─────► Verifier (A) ◄──────────────────────── zip
  │              │                          │                                       │
 TEAM            Lab: Record/Export ───────► SessionExporter (A) ──────────────────► exports/<session> ─► adb pull ─► Python lab (B)
                                                                                   replay / calibrate / verify / parity
```

## 2. Contracts to freeze on day 1 (PR #1, owner A, reviewed by B and lead)
| Contract | Where | Contents (field names from V4 §5) |
|---|---|---|
| `CaptureSession` | `contracts/session.schema.json` + `common/CaptureSession.kt` | session_id, claim_id, attempt, source, device, frame_size, main_photo, region_set, frames[], torch_events[], motion_request, gyro/accel paths, config_version |
| `Observation` | `contracts/observation.schema.json` + `common/Observation.kt` | id, kind, proposition, scope_region_id, state (SUPPORTED/CONTRADICTED/INCONCLUSIVE/NOT_APPLICABLE), metrics, units, reason_codes, depends_on, method_version |
| `Receipt` | `contracts/receipt.schema.json` + `common/Receipt.kt` | receipt_id, claim_id, outcome, observations, limitations, config hash, versions, signer_key_id |
| Thresholds | `contracts/thresholds.schema.json` + `config/thresholds.v4.dev.json` | V4 §7.1 keys |
| Engine interfaces | `common/EngineApi.kt` | Kotlin interfaces only: `Segmenter`, `QualityGate`, `LightAnalyzer`, `GeometryAnalyzer`, `MotionAnalyzer`, `DecisionPolicy`, `Signer`, `Verifier` |
| UI state | `common/CaptureState.kt` | States and events listed in `02-FRONTEND.md` §4 |

After PR #1 merges:
- A implements the capture side and **fake analyzer stubs** returning INCONCLUSIVE, so the UI can be finished end to end.
- B implements the real analyzers behind the same interfaces and swaps them in later with no UI change.
- Any change to a contract is its **own small PR**, reviewed by both developers, merged before code that uses it.

## 3. Threads (V4 §3.1)
| Work | Thread | Rule |
|---|---|---|
| Camera frames | CameraX analysis executor | Copy Y plane + timestamp, close the frame in `finally`, nothing else |
| Capture steps | One coroutine owned by `CaptureOrchestrator` | One session at a time; torch off and sensors stopped in `finally` with `NonCancellable` |
| Segmentation | Background dispatcher | Once per tap |
| Analysis + decision | `Dispatchers.Default`, after capture ends | Never during capture |
| Zip + signing + disk | `Dispatchers.IO` | Atomic writes |

## 4. Integration milestones (who merges what, and when)
Revised on 18 Dec 2026 for a build start on the morning of 18 Dec (see `08-BUILD-KICKOFF.md`).

| Milestone | Merged into `main` | Proof | Target (IST) |
|---|---|---|---|
| I0 | Skeleton + contracts + stubs + CI | App builds in CI and opens on the Reno | 18 Dec 13:00 |
| I1 | Device probe + raw session export | Real export loads in Python | 18 Dec 20:00 |
| I2 | Commissioning test + go/no-go plots from 15 sessions | Lead decides headline (see `01` §6) | 19 Dec 10:00 |
| I3 | Full capture flow with stub analyzers | Cancel always turns torch off | 19 Dec 13:00 |
| I4 | Real analyzers + policy | Parity on 5+ sessions | 19 Dec 20:00 |
| I5 | Package, signing, Review, verifier | Tamper demo works in app and Python | 19 Dec 23:00 |
| I6 | Thresholds frozen (10:00), test group run | Results CSV committed | 20 Dec 12:00 |
| Freeze | Only crash fixes after this | — | 20 Dec 14:00 (code) |
| I7 | Release APK, README status table, videos, deck | Links open in a private window | 20 Dec 18:00 |

## 5. Definition of done for any feature
- Builds with `assembleDebug` and existing unit tests pass.
- Runs on the Reno in airplane mode.
- No new warnings about torch left on; cancel path tested.
- Logs real values; no hard-coded outcomes, no fake camera data marked live (V4 rule 9).
- Updates the README status table: IMPLEMENTED_AND_TESTED, IMPLEMENTED_UNVALIDATED, BLOCKED or NOT_STARTED.

## 6. Final checklist before submission
- [ ] Real object, glossy-screen photo, print: each shown live in the demo video with its actual outcome
- [ ] Edited package fails in the app and in `verify.py`
- [ ] Test numbers in deck = results CSV
- [ ] README status table lists every V4 module honestly
- [ ] `THIRD_PARTY_NOTICES.md` complete
- [ ] No personal data, datasets or model files over 10 MB in Git
