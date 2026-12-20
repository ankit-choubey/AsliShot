# 06 — Git workflow: branches, ownership and conflict-free merging

> Historical workflow. For current two-person ownership and branch policy see 09, 10 and AGENTS.md. Ankit approved feature/ai-engine on 18 Dec 2026; main protection setup is deferred. Hosted CI is limited to necessary engine checks.

The team lead reviews and merges every pull request (PR). The goal is that A and B **almost never edit the same file**.

## 1. Repository setup (lead, once)
1. Create a GitHub repository, public at submission time, with the folder structure from V4 §3 (`android/`, `lab/`, `contracts/`, `config/`, `datasets/`, `models/`, `runs/`, `reports/`).
2. Add the V4 blueprint and these `team-docs/` to the repository root.
3. Add a short `AGENTS.md` that points AI agents to the V4 blueprint and `team-docs/` (V4 §0.2).
4. `.gitignore`: `datasets/`, `runs/`, `models/*` except `models/manifest.json`, `*.keystore`, `local.properties`, `.gradle/`, `build/`, `.idea/`, `lab/.venv/`, `__pycache__/`, exported sessions.
5. Main protection setup deferred by Ankit. Use reviewed PRs, no direct or force pushes to main.
6. Add `.editorconfig` (4 spaces Kotlin, 4 spaces Python, LF line endings, final newline) so formatting never causes conflicts.

## 2. Who owns which folders
Only the owner edits a folder. Anyone else asks the owner, or makes a tiny PR that the owner reviews.

| Path | Owner |
|---|---|
| `android/app/src/main/java/com/aslishot/ui/` | A |
| `.../capture/`, `.../evidence/`, `.../lab/`, `.../identity/` | A |
| `.../analysis/`, `.../segmentation/`, `.../policy/`, `.../history/` | B |
| `.../common/` (contracts in Kotlin) | A writes; both review; changes only in contract PRs |
| `android/app/src/main/AndroidManifest.xml`, `build.gradle.kts`, `gradle/libs.versions.toml`, `settings.gradle.kts` | A only. B requests new dependencies in the PR description or an issue |
| `android/app/src/main/assets/` | B (models, thresholds copy) |
| `lab/` | B |
| `contracts/`, `config/` | B writes thresholds; contract schema changes need both |
| `team-docs/`, `README.md`, `reports/`, deck and video notes | Lead |

## 3. Branches
Short-lived branches from the latest `main`, merged within a day.

| Branch | Owner | Contents |
|---|---|---|
| `setup/p0-skeleton-contracts` | A | Android project, Gradle, contracts, interface stubs, `.editorconfig` (**merge first**) |
| `lab/p0-python-skeleton` | B | `lab/` package, venv instructions, schema loader, tests |
| `android/p1-device-probe-export` | A | DeviceProbe, CameraController, SensorRecorder, SessionExporter, Lab screen |
| `lab/p2-light-geometry-motion` | B | Python analysis + go/no-go plots |
| `android/p3-capture-flow-ui` | A | Orchestrator, TorchController, Select/Capture/Result screens with stubs |
| `engine/p4-native-analyzers` | B | Kotlin QualityGate, Light, Geometry, Motion, Segmenter |
| `engine/p4-decision-policy` | B | DecisionPolicy + truth-table tests |
| `android/p6-evidence-signing-review` | A | PackageWriter, Signer, Verifier, Review screen |
| `lab/p6-verifier-calibration` | B | `verify.py`, calibration, metrics |
| `docs/submission` | Lead | README status table, results, deck/video links |
| `contract/<short-name>` | A or B | Any contract change, alone |

Naming: `<area>/<phase>-<topic>`. Delete a branch after merging.

## 4. Daily routine
1. **Morning (10 min call):** what each person will merge today; any contract change needed?
2. **Before starting work:** `git switch main`, `git pull`, then `git switch -c <new-branch>`, or rebase the existing branch: `git fetch` then `git rebase origin/main`.
3. **Commit small and often** with clear messages: `capture: log torch completion time`.
4. **Before opening a PR:** rebase on `origin/main`, build, run unit tests, run on the Reno if it touches capture.
5. **Evening merge window:** the lead merges in this order: contract PRs → engine PRs → UI PRs → docs. Each developer rebases after each merge.

## 5. Pull request rules
- One topic per PR, ideally under ~400 changed lines.
- Description: what changed, how it was tested, screenshots for UI, which milestone (I0–I7).
- Checklist: builds · tests pass · runs on Reno (if relevant) · no secrets · no files over 10 MB · README status updated.
- Use **squash merge** so `main` history stays one commit per PR.
- The lead checks: does it touch a folder the author does not own? If yes, ask the owner to review first.

## 6. Avoiding conflicts in shared files
| Shared file | Rule |
|---|---|
| `libs.versions.toml`, `build.gradle.kts` | Only A edits. Add all expected libraries in PR #1 (CameraX, OpenCV, MediaPipe, serialization, coroutines, ML Kit, ONNX Runtime) so later PRs rarely touch it |
| `AndroidManifest.xml` | Only A edits; permissions fixed in PR #1 (CAMERA only; no INTERNET) |
| Navigation graph | Only A |
| `common/*.kt` contracts | Only through `contract/*` PRs |
| `config/thresholds*.json` | Only B, only with a calibration run ID |
| `strings.xml` | A owns; B sends wording in the PR description |

## 7. If a conflict happens anyway
1. The PR author resolves it, not the reviewer.
2. `git fetch` → `git rebase origin/main` → fix the files → `git add` → `git rebase --continue` → build and test again → push with `--force-with-lease` (own branch only).
3. In contract files, keep both changes only if both developers agree; otherwise stop and discuss.
4. Never resolve by deleting another person's code without asking.

## 8. Working with AI coding agents (Antigravity, Claude)
- Each developer runs the agent **only on their own branch** and only on their folders.
- Tell the agent: "Read AGENTS.md, the V4 blueprint and team-docs/0X. Work only in <folders>. Do not edit contracts, Gradle files or the manifest."
- Review the agent's diff before committing; agents often reformat or touch unrelated files, which causes conflicts.

## 9. Release tagging
- `v0.2.0-r2` on the commit submitted for Round 2; attach the signed release APK to the GitHub Release.
- Never commit the release keystore or passwords.
