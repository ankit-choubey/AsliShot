# AsliShot — current implementation status

**Updated**: 18 December 2026 (IST), ML0 preflight.
**Scope**: Round 2 cut of V4.
**Owners**: Ankit (all non-Android work including portable executable engine, Python, QA/evidence); Devraj (Android, device bindings, builds, actual-device QA and integration). Decision 0001 supersedes older staffing.
**Actual repository**: `AsliShot (local checkout)`, public `https://github.com/ankit-choubey/AsliShot.git`, clean main `86e31d1c043447dd43276642f758354f32082b08`, same remote main.
**Last known-good code commit**: NOT_AVAILABLE — inspected actual repository contains documentation only.
**Last verified runtime**: NOT_RUN — no source code/software tests or device runs.
**Active milestone**: ML1 ingestion fixture gate passed; ML0 hosted contract smoke passed. Real device export pending; ML2 independent numerical work next.

## Current evidence
- Read master blueprint, public-data feasibility audit, team-docs/01–08, START-HERE/README, and ignored ml-handoff/AGENTS.md, team-docs/09–10 and context. Root AGENTS.md/context and canonical 09/10 absent. Promote overlay after approval.
- Git remote and CLI authentication verified (Keychain, push/admin rights). GitHub Actions enabled, zero workflows; main unprotected, no applied rules. No non-owner push collaborator, one pending invitation; Devraj access requires confirmation. `feature/ai-engine` created and pushed at 0333852; remote ref verified. CI NOT_RUN.
- Python 3.12.12 installed with pip; selected interpreter has none of the required packages. Default 3.14 has mixed global packages including two OpenCV wheels; isolated lab/.venv Python 3.12 configured with exact resolved lock; pip check and one runtime smoke passed.
- Kaggle CLI 2.2.4 authenticated and able to list own notebooks; installed CLI supports kernel operations. No runner launched, quota/execution availability unverified. HTTPS metadata probes successful across required providers. Public MagicTouch candidates found; actual bytes/hash/runtime/license compatibility unverified.
- Public-data audit reported exploratory reference tests, not reproduced here. Round 2 remains zero custom training; device analysis offline; actual physical capture and native parity required.

## Feature readiness
| Module | Status | Evidence / gate |
|---|---|---|
| Git/auth/preflight | VERIFIED (read-only) | Iteration 0002; actual write proof pending approval |
| Python environment | IMPLEMENTED_AND_TESTED (local smoke) | Python 3.12, locked dependencies, pip check and 1 pytest passed |
| Hosted CI | IMPLEMENTED_AND_TESTED | Run 50340576980 success; portable JVM actual OpenCV and Python cross-language fixture parity |
| Shared schemas and ML lab | IMPLEMENTED_AND_TESTED (local fixture) | V4 contracts and fixtures, 4 pytest passed; Kotlin parity pending |
| Export loader / validation | IMPLEMENTED_AND_TESTED (fixture) | 7 local tests passed; real Devraj export pending |
| Quality and tracking | IMPLEMENTED_AND_TESTED (quality fixture) | Python and Kotlin golden quality CI success; tracking next |
| Light Witness | IMPLEMENTED_AND_TESTED (math fixture) | Python and Kotlin golden response, cumulative CI passed; device pending |
| Geometry Witness | IMPLEMENTED_AND_TESTED (math fixture) | Python 15px/0–3px residual, Kotlin cumulative CI success; device proof pending |
| Motion and Damage Anchor | IMPLEMENTED_AND_TESTED (math fixture) | Python and Kotlin cumulative CI success; real capture pending |
| Pretrained segmentation/manual fallback | IMPLEMENTED_AND_TESTED (remote model and JVM fixtures) | MagicTouch version 1 byte verification and version 3 MediaPipe 1.4.0 runtime smoke success; Android pending |
| Isolated executable Kotlin-compatible engine | IMPLEMENTED_AND_TESTED (hosted fixture) | Kotlin numerical/session and actual desktop OpenCV adapter CI success; device parity pending |
| Policy/recovery | IMPLEMENTED_AND_TESTED (fixture) | Python/Kotlin integrated session and recovery tests passed, CI 50338327959 |
| Native Android integration | NOT_STARTED | No app in repository baseline, Devraj owns |
| Independent verifier | IMPLEMENTED_AND_TESTED (synthetic zip) | P-256 supplied-key, strict manifest, tamper and archive tests passed; actual Devraj package pending |
| Physical calibration and holdout | BLOCKED (tools implemented/tested fixture) | Group manifest, calibration/freeze/heldout and parity CLI implemented; no Devraj recordings yet |
| Android phone test / offline / stability | NOT_RUN | Devraj device proof |
| Model training, passive detector, LLM, ARCore, SDK | NOT_STARTED (deferred/optional) | No custom training Round 2 |
| Kaggle jobs | IMPLEMENTED_AND_TESTED (remote CPU smoke) | v1 bytes verified, v2 failed documented, v3 inference smoke passed; no local model download |
| Presentation and release guide | NOT_STARTED | DEVRAJ-INTEGRATION.md remains DRAFT |

## Open blockers / decisions
| Item | Owner | Status |
|---|---|---|
| Initial ML0, repository/branch, standing pushes, light dependency and hosted CI authorization | Ankit | APPROVED |
| Canonical documentation promotion and clean guards | Ankit | Completed 0333852, remote verified |
| Devraj collaborator and exact CI/native runtime versions | Ankit + Devraj | Contract/module agreed via Ankit; versions and collaborator access open |
| Main protection and required checks | Ankit | Deferred by Ankit |
| Actual recorder/device/commissioning, signed export and private data transfer | Devraj + Ankit | OPEN, later device gates |
| Confirm organizer rules and deadline | Ankit | OPEN |
| Asset selection, rights, byte hash and device runtime | Ankit + Devraj | Metadata only, ML5 |
| Kaggle job quota/permissions, approved private workload/outputs | Ankit | Authentication verified, run NOT_RUN |

## Last verified tests and artifacts
| Verification level | Command/run | Result | Revision / artifact |
|---|---|---|---|
| Preflight | See iterations/0002-ml0-preflight.md | Read-only checks recorded | 86e31d1 |
| Python unit/fixture/replay | NOT_RUN | NOT_RUN | — |
| Kotlin/JVM build/fixture parity | NOT_RUN | NOT_RUN | — |
| Android build/parity/device | NOT_RUN | NOT_RUN | — |
| Physical heldout | NOT_RUN | NOT_RUN | — |
| Model byte verification | NOT_RUN | NOT_RUN | — |
| Kaggle remote compute | NOT_RUN | NOT_RUN | — |

## Next action
Proceed with ML0 on feature/ai-engine. Ankit approved ML0–ML8 and recurring verified commits/pushes, minimal hosted CI and private free Kaggle when needed. Devraj agrees to proposed schema/module per Ankit; exact runtime pins remain open. Keep data/model bytes/secrets out of public Git.

## Latest context entries
- iterations/0000-planning-checkpoint.md
- decisions/0000-role-compute-and-gates.md (historical)
- iterations/0001-two-person-plan.md
- decisions/0001-two-person-delivery.md (active)
- iterations/0002-ml0-preflight.md
- iterations/0003-ml0-repository-setup.md
- iterations/0004-python-environment.md
- decisions/0002-ml0-boundary-and-toolchain.md (proposed)
- handoffs/ML0-CONTRACT-REVIEW.md (proposed)
- handoffs/DEVRAJ-INTEGRATION.md (DRAFT)
