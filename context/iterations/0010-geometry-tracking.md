# Iteration 0010 — tracking and reference-plane geometry

Baseline 3d71950 pushed. Added OpenCV corner/forward-back LK/RANSAC primitives, safe warp to anchor, sequential retention, spatial spread, deterministic reference fit/validation split and scoped residual summary; Kotlin reusable geometry and tracking logic invokes injected platform primitives. Python known 15px translation and 0/3px injected claim residual tests, degenerate line rejection; suite 13 passed in 0.94s at this increment. Kotlin residual fixture pending hosted CI. No device or field data.

Commit 00c97d6 pushed successfully (3d71950..00c97d6).

Hosted run 50336908082 cancelled by subsequent push; cumulative geometry tests included in successful 50337011733.
