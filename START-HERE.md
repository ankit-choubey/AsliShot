# START HERE — AsliShot Round 2 build pack

Updated 18 December 2026. Round 2 deadline: **20 Dec 2026, 23:59 IST** (our target: 18:00).

## What is in this pack
| File | What it is | Who reads it |
|---|---|---|
| `AsliShot_V4_Master_Implementation_Blueprint.md` | The full product specification (the "source of truth") | Everyone; developers read the sections listed below |
| `AsliShot_V4_Public_Data_Feasibility_Audit.md` | Tests run on public data on 17 Dec; confirms no training and no big dataset are needed | Developer B |
| `team-docs/` | What **we** build by 20 Dec, who builds it, and how we merge without conflicts | Everyone |

The older 16 Dec plan (`asli-shot-plan/docs`) is replaced by V4 and is not included.

## What we are building (one paragraph)
AsliShot is an offline Android app. The customer taps the damaged item. For a few seconds the phone flashes its torch in a random pattern and asks the user to move the phone left or right at random. Plain code measures how the damaged area responds to the light and how it moves, compares it with a clean nearby area, and signs everything so later edits are detected. The reviewer sees the real views, each measurement and one of three results. **No AI model training. No server. No internet permission.** Details: `team-docs/01-REALITY-CHECK.md`.

## Roles

Current roles: Ankit owns all non-Android work, including the complete reusable engine, and Devraj owns Android plus integration. Older assignments and times below are historical; 09/10 and context/STATUS.md govern implementation.
| Role | Person | Read first | Owns |
|---|---|---|---|
| A — Android | [name] | `team-docs/02`, `03`, `05`, `06`, `08`; V4 §5–6, §10–11 | UI, camera, torch, sensors, evidence, signing |
| B — Vision/ML | [name] | `team-docs/03`, `04`, `05`, `06`, `07`; V4 §7, §9, §12–14 | Analysis, decision policy, segmentation, Python lab, calibration |
| Lead | [name] | All of `team-docs/` | Repository, reviews and merges, test sessions, results, videos, deck, submission |

## Today (18 Dec), in order
1. **Ankit:** use the existing GitHub repository and owned `feature/ai-engine` branch; main protection setup is deferred. See team-docs/09–10 for the active two-person workflow.
2. **A:** set up Android Studio and open PR #1: project skeleton, all libraries, contracts, placeholder analyzers, CI (`team-docs/08` §3).
3. **B:** set up Python 3.12 and open PR #2: the `lab/` package with tests (`team-docs/08` §4).
4. **Lead:** collect test objects, a glossy phone screen, a laptop screen and colour prints (`team-docs/04` §3.1).
5. **Evening:** merge PR #1 and #2; A starts the device check and session export; B starts the light/geometry analysis in Python.

## Rules everyone follows
1. Work only in your own folders, on your own branch (`team-docs/06` §2–3).
2. Never edit contracts, Gradle files or the manifest unless you own them.
3. Every pull request must pass CI. Camera changes also need the phone check in `team-docs/08` §6.
4. No hard-coded results, no fake data marked as live, no accuracy numbers we did not measure.
5. "Possible recapture" stays off until our own calibrated thresholds are frozen (`team-docs/07`).
6. Never commit datasets, model files over 10 MB, keys or passwords.

## Using an AI coding agent (Antigravity, Claude, etc.)
Open the repository and paste:

> Read AGENTS.md, AsliShot_V4_Master_Implementation_Blueprint.md and team-docs/START-HERE.md. I am Developer [A/B]. Current milestone: [I0–I7 from team-docs/05-INTEGRATION.md §4]. Work only in my folders from team-docs/06-GIT-WORKFLOW.md §2. First give me an implementation plan for this milestone; do not write code until I approve it.

Review every change the agent makes before committing.

## Key times (IST)
| When | Milestone |
|---|---|
| 18 Dec 13:00 | Skeleton, contracts and CI merged |
| 18 Dec 20:00 | Device check and session export work |
| 19 Dec 10:00 | Go/no-go after 15 test sessions |
| 19 Dec 20:00 | Real checks running on the phone |
| 19 Dec 23:00 | Signing and review screen work |
| 20 Dec 10:00 | Thresholds frozen |
| 20 Dec 14:00 | Code freeze |
| 20 Dec 18:00 | Round 2 submitted (5 links) |
