# 01 — Reality check of the V4 blueprint

Reviewed: `AsliShot_V4_Master_Implementation_Blueprint.md` (1,535 lines), on 17 December 2026.
Target device for Round 2: OPPO Reno 12 Pro (MediaTek Dimensity 7300-Energy, 12 GB RAM, Android 14).
Team: two developers (A — Android, B — vision/ML) plus the team lead (reviews, merges, testing, submission).
Deadline: 20 December 2026, 23:59 IST.

## 1. Verdict in one paragraph
The **core idea is buildable** on the Reno 12 Pro: camera, torch pattern, sideways move, light and geometry measurements, signed evidence, review screen. All of it uses ready-made libraries and needs **no AI training**. **The full V4 scope is not buildable by 20 December.** V4 describes about 20 modules plus a retailer SDK, a 750-image benchmark, a local language model, ARCore depth and optional transfer learning. The blueprint itself says not to claim a full production solution in 72 hours (§17). We must build a clearly marked **Round 2 cut** of V4 and report every other module honestly as "not started" (V4 rule 11 allows this).

## 2. What V4 contains, and whether we can build it by 20 Dec
Effort figures are V4's own estimates (§17) plus our judgement. "Yes" means buildable by our two developers in the time left, if nothing else slips.

| V4 area (section) | What it is | Needs data or training? | Buildable by 20 Dec? | Decision |
|---|---|---|---|---|
| Device probe (§6.1) | Reads camera level, clock source, torch delay, exposure lock | No | Yes | **MUST** |
| Camera capture + torch pattern + sensors (§6.2–6.5) | CameraX preview/analysis/photo, random 6-slot torch, gyro/accel | No | Yes, hardest Android part | **MUST** |
| Object selection (§6.4) | Tap → MediaPipe outline; manual box fallback | Pretrained 6.2 MB model | Yes | **MUST** |
| Claim box + reference box (§6.4) | User marks the damage and a nearby clean area | No | Yes (simple boxes) | **SHOULD** (this is V4's novelty) |
| Quality gate (§7.1) | Blur, glare, dark, points | No | Yes | **MUST** |
| Tracking + homography (§7.2) | OpenCV optical flow and RANSAC | No | Yes | **MUST** |
| Light Witness (§7.3) | Torch response per region | Calibration from our own captures | Yes | **MUST** (object-level), **SHOULD** (claim vs reference) |
| Geometry Witness (§7.4) | Flat vs 3D, local reference plane | Calibration from our own captures | Object-level yes; local reference is risky | **MUST** (object-level), **SHOULD** (local) |
| Motion check (§7.5) | Image motion vs requested direction and gyro | No | Yes | **MUST** |
| Damage Anchor (§7.6) | Keeps tracking the exact damage box | No | Partly (box follows tracked points) | **SHOULD** |
| ARCore depth (§7.6) | Extra depth sensor path | No | Risky; separate camera session | **WON'T** (Round 2) |
| Python lab + parity (§7.7, §14) | Replay recorded sessions, plots, calibration | Our own captures | Yes | **MUST** |
| AI-image detector, Detectra ONNX (§8.2) | Advisory score for imported photos | Pretrained 43.7 MB | Possible but low value; audit flagged only 2 of 10 AI product images | **COULD**, advisory only, never for decisions (see `07`) |
| Region crops, local edits, TruFor (§8.3) | Detector on crops, edit maps | Public datasets for evaluation | No | **WON'T** |
| Passive recapture screening (§8.4) | Moiré/FFT clues, optional trained head | Licensed recapture data | Clues only (no training) | **COULD** |
| Exact + near duplicates (§8.5) | SHA-256 and pHash | No | Yes, small | **COULD** |
| OCR / barcode (§8.6) | ML Kit, bundled | No | Yes, small | **COULD** |
| Earlier/later comparison (§8.7) | Needs merchant records | External data | No | **WON'T** |
| Evidence policy (§9.1) | V4 conservative decision table | No | Yes | **MUST** |
| Recovery planner (§9.2) | Up to 2 extra captures, deterministic | No | Simple version yes | **SHOULD** (one retry with reason) |
| Local LLM (§9.3) | Gemma 4 E2B, 2.6 GB, guidance text only | No | Not safely on this device by 20 Dec | **WON'T** (template text instead) |
| Package + signing + verifier (§10) | Zip, SHA-256, Keystore ECDSA, Python verifier | No | Yes | **MUST** |
| Retailer contract signing, SDK, mock host (§5.2, §11) | Signed request, AAR, callbacks | No | No | **WON'T** (use a fixed demo request) |
| Static 750-image benchmark (§12.3) | Public datasets, licences | Downloads + licence checks | No | **WON'T** |
| Physical calibration + held-out (§12.5) | 80–160 of our own sessions | Our own captures | Partly (aim 80) | **MUST** (scaled) |
| Transfer learning head (§13.3) | MobileNet head on recapture data | Licensed data | No | **WON'T** |
| Ablation A–E (§16.2) | Compare versions on same sessions | Our sessions | Small A/C/D comparison only | **SHOULD** |

## 3. Problems we will hit on the Reno 12 Pro
| # | Problem | Why it happens | What we do |
|---|---|---|---|
| P1 | Exposure lock may be ignored, so the camera "cancels" the torch brightening | MediaTek camera stacks vary; V4 §6.2 asks us to verify lock results | Device probe on day 1 logs actual AE/AWB state per frame; if lock fails, compare frames with equal exposure/ISO only |
| P2 | Torch takes 100–400 ms to settle | Torch command is asynchronous (V4 §6.2) | Measure delay in probe; make slots longer (300–600 ms) as V4 §6.3 allows |
| P3 | Camera clock may not match sensor clock | `SENSOR_INFO_TIMESTAMP_SOURCE` can be UNKNOWN | Probe it; if UNKNOWN, skip timing claims (V4 §7.5), keep direction check |
| P4 | Users turn the phone instead of moving it | Natural hand motion | Big arrow, progress bar, gyro rotation guard with "move sideways without turning" |
| P5 | **Matte laptop screens reflect the torch** | Anti-glare coating scatters light like paper | Never call "recapture" from light alone; needs flat geometry too (V4 §9.1 row 4); expect many INCONCLUSIVE on matte screens and say so |
| P6 | Glossy, black, textureless objects give few tracking points | Physics | Quality gate explains; pick test objects with texture; INCONCLUSIVE otherwise |
| P7 | YUV frame copy bugs (row stride, pixel stride, rotation) | Common CameraX mistake | Unit test the copy; save PNGs in Lab mode and look at them |
| P8 | APK size | OpenCV adds tens of MB | arm64-v8a only; report actual size |
| P9 | Three camera outputs at once may not be supported at our sizes | Camera hardware level (V4 §6.2) | Probe; if needed, take the full photo first and then rebind preview + analysis |
| P10 | Heat after many test runs | Camera + torch + CPU | Stop camera between sessions; 30-run stability test |

## 4. The dataset problem — your question answered
**Your worry:** "We do not have images of objects from side angles, or photos of laptop screens, so how will the app know a photo was taken of a laptop? And how will Qwen or a Llama-based offline model do it without data?"

### 4.1 The short answer
**Our detection does not use a trained model, so it does not need that dataset.** AsliShot does not look at one picture and guess "screen or real". It runs a small physical test on the spot and **compares the frames of the same session with each other**:

| Check | What it compares | Data needed |
|---|---|---|
| Light | The same object's brightness with torch ON vs OFF, inside one session | None. It is a measurement |
| Geometry | How points on the object move between the start and end of the sideways move. A flat screen moves as one plane; a real cup does not | None. It is geometry |
| Motion | Whether the image moved in the direction we randomly asked for, and in step with the gyroscope | None |

The side-angle views are **captured live** during the move, so we never need a library of side-angle photos.

### 4.2 What data we DO need, and how we make it ourselves
We need a small set of our **own recorded sessions** to choose the threshold numbers ("how big a brightness change counts as a response?") and to measure results honestly. This is calibration, not training. No public dataset can provide it, because public datasets are single photos without torch timing and gyroscope logs (V4 §12.1 says the same).

| Step | What | Time |
|---|---|---|
| 1 | Lab mode records a raw session: frames, torch log, gyro/accel, masks | Built by A on day 1 |
| 2 | Collect 20 objects (mug, bottle, shoe, toy, boxes, a dented box, cloth, glossy and matte items) | 30 min |
| 3 | For each object record: real object, its photo on a **glossy phone screen**, on a **laptop screen**, and a **printed photo** | ~1–2 min per session |
| 4 | Do it in two lights (room, window) | 20 × 4 × 2 = 160 sessions ≈ 3–5 hours for one person, less if split |
| 5 | Split by **object**: 10 objects to set thresholds, 10 different objects to test | — |
| 6 | B plots the numbers in Python and picks thresholds; then we freeze them and run the test group once | 1–2 hours |

If time is short, do 10 objects × 4 presentations × 1 light = 40 sessions for calibration and report the smaller test honestly.

### 4.3 Why not use Qwen, Llama or Gemma to decide "screen or real"
| Reason | Detail |
|---|---|
| Not what they are trained for | General vision-language models are not trained to spot recaptured screens. We found no benchmark showing reliable zero-shot screen-recapture detection; research on zero-shot fake detection covers AI-generated images, not photos of screens |
| It would need the dataset you don't have | To trust or tune an LLM's answer we would need exactly the labelled side-angle and screen data we lack |
| It is the weakest attack defence | Research (Chimera, USENIX Security 2025) shows single-image detectors can be fooled by carefully photographed screens. Our physical tests do not judge one image |
| It is heavy on this phone | A 2B-parameter vision model is 1.5–3 GB, loads slowly and heats a mid-range phone; HackTracker scores heat and performance in the final |
| Judges will ask "how accurate?" | We could not answer honestly in 3 days |

**Use of an LLM in our product:** only optional, later, for writing friendly guidance text from the measured results (V4 §9.3). Never for the decision.

### 4.4 If we still want a passive "screen photo" signal (optional, later)
| Option | Data | Training? | Round 2? |
|---|---|---|---|
| Moiré / pixel-grid clues via FFT (V4 §8.4) | None | No | COULD, as an advisory clue only |
| Public recapture datasets: NTU ROSE (2,000 real + 2,700 recaptured, ~17 GB, academic approval), ICL, MTurk | Download + licence approval | Yes, small head | No — approval time and non-commercial terms |
| Self-made frames from our sessions | Our videos | Yes, small head | No — frames from the same session are not independent, so results would be misleading |

## 5. If the light/geometry check fails on the Reno: can we still sell AsliShot?
Yes, but the pitch changes from "detects screens" to "**trusted evidence capture**". This is important because it removes the dataset question entirely.

| Attack | How common/easy | Defeated by | Needs the light/geometry check? |
|---|---|---|---|
| Upload an old or downloaded photo | Easy | Live capture only — no gallery upload | No |
| Edit a real photo with an AI tool after taking it (the viral egg-refund case) | Easy | Live capture + signature: any edit breaks it | No |
| Reuse a photo from another claim | Easy | SHA-256 / pHash duplicate check | No |
| Show an AI image on a screen and photograph it | Harder: needs a second device and a careful shot | Light + geometry checks; extra views shown to the reviewer | **Yes** |

So **the most common, cheapest attacks are blocked without any detector.** The physical checks add protection against the harder screen attack. This is also how existing companies sell: Truepic markets guided, authenticated capture to warranty teams, which shows businesses pay for trusted capture itself.

**Fallback pitch (if checks are weak):** "AsliShot makes a refund photo trustworthy: it can only be taken live in the app, it cannot be edited afterwards without detection, it cannot be reused, and the reviewer sees several real angles. Our experimental light and motion checks are shown with honest test numbers."

## 6. Recommendation
1. **Build the Round 2 cut** (all MUST items, then SHOULD) described in `03-BACKEND-ENGINE.md` and `02-FRONTEND.md`. Mark every other V4 module NOT_STARTED in a status table in the README.
2. **Do not use an LLM or any trained classifier for the screen decision.** A large dataset is **not required** (confirmed by the 17 Dec audit, see `07-AUDIT-UPDATES.md`). Minimum: the short commissioning test plus the 15-session go/no-go. Recommended if time allows: 40 calibration + 40 test sessions. Without frozen calibrated thresholds, the app never shows POSSIBLE_RECAPTURE; it reports the measurements and returns INCONCLUSIVE.
3. **Go/no-go on 19 Dec, 10:00 IST (revised):** after 15 sessions (5 objects × real/screen/print), check whether the light and geometry numbers separate real objects from **glossy** screens. If yes, keep the physical checks in the headline. If no, switch the headline to the fallback pitch above and keep the checks as "experimental" in Lab mode.
4. **Never claim more than the test sheet shows.** V4 already says this; judges reward honest numbers.

## 7. Sources
- V4 blueprint sections cited above.
- Detectra model card (MIT, 43.7 MB ONNX, no recorded downloads as of 17 Dec 2026): https://huggingface.co/TensorFold/detectra-v1
- ARCore supported devices (lists "Oppo Reno12 Pro 5G — Supports Depth API" and "Vivo iQOO 16 — Supports Depth API"): https://developers.google.com/ar/devices
- NTU ROSE recaptured images dataset (2,000 natural + 2,700 recaptured, ~17 GB): https://rose1.ntu.edu.sg/dataset/recapturedImages/
- Domain-generalised recapture identification (lists ROSE, ICL, MTurk datasets): https://arxiv.org/pdf/2407.17170
- SHIELD, zero-shot AI-edited image detection with vision-language models (NeurIPS 2025): https://neurips.cc/virtual/2025/128275
- Chimera, USENIX Security 2025: https://www.usenix.org/conference/usenixsecurity25/presentation/park
- Truepic consumer warranty: https://www.truepic.com/vision/consumer-product-warranty
- Camera timestamp source: https://developer.android.com/reference/android/hardware/camera2/CameraCharacteristics#SENSOR_INFO_TIMESTAMP_SOURCE
