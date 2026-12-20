# Third-party dependencies and assets

## MagicTouch interactive segmenter

Google AI Edge / LiteRT Community, [pinned model repository](https://huggingface.co/litert-community/MediaPipe-InteractiveSegmenter-MagicTouch/tree/61de3ef0dcf18e1ad21636bb206439dff5cf516d). Upstream repository declares Apache-2.0. The task bundle is acquired separately; include applicable upstream attribution and the included `models/LICENSE-MAGICTOUCH.txt` with redistribution. See `models/manifest.json` for exact asset identity. No private datasets, custom training or passive classifier weights are required.

## Reference dependencies

NumPy (BSD-3-Clause), OpenCV (Apache-2.0), Pillow (HPND), jsonschema (MIT), cryptography (Apache-2.0 or BSD-3-Clause), pytest (MIT). Exact versions and transitive dependencies in `lab/requirements.lock`; their distributions include license notices. Kotlin and kotlinx.serialization are Apache-2.0. Android dependency notices and packaged native binaries are Devraj's integration responsibility.
