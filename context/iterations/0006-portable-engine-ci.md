# Iteration 0006 — portable engine scaffold and hosted CI

Baseline a371715 pushed. Created standalone Gradle Kotlin/JVM engine with serializable wire DTO, typed input and CV primitive boundary, explicit unavailable analysis placeholder, contract fixture tests. Added a single hosted CI job for Kotlin and Python; no Android build or local Gradle computation. Kotlin compilation and first CI run pending (requires workflow push); no pass claimed. Python contract tests previously 4 passed. Next: ingestion and numerical implementations while hosted runner executes.
