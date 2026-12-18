# team-docs — Round 2 execution layer for the V4 blueprint

Written 17 December 2026. These docs **do not replace** `AsliShot_V4_Master_Implementation_Blueprint.md`. V4 is the full product specification. These docs say **what we build by 20 December**, who builds it, and how the parts and branches fit together. Where they differ, the reason is the deadline, and the V4 module is marked NOT_STARTED rather than deleted (V4 rule 11).

| File | For | Covers |
|---|---|---|
| `START-HERE.md` | Everyone, read first | What the pack is, roles, today's steps, rules, AI agent prompt, key times |
| `01-REALITY-CHECK.md` | Everyone, read first | Is V4 buildable, Reno 12 Pro problems, the dataset question, why not an LLM, how to sell if the checks are weak, recommendation |
| `02-FRONTEND.md` | Developer A | Screens, wording, navigation, state, coordinates, UI tasks |
| `03-BACKEND-ENGINE.md` | Developers A and B | On-device engine modules, decision table, storage, signing, Python lab |
| `04-ML-AND-DATA.md` | Developer B and lead | Models used, no training, self-made session data, calibration, metrics |
| `05-INTEGRATION.md` | Everyone | End-to-end flow, contracts to freeze first, threads, milestones, definition of done |
| `06-GIT-WORKFLOW.md` | Everyone, lead enforces | Branches, folder ownership, daily merge routine, conflict rules, AI agent rules |
| `07-AUDIT-UPDATES.md` | Everyone | What the 17 Dec public-data audit confirmed and changed |
| `08-BUILD-KICKOFF.md` | Everyone, start here on build day | Repo setup, machine setup, first two PRs, CI guards, device checks, known traps |

Updated 18 Dec 2026: schedule moved one step later (build starts 18 Dec); audit rules added (no POSSIBLE_RECAPTURE before calibration, within-session baselines, AI-image detector off for decisions).

## Team

Current decision 0001: exactly Ankit (all non-Android work) and Devraj (Android, bindings and integration). 09 and 10 supersede historical assignments and workflow.
| Role | Person | Focus |
|---|---|---|
| A — Android | Devraj | UI, camera, torch, sensors, evidence, signing |
| B — Vision/ML | Ankit | Analysis, decision, segmentation, Python lab, calibration |
| Lead | Ankit | Evaluation design, results, videos, deck, submission; Devraj reviews and integrates app |

## Prompt for an AI agent
"Read AGENTS.md, AsliShot_V4_Master_Implementation_Blueprint.md and team-docs/README.md. We are building the Round 2 cut described in team-docs. I am Developer [A/B]. Current milestone: [I0–I7]. Work only in my folders from team-docs/06-GIT-WORKFLOW.md §2. First give me an implementation plan for this milestone; do not write code until I approve it."
