# Third-party dependencies and assets

## MagicTouch interactive segmenter

Google AI Edge / LiteRT Community, [pinned model repository](https://huggingface.co/litert-community/MediaPipe-InteractiveSegmenter-MagicTouch/tree/61de3ef0dcf18e1ad21636bb206439dff5cf516d). Upstream repository declares Apache-2.0. The task bundle is acquired separately; include applicable upstream attribution and the included `models/LICENSE-MAGICTOUCH.txt` with redistribution. See `models/manifest.json` for exact asset identity. No private datasets, custom training or passive classifier weights are required.

## Reference dependencies

NumPy (BSD-3-Clause), OpenCV (Apache-2.0), Pillow (HPND), jsonschema (MIT), cryptography (Apache-2.0 or BSD-3-Clause), pytest (MIT). Exact versions and transitive dependencies in `lab/requirements.lock`; their distributions include license notices. Kotlin and kotlinx.serialization are Apache-2.0. Android dependency notices and packaged native binaries are Devraj's integration responsibility.

## On-device AI models and runtimes (Android app)

None of these were trained by us. None of the model files are stored in this repository.

| Component | Used for | Licence (as stated by publisher) | Source |
|---|---|---|---|
| Gemma 4 E2B (`gemma-4-E2B-it.litertlm`) | Checks a customer's complaint against the photo | Apache-2.0 | [litert-community/gemma-4-E2B-it-litert-lm](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm) |
| LiteRT-LM Android 0.16.1 | Runs Gemma on the phone | Apache-2.0 | [google-ai-edge/LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) |
| imdet PE-Core Small (`imdet_pe_small.onnx`) | Experimental AI-made image score | Apache-2.0 | [Deckard618/imdet](https://huggingface.co/Deckard618/imdet) |
| ONNX Runtime Android 1.32.0 | Runs the detector | MIT | [microsoft/onnxruntime](https://github.com/microsoft/onnxruntime) |
