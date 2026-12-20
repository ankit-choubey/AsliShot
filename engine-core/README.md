# Portable Kotlin engine

Package `com.aslishot.engine`, Kotlin/JVM 2.1.21, kotlinx-serialization-json 1.8.1, JDK 17, Gradle 8.12.1. Hosted GitHub Actions compiles and runs contract tests. The module is Android-independent; Devraj adds it as an agreed project dependency or consumes its JVM jar. Android owns OpenCV and MediaPipe device-specific bindings; numerical eligibility, comparison and policy remain within this module.

Hosted or equivalent development runner: `gradle -p engine-core test --no-daemon`. The engine produces per-region quality, light, geometry, motion and continuity observations from a frozen session through the typed frame/CV adapter. Development and replay results remain INCONCLUSIVE; physical calibration and real device parity are pending. The CV backend must histogram-equalize images for LK correspondence only, preserving original Y for illumination measurements.

## Android source integration

The standalone build has group `com.aslishot`, version `0.1.0`. In the Android settings use `includeBuild("../engine-core")`; app dependencies are `implementation("com.aslishot:aslishot-engine-core:0.1.0")` and `implementation("com.aslishot:opencv-adapter:0.1.0")`. Add the Android OpenCV artifact separately. The composite keeps the OpenCV adapter's project dependency within its own build. If Android Gradle/toolchain requires a different version, agree and verify before changing pins.
