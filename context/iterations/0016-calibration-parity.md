# Iteration 0016 — ML7 grouped evaluation tools and cross-language fixture parity

Baseline bfb4aee pushed. Implemented grouped manifest validation, immutable digest and provenance verification, preserved invalid session denominator, per-presentation counts and distributions, exploratory minimum-count threshold selection, explicit reviewed config freeze with report hash, heldout split guard, parity comparer with exact states/reasons and numeric tolerances. Wired probe/replay/verify/calibrate/freeze/eval/parity CLI. Shared synthetic session generated identically in Python and hosted JVM OpenCV; CI now compares actual native fixture JSON vs reference. Local 31 pytest passed in 0.50s; device data unavailable, no calibration or heldout metrics fabricated. Hosted cross-language parity run pending. Kaggle runtime v2 failed due documented stroke names mismatch; corrected and version 3 pushed (private CPU, 240s).

Commit bbfebfc2890f81903c14bd1cb3f5e4ee92d18299 pushed; CI run 50340576980 pending at next checkpoint.

CI 50340576980 SUCCESS; logs job 155291936355 showed :opencv-adapter:test, BUILD SUCCESSFUL, ASLISHOT_NATIVE_FIXTURE path and 31 Python tests passed. Shared synthetic session native/OpenCV vs reference parity passed. No real phone parity.
