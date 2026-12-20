# 10 — Codex setup, credentials, acquisition, continuous delivery and final handoff
**Two-person AsliShot V4 Round 2 · Ankit / Devraj · 18 December 2026**

This is a runbook, not evidence that accounts, network, models, app or repositories are connected. Use AGENTS.md and 09 as active role/scope rules. No additional cloud API/AI service in the final app.

## 1. One-time setup checklist (Ankit)

| Service/tool | Need | What user supplies/connects | Codex expected verification |
|---|---|---|---|
| Actual GitHub repository | REQUIRED | Repo HTTPS/SSH URL, permission to write own branch, Devraj collaborator; approved starting ref/default branch | Inspect git status, remote -v (redact embedded credentials), branch, actual history; verify authenticated access to correct repo and branch |
| Local Codex project | REQUIRED | Open actual cloned coding repo in Codex; copy this overlay plus original source docs using canonical names; safely reconcile existing AGENTS | Confirm working directory, source specs, workspace read/write and permitted network. Do not work in planning-only folder |
| Git/GitHub authentication | REQUIRED for pushes | Existing working Git SSH auth OR GitHub CLI interactive login; no secret pasted to chat | git --version, gh --version/gh auth status if installed, git ls-remote --heads origin after permitted network. Authenticated read is not write proof; actual authorized first push confirms |
| GitHub Actions/hosted CI | REQUIRED for larger build/test gates | Repo Actions enabled, access/runner quota, approval for workflow changes, Devraj reviews JVM/toolchain/Android boundaries | Read workflows, configure Ankit-owned Python/isolated-engine CI (avoid duplicate), run actual checks and inspect logs. If unavailable, report BLOCKED |
| Kaggle | CONDITIONAL, recommended remote compute | Kaggle account with verified API/notebook access, private authorized project/dataset, quota, OAuth login or secure credential file; user approves permitted workloads/data | kaggle --version; authenticate safely; read-only list/quota check (verify exact available commands); small permitted private CPU smoke before bulk workload. GPU not required for Round 2 math |
| Colab | OPTIONAL fallback, not required | Google login, manual notebook open/runtime selection if Kaggle unavailable and owner approves | Generated reproducible notebook/script; run by authorized user in remote environment; verify outputs/versions. No promised unattended session, quota or guaranteed accelerator |
| Official MediaPipe model sources | REQUIRED pretrained asset | No account ordinarily for public asset; authorization for version/license-approved retrieval, build-time download, review redistribution rights. Gated source requires user's own authorized access | Verify exact official source, model card, compatible artifact revision/size/hash/license and task/runtime with Devraj |
| Hugging Face | CONDITIONAL only gated/private approved sources | If public files accessible, no token needed. User grants access for gated asset; scoped token only if needed | Check public source metadata, pin revision, license/terms and hash. No default broad credential |
| Python 3.12 + minimal venv | REQUIRED | Existing installation or approve lightweight dependencies in project | python3.12 --version; verify venv/import and actual pytest. Lock resolved deps; no local torch/TF/large frameworks or full data |
| JDK/Gradle/Kotlin/OpenCV toolchain | REQUIRED on CI and Devraj environment | Agree engine artifact/API and compatible versions with Devraj; CI runner | Compile isolated engine and run tests in CI, never app/emulator build on user laptop |
| Private artifact storage: agreed GitHub release with rights, private Kaggle, or teammate authorized storage | REQUIRED for large files not Git | Agree location both can retrieve, private access and rights; user approves upload and sharing | Immutable version, digest/size, provision/test retrieval, avoid credentials in links/files. Never make restricted data public |
| Physical phone(s), props, exporter and data path | REQUIRED for physical evidence | Devraj provides correct device/exporter; Ankit/Devraj arrange actual tests, rights/consent and ground truth | Actual G0/G0b/G1/G2/G3 reports; capture/metadata logs, session manifests. No synthetic substitute |
| OpenAI API key, Gemini API, hosted inference backend, Hugging Face paid endpoint, extra MCP connectors | NOT REQUIRED | None | Codex coding session uses its own access; app is offline. Do not add cost or vendor dependency |

You do not need to connect every optional account. Start with repo, Codex project, Git auth, CI, Python; prepare Kaggle now if convenient but don't launch jobs until useful. No Colab/HF token if not needed. A GitHub app/connector is optional for read/review tools; it is not a substitute for Git CLI remote write credentials in a local coding session. Codex network access and Git/Kaggle credentials are distinct; this environment's managed sandbox blocked a direct shell documentation fetch, even though web search retrieved official pages. Verify actual future session's permissions, use narrow approvals, never bypass sandbox or request all-permissions access.

## 2. Secure setup commands — run/approve in actual coding repo
Run version checks first; install only missing lightweight tooling with owner authorization. Git CLI if installed; one-time interactive auth done by user (no secret in chat).

    git --version
    git status --short --branch
    git branch --show-current
    git remote -v                  # do not reveal URL credentials in report
    gh --version
    gh auth status
    git ls-remote --heads origin    # read-only after approved network
    python3.12 --version
    kaggle --version

If GitHub authentication needed: use existing authorized SSH or run gh auth login interactively and choose HTTPS/Git credential integration as appropriate. Never print tokens. Do not authorize extra org/repo access beyond necessary. If git remote is absent or wrong ask for URL, do not guess. If package/tool missing, ask before install, use lightweight project environment (separate optional tooling). Kaggle CLI supports OAuth via kaggle auth login, an account API token configured securely in KAGGLE_API_TOKEN or ~/.kaggle/access_token, or legacy ~/.kaggle/kaggle.json; prefer interactive/scoped login when supported; secret stays out of repository. Never invoke token printing, paste a key or expose environmental dumps. Verify installed version and help before use. Avoid secrets in command history and process arguments. If working via hosted Codex, securely configure credentials via provided secret mechanisms and confirm workspace/network access; local auth is not automatically available to cloud.

## 3. Downloads: what Codex can procure vs what user must supply
| Asset/source | Required? | How procured | User action / gate |
|---|---|---|---|
| MediaPipe Interactive Segmenter MagicTouch | REQUIRED neural perception model | Official Google AI Edge Interactive Segmenter reference and Android sample link to exact model artifact; create pinned manifest + retrieval script, verify runtime/task version, license and checksum; use version/module agreed with Devraj. The official sample demonstrates .task file packaged into Android assets, with build-time verification. Do not select "latest" silently or invent input dims. | No manual model upload typically, if public and allowed. If endpoint blocked, ask for authorized download or use approved remote+private artifact; if license/runtime fails, manual ROI with explicit unavailable status |
| Python/OpenCV/NumPy/Pillow/jsonschema/pytest/cryptography | REQUIRED lightweight references | Approved package index (PyPI) pinned lock; check compatible wheel/needed sizes; local tiny tests or hosted CI | approve install/network; no large optional framework by default |
| Kotlin/OpenCV/MediaPipe Android libraries/JDK | REQUIRED native runtime | Devraj/CI resolves Google Maven/Maven Central appropriate pinned stable artifacts, checks ABI and app compatibility; Ankit pins engine-facing interface | Devraj owns Android Gradle + asset bundling. No heavy download/build on Ankit machine |
| Detectra / alternate passive forensic model | OPTIONAL research after core | Official repo/model card plus license/revision/runtime verification; Kaggle compare if worthwhile | Ankit explicitly approves optional work; never decision gate |
| V4 authorized public benchmark candidate imagery | OPTIONAL limited engineering tests only | Inspect audit/source rights before choosing sample IDs, verify official upstream/Kaggle/HF dataset terms and pinned revision, download on Kaggle; record manifest and group split, no multi-GB automatic local download | user accepts gated dataset terms if necessary. No demand for large datasets on Round 2 critical path |
| G0–G3 physical sessions | REQUIRED for physical conclusions | Devraj's actual device recorder, Ankit/Devraj collect and label. Export immutable session metadata including all attempts; use approved private storage | user/team must physically capture; no public dataset or synthesized data can replace this |
| Saved config and model outputs | GENERATED | Reference + CI/Kaggle approved pipeline, record exact run ID, code revision, input hashes, output SHA and licenses | approval for upload/share where applicable; Devraj confirms retrieval |

Model registry template fields: asset_id, exact source_url, immutable revision/version/commit, filename, bytes, sha256, provenance/license/card, redistribution permitted/restrictions, framework/runtime + compatibility, verified input/output/API/shape/layout/dtype, preprocessing/color/mask/coordinates, expected outputs/tolerance, retrieval/provision command, offline fallback. No placeholders in release manifest. Inspect official model license (separate from sample code license); never rehost unless permitted. If original blueprint candidate vs latest task differ, choose measured compatible pinned revision with Devraj and record decision.

Implement a reproducible asset provisioning script: metadata/size check -> allowed HTTPS source -> temp download in approved remote/cache -> digest and exact byte count -> atomic verified file -> access controlled artifact reference -> Devraj build provisioning. Reject mismatch, unexpected redirect/host, missing or corrupt file; no silent version change. Test script with tiny local fixture including invalid hash, missing asset and offline cached operation; do not run heavy downloads locally. Devraj packages verified asset at build time; app must never fetch it at runtime. Small code/docs/checksum files in Git, model binary only via agreed permitted release/cache; actual download only with user approval and available network.

## 4. Kaggle remote execution (only where needed)
Official Kaggle CLI supports kernel push/run, status, logs, and versioned output retrieval. Prepare private notebook or script (using pinned Git revision or approved immutable code archive; do not make a private repo public). Confirm data rights, account quota, accelerator availability, visibility private, internet setting, time/budget cap, source/manifest and dependency pin. Public source can be downloaded remotely if rights/permissions allow. Do NOT embed GitHub token into notebooks; use approved scoped secret/access method or snapshot code into private authorized dataset/archive. Use declared CPU first; request GPU only for useful workload or separately approved future training.

Example commands after confirming installed CLI help, real account, chosen private kernel, metadata, sources and user approval:
    kaggle kernels init -p <runner-directory>
    # fill metadata, verify account/visibility/input sources, set accelerator only when needed
    kaggle kernels push -p <runner-directory> --no-run
    # confirm version and user-approved execution parameters
    kaggle kernels push -p <runner-directory> -t <approved_seconds>
    kaggle kernels status <owner>/<kernel-slug>
    kaggle kernels files <owner>/<kernel-slug>/<verified-version>
    kaggle kernels output <owner>/<kernel-slug>/<verified-version> -p <approved-small-output-dir> --file-pattern <approved_regex>

Use actual installed CLI options, explicit version handles and correct remote path; commands are examples, not run here. For accelerator consult installed help/quota; no guarantee. Avoid polling continuously—continue independent coding/wait sensibly. Notebook returns run.json, actual environment, split/seed/inputs, commit/config/model hashes, status/errors, metrics and sanitized plots, plus artifacts if authorized. Download selected small outputs only. Large intermediates stay remote. Verify checksums and expected format before using. If failed/timeout/denied, preserve logs, mark BLOCKED remote; don't silently use local compute, rerun costly jobs without approval, or falsify a run.

If future neural training separately approved: license/dataset and split freeze -> baseline and predeclared improvement metric -> remote data prep -> smoke training -> capped real run with seed/checkpoints and logs -> frozen candidate -> untouched held-out eval -> export TFLite/ONNX only if justified and runtime compatible -> golden/actual-device parity, model manifest and rollback. Training not required or automatically triggered this round. No synthetic data presented as actual live evidence. Colab fallback only with approved manual/interactive runtime, user respects usage limits, and identical versioned scripts/outputs.

## 5. Git strategy — meaningful continuous delivery
Recommended branches (confirm existing base/ref and team agreement; no auto-rename existing branches):
    main                     # integration/release base, never direct Ankit push
    feature/ai-engine        # Ankit complete non-app deliverable
    feature/android-app      # Devraj existing/approved app branch
    contract/<topic>         # temporary optional joint review branch only if needed

Proposed fresh branch from approved base only after inspect clean tree, fetch permitted remote and confirm it does not already exist locally/remotely. Use git switch -c feature/ai-engine <approved-base-ref>. For existing branch switch without resetting. One writer to a branch; no force push/rebase shared history. Ankit approves standing scope for commit/push to own branch and target remote once. Standard policy after each good increment:
1. Recheck status/diff; inspect source and changes; relevant tests (tiny local, CI or approved remote), source/config/version, no secrets, no raw dataset/model/log or private metadata. No destructive commands.
2. Stage only explicit reviewed files, not git add . on unknown tree. Meaningful commit message such as feat(cv): implement stable ROI torch metrics, test(policy): cover missing signal states, docs(handoff): document engine integration. Commit one cohesive improvement, context entry included where practical.
3. Push authorized owned branch immediately (initial: git push -u origin feature/ai-engine; subsequent git push origin feature/ai-engine). Mark PUSH_PENDING on network denial/failure; actual local commit retained. Push successful != tested remotely.
4. CI runs in parallel; check actual CI evidence before dependent gates and release. If failure, create focused fix commit after tests; document failing SHA and result. Never claim all tests passed because a commit exists.
5. Continue independent work while CI/push/network/remote notebook runs, with separate nonoverlapping files/worktree if safe and authorized, no overlapping Git operations on one branch. Queue next push when prior completes. Don't bypass checks to chase count. Context logs record actual SHA/push/CI state with follow-up updates rather than self-referential commit metadata.
6. Publish Ankit-owned PR and release package only after reproducible applicable tests; Devraj reviews exact source SHA and merges into agreed Android integration branch/reference, then actual phone parity and final PR. Both sign off. Never auto-merge base; explicit approval for release and private artifact sharing.

**25–40 meaningful commits** is planning estimate only (possibly fewer or more). 120 pushes/commits not mandatory unless organizer confirms documented requirement. Example rough distribution:
| Work | Meaningful commits estimate |
|---|---:|
| repo setup, contracts, dependency lock, CI | 4–5 |
| validated loader, schema fixtures, recorder interface | 3–4 |
| reference quality/track/light/geometry/motion/anchor | 7–9 |
| policy, recovery, verifier/security fixtures | 4–6 |
| Kotlin engine ports, runtime contract, model provisioning, parity CI | 5–8 |
| real calibration/evaluation/reports, presentation, final handoff | 4–6 |

Count follows real work; don't artificially split/join commits or claim number achieved without git log. Commits and pushes are distinct; push each verified cohesive change or batch if network/CI limits make sense. Devraj can begin integration on stable milestones instead of waiting until end. At most two tiny local tasks, one costly remote job; use CI, not laptop, for heavy tests/build.

## 6. Final deliverables and presentation evidence (Ankit)
Build these in actual repo, following existing layout to avoid duplicate directories:
- lab/ executable reference, exact requirements/lock, CLI, fixtures, unit tests and documentation.
- agreed isolated engine-core/ source/module and compatible build/test configuration; production numerical code, typed API, exceptions/reason handling; golden vectors plus native/Python parity runner. Devraj should not port algorithms from a notebook; app-specific bindings only. If specific platform constraint forces implementing a helper in Android, agree ownership and hand off exact testable interface and results.
- contracts/ versioned schemas/fixtures, config/ development and (only when validated) frozen thresholds + SHA/run metadata.
- models/manifest.* plus licensed pinned build/provision script and exact retrieval source/private artifact/releases; verified digest and runtime instructions. Do not commit binaries/raw data; release package may contain only rights-cleared asset/artifact when access/sharing approved.
- run manifest/calibration eval pipeline, sanitized run.json/CSV/log links and plots, grouped split and labels at authorized storage, no customer data in Git.
- CI checks for portable engine and Python, locked deps, golden vector and verifier; actual app CI owned by Devraj. Record test fixture/replay/phone proof separately.
- reports/ML_EXECUTION_REPORT.md (scope, branch/commit and proof index, design/algorithms/model identity/config, data sources + counts/split, verified results/metrics/failures, actual timings/resources, parity, limitations, deferred modules). Include tables/plots populated from measured CSV, exact denominators and abstentions; claims mapped to verification. No fabricated graphs, screenshots or results.
- reports/DEMO_EVIDENCE.md (demo scenario, real capture and fallback, expected/observed, evidence links, actual recorder video/screens artifacts from Devraj, feature status, benchmark proof, who operates and presentation narrative; do not silently omit failed cases). Ankit owns pitch/submission.
- context/handoffs/DEVRAJ-INTEGRATION.md: fill all required fields and mark appropriate readiness. This is Devraj's executable coding-agent handoff: exact source SHA, file paths, API and example payload, model/config checksums, Gradle/runtime dependencies that Devraj adds, how to test golden fixtures, how to wire app-owned adapters, failure/rollback, actual results/blocked and actual post-integration QA commands/proof. No generic "integrate with Android" instructions.
- Versioned release manifest + allowed assets/checksums, exact branch/PR and reproducible clean checkout instructions. Ankit verifies fresh checkout artifact retrieval and CI independently, not just working tree.
- After integration, Devraj supplies app revision, actual device logs/exports, offline clean install, signing/tamper & lifecycle, 30-session performance/stability. Ankit runs reference vs device parity and physical/heldout evaluation; report/fix owned bugs and handoff updated SHA. Release labeling distinguishes READY_FOR_INTEGRATION from DEVICE_VALIDATED. Unknown cannot be a completed gate. If timeline ends first, report exact scope/limitations and working fallback.

## 7. First prompt for Ankit's Codex
> Read AGENTS.md, V4 blueprint/audit, relevant original team docs, 09 and 10, context/STATUS.md and decision 0001. We are exactly Ankit and Devraj. I own all non-Android work, including a fully executable self-contained AI engine and Kotlin-compatible numerical code, data/QA design, evidence, presentation and handoff; Devraj owns the complete Android app, device bindings/build/tests and integration. Inspect actual repo/remote/status and preflight Git/GitHub, Python, CI, approved network, Kaggle if available; do not print credentials. Ask for missing URL/base/branch and permissions only. Propose specific ML0 plan, shared module boundary and tests; obtain approval before coding/remote work. Once I approve the repository, feature/ai-engine branch and routine Git pushes, implement coherent increments, run exact tests, commit and push right away. CI/network/remote waits must not stall independent tasks. 25–40 meaningful commits is an estimate, not quota. Update context every iteration. No heavy local computation, training, large downloads, public uploads, paid jobs or unauthorized Android edits. Deliver tested engine, pinned assets/config, reproducible tests, results and complete Devraj integration guide; only claim actual proven readiness.

## 8. Official references checked for this runbook (18 Dec 2026)
- Codex permissions and network: https://developers.openai.com/codex/agent-approvals-security (redirects to official ChatGPT Learn documentation).
- Codex worktrees: https://developers.openai.com/codex/app/worktrees
- GitHub CLI login: https://docs.github.com/en/github-cli/github-cli/quickstart
- Kaggle official CLI/authentication: https://github.com/Kaggle/kaggle-cli/blob/main/docs/README.md
- Kaggle kernel push/status/output: https://github.com/Kaggle/kaggle-cli/blob/main/docs/kernels.md
- Colab resource/access limitations: https://research.google.com/colaboratory/faq.html
- Google AI Edge Interactive Segmenter: https://developers.google.com/edge/mediapipe/solutions/vision/interactive_segmenter
- Official Android model example: https://github.com/google-ai-edge/mediapipe-samples/tree/main/examples/interactive_segmentation/android
Actual installed versions, repo, CLI auth, remote quota, model files/license, Android runtime and cloud access are NOT verified. Docs reviewed via web search; direct local manual fetch failed due to network restriction. Confirm live behavior in actual coding environment before actions.

## 9. Approved implementation workflow (18 Dec 2026)
Ankit approved ML0–ML8 on feature/ai-engine, every verified cohesive commit and push, lightweight local dependencies, hosted CI and free private Kaggle as required. Main branch protection setup is deferred. CI is limited to necessary hosted compile/test/parity work; do not add duplicate Android or unrelated workflows.
