# Required pretrained asset

MagicTouch v2 is the official INT8, stateful two-stage interactive segmenter. `manifest.json` pins the exact upstream task bundle revision, expected SHA-256, size and repository-declared Apache-2.0 license. No trained weights are committed. The earlier 6 MB TFLite is a different API/architecture; do not substitute it.

From `lab/`, use `.venv/bin/python -m scripts.provision_models --destination /path/to/android/app/src/main/assets` before build (on the approved provisioning machine/runner). Use `--offline` on a previously provisioned directory to validate cached bytes. Missing or corrupt asset is explicit failure; the app supports manual ROI selection. The Android app must verify the asset hash and never fetch it at runtime.

Model API: MediaPipe `tasks-vision:1.4.0`, CPU default, upright RGB image, normalized positive tap, task returns float mask. Remote CPU runtime smoke with MediaPipe Python 1.4.0 succeeded (see reports/magictouch-runtime-smoke.json). Android load/inference and user-confirmed outline quality remain unverified until Devraj’s app test.
