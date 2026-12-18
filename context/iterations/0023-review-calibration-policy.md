# Iteration 0023 — pre-handoff review: calibration and recovery safeguards

Baseline 7dae547 pushed, CI 50344905428 success. Retain invalid attempts and distinguish sufficient usable claim measurements/groups rather than requiring every attempt to succeed or counting invalid reports as validated. Freeze record pins exact config/report hashes; heldout checks group/session/digest leakage. Recovery accepts device-approved action allowlist and rejects invalid budget. Added development-only descriptive response/plane/timing bands computed from existing thresholds; no physical decisions enabled. Regenerated shared golden from actual reference. Local suite 38 passed in 0.74s; hosted final regression pending.

Commit f900786aa1844f3bb96b8a7cf0314e24f449499b pushed; hosted run 50345658444 completed SUCCESS, job 155309432489 confirmed actual OpenCV adapter test, BUILD SUCCESSFUL, shared parity and 38 Python tests.
