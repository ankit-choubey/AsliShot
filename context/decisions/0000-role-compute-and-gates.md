# Decision 0000 — role and compute clarification

**HISTORICAL / SUPERSEDED for staffing and workflow by decision 0001.** Retain this record for audit; do not use its old three-person allocation.

Date: 18 December 2026 (IST)
Status: proposed execution allocation based on user's stated role split; team acceptance pending for technical merge duty, submission lead and optional Kotlin contribution.
Source: user instructions, V4 blueprint, audit, team docs 01–08.

- AI/ML owner: Python reference/CV, calibration, model selection, export/manifests, independent verifier, numerical contracts and handoff. Devraj owns Android app and production Kotlin ports/integration. Utkarsh owns independent QA and data collection. Devraj technical merges recommended; actual submission owner unresolved.
- No custom training, passive detector or LLM in Round 2 decision path. Physical Witness uses measurements; pretrained segmenter and manual fallback. Heavy compute off user's machine, on approved Kaggle if needed; actual inference and capture offline on phone.
- Python 3.12 local lightweight only; no unsanctioned data upload, credentials, large downloads or remote jobs.
- Final parity uses >=10 actual independent exported sessions; 5 is preliminary. G2/G3 distinct object groups. Development-only configurations yield descriptive measurements/INCONCLUSIVE; recapture gate requires calibrated corroboration, not two weak signals alone.
- Keep original V4 scope/docs unchanged; use 09 addendum for these updates.

Review and confirm with team before implementation and contract freeze. See team-docs/09-ML-OWNERSHIP-AND-EXECUTION.md for detailed audit and execution.
