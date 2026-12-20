# V5 R0 Android review handoff

The approved R0 scope is the existing offline Gemma inspection and separate physical findings. Devraj owns the app changes and candidate APK. The [V4 integration handoff](DEVRAJ-INTEGRATION.md) still supplies the portable engine and evidence interfaces.

## Review baseline

| Remote ref | Audited SHA |
|---|---|
| main APK source | `ed89c7d75b891e66b2063dd1da98e5872f2abfaa` |
| feature/android-app | `e5beb9819e04c6184a74a827b07f448b3de0f58b` |
| feature/ai-engine before R0 | `d3cd973c8cfc05a7b7d966adf223e79d9a8cc1b8` |

The original audited Android ref `e5beb98` had `SEEN` and `MATCH` only, takes the anchor JPEG and has a `NO_ISSUES` display path. It checks the active attempt, complaint and item before applying an asynchronous result. The successor commit `7482ae7` is reviewed in the final section. Devraj owns the remaining Android changes and candidate gate. Independent portable work can proceed before that review.

The baseline contains Kotlin 2.2.21 and a distinct V4 config under the same `4.0.0-dev` label. Rotation changed from 5° to 30° and nonplanar residual from 1.5 to 1.0 px. Use exact config digests and the matching receipt fixture for each build. Keep the main APK as a separate control and agree the integration base before syncing.

## Model checks

Run the [offline file verification commands](../../models/README.md) on the exact staged Gemma and imdet files before packaging or installing them. The [identity manifest](../../models/vision-identities.json) is separate from the V4 MagicTouch manifest. Check that a missing or invalid artifact makes the corresponding model unavailable. Record actual file identity, runtime version, selected CPU or GPU backend and offline load outcome.

## Candidate acceptance

| Case | Required observation |
|---|---|
| Visible damage, complaint mismatch or uncertainty | `damage=YES` acknowledges visible damage indicators. The specific complaint remains unestablished. |
| No visible damage or contradictory model fields | Scope the negative assessment to the inspected view. Route contradiction to uncertainty or review. |
| Wrong product | `same` governs product association. Treat missing or uncertain results as uncertain. |
| Missing model, malformed/legacy output or stale result | Show advisory unavailable or uncertain as appropriate. Preserve legacy receipt parsing and discard results tied to a different view, item or complaint. |
| Flagged, Suspicious and Retake | Preserve scoped physical findings independently of the model. The former positive title should describe the measured findings without a blanket clearance. |
| Genuine intact and broken controls, wrong item, receipt round trip | Test the same labeled cases on both APKs, distinguish saved from live capture, record sample counts, and verify signed receipt bytes and outcomes. |

After pushing the revised Android commit, provide its SHA, test evidence, build settings, model and config digests, and actual device outcomes. Use the [device evidence intake checklist](../../ml-handoff/ASLISHOT_AI_ENGINE_CONTINUATION.md) for private exports. Baseline and candidate must be separately identified. Candidate review, device validation and promotion are separate gates.

## Signed receipt check at final integration

Run the portable regression from `lab/`.

```sh
python -m pytest -q tests/test_verify.py
python -m aslishot_lab.cli verify --zip /private/baseline.zip --trusted-key /private/baseline-public.pem --expected-claim fixture-claim
python -m aslishot_lab.cli verify --zip /private/candidate.zip --trusted-key /private/candidate-public.pem --expected-claim fixture-claim
```

Replace the paths and expected claim identifier with the actual values. Use the public key for the corresponding build, confirmed through a separate trusted channel. Save the verifier output for both APKs and report build SHA, session ID, exact config digest, whether advisory review was present, signed receipt outcome, and the separate UI headline. Include a candidate case where the model reports visible damage and a complaint mismatch. The verifier confirms signed bytes and bindings under the supplied key. Device observation accuracy and the advisory field interpretation require separate checks against the acceptance matrix.

The portable tests use synthetic V4 receipts with no review, legacy review, and illustrative three-field advisory payloads. They check that the signed outcome remains unchanged, a modified advisory payload fails verification, and a changed config with the same version string still requires its exact digest.

## Native and reference replay

For each APK, obtain the raw session folder, its native-run.json and the exact config used by that build. Run these commands from `lab/` for each export, using a fresh output directory.

```sh
python -m aslishot_lab.cli probe-session /private/export
python -m aslishot_lab.cli replay --session /private/export --config /private/config_snapshot.json --out /private/replay-output
python -m aslishot_lab.cli parity --android /private/export/native-run.json --python /private/replay-output/run.json --config /private/config_snapshot.json
```

Keep the output for each APK. Compare the native engine outcome with the replay outcome and assess the visible Android headline using the candidate acceptance table. Bound parity rejects a native outcome that differs from replay even when source-specific policy reasons differ. The replay assesses engine behavior on exported bytes. Actual on-device accuracy and presentation require the labeled device cases.

## R1 semantic targets and original-resolution crops

The additive portable entry point is `com.aslishot.engine.v5.SemanticCrop.originalBox`. Pass an `InspectionTarget` with a typed surface, boundary, expected component or context kind and half-open upright analysis pixel edges. Supply analysis dimensions, original stored pixel dimensions and the clockwise rotation needed to make those pixels upright. The function clips to the frame, rounds outward against the original resolution, and returns a half-open rectangle in stored pixel coordinates. Use it for a full-frame aspect-preserving analysis transform. Capture paths with letterbox, zoom, mirror or a different crop need their actual transform before integration.

For the candidate, Devraj should compare the output against the original at 0°, 90°, 180° and 270°, including a clipped edge and a missing-part region containing background. Crop original pixels, then rotate the result upright. Record both rectangles, dimensions, rotation, original digest and session/view identity alongside the real diagnostic output. Existing V4 binary masks and capture path remain independent of this API. Python reference `aslishot_lab.v5.semantic_crop.upright_crop` and shared `fixtures/v5/semantic-crop.json` cover the exact pixel convention. Treat the API as an integration proposal until reviewed on both sides.

## R1 advisory provider contract for review

The Python reference `aslishot_lab.v5.vision.VisionProvider` exposes `probe()` and `inspect(Request)` over an injected local or remote exchange. The draft [response schema](../../contracts/v5/vision-inspection.schema.json) binds a result to the exact claim, prompt revision, ordered view IDs and byte digests, optional reference digest, and pinned model revision. A strict parser rejects duplicate fields and malformed, oversized or unbound responses. Inadequate visibility keeps negative damage and missing-component conclusions uncertain. Model errors produce typed unavailable results. Remote use requires explicit consent, and the caller selects the provider.

Devraj should review the draft contract before Android wiring. Supply the real vision-capable endpoint details only if the optional remote mode has approval. Verify device runtime, schema shape, timeouts and status handling with actual authorized inputs. Synthetic injected exchanges cover typed behavior in Python. Actual Gemma, Reskill and Android transport have separate verification gates.

## R1 deterministic capture guidance

Use `com.aslishot.engine.v5.Recovery.next(RecoveryContext)` with a gap derived from actual observations, measured capability/thermal status, consent, remaining time and attempts, and prior completed actions. Record the returned suggestion and debit the attempt/time budget in the authoritative session lifecycle. A language model may inform a gap assessment, while the typed function determines the eligible suggestion. Manual review and finish do not launch capture. The Python twin uses the same 22 golden scenarios, with examples of insufficient time, unsafe capture, prohibited duplicate action and wrong claim type.

## Reference comparison and sparse geometry feasibility

The Python reference loader `aslishot_lab.v5.reference.Reference.load` checks a supplied SHA-256, then parses the version, exact merchant SKU and expected part identifiers. Match readable SKU strings against the reference, and supply a separate alignment and visibility assessment for a component. Missing or occluded observations remain unknown or occluded. A possible missing component requires an expected part and an adequately visible, aligned attachment area. Actual merchant enrollment and Android barcode/OCR bindings are integration gates.

The Python sparse prototype `aslishot_lab.v5.reconstruction.triangulate` takes keyed, undistorted track endpoints, calibrated intrinsics and camera-from-world extrinsics. It triangulates with the first pair and checks reprojection against independent additional views. The supplied pose scale defines relative coordinates. Request camera intrinsics/distortion, pose and timestamps, tracks in distinct measured views, and an independently measured scale if metric dimensions are required. Degenerate motion, low parallax, nonpositive depth and excessive reprojection error do not emit a point. Synthetic tests cover these cases. Phone pose estimation, robust track selection, device thresholds, spatial display and optional ARCore integration require further implementation or device evidence.

The optional server-side `HttpsVisionExchange` sends the draft JSON to a configured HTTPS endpoint with an explicit credential and finite timeout. It rejects redirects, requires consent even if called directly, and limits the response read. The adapter is exercised with mocked HTTP I/O. No Reskill endpoint or model is configured. Before enabling a real provider, confirm authorization, modality, credentials, payload and response compatibility, and measure latency separately.

The anomaly baseline `nearest_normal_distance(normal_descriptors, inspected_descriptors)` provides a raw per-patch cosine distance for same-model descriptors. It requires separately validated normal reference memory, consistent preprocessing and an independent labeled benchmark before interpreting or displaying the distances as defect evidence.

### Portable Android adapter entry point

`com.aslishot.engine.v5.VisionProvider` accepts `VisionCapabilities`, a pinned model revision, and an exchange callback. Build `VisionRequest` from the frozen current claim and inspected `VisionView` byte arrays. The portable provider verifies response binding and scopes damage, association and component fields. The platform exchange owns the byte limit, strict JSON/schema decoding (including duplicate rejection), runtime timeout and conversion to typed `VisionResult` failures. Verify that item/claim edits and a new capture invalidate any cached response. Keep R0 on its existing approved Android adapter until joint review of this R1 proposal.

### Anomaly and spatial checks

From `lab/` run `python -m scripts.evaluate_v5_anomaly /private/descriptors/manifest.json --threshold <frozen-threshold>`. The manifest carries `extractor`, `revision`, `license` and `examples`. Each example carries `item_id`, object `group`, `split` (reference or heldout), `label` (NORMAL or ANOMALY), relative descriptor `path`, `sha256` and `source`. Descriptor files contain JSON matrices with one row per patch. Use the same frozen extractor, preserve group separation and select the threshold independently before this evaluation. The report retains unavailable cases in attempted counts. Actual descriptor extraction, negative examples, localization masks and device profiling are pending.

`measured_spatial_map` exposes one sample per supplied track with source pixel links, a relative point only when triangulation checks pass, reprojection errors and failure reason. Device overlays must respect the source-view pixel transform and keep unavailable tracks visible as unavailable. The prototype generates measured points and explicit missing samples. Device track selection, pose calibration and validation remain open.

## V5 verification ownership and current gate

| Workstream | Portable delivery | Devraj verification or remaining dependency |
|---|---|---|
| R0 APK comparison | Model verifier, V4 signed receipt and live/replay outcome parity | Candidate APK, three-field headline, real signed ZIPs, actual device timings |
| R1 semantic crop | Original-pixel mapping Kotlin/Python and shared golden cases | Verify actual CameraX crop/orientation and bind source-view identity |
| R1 guidance | Kotlin/Python typed policy and shared recovery cases | Wire verified gaps, consent and device budgets into Android lifecycle |
| R1 vision | Draft response schema, Kotlin/Python provider checks and optional Python HTTPS exchange | Joint contract review, strict platform decoding, Gemma and authorized API device smoke |
| R1 reference | Digest-bound Python SKU and expected part comparison | Merchant reference provenance, readable OCR/barcodes and aligned attachment photos |
| R2/R3 geometry | Known-pose triangulation and sparse source-linked map prototypes | Actual calibrated pose/IMU/tracks, robust pose estimation, device parity and held-out gates |
| R2 anomaly | Normal reference cosine scorer, corpus audit and frozen threshold evaluator | Measured descriptors, rights-cleared labeled benchmark, mobile profiling and thresholds |
| R2/R3 digital and production | Existing V4 integrity and pinned model checks | Regional detector benchmark, passive recapture/localization, ARCore, tenant history, C2PA, SDK and production backend deployment remain roadmap work |

### Backend prototype

`aslishot_lab.v5.vision_service.create_app(authorize)` provides `GET /health` and `POST /v5/inspection`. The host-supplied authorization function resolves the bearer credential to a tenant-scoped `VisionProvider` and owns tenant quotas. The route validates consent, content size, exact image digest and provider status. Run `python -m pytest -q tests/test_v5_vision_service.py tests/test_v5_transport.py tests/test_v5_vision.py` from `lab/` for the credential-free mock acceptance suite. The production host still needs enrollment, TLS termination, tenant quotas, request deduplication and infrastructure validation. Devraj verifies the actual optional endpoint and device behavior using authorized test inputs, with no external call required for the offline path.

## Copyable candidate verification task

> Pin the main control APK and your V5 candidate by source SHA, APK SHA-256, config digest and model identity. Keep actual camera and model checks on the Android side. Use the V5 candidate acceptance table to record the returned `damage`, `same`, `match` values and screenshot or summary of displayed headlines. Verify stale-result discard, offline model load, a runtime failure, Flagged/Suspicious/Retake, and valid and altered signed evidence. Run the export, replay and verifier commands above against each APK's own inputs. For candidate modules you choose to wire after joint review, record which paths were enabled and verify each against its dedicated checklist. Supply sanitized results and actual timings with raw consented exports through the agreed private channel. Identify unavailable checks and their cause. Keep production promotion separate from verification.

For Ankit-side review, compare the two APKs only on matching labeled scenarios with the corresponding config and input bytes. Report measured counts and abstentions by task. A mocked provider result, synthetic patch descriptor, or generated camera pose cannot establish field accuracy. See [the V5 execution status](../STATUS.md) for scope and open work.

## Paired Android benchmark export

Keep one private JSON file alongside the two builds' exports. At the top level include `baseline_build`, `candidate_build` and `cases`. Each build object contains the actual `source_sha`, `apk_sha256`, `config_sha256` and `gemma_sha256`. Record each pre-labeled scenario once, with a unique `case_id`, `mode` (SAVED or LIVE), `truth` (DAMAGE, INTACT, WRONG_ITEM or SAME_ITEM), and a `baseline` and `candidate` result. Both saved runs should use identical original bytes. Both live runs should use matched objects, claims, device settings and lighting. Preserve respective capture IDs and export bytes.

Each side's result contains `session_id`, `damage`, `same`, `match`, `physical_label`, `blanket_clearance` and `elapsed_ms`. The three model answers use YES, NO, UNCLEAR or null as observed. Set `physical_label` to the observed label or null. Set `blanket_clearance` from the actual displayed summary and preserve its screenshot or text in the private export. Use measured milliseconds, or null when timing was unavailable. Keep the original image, logs and signed ZIPs as specified above. Supply the signer public key separately through the trusted channel.

Ankit runs `python -m scripts.compare_v5_device /private/case-pairs.json` from `lab/` to count correct, incorrect, unavailable, blanket clearance and timings per mode. Damage scenarios use `damage`; wrong-item scenarios use `same`. Legacy missing fields remain unavailable. Pair coverage, receipts, native/reference parity, systematic misses and any recommendation to enable a feature are reviewed after this report. This script evaluates the labeled device test data and cannot establish the accuracy of unrepresented categories.

The portable `Reuse.candidates` filters caller-authorized history to the specified tenant and returns exact and dHash candidates without issuing a fraud decision. Confirm the tenant boundary at the storage query, keep the existing dHash preprocessing, and manually review near matches. This library does not provision a history backend.

## Public benchmark disposition and next evidence

The [V5 public benchmark](../../reports/V5_PUBLIC_BENCHMARK.md) records actual pinned ONNX and pretrained ResNet results by category. The regional implementation is an advisory candidate. Same-case controlled inserts showed higher regional AUROC than the V4-style center input, but the whole-image detector had frequent false positives at the diagnostic threshold. Use the listed metrics as development evidence. Keep the APK verdict/display wiring subject to real labeled device acceptance.

| Devraj supplies privately | Ankit-side follow-up |
|---|---|
| Two build identifiers and a paired case JSON for the same pre-labeled scenarios, including damaged/intact and same/wrong-item cases | Run the paired scorecard and compare correct, incorrect and unavailable outcomes, false reassurance and measured latency separately for live and saved cases |
| Exact config, raw session folders, native-run JSON and original images for both APKs | Probe and replay each export against its own config, compare native parity, isolate capture or engine discrepancies and provide verified AI-side fixes |
| Actual signed ZIP per APK, independently trusted public key, and matching claim identifier | Verify hashes, signatures, claim bindings and changed-payload rejection |
| Exact Gemma file digest, runtime/backend, field-level outputs, display text and recorded timings for success and failure scenarios | Verify artifact identity, assess advisory scope and stale-output behavior, and report each observed regression without inferring missing fields |
| For multi-view experiments, calibrated camera intrinsics, distortion, timestamps, matched tracks and poses from distinct views, plus independent scale evidence when available | Validate track and pose conventions, run reprojection and geometry diagnostics, then measure accuracy/abstention on held-out sessions |
| For optional online mode, approved provider capability and actual response/status samples with sensitive fields removed | Check request/response contract and error behavior. Use a separately authorized environment for any live request |

Real device comparisons should begin where event permission and available fixtures permit. For wider physical claims keep the G0/G1 commissioning and group-disjoint G2/G3 validation from the physical QA protocol. Model anomalies and regional forensics need relevant product images, material variation, real localized edits and disjoint generator/source groups. Production C2PA trust, SDK, ARCore and deployed tenant infrastructure still require implementation and qualification.

The Python `estimate_relative_pose` diagnostic now proposes camera-from-camera rotation and unit translation from undistorted paired tracks and a supplied calibration matrix. It rejects insufficient, planar/rotational, cheirality and low-parallax solutions. The proposal is relative scale. For on-device qualification, use a third measured view and independently check reprojection and rotation against the recorded device geometry. Kotlin motion/capture and release policy remain on their established path pending this qualification.

## Read-only review of Android commit 7482ae7

The updated Android source arrived at `7482ae7fa2d7a0f65c36ee251ba4a13becce8fbd`. It adds claim-specific prompts, optional serialized `damage` and `same`, a stale check that includes claim kind, and a damage JPEG enlarged to a 1280-pixel long side. The JPEG still comes from the existing anchor and therefore has that anchor's original detail. This audit read the source and test files. There is no Android build or device result for this SHA in the reviewed evidence.

| Case to close before the candidate gate | Observed at 7482ae7 | Expected in Devraj's release test |
|---|---|---|
| `damage=YES`, `match=NO` or `UNCLEAR` | `AiReview.headline()` separates the two. The primary `Headlines.passed` title/line ignores `match` and says “Damage found” with generic share guidance. | The primary headline acknowledges visible indicators and the accompanying text states that the specific complaint is unconfirmed. |
| `damage=NO`, `match=YES` | Two output surfaces do not resolve the contradiction into uncertainty. | Treat conflicting evidence as uncertain and route to review. |
| Unexpected `same` in a damage response, or missing/duplicate fields | The parser takes the first matching line and does not receive claim kind. Primary display selects any present `same` before `damage`. | Bind parsed fields to the selected claim kind, and make conflicting or malformed output unavailable/uncertain. Keep legacy receipt readability. |
| Flagged, Suspicious and Retake with advisory damage | Physical headline takes precedence. | Retain the scoped physical finding and show an explicitly advisory, separate vision finding when applicable. |
| No vision result, legacy result or weak physical checks | Primary display can say “Real item captured”; the physical display path can say “Real object check passed”. | Describe measured physical observations and uncertainty. The signed V4 outcome and original evidence must remain intact. |

Devraj owns the Android parser, display and build fixes. Include exact phone outputs for these cases, actual model asset digest, and APK and source SHA with the candidate export. Use the paired scorecard and verifier commands above afterward. The baseline APK `ed89c7d` remains the comparison control.

### Tenant-mode retry and quotas

The optional WSGI host accepts `create_app(authorize, store=InspectionStore(private_sqlite_path))`. The host resolves each authenticated credential to `TenantAccess(tenant_id, provider, quota)`. Requests use `Idempotency-Key`, and clients retain the same key and exact encoded request on retry. Completed retries replay the stored response, simultaneous retries receive 409 IN_PROGRESS, changed bodies receive 409 CONFLICT, and new attempts over the tenant quota receive 429. Tenant identity comes from host authorization. The existing unconfigured mock path remains available for local acceptance tests.

Use a private database on one host, keep the retention period longer than the upstream request deadline, and schedule removal of expired rows if the service is idle. Responses may contain advisory descriptions and require protected storage. This configuration needs a real authentication issuer, TLS termination, server timeouts, quota policy and retention approval before deployment. Devraj only wires this optional path when approved, with user consent and a host-managed credential. Retest repeat/collision/over-quota behavior against the actual deployment. The portable offline engine uses its current runtime path.

### Optional original-image C2PA check

Use the lab command `python -m scripts.verify_content_credentials /private/original.jpg` with the pinned `c2pa-python` version in the provenance test requirements. Supply an approved local PEM file with `--trust-anchors` when testing a particular trust set. Keep the exact original bytes. Collect the JSON status alongside the V4 signed package verification and evidence source. C2PA verification uses the upstream reader with remote manifest and OCSP fetching disabled. The app's capture and package outcome remain separate from this advisory check. Hosted fixture acceptance exercises a signed upstream test image, an unsigned generated image and malformed local trust input. Production trust anchors and enrollment remain a deployment dependency.

### Merchant challenge and signed package boundary

`MerchantChallenges.issue(tenant, claim, signer_key_id)` returns exact request bytes, request SHA-256 and expiry. The authorized merchant host supplies tenant and claim identity and the previously enrolled P-256 signer key ID. Send the byte-exact request to the permitted capture process. If implementing this optional path, Devraj includes those original bytes as `request.json` and binds their SHA-256 in the existing V4 manifest. After receiving the ZIP, the host invokes `verify_response(tenant, challenge_digest, zip_path, enrolled_public_pem)`. This calls the established archive verifier and atomically consumes the challenge only after a valid matching response. The same challenge cannot authorize two accepted responses. Verify cross-tenant rejection, signer mismatch, expiration and duplicate responses in the real host integration.

This establishes receipt response binding to an expiring merchant challenge. Camera attestation, scene truth and capture freshness are still reported by their separate gates. Deployment requires an authenticated merchant and device enrollment workflow, protected SQLite storage or an agreed shared backend, time policy and expiry cleanup. The existing offline submission route is available independently.

## Remaining evidence and release inputs

| Gate | Exact input Devraj or the owner supplies | Verification and owner |
|---|---|---|
| R0 candidate | Control APK at `ed89c7d`, candidate source and APK digests, frozen configs, Gemma file digest and runtime versions. Matched intact, damaged, wrong-item, weak physical, stale and unavailable cases with actual `damage/same/match` and displayed text. | Devraj resolves the parser/headline findings in the Android review and runs both APKs offline. Ankit runs the paired scorecard and reports outcomes and abstentions. |
| V4 receipt and engine parity | Each APK's raw session, original image, frame/mask/sensor files, config snapshot, `native-run.json`, signed ZIP, expected claim ID and signer public PEM through a trusted channel. | Ankit runs probe, replay, parity and signed package checks, then fixes any portable discrepancy on the AI branch. |
| Pose, spatial map and optional ARCore | Device model, capability probed, undistorted pixel tracks from three or more distinct views, intrinsics/distortion and orientation, camera/IMU clock and poses, comparable held-out objects and independent scale if metric output is desired. For ARCore add frame-aligned raw depth and confidence with units and SDK version. | Ankit checks numerical isolation, pose/reprojection, scale and held-out error. Devraj owns actual Native/OpenCV and ARCore acquisition and mobile validation. |
| Model research-to-device promotion | Consented, rights-cleared product images with normal and defect labels, localized annotations, diverse source groups, and fixed independent holdout. For edit detection add true localized edits plus unchanged controls. | Ankit runs model comparison and freezes thresholds before held-out scoring. Devraj profiles only approved candidates for latency, memory, thermal and offline behavior. |
| Merchant host and C2PA trust | Approved deployment environment, authorization issuer, tenant/rate/retention policy, genuine approved upstream model/endpoint, enrolled public signer and approved local C2PA trust anchors if used. | Ankit owns host qualification and checks concurrency, tenant isolation and retention. Devraj verifies authorized online opt-in and actual signed challenge response. Hosted fixture results do not qualify production trust or deployment. |

### Optional ARCore raw depth adapter boundary

The portable entry point `com.aslishot.engine.v5.RawDepth.summarize` and its Python reference accept packed little-endian D_16 millimeters, matching Y8 confidence, and a binary target already mapped onto the native depth raster. The Android adapter must check Depth API capability, close both images, honor plane row and pixel strides while packing, and map the target using the actual camera-to-depth transform. Pass frame, depth and confidence timestamps and the last accepted depth timestamp. The summary accepts only a fresh aligned sample, counts valid pixels above the configured confidence threshold, and emits median distance to the camera plane only when count and coverage pass. [Google ARCore Raw Depth](https://developers.google.com/ar/develop/java/depth/raw-depth)

Verify actual matching timestamp behavior, nontrivial row stride, target mapping in all supported rotations, and the unavailable path on unsupported hardware. Export both original planes, dimensions, strides, timestamps, orientation and transforms along with a measured flat control at independently known distances. Compare against the portable reference. Sensor depth and visual geometry remain scoped measurements. No physical verdict threshold is supplied by this module.

## Copy-paste message for Devraj

```text
Devraj, please integrate the AsliShot V5 candidate using this handoff.

Handoff: https://github.com/ankit-choubey/AsliShot/blob/feature/ai-engine/context/handoffs/DEVRAJ-INTEGRATION-V5.md
Pinned AI revision: https://github.com/ankit-choubey/AsliShot/commit/d0292834b1509cb75ecc98e9c7dee6114d2e3c3e

Build the candidate on your integration branch and keep the main-based control APK at `ed89c7d` separate. Integrate the portable engine, exact config, pinned offline models, and existing V4 export/signing flow. Close the parser and headline cases from the review of `7482ae7`, especially visible damage with complaint mismatch, contradictory or malformed fields, and stale or missing model output. Enable optional R1–R3 modules only after their corresponding review and device checks.

Test both APKs offline on matched intact, damaged, wrong-item and same-item cases. Use identical originals for saved-image tests and label live tests separately. Check Flagged/Suspicious/Retake, model load and failure, stale-result discard, original image linkage, and valid versus tampered signed ZIPs. Follow the handoff commands for session probe, replay, parity and receipt verification. Mark each case passed, failed or unavailable with its reason.

Please send me privately:
- Both APKs or private build links, Android and AI commit SHAs, APK SHA-256s, exact config/model hashes, device/OS and runtime versions.
- `case-pairs.json` in the handoff format, actual `damage/same/match` values, displayed headlines or screenshots, measured timings and relevant filtered logs.
- Each tested attempt's original `session.json`, original image, all referenced frames, masks and sensor CSVs, exact `config_snapshot.json`, `native-run.json`, and model manifest where applicable. Preserve relative paths and bytes. Include failed and inconclusive attempts.
- An actual signed evidence ZIP for each APK, expected claim IDs, and the public signer PEM for each build through a separate trusted channel. Keep private signing keys and credentials on your side.
- If an optional feature was enabled, its specific evidence from the handoff. For ARCore include the raw depth/confidence planes, strides, timestamps, transforms and known-distance controls. For merchant/provider tests include sanitized results, statuses and timings.

Send the private export link and any blockers once the candidate tests finish so I can run the independent AI-side comparison.
```
