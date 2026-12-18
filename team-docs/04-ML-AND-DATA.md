# 04 — AI, models and data

Owner: **Developer B** (models, calibration), with the **team lead** (data capture).

## 1. What "AI" is in AsliShot
| Part | Type | Trained by us? | Round 2 |
|---|---|---|---|
| Object outline from a tap | Pretrained MediaPipe Interactive Segmenter (`magic_touch.tflite`, 6.2 MB) | No | MUST |
| Point tracking, flat-surface fit | Classical computer vision (OpenCV: Shi-Tomasi, Lucas–Kanade, RANSAC homography) | No | MUST |
| Light response, motion agreement | Signal processing on our own measurements | No | MUST |
| Thresholds | Calibration on our own recorded sessions | Calibration only | MUST |
| AI-image score for imported photos | Pretrained Detectra ONNX (43.7 MB, MIT) via ONNX Runtime | No | **Off for decisions.** Audit: flagged only 2 of 10 AI product images. At most an "experimental" advisory number on imported photos, after everything else works |
| Barcode / text on labels | ML Kit bundled models | No | COULD |
| Guidance text | Local LLM (Gemma 4 E2B, ~2.6 GB) | No | WON'T in Round 2 (fixed templates instead) |
| Screen-photo classifier head | MobileNet transfer learning | Would need licensed data | WON'T |

**No custom neural-network training anywhere in Round 2.**

## 2. Why we do not need a screen/side-angle dataset
The decision comes from **measurements inside one session**: torch ON vs OFF frames, and the start vs end of the sideways move. A trained classifier would need thousands of labelled screen photos from many phones and displays; a measurement needs none. The side-angle views are captured live. Full explanation and the LLM question: `01-REALITY-CHECK.md` §4.

## 3. The data we create ourselves
### 3.1 Recording kit (team lead)
| Item | Examples |
|---|---|
| 3D objects with texture | Mug, bottle, shoe, toy, fruit, dented box, crushed carton |
| Flat or hard items | Flat box face, folded cloth, glossy phone case, black item |
| Displays | One **glossy** phone screen, one laptop screen (note matte or glossy) |
| Prints | Colour A4 prints of each object's photo |
| AI fakes for the demo | 3–5 "damaged" images made with a public image generator, clearly labelled as ours |

### 3.2 Session plan
| Stage | Sessions | Use | Required? |
|---|---|---|---|
| G0 Probe | 10 torch transitions × 2 lights on a matte card | Torch delay, exposure lock, fps | **Yes** |
| G0b Commissioning (audit §4 step 7) | 1 textured 3D object, 1 real flat printed package, 1 screen, 1 cancel, 1 poor light | Proves the live camera path produces real measurements; 15–30 min | **Yes** |
| G1 Go/no-go (by 19 Dec 10:00) | 5 objects × (real, glossy screen, print) = 15 | Does the physics separate anything on the Reno? | **Yes** |
| G2 Calibration group | 10 objects × (real, phone screen, laptop screen, print) × 2 lights = 80 | Choose thresholds | Recommended (minimum 40) |
| G3 Test group (after freeze) | 10 **different** objects, same grid = 80 | Report honest results once | Recommended (minimum 40) |

If G2/G3 are not done, thresholds stay DEVELOPMENT-only: the app shows measurements, never POSSIBLE_RECAPTURE, and the README says so.

Rules: split by object, never by frame; each object and all its presentations stay in one group; record every attempt including failures; two different people should capture.

### 3.3 Session manifest (one row per session)
`session_id, object_group, split, presentation (REAL/PHONE_SCREEN/LAPTOP_SCREEN/PRINT/VIDEO), screen_finish (GLOSSY/MATTE), lighting, operator, distance_cm_range, material, outcome, quality_state, light_state, geometry_state, motion_state, retries, duration_s, notes`.

### 3.4 Storage
Each session ≈ 28 MB of raw frames (V4 §4.3). 160 sessions ≈ 4.5 GB. Keep in `datasets/physical/` on a laptop, **never in Git** (gitignored). Commit only the manifest CSV and summary results.

## 4. Calibration procedure (Developer B)
1. Run `replay` on all calibration sessions → one feature row per session.
2. Plot each feature by presentation: light relative change and correlation; geometry median residual, normalised residual, inlier ratio; motion direction and timing.
3. Choose thresholds favouring **zero false "recapture" on real objects** (V4 §13.2). If a feature does not separate the groups, do not use it for decisions; leave it descriptive.
4. Write `config/thresholds.v4.r2.json` with `calibration_run_id`, sample counts and date. Freeze by **20 Dec 10:00 IST** (revised). Do not change a threshold because one public sample looked wrong (audit §2.2); change it only from our own calibration group.
5. Run the test group once. Report counts as in §5.

## 5. Metrics to report (from V4 §16.1, Round 2 subset)
| Metric | Definition |
|---|---|
| Screen flagged | POSSIBLE_RECAPTURE ÷ screen sessions (glossy and matte reported separately) |
| Real wrongly flagged | POSSIBLE_RECAPTURE ÷ real sessions (target 0) |
| Real passed | CHECKS_PASSED ÷ real sessions |
| Print not passed | not CHECKS_PASSED ÷ print sessions |
| Inconclusive rate | per presentation |
| Time to result | median and worst, seconds |
| Tamper caught | edited packages failing verification (must be all) |

Always give numerator and denominator. Zero errors in N sessions supports only "under about 3/N" (V4 §13.2).

## 6. Optional pretrained models (only after all MUST items work)
| Model | Get it | Check before use |
|---|---|---|
| Detectra v3 ONNX | `TensorFold/detectra-v1` on Hugging Face, pinned revision, SHA-256 | Third-party, uploaded Oct 2026, no recorded downloads: test on 20 images, check Android ONNX Runtime runs it, label score "advisory" |
| ML Kit barcode/text | Bundled Gradle artifacts | Works in airplane mode on a clean install |
| Gemma 4 E2B (final only) | `litert-community/gemma-4-E2B-it-litert-lm` | Ask mentor if a 2.6 GB pack is allowed on the iQOO 16; text guidance only |

## 7. Licences
List every model and library in `THIRD_PARTY_NOTICES.md` with licence and source URL. Do not commit model files larger than 10 MB; keep them out of Git and record name, URL, revision, SHA-256 in `models/manifest.json`.
