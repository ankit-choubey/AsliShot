# Iteration 0021 — pre-handoff review: separate JPEG and analysis exposures

Baseline 1290005 pushed, CI run 50343677997 success. Exact timestamp matching was too restrictive for separate CameraX JPEG/analysis streams. Added bounded 150ms REALTIME association only when actual main-to-analysis transform is recorded, exact original JPEG decoded upright and mapped to analysis, and claim/object LK matches have sufficient spread/count/retention and 80% proximity/inliers. MainImage/readMainGray optional native adapter; exact timestamp path unchanged. Unsupported registration remains ORIGINAL_LINK_UNPROVEN. Python original file validation and duplicate original/sensor paths. Python tests: matching separately timed real JPEG fixture verifies image linkage; unrelated flat JPEG rejected; 34 passed in 0.74s. Kotlin same synthetic actual OpenCV test added, hosted CI pending. No hardware association claim.

Commit f1bf6660114666e62c4a55e7bd47f3727a37b76d pushed; hosted CI run 50344156422 SUCCESS.
