# Complete reusable OpenCV primitive binding

`OpenCvBackend` implements `CvPrimitives` using the standard OpenCV Java API. The hosted JVM test uses `org.openpnp:opencv:4.9.0-0`; Android uses its own initialized OpenCV library (`org.opencv:opencv:4.12.0` is proposed to match reference Python 4.12). Devraj can consume this source with the Android OpenCV dependency or its compiled adapter jar plus Android-provided OpenCV classes. Do not package desktop OpenPnP natives in the APK. Android actual library/version and device parity must be checked.

Call `Engine(OpenCvBackend())` after initializing OpenCV. The adapter owns corner settings, histogram-normalized forward/back LK, RNG/RANSAC, anchor warp and validity masks; no numerical algorithm needs porting by the Android agent. Every native Mat is released on all paths.
