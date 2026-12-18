# Physical Witness recording and validation protocol

**Status: BLOCKED on actual Android recorder.** Ankit confirmed no Devraj export is currently available. The Python reference and device-ready Kotlin engine can be tested independently using synthetic fixtures. No physical metrics, accuracy, or phone performance have been measured.

## Record requirements

Use the same target device profile and consented non-personal props. Record all attempts, including cancellation, invalid/unmeasurable signals and retries, with distinct UUIDv4 session IDs. Capture the original image, upright lossless Y frames, masks, slot metadata, observed torch states/command completion times, camera timestamp source, gyro rad/s and acceleration m/s² with actual sensor source, frame gaps/drop reasons, and native observations. See `contracts/session.schema.json`. Export the folder privately. Never add raw sessions to the public repo.

- `rotation_deg` must be 0 for canonical upright PNG; preserve actual source transform in `transforms`. Mask dims must match frame. `CLAIM` and `REFERENCE` are separate, inside the object; background outside object. Reference user confirms comparable material/same local face or mark unknown.
- Capture real metadata, with explicit nullable unknowns and reasons. A live original link requires actual associated frame ID/time; separate exposures need actual transform and image-verified linkage within 150ms REALTIME. An unverified linkage stays unknown. Record `REALTIME` only when confirmed. Never synthesize metadata to satisfy eligibility.
- Sensor CSV header `timestamp_ns,x,y,z,accuracy,source`; sources `GYROSCOPE`, `LINEAR_ACCELERATION` or `ACCELEROMETER` (latter includes gravity, so timing does not use it). Decimal exact timestamps, strictly increasing. Use one clock basis only where validated.
- For pose 1, record balanced six slots with both rises and falls, >=2 accepted frames in each valid slot and >=2 stable slots per state. Actual state and future completion plus reported state, first stable frame and metadata; the session analyzer uses verified REALTIME state linkage, matched ISO/exposure and known stable focus. Unknown conditions produce unavailable observations. Hold steady under safe torch settings; cancel and lifecycle always turn torch off.
- Motion: capture frames before and during safe sideways movement, with gyroscope spanning frame interval and linear acceleration if available. Avoid rotation; no unsupported angle/translation inference. Preserve original and exact source image bytes.

## Gates

| Gate | Required captures/evidence |
|---|---|
| G0 | 10 actual torch transitions in each of two lighting conditions, stationary matte object. Device/OS/build, camera and timestamp capabilities, actual lock, FPS, latency, settling and thermal. |
| G0b | Textured real 3D object, real flat printed package, screen, cancel, poor light. Real output available, no torch leak. |
| G1 | Five distinct object groups × direct real, glossy screen and printed presentation = 15 sessions. Inspect actual per-region measurements, all failures retained. Feasibility only. |
| G2 | Target 80 calibration sessions (minimum target 40), distinct objects × real/phone display/laptop display/print × two lights. All related presentations of each object stay in one split. |
| G3 | Separate object groups, target 80 heldout (minimum target 40); freeze reviewed config before scoring once. No threshold adjustment after viewing heldout; use new heldout if changed. |
| Native parity | First five real independent sessions preliminary, at least ten final. Exact observation IDs/states/reasons/source session, matching config hash, correlation ±0.01, relative change ±0.01, residual ±0.2 px; additional tolerance in parity.py. |
| Offline integration | Clean airplane-mode app install with preverified model and no INTERNET permission. Verify cancel/background/exception cleanup, one retry, unavailable/manual ROI, signer and tampered package, thirty-run stability, measured FPS/memory/thermal/timing. |

Log object labels before inference; capture no personal/customer images. Distinguish known presentations from actual damage and cause (unknown). Store each attempt and label in a private copy of `fixtures/physical-manifest-template.csv`. `path` is relative to manifest parent, `session_sha256` is the probe-session digest. Groups must never cross splits. Use absolute/controlled private storage for exports. Time and device measurements come only from real device logs. Ankit reviews results and Devraj executes app/device QA.

## Commands (from `lab/`)

```sh
.venv/bin/python -m aslishot_lab.cli probe-session /private/export/session
.venv/bin/python -m aslishot_lab.cli replay --session /private/export/session --config ../config/thresholds.v4.dev.json --out ../runs/real-replay-001
.venv/bin/python -m aslishot_lab.cli parity --android /private/export/native-run.json --python ../runs/real-replay-001/run.json --config ../config/thresholds.v4.dev.json
.venv/bin/python -m aslishot_lab.cli calibrate --manifest /private/physical/manifest.csv --config ../config/thresholds.v4.dev.json --out ../runs/g2
.venv/bin/python -m aslishot_lab.cli freeze-config --config /private/reviewed-candidate.json --calibration-report ../runs/g2/run.json --out ../runs/thresholds.frozen.json
.venv/bin/python -m aslishot_lab.cli eval-physical --manifest /private/physical/manifest.csv --config ../runs/thresholds.frozen.json --calibration-report ../runs/g2/run.json --out ../runs/g3
```

The freeze command needs adequate usable G2 claim measurements plus a reviewed candidate; failures remain in the attempted denominator. Preserve `thresholds.frozen.json.freeze.json` beside the frozen config; evaluation checks exact config/report hashes. The policy currently remains descriptive and INCONCLUSIVE, even with a frozen config, until a separately validated presentation/physical policy is established with real evidence. Group-disjoint results and actual counts, abstentions and failure cases must be reviewed before any new outcome gate is enabled. Synthetic examples and remote model smoke cannot substitute for device accuracy or parity.
