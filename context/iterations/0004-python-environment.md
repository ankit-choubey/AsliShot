# Iteration 0004 — isolated reference lab environment

Baseline: 0333852 pushed and verified. ML0, approved. Created lab/.venv with Homebrew Python 3.12.12, installed 6 direct dependencies and resolved lock; only headless OpenCV installed. `lab/.venv/bin/python -m pip check` reported no broken requirements; `cd lab && .venv/bin/python -m pytest -q`: 1 passed in 7.36s. Smoke verified NumPy/OpenCV, Pillow, JSON Schema and P-256 crypto. No model or dataset downloads. Local runtime smoke only. CI NOT_RUN. Next: shared contract draft and loader.

Commit 257dd52 pushed successfully (remote 0333852..257dd52).
