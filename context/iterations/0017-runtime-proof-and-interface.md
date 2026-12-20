# Iteration 0017 — model runtime evidence and integration refinements

Baseline bbfebfc pushed. Private Kaggle CPU version 3 COMPLETE. Selected run.json SHA-256 51de28f771d366a9e37fa0b25e7352608211137e68931074e8def3765c42a995: MediaPipe Python 1.4.0, synthetic 128x128 RGB, output 128x128x1 float confidence mask range [0,1], repeat max abs difference 0, foreground fraction 0.28778076171875, mask SHA-256 7b2251aa5893f650262f5f5ab9b0ea2ed27781c5040f24eb2befbe30028983ee. Remote total elapsed 40.605s includes installation, download and inference; no mobile timing claim. Version 2 failure stored separately. No weights acquired on Mac.

Wired sensor timing energy into Python/Kotlin session analysis, added receipt/manifest wire DTOs, parity exact config hash check for exported real runs, and Gradle composite build coordinates/public serialization dependency to simplify integration. Local suite 31 passed in 0.30s before final hosted build. CI and actual cross-language fixture status to be checked. Device data remains unavailable.

Commit c0755bf58f00487008be80e0818ebf40951d62fc pushed; hosted run 50341098751 completed SUCCESS, inclusive of shared synthetic parity and interface refinements.
