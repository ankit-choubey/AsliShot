# 07 — What the 17 Dec public-data audit changes

Source: `AsliShot_V4_Public_Data_Feasibility_Audit.md` (an addendum to V4, not a replacement). Reviewed 18 Dec 2026.

## 1. Bottom line
The audit **agrees with our plan**: keep the V4 core (Physical Witness: claim-local light and geometry tests, Damage Anchor, signed receipt), build it with **no custom training**, and do **not** depend on a large dataset. Public data can test single algorithms, but none of it contains what our checks need: a live random torch pattern, exposure and timing logs, synchronised frames, motion and masks from our phone.

**The original source (V4 master) and our Round 2 cut stay the same.** The audit adds safety rules and lowers the priority of the AI-image detector.

## 2. What the audit actually ran (reported by its author)
| Test | Result | What it means for us |
|---|---|---|
| V4 reference maths on synthetic data (light, geometry, planner, verifier) | All behaved as expected; verifier rejected 5 kinds of tampering | The reference functions are a sound starting point for `lab/` |
| Detectra AI-image model, 30 public images | Flagged **2 of 10** AI e-commerce product images, 4 of 5 general AI images, 0 of 5 real, 0 of 10 Amazon catalog photos | Weak on product images. **Not used for any decision** |
| FFT "moiré" score on 10 + 10 screen-recapture photos | Real and recaptured scores overlap | A single-photo texture clue cannot decide "screen" |
| pHash duplicate check on 40 JPEG/resized variants | 40/40 matched | Duplicate check is cheap and works; keep as COULD |
| ORB + homography on OpenCV sample images | A flat box gave 84.8% inliers, below V4's 95% "planar" gate | The starting thresholds are not trustworthy; they must be set from **our** sessions with in-session tracking, never adjusted from one public sample |
| Public multi-light photos | Large local brightness changes | Good sanity check for the light maths, not a torch session |

## 3. Changes applied to our team docs
| # | Change | Where |
|---|---|---|
| C1 | A large dataset is no longer required. Minimum is a 15–30 min **commissioning test** (3D object, real flat printed package, screen, cancel, poor light) plus the 15-session go/no-go | `01` §6, `04` §3.2 |
| C2 | **POSSIBLE_RECAPTURE stays switched off until thresholds are frozen from our own calibration group.** Before that, sessions show measurements and end INCONCLUSIVE with "presentation indicators observed; review recommended" | `01` §6, `03` §2 |
| C3 | **Within-session baselines:** light noise from OFF-vs-OFF slots of the same session; geometry error from a held-out part of the same clean reference area | `03` §2 |
| C4 | Detectra is **off for decisions**; at most an "experimental" number on imported photos after everything else works | `04` §1 |
| C5 | Thresholds change only from our calibration group, never because a public example looked wrong | `04` §4 |
| C6 | Schedule moved one step later because the build starts 18 Dec; code freeze and submission times unchanged | `05` §4, `08` |

## 4. Things to keep out of the product repository
| Item | Reason |
|---|---|
| Audit scripts in its §6 (they `exec` code blocks out of the Markdown) | Exploratory only, not product code. Re-implement properly in `lab/` with tests |
| ICCIT recapture images (`iamthejahid/recaptured-image-recognition`) | **No licence file** in the repository (checked 18 Dec 2026). Do not commit, train on or ship them |
| OpenFake | CC BY-NC (non-commercial) — research comparison only |
| Any downloaded dataset or model bytes | Gitignored; record source, revision and SHA-256 in a manifest instead |

## 5. Facts checked again on 18 Dec 2026
| Fact | Result |
|---|---|
| Detectra revision `2bbc3116…` | Matches the audit |
| ICCIT repository image counts | 481 original + 90 recapture, matches the audit; no licence file |
| AI e-commerce dataset | `JoyCN/ai-generated-ecommerce-images` exists (CC0); V4 names `rk34th/…`, which also exists (CC0) |
| Amazon Berkeley Objects | CC BY 4.0 (attribution required) |
| EPR parcel dataset paper | DOI resolves to MDPI *Sensors* 26(19):6036 |

The audit's detector scores and timings were **not re-run** here; they are the audit author's measurements on a Mac, not on the Reno.

## 6. Python version
The audit ran on Python 3.14 on a Mac. V4 §4.1 recommends 3.11 or 3.12 for reliable ML packages. **Team decision: everyone uses Python 3.12** for `lab/`, so results are the same on every laptop.
