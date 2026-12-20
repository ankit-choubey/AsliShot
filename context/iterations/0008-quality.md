# Iteration 0008 — per-ROI quality numerical twins

Baseline 52038ed pushed. Added Python and pure Kotlin quality metrics: 8-bit unsigned Y, binary mask erosion, matched REFLECT_101 Laplacian, glare/dark/coverage and config-based reasons. Local Python suite: 9 passed in 0.26s; checkerboard expected variance 25600 matched. Kotlin same golden values pending hosted run. Empty, clipped, dark and blur cases tested. No real capture.

Commit 6b2c1928dbb58952fcbdfb9db8c48184e919bb5a pushed; hosted quality CI run 50335939170 completed success.
