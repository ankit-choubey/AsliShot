# Public-data validation and acquisition strategy

Public data is suitable for independently exercising numerical components and the exact pretrained segmenter. A static dataset cannot produce new randomized LED challenges or actual camera/IMU timestamps. We will not fabricate them or treat repeated pairs as live capture. No model training, no policy threshold changes, no raw datasets or images committed. All downloads and inference are in capped private free Kaggle CPU; deliver sanitized measurements and source identifiers.

| Check | Best practical public source(s) for current scope | What can be validated / limits |
|---|---|---|
| MagicTouch segmentation/manual ROI | COCO 2017 validation masks, product-like categories; Oxford-IIIT Pet trimaps as secondary out-of-domain | Actual pinned MagicTouch mask overlap/foreground component from a predetermined foreground click. COCO masks are segmentation annotations, not damage labels. COCO individual CC BY image subset only; annotation CC BY 4.0. Pet dataset has limited product relevance. |
| Quality blur/exposure/glare | COCO object masks with known blur, dark and clipped perturbations; LIVE/IQA datasets if subjective quality needed | Known perturbation response inside object. Synthetic distortions of actual photos do not establish sensor-specific thresholds. |
| Tracking and original link | Middlebury public optical flow set (public training GT); HPatches viewpoint sequences with homography GT; controlled warp of actual COCO object images | Track endpoint error/retention and homography on known transforms, stable vs rejected matches. No actual JPEG/CameraX linkage. |
| Geometry | HPatches for planar homography; Middlebury stereo with disparity and illumination; controlled image warps | Actual track correspondence and plane/deviation math. Stereo baseline or turntable is not a phone sideways prompt; no damage inference. |
| Light Witness | Middlebury 2005/2006 multi-illumination fixed views with recorded exposure; DiLiGenT calibrated directional lighting/normal benchmark as secondary | Real relative brightness differences, material dependence and clipping. Repeating two images as slots is explicitly proxy; cannot validate randomized torch response, timing, drift, repeatability or material/presentation prediction. |
| Motion / IMU | TUM VI calibrated hardware-synchronized camera+IMU, motion-capture trajectory; actual prompted direction and phone timebase remain unavailable | Sensor numerical methods on physical logs if accessible, but not app prompts or CameraX clocks. Use existing deterministic timing/rotation fixtures for current scope, and actual recorder for target-phone opportunity. |
| Evidence policy / adaptive recovery / signer and verifier | Deterministic structured scenarios and ephemeral signed ZIPs | No real images required for policy truth tables and tamper tests. Actual Android Keystore and package path require app. |
| Passive synthetic, edit, screen/print classifier | Deferred; audit reports poor product detector recall and overlapping moiré | No additional classifier or training on critical path. Existing static recapture data cannot replace active session truth. |

## Sources and rights

- COCO official documentation and terms: https://cocodataset.org/dataset/termsofuse.htm and https://cocodataset.org/dataset/detection-2017.htm . Official annotations CC BY 4.0; Flickr image rights separate. Use only metadata-identified license ID 4 (CC BY 2.0), record original source URL and IDs, no image redistribution. Pinned mirror https://huggingface.co/datasets/merve/coco/tree/9e50abcdc1361852f34841af4939cbcd2d37c92f ; mirror not a new grant of image rights. Exclude annotated person scenes and use small object categories; no private/customer images. Results are illustrative small sample, not independent model-generalization guarantee (training overlap unknown).
- Middlebury optical flow: https://vision.middlebury.edu/flow/data/ and Baker et al., IJCV 2011, https://vision.middlebury.edu/flow/ . Provided public GT for research; cite author, no raw redistribution. Middlebury stereo: https://vision.middlebury.edu/stereo/data/ and https://vision.middlebury.edu/stereo/data/scenes2006/ . Dataset makers explicitly provide use/publication rights with citation; recorded exposure and changing illuminations useful for diagnostics.
- HPatches: https://github.com/hpatches/hpatches-dataset ; 1.3GB full sequences, cite source scene contributors; bulk archive deferred when smaller known-warp and public-flow tests meet diagnostic goal.
- DiLiGenT: https://sites.google.com/site/photometricstereodata/single ; research benchmark, 850MB, not a phone torch challenge. Defer bulk download pending necessity/rights.
- TUM VI: https://arxiv.org/abs/1804.06120 and https://cvg.cit.tum.de/data/datasets/visual-inertial-dataset ; hardware synchronized camera/IMU, different sensor setup. No on-device linear-acceleration or prompted left/right label inferred. Large archive deferred pending actual need, use real phone data for relevant gate.

## Executable benchmark

`lab/scripts/public_benchmark.py` is the exact private CPU runner. It retrieves reviewed public engine commit, metadata and bounded selected licensed public images, pins MagicTouch runtime 1.4.0, reports exact downloads/hashes and per-image failures. Target 24 COCO product-like masks, with known warp and illumination perturbations and actual Middlebury ground truth/paired lighting where accessible. No accuracy claim without actual run evidence; report dataset failures and abstentions. The run may show weak results, which are preserved. Do not tune deployed thresholds from these diagnostics.

See `MINIMUM_PHONE_CAPTURE_GUIDE.md` for the minimal real operator procedure. All G2/G3 and final device requirements are preserved if a validated physical conclusion is requested.

## Actual private Kaggle results

Kernel `theankitchoubey/aslishot-public-diagnostic`, free CPU, private, no input datasets uploaded. Version 1 ran with Python 3.13.18, NumPy 2.1.3, OpenCV 4.14.0; target 24, 13 eligible COCO images across bottle/bowl/cup/laptop/suitcase after license/area/person-annotation filtering. Verified exact MagicTouch model SHA and ran MediaPipe 1.4.0. 13/13 known blur checks decreased Laplacian variance, dark/clipped tests returned fraction 1, controlled +24 Y-code response measured exactly in all 13. 2,501/2,636 known warp points retained; mean scene EPE 0.1495 px, homography found 13/13. Segmentation mean IoU .7532, median .9046, minimum .3371, 10/13 IoU≥.5 and 7/13≥.75. Some outlines are weak: user confirmation/manual fallback is essential. These are not app-domain accuracy claims. Five actual Middlebury illumination pairs yielded median Y deltas +28,+58,-17,+30,+22; Cloth3 differed in exposure, so compare descriptively only. Repetition of the pair is a simulated slot sequence; inferred repeat correlation/noise are synthetic, no valid torch timing. Middlebury flow v1 URL failed 404; corrected exact official archive links in v2.

Version 2, 8 public Middlebury GT flow pairs: 2,983/3,053 eligible points retained (97.71%), 2,804/2,983 retained points within 2 px (94.00%); weighted mean endpoint error 0.5519 px. Remaining 70 lost points, 179 retained >2px, explicitly counted. Results on public images not guaranteed phone motion.

Exact result files: `public-diagnostic-v1.json` SHA-256 `874091d059a4495fef2f6d832fb115c0a2c4b0faef7a933af51adef938e98d16`, `public-diagnostic-v2-flow.json` SHA-256 `99bc463fbce105069618f51e6b431bf5fc6238284edc8ea569cb016942253ba4`. Version 3 completed with exact NumPy 2.2.6 and OpenCV 4.12.0 reference versions (Kaggle Python 3.13.18). 31 eligible/36 target images across 13 categories, all 31 ran successfully. 31/31 controlled blur responses decreased; 31/31 +24 code light perturbations measured exactly; 4,454/4,600 known warp points retained, 31/31 homographies estimated, mean scene endpoint error 0.1035 px. MagicTouch mean IoU 0.7459, median 0.8610, 24/31 ≥0.5 and 20/31 ≥0.75. This confirms meaningful segmentation variability; confirm or manually correct every mask. Eight Middlebury public flow cases reproduced 2,983/3,053 retained and 2,804/2,983 within 2 px at the reference OpenCV version. Real multi-light pair diagnostic repeated. No errors; elapsed 126.38s total, not device inference latency. Exact result `public-diagnostic-v3-pinned.json` SHA-256 `8dbdab80dd32767e9cca50643a8a1a223a5a6caef64adc36adf8afbcd5a560d0`. V1 and v3 overlap in source images; do not pool counts as independent. No calibration threshold changed; physical verification gates remain open.

## No-recording phase (18 December 2026)

Ankit confirmed recording is currently prohibited by the event. Continue with existing public-data diagnostics and explicit replay fixtures; postpone physical gates until Devraj is permitted to operate the integrated app. No dataset found that provides the combined V4 capture procedure (selected claim/reference ROI, original exposure linkage, randomized phone torch commands and stable observed states, prompted translation, same-device synchronized inertial data, and physical ground truth).

Additional primary-source candidates, inspected for applicability:

| Source | Real signals | Limitation for V4 |
|---|---|---|
| [ADVIO](https://github.com/AaltoVision/ADVIO) | Smartphone video, accelerometer/gyroscope and reference trajectory | No controlled V4 torch or labelled damage; sensor semantics and timebase must be mapped from actual documentation. |
| [TUM VI](https://arxiv.org/abs/1804.06120) | Hardware-synchronized camera/IMU, calibrated camera response, reference pose | Research sensor rig; lacks phone-specific torch and damage label. |
| [Scoop](https://www.usenix.org/conference/usenixsecurity25/presentation/liu-yuxin) | 78 recapture scenarios captured on phones with depth sensors | Uses actual ToF depth; RGB/depth data cannot establish V4 active illumination/motion checks. |
| [MVTec 3D-AD](https://www.mvtec.com/research-teaching/datasets/mvtec-3d-ad) | More than 4,000 industrial 3D scans, annotated anomalies and defect-free objects | Industrial depth scanner, no V4 active capture; CC BY-NC-SA 4.0 and download form. Research candidate only, no redistribution or download in this iteration. |
| [MSDD](https://www.nature.com/articles/s41597-025-04454-6) | Metal defects, including dents, acquired under multi-angle strobe illumination | Different optics and illumination geometry; meaningful labelled defect benchmark for its own modality, cannot calibrate smartphone torch or infer dent causation from V4 residuals. |

These additional sources were researched, not executed. The executed Kaggle results above remain the real-image evidence. Combining unrelated sensor recordings with real photos would destroy physical synchronization; such a combination could only be a labelled simulation. The existing app-independent engine will compute measurements from the actual Android input once available.

### Full-session controlled regression without recording

Generate both known-geometry scenarios from the lab directory:

```sh
.venv/bin/python -m scripts.create_motion_fixture --scenario planar --out ../runs/motion-planar
.venv/bin/python -m scripts.create_motion_fixture --scenario recessed --out ../runs/motion-recessed
.venv/bin/python -m aslishot_lab.cli replay --session ../runs/motion-planar --config ../config/thresholds.v4.dev.json --out ../runs/motion-planar-result
.venv/bin/python -m aslishot_lab.cli replay --session ../runs/motion-recessed --config ../config/thresholds.v4.dev.json --out ../runs/motion-recessed-result
```

Each replay has actual generated image pixels, 13 original/torch frames, nine motion frames, synthetic zero-rotation gyro samples, explicit claim/reference/object masks, and exact session schema. The same seeded texture and light change are used for both. The known reference displacement is 24 px; the claim displacement is 24 px or 18 px respectively. A two-depth warp is a simplified numerical example, not a realistic photometric model of a dent. No accelerometer recording is provided; timing abstains. The per-session provenance sidecar is marked SYNTHETIC_FIXTURE.

Actual local pinned Python evaluation:

| Measurement | Planar control | Recessed control |
|---|---:|---:|
| Claim track retention | 1.0 | 1.0 |
| Claim light delta (Y code) | 24.0 | 24.0 |
| Reference median flow (px) | 23.9997 | 24.0001 |
| Claim median flow (px) | 23.9998 | 17.9989 |
| Held-out reference median residual (px) | 0.0016 | 0.0019 |
| Claim minus reference residual (px) | 0.0034 | 5.9988 |
| Motion timing | INCONCLUSIVE | INCONCLUSIVE |
| Policy outcome | INCONCLUSIVE | INCONCLUSIVE |

Both assertions pass within 1 px of analytically known residual difference. This exercises the whole reference-session path from pixels and gyro through tracking, light, prompted movement and held-out reference geometry. It does not demonstrate real defect sensitivity/specificity, target-device calibration, randomized live response, or real sensor accuracy. The hosted desktop Kotlin test consumes the same generated files and checks the expected residual independently; its result must be confirmed from CI.

Devraj can use the replay as a non-camera integration smoke test where event rules allow replay. Keep source REPLAY_LAB and visible demo provenance. For actual judge captures, use the live producer and the same engine, with the observed sensor data, original linkage, quality checks and independent evidence signing; missing signals produce inconclusive measurements. No precomputed physical output or thresholds are supplied. Manual recordings by Ankit are deferred.

### Real stereo geometry diagnostic (private Kaggle v4–v6)

The official Middlebury 2006 third-size stereo images have paired disparity ground truth. v4 aggregate archive download returned HTTP 403, zero evaluated scenes. v5 per-scene files succeeded (eight scenes, six oracle-selected pairs of textured approximately constant-depth patches, two scenes without comparable patch pairs). Reference/claim region selection uses published ground truth for this diagnostic; a phone app cannot access that oracle. v6 uses the intervening recorded views (1–5), exercising sequential tracking as in V4, and compares the estimated local residual with the corresponding ground-truth flow on the retained points. Downloads: 10,633,827 bytes in 57 files including pinned source archive, exact SHA recorded in JSON. NumPy 2.2.6, OpenCV 4.12.0, Python 3.13.18. Direct two-view tracking retained 488/563 eligible corners, 395/488 within 2 px. Sequential tracking retained 549/563, 528/549 within 2 px. Six of eight scenes produced sequential local geometry measurements; two lacked comparable patches. Absolute sequential residual-delta error against published disparity on matched points ranged 1.23–7.55 px (mean 3.79 px; 2/6 within 2 px). This exposes a real extrapolation sensitivity even when point tracking is accurate. These are real stereo data, not smartphone defects or V4 physical calibration.

Corrective work: geometry-comparison-v2 refits the reference on two additional disjoint-heldout partitions and rejects an unstable projected claim-region position using the existing 2 px development reprojection tolerance. It still validates the original held-out reference and retains its descriptive metrics on abstention. The output reason is REFERENCE_PROJECTION_UNSTABLE. This is a numerical robustness gate, not a new calibrated damage cutoff. Repeat the same real-data diagnostic using updated source before judging its effect. Existing planar and recessed known-geometry sessions and the new noisy reference/distant claim regression pass locally. Hosted native validation pending.

Exact raw numerical reports: `public-diagnostic-v4-stereo-failure.json`, `public-diagnostic-v5-stereo.json`, `public-diagnostic-v6-sequential-stereo.json`. All preserve the failed/no-comparable cases. v6 SHA-256 `8207797f1622a5fb5a460c51ff8beb0776f05bbb60504cf0ee31deb5b4a74b8b`.

### Guarded real stereo repeat (Kaggle v7–v8)

v7 repeats the largest-disparity patch selection using exact source 6c7b06a075165a26200ba3eb728540614107fe98. All six estimated local comparisons returned REFERENCE_PROJECTION_UNSTABLE; two of eight scenes had no comparable patches as before. Four ground-truth-only fits also failed stability, illustrating that quantization and reference extrapolation are real limitations. No output was forced. v8 changes only the diagnostic region selection to the closest available nonoverlapping patch pair (centers 96 px apart in all six eligible scenes), selecting largest disparity difference only to break ties. Four of six returned supported local measurements, with absolute errors 0.069, 0.191, 0.172 and 0.615 px versus disparity-derived residuals on the same points (mean 0.262 px). Rocks1 and Wood1 abstained due projection instability. Monopoly and Plastic remained without valid patch pairs. The denominator is all eight selected scenes, four measurable/accurate numerical cases and four unavailable. Both use oracle-informed patch eligibility and real stereo, not a blind dent classification benchmark. Nearby well-textured comparable references materially improve measurement utility in this diagnostic, and unsuitable geometry still abstains. No policy calibration or threshold optimization was performed.

Exact files: `public-diagnostic-v7-guarded-stereo.json` SHA-256 `0fcc8de02d254b6ae4bafab5f6b66776205a4e6051360b25caf4f517177e1d45`, `public-diagnostic-v8-nearby-stereo.json` SHA-256 `ff45897ebbb5dffe027dc053db7597ca927f95575d58db343d4a56067e2fca36`. Executable `lab/scripts/public_stereo_geometry.py` defaults to v8: private Kaggle CPU with Internet, no input dataset or GPU; set ASLISHOT_PATCH_SELECTION=largest_disparity for v7 or ASLISHOT_SOURCE_REVISION=c36fff45362b54cb34698fb22de3ee876c8b5536 plus largest_disparity for v6. v5 was direct-pair-only, v4 rejected aggregate archive. Source and raw download hashes are embedded in each report. No recording, no custom training, no raw dataset redistribution.

Final guarded source hosted run [50353265064](https://github.com/ankit-choubey/AsliShot/actions/runs/50353265064) SUCCESS: 43 Python tests, desktop OpenCV Kotlin Gradle BUILD SUCCESSFUL, known-geometry motion replay tests and unstable-reference regression. The physical device remains untested.
