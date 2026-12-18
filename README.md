# AsliShot V4 — Physical Witness

Offline Android evidence capture for disputed product condition. Controlled illumination, local geometry and tracking produce scoped measurements and a signed evidence receipt. Round 2 uses no custom neural-network training.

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
| Android integration, device QA, offline APK | NOT_RUN; Devraj's app/recorder pending |
| Passive AI detection, local editing, passive recapture, duplicate retrieval, OCR/barcode, history, ARCore, local LLM, retailer SDK | NOT_STARTED (deferred/optional) |

Deployment is designed to run offline. Private captures, secrets, model weights and generated runs stay outside public Git. A development configuration permits descriptive measurements and inconclusive outcomes only. No actual device or physical accuracy results exist yet.

- [Devraj integration guide](context/handoffs/DEVRAJ-INTEGRATION.md)
- [Python reference quickstart](lab/README.md)
- [Portable Kotlin module](engine-core/README.md)
- [Execution evidence](reports/ML_EXECUTION_REPORT.md)
- [Physical QA protocol](reports/PHYSICAL_QA_PROTOCOL.md)

- [AI engine maintenance and continuation handoff](ml-handoff/ASLISHOT_AI_ENGINE_CONTINUATION.md)
