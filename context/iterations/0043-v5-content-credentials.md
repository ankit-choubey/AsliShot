# Optional C2PA original-media check

Integrated the official c2pa-python reader at version 0.39.2, with remote manifest and OCSP fetching disabled and an optional local trust set. Maps unavailable, missing, invalid, valid and explicitly trusted states without influencing V4 results. Added hash-pinned Linux CI wheel and upstream signed image fixture. Hosted test covers the actual reader, ordinary unsigned media and invalid anchors. Local tests use lightweight path/version checks; real SDK test deferred to hosted job.
