# V5 public benchmark and release decision

These runs measure different tasks from the V4 physical stereo study. The V4 V11 result was six supported scenes out of eight and mean residual delta error of 0.3943 px on the six measured scenes. This benchmark uses labeled image anomaly and image forensics cases, so AUROC and localization hit counts cannot be converted into a physical accuracy improvement over V4. [V4 physical benchmark](PUBLIC_DATA_VALIDATION.md)

## Protocol

- Private Kaggle CPU kernel `theankitchoubey/aslishot-public-diagnostic`, no training and no private images. Select bounded samples by deterministic hash of the image path. Keep publisher train normals in the reference memory and test samples for evaluation. Check source SHA-256 and preserve reported errors.
- For VisA, use 20 reference normals and 16 test normals plus 16 test anomalies per category. Global handcrafted baseline uses averaged RGB and gradient descriptors, while the patch variant uses 49 patch descriptors. ResNet-18 uses the official ImageNet checkpoint, the layer3 feature grid and the same 49-patch scoring. A localization hit means the highest scoring patch overlaps any annotated anomaly pixel. This is a coarse grid hit rate. [VisA data and license](https://registry.opendata.aws/visa/) · [ResNet-18 weights](https://docs.pytorch.org/vision/stable/models/generated/torchvision.models.resnet18.html)
- For imdet PE-Core Small, verify the exact 47,477,440-byte ONNX file against `models/vision-identities.json`. Measure 24 real and 24 generated CIFAKE test images. Test regional behavior separately using 24 matched real-image controls and 24 synthetic top-left inserts made from their paired generated images. Compare center-only with maximum of center and four pixel crops. The CPU Pillow preprocessing is a reference approximation of Android downsampling. [CIFAKE source and license](https://github.com/jordan-bird/CIFAKE-Real-and-AI-Generated-Synthetic-Images) · [imdet source](https://huggingface.co/Deckard618/imdet)

## Kaggle v12 and v13 results

| Run | Category | Global AUROC | Handcrafted patch AUROC | ResNet patch AUROC | Highest-scoring patch hit, handcrafted / ResNet |
|---|---|---:|---:|---:|---:|
| v12 | candle | .504 | .457 | unavailable | 2/16 / unavailable |
| v12 | capsules | .715 | .664 | unavailable | 1/16 / unavailable |
| v12 | pcb1 | .820 | .613 | unavailable | 3/16 / unavailable |
| v13 | fryum | .844 | .770 | .672 | 5/16 / 3/16 |
| v13 | macaroni1 | .637 | .660 | .707 | 2/16 / 0/16 |
| v13 | pcb2 | .922 | .563 | .770 | 3/16 / 5/16 |

The whole-image ONNX diagnostic scored **AUROC .606**. At the diagnostic threshold .5, 21/24 generated images scored positive and 20/24 genuine images also scored positive. The synthetic insert diagnostic improved **AUROC .425 → .629** with regional crops. The score increased in 13/24 matched pairs for regional scoring versus 7/24 for center-only. The inserted corner had the highest regional score in 15/24 composites. A paired bootstrap over the 24 control/insert pairs (5,000 resamples, NumPy seed 2017) gives a descriptive percentile interval of [.102, .319] for the AUROC difference. Sample size, reused corpus, synthetic edits, and 32×32 source images limit generalization. These scores support further regional research and do not establish a production threshold or actual edit localization accuracy.

Both runs completed without image-level errors. v12 took 169.45 s and used ONNX Runtime 1.22.1. v13 took 98.42 s and used Torch 2.11.0 CPU, TorchVision 0.26.0 CPU and NumPy 2.1.3. The ResNet checkpoint SHA-256 was `f37072fd47e89c5e827621c5baffa7500819f7896bbacec160b1a16c560e07ec`. These are whole job times, including I/O, not mobile latency. [v12 exact output](v5-public-benchmark-v12.json) · [v13 exact output](v5-public-benchmark-v13.json)

Reproduce from `lab/` with `python -m scripts.prepare_kaggle_v5_benchmark --out ../runs/fresh-job --kernel <owner/private-kernel> --revision <full-source-sha> --mode <initial|pretrained|ensemble>`. Push the staged private kernel to the authorized account. For initial v12 use `c529d737333ca3443dd26b087f3a52d9c0a29e0c`. For pretrained v13 use `5797171d3e58ed7ccb16a4b137dbf78f86b4d16e`. The original executions used equivalent staging code. Scores include sample paths and exact input hashes. Artifacts contain no images or model files.

## Kaggle v15 final fresh-category comparison

V14 sampled three fresh VisA categories with the predeclared ensemble of handcrafted and ResNet global distances. One input download reset and both methods were compared on the same 95 received images. V15 repeats the same samples, feature extractor and formula with bounded retries. All 60 reference normals and all 96 test images were received. For each feature family, standardize its distance using the median and 90th-percentile spread of normal reference leave-one-out distances, with a fixed .001 scale floor. Average the two normalized distances. No threshold or combination weights were fitted on these 96 cases.

| Category | Handcrafted global | ResNet patch | ResNet global | Ensemble |
|---|---:|---:|---:|---:|
| cashew | .9688 | .8281 | .9219 | .9531 |
| macaroni2 | .3164 | .5430 | .5703 | .5469 |
| pcb3 | .6680 | .7461 | .7422 | .7461 |
| Macro-average AUROC | **.6510** | .7057 | .7448 | **.7487** |

The ensemble improved the handcrafted global baseline by **0.0977 macro AUROC** on these categories. It regressed cashew and was close to ResNet global on average. The ResNet spatial patch hit count was **9/48** compared with **5/48** for handcrafted patches. Both are weak localization results and are kept as research diagnostics. The ensemble is a candidate for independent product tests; category variation and device cost need qualification before release enablement. V15 took 124.68 s for the whole Kaggle job. [V14 with one recorded download failure](v5-public-benchmark-v14.json) · [V15 complete result](v5-public-benchmark-v15.json)

V15 source `0ec5172c8c7a1e029ec3c1bfb96ab030d454a142`, mode `ensemble`. Exact v15 report SHA-256 `a73675dd71db3e01493876fe89a9e9090102bd623e0305d47116f82a1a409466`.
