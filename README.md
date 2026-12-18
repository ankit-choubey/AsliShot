# AsliShot V4 — Physical Witness

Offline Android evidence capture for disputed product condition. Controlled illumination, local geometry and tracking produce scoped measurements and a signed evidence receipt. Round 2 uses no custom neural-network training.

## Team and ownership

- Ankit: Python reference, complete reusable Kotlin engine, contracts, models/assets, data, evaluation, verifier and handoff. Branch `feature/ai-engine`.
- Devraj: Android application, platform bindings, capture, signing, build, device testing and integration.

See [AGENTS.md](AGENTS.md), [execution plan](team-docs/09-ML-OWNERSHIP-AND-EXECUTION.md) and [current status](context/STATUS.md). Shared interface proposals are in [ML0 contract review](context/handoffs/ML0-CONTRACT-REVIEW.md). Original specifications describe intended behavior; tests and measured evidence determine readiness.

## Round 2 features

| Component | Status |
|---|---|
| Session schema and Python laboratory | IMPLEMENTED_AND_TESTED (local schema and environment smoke) |
| Portable Kotlin engine and fixture parity | NOT_STARTED |
| Quality, tracking, Light Witness, Geometry Witness | NOT_STARTED |
| Motion and Damage Anchor | NOT_STARTED |
| MagicTouch segmentation and manual ROI | NOT_STARTED |
| Evidence policy and one-step recovery | NOT_STARTED |
| Independent verifier | NOT_STARTED |
| Physical calibration and heldout evaluation | NOT_STARTED |
| Android integration, device QA, offline APK | NOT_STARTED |
| Passive AI detection, local editing, passive recapture, duplicate retrieval, OCR/barcode, history, ARCore, local LLM, retailer SDK | NOT_STARTED (deferred/optional) |

Deployment is fully offline. Private captures, secrets, model weights and generated runs stay outside public Git. A development configuration permits descriptive measurements and inconclusive outcomes only.
