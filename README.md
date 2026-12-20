# AsliShot V4 — Physical Witness

Offline Android evidence capture for disputed product condition. Controlled illumination, local geometry and tracking produce scoped measurements and a signed evidence receipt. Round 2 uses no custom neural-network training; the Android app uses pretrained models on the phone as advisers only.

**Start here for the AI:** [what the AI does, how to install it, and what was measured](docs/AI_IN_THE_APP.md).

## Team and ownership

- Ankit: Python reference, complete reusable Kotlin engine, contracts, models/assets, data, evaluation, verifier and handoff. Branch `feature/ai-engine`.
- Devraj: Android application, platform bindings, capture, signing, build, device testing and integration.

See [AGENTS.md](AGENTS.md), [execution plan](team-docs/09-ML-OWNERSHIP-AND-EXECUTION.md) and [current status](context/STATUS.md). Shared interface proposals are in [ML0 contract review](context/handoffs/ML0-CONTRACT-REVIEW.md). Original specifications describe intended behavior; tests and measured evidence determine readiness.

## Round 2 features

| Component | Status |
|---|---|
| Session contracts, loader, Python lab | IMPLEMENTED_AND_TESTED (fixture) |
| Portable Kotlin engine, OpenCV adapter, Python parity | IMPLEMENTED_AND_TESTED (hosted synthetic fixture) |
| Quality, tracking, Light Witness, Geometry Witness | IMPLEMENTED_AND_TESTED (math and session fixtures) |
| Motion and Damage Anchor | IMPLEMENTED_AND_TESTED (fixtures; phone pending) |
| MagicTouch segmentation and manual ROI | IMPLEMENTED_AND_TESTED (model bytes and remote CPU smoke, JVM mask fixtures) |
| Evidence policy and one-step recovery | IMPLEMENTED_AND_TESTED (conservative development outputs) |
| Independent signed ZIP verifier | IMPLEMENTED_AND_TESTED (synthetic signed/tampered archives) |
| Physical calibration, heldout evaluation, parity tooling | IMPLEMENTED_AND_TESTED (tool fixtures); real evaluation BLOCKED |
| Android app, capture, signing, offline APK | IMPLEMENTED; tried on one phone (OPPO Reno 12 Pro), small number of captures |
| App verdict (Flagged / Suspicious / No issues / Retake) | EXPERIMENTAL; uncalibrated rules over engine measurements |
| On-device language model: complaint vs photo (Gemma 4 E2B) | EXPERIMENTAL; 4 test complaints on the phone, no real damage tested |
| AI-made image detector and file-marker check for uploads | EXPERIMENTAL; the detector missed our test AI image |
| Local editing detection, passive recapture model, OCR/barcode, ARCore, retailer SDK | NOT_STARTED (deferred/optional) |

Deployment is designed to run offline. Private captures, secrets, model weights and generated runs stay outside public Git. The engine's signed receipt still records inconclusive outcomes only; the app adds its own experimental verdict beside it. No physical accuracy figures exist.

- [Devraj integration guide](context/handoffs/DEVRAJ-INTEGRATION.md)
- [Python reference quickstart](lab/README.md)
- [Portable Kotlin module](engine-core/README.md)
- [Execution evidence](reports/ML_EXECUTION_REPORT.md)
- [Physical QA protocol](reports/PHYSICAL_QA_PROTOCOL.md)

- [AI engine maintenance and continuation handoff](ml-handoff/ASLISHOT_AI_ENGINE_CONTINUATION.md)
