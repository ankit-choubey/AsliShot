# AI in the app: what it does, how to install it, what was measured

Everything runs on the phone. The app has no internet permission. We did not train any model.

## What decides, and what only advises

| Part | What it does | Can it change the verdict? |
|---|---|---|
| Fixed rules over engine measurements (`verdict/Verdict.kt`) | Flagged / Suspicious / No issues / Retake, from the shape seen during the slide and the torch response | This **is** the verdict |
| Gemma 4 E2B, on-device language model (`ai/`) | Looks at the captured photo and says whether it appears to show the customer's complaint | No |
| imdet PE-Core Small detector (`upload/AiDetector.kt`) | Experimental AI-made score for an uploaded photo | No |
| File markers and history (`upload/PhotoInspector.kt`) | AI-tool labels inside the file, camera data, reused photos | Separate upload check |
| MediaPipe MagicTouch (`segmentation/`) | Outlines the item when tapped | No |

## Install the language model (Gemma 4 E2B)

Use the **pinned earlier version**. The version published on 14 December 2026 does not load with LiteRT-LM 0.16.1.

| | |
|---|---|
| File | `gemma-4-E2B-it.litertlm` |
| Revision | `0cf3bf1bda` |
| Size | 2,588,147,712 bytes |
| SHA-256 | `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c` |

Download (on the laptop):

    curl -L -o gemma-4-E2B-it.litertlm https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/0cf3bf1bda/gemma-4-E2B-it.litertlm

Put it on the phone, after installing the debug app (tested method; Git Bash):

    export MSYS_NO_PATHCONV=1
    adb push gemma-4-E2B-it.litertlm /data/local/tmp/gemma.litertlm
    adb shell "run-as com.aslishot.app mkdir -p files/models"
    adb shell "run-as com.aslishot.app cp /data/local/tmp/gemma.litertlm files/models/gemma-4-E2B-it.litertlm"
    adb shell rm /data/local/tmp/gemma.litertlm

Without a laptop (not yet tested on a phone): copy the file to the phone, finish a capture, and press
**Load AI model** on the result screen.

The phone needs about 3 GB free for the file and several GB of free memory while the model runs.
Uninstalling the app removes the model.

## Add the image detector (optional)

See `android/app/src/main/assets/detector/SOURCE.txt`. Without the file the app builds and runs, with no AI score.

## How the code starts the model

`ai/GemmaModel.kt`:

1. checks that the model file is in the app's private storage;
2. creates a LiteRT-LM `Engine` on the graphics chip, and falls back to the processor if that fails;
3. sends the photo and a fixed prompt, then closes the engine to free memory for the camera.

`ai/AiReview.kt` builds the prompt and reads the two-line answer. Anything unexpected becomes "could not tell".
The customer's text is passed as quoted data, but a model can still be steered by it; that is one reason it
never decides.

## Using it

Capture an item, mark it, then on the result screen type the item and the complaint and press
**Check complaint with AI**. **Share case summary** sends a plain-text report.

## What was measured (OPPO Reno 12 Pro, 20 December 2026)

Language model, four complaints against saved captures, 17 to 23 seconds each:

| Photo | Complaint | Answer |
|---|---|---|
| Intact white shoe | Sole torn | No |
| Intact white shoe, ordered black | White one arrived | Yes |
| Shoe, ordered a mobile phone | Screen cracked | No |
| Sealed chocolate packet | Torn open | No |

**No photo of real damage was tested**, so we do not yet know how well it confirms damage.

Screen versus real item, one capture of each:

| | Real shoe | Same shoe on a laptop screen |
|---|---|---|
| Points fitting a flat surface | 69% | 90% |
| Misfit from flat | 1.26 px | 0.58 px |
| Torch brightening | 9.6% | 0% |
| Verdict | No issues found | Suspicious |

Detector: an AI-made image scored 0.28 (missed), two real camera frames 0.05 and 0.06, a screen photo 0.28.
It is not reliable and is shown as experimental.

## Limits

- Thresholds were set from very few captures. They are not calibrated.
- Flat items (packets, paper, folded cloth) can show as Suspicious even when real.
- A video played on a screen might pass the shape check.
- Nothing here proves that damage is genuine. A person makes the final decision.
