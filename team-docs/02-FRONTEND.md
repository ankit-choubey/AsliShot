# 02 — Frontend (Android UI) — Round 2 cut

Owner: **Developer A**. Reviewer/merger: team lead.
Built in Kotlin with Jetpack Compose. Names follow V4 §3 (`ui/` package) and §11 (screens).
The UI never computes evidence. It shows state from the engine (see `03-BACKEND-ENGINE.md`) and sends user actions to it.

## 1. Screens for Round 2
| # | Screen | MUST/SHOULD | Purpose | Main elements |
|---|---|---|---|---|
| S1 | Home | MUST | Start or review | "New claim", "Review a claim", list of saved receipts, hidden "Lab" (long-press logo) |
| S2 | Consent | MUST | Explain camera, torch, sensors, local storage | Short text, "Continue", "Skip torch" toggle, "Submit without camera" link (manual route) |
| S3 | Select | MUST | Choose what is being claimed | Live preview; tap object → outline; "Mark damage" box; "Mark clean area" box (SHOULD); "Confirm" |
| S4 | Capture | MUST | Run the physical test | Step bar (Photo → Light → Move → Check); "Hold still"; big LEFT/RIGHT arrow; progress from valid frames; Cancel |
| S5 | Recovery | SHOULD | One retry with a reason | Reason in plain words ("Too much glare — tilt the phone slightly"); "Try again", "Submit anyway" |
| S6 | Result | MUST | Customer outcome | Neutral outcome text (below); thumbnails of real views; "Share evidence"; "Done" |
| S7 | Review | MUST | Reviewer view | Original photo + outlines; swipe real views; per-check list (state + reason + key numbers); integrity line; limitations |
| S8 | Lab | MUST (team only) | Debug and data capture | Live ROI brightness vs torch graph; point count; motion arrow; "Record raw session"; "Export"; active thresholds version |
| S9 | Device check | MUST | Day-1 probe | Hardware level, timestamp source, torch delay p50/p95, AE/AWB lock result, analysis fps, sensor rates, Keystore level |
| S10 | Settings | COULD | Privacy | Delete all data, language (English; Hindi COULD) |

Not in Round 2 (V4 §11, keep as "planned" in README): Claim details with merchant contract, import flow UI (COULD if B adds the passive detector), SDK launcher.

## 2. Customer wording (V4 §9.1)
| Outcome | Text shown |
|---|---|
| CHECKS_PASSED | "Selected evidence checks completed." |
| POSSIBLE_RECAPTURE | "Additional review recommended." |
| INCONCLUSIVE | "We could not collect enough evidence. You can still submit." |

Never show "fraud", "fake", "cheating" or a percentage.

## 3. Navigation
```
Home ─► Consent ─► Select ─► Capture ─► (Recovery ─► Capture)? ─► Result ─► Review
  │                                                               │
  ├─► Review (pick saved receipt) ◄───────────────────────────────┘
  ├─► Lab (long-press)
  └─► Device check (from Lab)
```
Back from Capture cancels the session (engine turns torch off). Rotation is locked to portrait for Capture to keep coordinates simple.

## 4. State handling
- One `CaptureViewModel` observes the engine's `CaptureState` (V4 §5.5 state machine) as a `StateFlow`.
- The screen renders only from state: `Preview`, `Selecting`, `MainCapture`, `LightPose`, `MotionPrompt(direction)`, `Analyzing`, `Recovery(reason)`, `Finished(receiptId)`, `Cancelled(reason)`, `Error(reason)`.
- User actions are events sent to the engine: `Tap(x, y)`, `ConfirmRegions`, `Start`, `Cancel`, `Retry`, `SubmitAnyway`, `SkipTorch`.
- Lifecycle: on `ON_STOP`, send `Cancel`. On return, show Home or the finished receipt, never a half session (V4 §5.5).

## 5. Coordinates (common bug source)
- The preview (`PreviewView`) is scaled and cropped; the analysis frame is 640 × 480; the photo is full size.
- A tap on screen must be converted: screen → preview → analysis frame using the transforms CameraX provides (`PreviewView` output transform / coordinate transform utilities). Store all regions in **analysis-frame upright coordinates** (V4 §5.1).
- Unit-test the mapping for portrait, letterbox and crop before trusting it.

## 6. Review screen details
| Section | Shows | Source |
|---|---|---|
| Header | Outcome, date, device, app/config version | `receipt.json` |
| Images | Original `main.jpg`, then each `views/view_*.jpg`; outlines of object, damage and reference boxes | package files + `regions/*.png` |
| Checks | Quality, Light (object, damage, reference), Geometry, Motion: state + one-line reason + 2–3 numbers with units | `signals/*.json` |
| Integrity | "Signature valid under this app's key" or "Files changed after capture" | Verifier result |
| Limitations | Fixed text from receipt, e.g. "Cannot show how or when damage happened" | `receipt.json` |
| Show measurements | Toggle for raw numbers and the light graph | `signals/*.json` |

## 7. Accessibility and style
Large text and buttons, high contrast, one instruction at a time, content descriptions on every icon, no flashing UI other than the torch itself. English first; Hindi strings only if time remains.

## 8. Frontend task list (Developer A)
| ID | Task | Depends on | Done when |
|---|---|---|---|
| FE1 | Compose app shell, theme, navigation, empty screens | P0 skeleton | App opens all screens |
| FE2 | Device check screen bound to `DeviceProbe` | BE1 | Shows real values on the Reno |
| FE3 | Select screen: preview, tap → outline, damage/reference boxes, confirm | BE2, BE6 | Regions saved in analysis coordinates; mapping tests pass |
| FE4 | Capture screen bound to `CaptureState` | BE3 | Full flow runs; cancel turns torch off |
| FE5 | Result screen | BE8 | Correct text per outcome; share opens Android share sheet |
| FE6 | Review screen | BE9 | Opens own and shared packages; shows tamper failure |
| FE7 | Lab screen: live graph, record, export | BE4 | Export folder pulls via `adb` and loads in Python |
| FE8 | Recovery screen | BE7 | One retry with reason |
| FE9 | Polish: strings, accessibility, icons | All | Checklist in `05-INTEGRATION.md` passes |
