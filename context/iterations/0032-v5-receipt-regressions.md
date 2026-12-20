# V5 portable receipt regressions

Clean baseline a12de0e. Added six synthetic regression cases for V4 archives with optional Android advisory payloads, payload byte changes, and exact config binding when two snapshots carry the same version label. The portable verifier passed without implementation changes. From lab, `.venv/bin/python -m pytest -q` passed 57 tests. Real Android archives and interpretation of Devraj's three-field output remain candidate integration checks. The V5 handoff lists the two verifier commands and what to capture alongside their results.

Commit `7adf0e0` pushed to feature/ai-engine. [Hosted run 50618499245](https://github.com/ankit-choubey/AsliShot/actions/runs/50618499245) succeeded, including Kotlin/OpenCV Gradle tests and Python with native replay parity. These are fixture checks.
