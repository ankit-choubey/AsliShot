# V5 R0 preflight and model identity

Initial `feature/ai-engine` checkout clean at `d3cd973c8cfc05a7b7d966adf223e79d9a8cc1b8`. Fetched `main` at `ed89c7d75b891e66b2063dd1da98e5872f2abfaa` and `feature/android-app` at `e5beb9819e04c6184a74a827b07f448b3de0f58b`. AI was ancestor of main by nine commits and of Android by seven. Android was ancestor of main by two merge commits with identical trees. GitHub returned zero workflow runs for those exact tips and successful run 50357209772 for AI parent `242bb7e4c19d6fb13b177ea74294532d9db9890a`.

Reviewed V5 release override against Android source. App branch still parses `MATCH` and emits `NO_ISSUES`. Gemma install checks minimum bytes. The shared V4 config and receipt digest differ from AI, and main uses Kotlin 2.2.21. Integration-dependent changes blocked on Devraj's pushed revision and base approval. R1–R3 remain post-freeze.

Publisher metadata for both pinned model revisions matched Android documentation fingerprints. Added separate identity metadata, a streaming offline verification command, synthetic missing/wrong-size/wrong-digest tests, targeted CI paths and the V5 handoff. No model download or device run. Actual imdet license review remains open due publisher metadata discrepancy. `cd lab && .venv/bin/python -m pytest -q` passed 51 tests. Hosted CI follows the authorized AI branch push.

Implementation commit `e29c7bfe003b9812bc68cc02376ac7d5db633c2b` pushed and verified on feature/ai-engine. [Hosted run 50617784206](https://github.com/ankit-choubey/AsliShot/actions/runs/50617784206) completed successfully, including Kotlin/OpenCV Gradle tests and Python with native fixture parity. Android ref rechecked at the same audited SHA.

Owner follow-up: Devraj’s Android changes and their review move to final candidate integration. This scheduling update changes documentation only.
