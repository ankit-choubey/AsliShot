# V4 engine wire contracts

Ankit and Devraj agreed to the proposed capture/export schema and isolated Kotlin module. Schema version 4 uses exact decimal-string nanoseconds (signed 64-bit non-negative range), upright analysis pixels, lossless 8-bit Y PNGs and aligned 0/255 masks. Paths are POSIX-relative within a session; readers must also enforce containment and refuse symlinks. Session provenance is LIVE_CAMERA, IMPORT or REPLAY_LAB. Lab replay always reports REPLAY_LAB, regardless of input provenance. A nullable metadata field is unknown; record the corresponding reason in frame reasons or session errors. No nonfinite JSON values.

`fixtures/` contains synthetic contract examples. The partial session has no frames and legitimately reports unavailable evidence. `config/thresholds.v4.dev.json` uses V4 starting thresholds; it has no calibration run and permits at most one additional capture. Neither a development configuration nor replay can establish a positive physical outcome.

Shared field changes require both owners' review. MediaPipe and OpenCV device runtime versions remain to be resolved with the Android integration environment. Ankit owns the complete numerical algorithms; Devraj owns platform bindings and device proof.
