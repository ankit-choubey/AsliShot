# Handoff YYYY-MM-DD-NNN — component / artifact

- Date/time (IST):
- From / to:
- Milestone / iteration:
- Status: DRAFT / READY_FOR_INTEGRATION / INTEGRATED / QA_PASS / QA_FAIL / BLOCKED
- Source commit / branch:
- Target Android app/API/config version:

## Delivery
| Artifact/path | Version / exact SHA-256 | Purpose / source |
|---|---|---|
| | | |

Contract version and links, expected function input/output, shapes/dtypes/units, orientation/timebase, preprocessing, output and reason codes, runtime dependencies/asset provisioning/license, CPU/GPU or device resource assumptions. If no ML model is used, say deterministic algorithm.

## Golden verification
- Exact reproduction commands, expected values and tolerance:
- Actual tests run and results / run IDs:
- Synthetic vs actual real captured session identifiers:
- Failure mode / missing asset / invalid data behavior:
- Known limits and blocked features:

## Integration actions (Devraj)
- Specific app-owned platform adapter, engine module consumption, config and asset wiring (Ankit provides completed numerical implementation):
- Required dependencies/versions, CI and offline check:
- Native observation output and captured replay session(s) return:
- Parity acceptance criteria:

## Actual-device QA (Devraj executes; Ankit reviews)
- Device/OS/app build SHA:
- Test matrix and exact outcomes:
- Session/config/model hashes and proof paths:
- Repro for failures; assigned owner:
- Acceptance/blocked and limitations:

## ML/evaluation review (Ankit)
- Parity result (preliminary 5+ / final >=10 actual independent sessions):
- Discrepancies and next action:
- Sign-off only after actual relevant verification:
