# AsliShot V4.0 — Public-data feasibility and validation audit

**17 December 2026 — engineering evidence, not an Android product certification.**

This is a proposed validation addendum to the V4 master blueprint, not a replacement or an edit to it. No custom training or physical acquisition session was performed. The local workspace contained the blueprint, not an Android implementation. The tests use Python on the Mac, not Reno 12 Pro or iQOO 16. Findings do not establish overall authenticity, damage truth, fraud, or population precision/recall. A successful demo requires actual hardware commissioning; a replay is never live evidence.

## 1. Decision

Keep V4 claim-local Light Witness, Geometry Witness, Damage Anchor, evidence contract, recovery and signed receipt. Eliminate the *requirement* to collect a large custom dataset in the hackathon sprint. Implement within-session controls and conservative measurement validity, not a learned presentation decision with unproven thresholds. Public datasets can benchmark isolated algorithms; none inspected supplies the full capture contract (fresh randomized LED challenge, camera exposure/timing, synchronized frames, motion, masks, known presentation and claim condition on our target device). If zero live tests are permitted, the product is only a desktop/replay prototype until a live device test is performed.

## 2. What actually ran

### 2.1 Reference functions and deterministic fixtures

Extracted the Python function blocks from the unmodified V4 master. Actual outputs:

- `light_maps`: 6 synthetic stable slots [0,1,0,1,0,1], OFF code value 80, ON 104, 4096 valid pixels: relative change 0.30, correlation ~1, delta 24, coverage 1.0. Completely clipped slots: `INSUFFICIENT_PIXELS`. Missing reference: `INCONCLUSIVE / NO_VALID_COMPARABLE_REFERENCE`.
- `compare_local_geometry`: planar reference fit with 15 px displacement, 12 held-out reference and 15 claim points: 0 px residual difference; injected 3 px claim deviation: exactly 3 px descriptive difference. These are simulated math cases, not photos of dents.
- `choose_action`: selects feasible SELECT_REFERENCE; returns none after budget exhausted, user refuses, or insufficient remaining time. Four intended scenarios behaved as expected.
- `verify_zip`: valid enrolled P-256 key accepted; 5 invalid fixtures rejected: changed payload, missing file, extra file, wrong key, path traversal. Reference verifier explicitly reports freshness NOT_CHECKED. Not a full security validation or Android Keystore test.
- Detectra preprocessing generated float32 `[1,3,384,384]` tensor.
- OpenCV QR encoder/decoder on 10 clean generated toy codes: 10/10. Not the proposed ML Kit Android integration or a real label benchmark.

### 2.2 Public imagery (30 decoded images; 119,064,694 bytes; network fetch and decode elapsed 47.07 seconds in this run)

ICCIT repo `iamthejahid/recaptured-image-recognition` commit `20c4d12497da884f54c51595f71fc48539dd1f91`: public Git tree count 481 original and 90 recaptured image-file entries. The recapture directory has a literal trailing space (`recapture_dataset/recapture /`). Full paper reports 544+544, full Drive dataset not acquired. Seed 42, sampled 10 images per folder; labels from folders, not audited paired identity. 20/20 decoded. FFT statistic = 99.9th percentile / median of windowed high-pass image FFT magnitude in radial band (40–220 pixels), resized to 640x480. Original scores [13.13,6.61,13.44,14.51,13.79,19.30,25.94,11.39,22.02,8.38]; recapture scores [9.59,14.90,26.69,18.08,19.75,46.30,29.32,21.51,11.74,11.91]. Overlap; not a classification benchmark. pHash (same V4 block) JPEG65 and half-size variants: all 40/40 match threshold distance <=8 (most distances 0, one 2). False-candidate and crop performance not measured. Do not use texture as decisive screen evidence.

Public photometric stereo example repo `dwang0721/Photometric-Stereo` commit `50eb2d73d598d4c722dbc4a480ccd9c5cab5be01`: six real-image TIFFs (cone and sphere, 3 lamps each), not a torch sequence or authenticated flash timestamps. On center ROI with valid Y=11..249, signed median/median absolute changes (Y code units), lamp1→2: cone -1/55, sphere 2/43; lamp1→3: cone 16/28, sphere 3/29. Large local spatial change even when global signed median small. No presentation classification, not a labeled damage dataset. Rights for redistributing assets not established; use original sources under permitted terms.

OpenCV public sample images (box and box_in_scene, aloeL and aloeR): ORB 1500, Lowe ratio .75, V4 homography function. Box: 46 matches, 84.8% 2px inliers, median residual .672px. Aloe stereo: 416 matches, 45.4% inliers, median residual 3.183px, many outlier matches. Different image sizes and camera conditions; these are geometry engineering diagnostics, not a physical classification score. The strict V4 95% planar inlier gate would not accept the box sample on this unnormalized ORB path; do not lower thresholds after seeing an example. Correct resolution normalization, local feature quality, source/target registration and motion checks. Real local claim/reference discrimination remains unvalidated.

### 2.3 Exact pretrained Detectra V3 inference (30 further images)

Model `TensorFold/detectra-v1` revision `2bbc31161daa46932e05ee6f96e7016ee817bbde`. Actual file 43,684,258 bytes; SHA256 `1414b9aafaa01a644ed706224973f09b53a1388282104409862df9893b1b962b` matches blueprint. `onnxruntime==1.32.0`, Mac arm64/Python 3.14, CPU provider, V4 reference preprocessing, threshold .65 unchanged. Session load .048 s, desktop median preprocessing+forward elapsed per group .144–.150 s. These timings do not predict Android/NPUs. No training. Model card says FP16 original graph; Android ORT provider still untested.

| Input group | n | flagged | interpretation |
|---|---:|---:|---|
| JoyCN synthetic e-commerce 5 class groups, row indexes 0,1,800,801,2400,2401,3500,3501,4500,4501 | 10 | 2 | exploratory positive recall 20%; 8 missed |
| OpenFake test, non-personal prompt selection, synthetic rows 8,17,27,36,60 | 5 | 4 | exploratory positive recall 80% |
| OpenFake test, real rows 2,3,16,21,23 | 5 | 0 | 0 observed flags, very small sample |
| ABO catalog images, seeded reservoir sample of catalog image metadata | 10 | 0 | catalog is not verified genuine damaged-return negative GT |

E-commerce raw scores by original order: .091382, .760651, .003324, .000247, .001642, .718496, .000101, .000890, .001721, .011961. No threshold tuning; missing positives matter. Sample selection is exploratory rather than a random product-domain population. General fake detector is not a primary decision. Keep adapter disabled for decisive use; optional advisory output only, with clear raw-score semantics. Compare a second vetted pretrained model under same preprocessing/independent holdout if time permits, not expensive training as critical path.


Model probe rows (no images embedded; dataset source identifiers and hashes):

| Group | ID | class/model | score | elapsed s | SHA256 |
|---|---|---|---:|---:|---|
| ecommerce_fake | 0 | 0 | 0.091382 | 0.155 | `0e52dac9dd6408329726e172a10683bf8ea027ee1def0d56392827fc68b9cf1f` |
| ecommerce_fake | 1 | 0 | 0.760651 | 0.149 | `d5295cdb06a4cc253a6fd3dee2b1f80b5d45c95ea8c0bccfb40a3a66510b4071` |
| ecommerce_fake | 800 | 1 | 0.003324 | 0.164 | `f694ca9a1ed22304713ea68c6704689eac7b3fe2c743bcc608378ec49a0467e4` |
| ecommerce_fake | 801 | 1 | 0.000247 | 0.160 | `6f20855b81c96af65d7210a0112cc1525d06b674b7f1a66c4f321a5e9fc35384` |
| ecommerce_fake | 2400 | 4 | 0.001642 | 0.147 | `f532c9f0bbeb7ac4252e6640363f78a7621787296c4307d78b0b5dccea64e355` |
| ecommerce_fake | 2401 | 4 | 0.718496 | 0.144 | `c3b2a8df53802fa41fafb850aef31e4415560e481d20175b50df56332b730d87` |
| ecommerce_fake | 3500 | 7 | 0.000101 | 0.145 | `7e4f14e39372d17b8b062e9f1459d9152417715220a261618b4227d5dff089a3` |
| ecommerce_fake | 3501 | 7 | 0.000890 | 0.145 | `86dfd29472bd769cae79b06a08c2f5af5970b2b1fd52c550c462ec556450b19e` |
| ecommerce_fake | 4500 | 8 | 0.001721 | 0.160 | `8d79fc096f16092c614d1aa0dac684dc5e502838aa9bb0d94bfa66828ebf7270` |
| ecommerce_fake | 4501 | 8 | 0.011961 | 0.145 | `4bbc5e8c4badba364ff8768910893cf0fe72d081d83c0760cdacdfa450ac7538` |
| openfake_real | 2 | imagenet | 0.000220 | 0.146 | `601f19f200e5e916fbe9c6cdf5dce909582e04cc1943a692498d026a13440169` |
| openfake_real | 3 | docci | 0.000614 | 0.150 | `e05372da434c1a2f34e991f0dedee00fae22cccbf7ab51964a7c61ac8ae41af0` |
| openfake_real | 16 | imagenet | 0.000016 | 0.143 | `6a5ba5a6a4ca678a5c81ec78dc1d19f444a24da3474dba760d29e7766863da23` |
| openfake_real | 21 | docci | 0.000240 | 0.151 | `22020a338b62b688d1d8ba8a460969e8a0afdd1fea6ef25ac6a762ceac1252eb` |
| openfake_real | 23 | docci | 0.025420 | 0.154 | `3a1b30a4a8d0e89f84af6de216d1e8c75b6feddbe4ee1b65b49f77a7131b076d` |
| openfake_fake | 8 | z-image-turbo | 0.004365 | 0.146 | `f4315201dd9349a836a2f9485c838578faba6dfeeef4895cb794df45b086723f` |
| openfake_fake | 17 | z-image-turbo | 0.999747 | 0.160 | `62cd96b0e47149b6ce991b8e7c4a2d0cb757a820a26d8e24ba4ade23f9e07b2d` |
| openfake_fake | 27 | z-image-turbo | 0.998579 | 0.144 | `e56e9fbbb93e058704ae2784bd098b85d7ab28407e8839907f540bca3a69ae6b` |
| openfake_fake | 36 | illustrious | 0.999764 | 0.144 | `e66d3c65663c4b82a423d1e0f66d5d328225ed4c2a20ece5407fbf8dde95e15f` |
| openfake_fake | 60 | ernie-image-turbo | 0.999917 | 0.143 | `19adee50c97bc502f3470aa1664df4a70eb16d9ff64e0a9295bc39dfb1fa61fb` |
| abo_catalog | 7171RodbyWL | catalog | 0.002011 | 0.161 | `a12b83a9a70112d54379e8e3b881c1fa58c41d5e6d091e5f7147cae7da1ca14d` |
| abo_catalog | 51KMwfxonsL | catalog | 0.460926 | 0.144 | `06972bf0a7bea6f870bf80b9e6deacb570b5ac124c4055407c3ee041b4afbf33` |
| abo_catalog | 51bSfx8X-YL | catalog | 0.008985 | 0.143 | `0764ed4a22674d55563275d06c5dc24e70b40c46efee9c38d64ad6a641df7ac5` |
| abo_catalog | 71uhh9+9ZlL | catalog | 0.003470 | 0.154 | `92bc2f5a0958d75ddefda6f96337ca2ee9d65c95be8214f79032083e4617ceee` |
| abo_catalog | 91tA83v9YML | catalog | 0.023509 | 0.155 | `67e1e8120332c719bb77a7a8c68581999d026d44b0bb8d3140591ef13fb15c67` |
| abo_catalog | 81CSRLlAUmL | catalog | 0.050237 | 0.149 | `461f5d98893009497b0ba314d040a1234855db82f257866722665a74478589c7` |
| abo_catalog | 91keOJaMQJL | catalog | 0.002541 | 0.173 | `85d7b943370b002e84e5d2b4cc917057dc57432b0d80f73d7cec14506ee8ffb5` |
| abo_catalog | 71rg1qTKBaL | catalog | 0.004503 | 0.148 | `0d781d6f3a2ac966c62df03a9e88e264b37da747cd2ecbb64b650c32fc84e8cb` |
| abo_catalog | 81ViLD3z2rL | catalog | 0.189972 | 0.149 | `e5750661879f3e5cbdd53fa8fc365e7a19902469a6f38d2312e2223237db1115` |
| abo_catalog | 71IVhu3KkmL | catalog | 0.382141 | 0.151 | `a7255ecbd8c0b04fdc64080e8f7e032835dad77e2ac29fe1fc358b43ce8c3875` |

### 2.4 EPR public dataset access

Kaggle API metadata successfully resolved: Express Parcel Recognition, 467,364,663 total bytes, MIT listed (audit underlying rights/provenance before redistribution). https://www.kaggle.com/datasets/ongkingu1/express-parcel-recognition-epr-dataset . Individual image and corresponding YOLO annotation endpoint succeeded for three images at 320x320: 2, 4 and 1 normalized boxes respectively, all class index 0. Class map not verified; do not call these damage samples. Dataset source paper states 5,603 annotated images across eight parcel categories, including damaged variants. Use selected approved labeled real damage and intact cases for static ROI/visible damage experiments, not torch or damage causation. Paper https://doi.org/10.3390/s26196036 .

## 3. Public source decision matrix (recommended subsets, not completed benchmarks)

| Feature | Source | initial small set | What it proves / blocker |
|---|---|---:|---|
| Whole-image synthetic | https://huggingface.co/datasets/JoyCN/ai-generated-ecommerce-images (6,031 synthetic, CC0 declared); https://huggingface.co/datasets/ComplexDataLab/OpenFake (CC BY-NC) | 100 synthetic product, 50+50 general, balanced by generator/source | Reader and model tested; poor product recall; openfake research-only, no wholesale download |
| Genuine product negatives and multi-view | https://amazon-berkeley-objects.s3.amazonaws.com/index.html (ABO, current CC BY 4.0) | 50 catalog, 10 spin groups × 6–8 views | Catalog asset bytes verified; spin metadata schema verified, spin frames NOT tested; catalog cannot stand in for authorized genuine return photos. Product spin is turntable rotation, NOT phone translation/IMU. Attribution Amazon.com + dataset builders. |
| Local manipulation | https://github.com/IDLabMedia/tgif-dataset (TGIF/TGIF2 3,124 source images, 271,788 edited; CC BY-SA declared) | 25 held-out parent IDs × original/edit/mask | Repository and cloud share accessible; no actual full paired sample/inference tested. Use paired scores and mask IoU only for true localization model. Keep scope advisory. |
| Screen recapture passive | https://github.com/iamthejahid/recaptured-image-recognition (actual partial repo 481+90) | 50+50 with source group split if pair metadata available | Actual 20 sample read and feature diagnostic; no decisive detector; rights audit; do not download 6GB full set for sprint. |
| Active light | ECCV FAID https://yaksoy.github.io/flashambient/ no longer officially hosted; research examples https://github.com/dwang0721/Photometric-Stereo; DiLiGenT-Pi https://photometricstereo.github.io/diligentpi.html | 10 scenes × paired known lights if licensed | Six multi-light photos tested; no complete torch session. DiLiGenT near-planar material benchmark untested, not phone randomized challenge. Avoid mirror without clear rights. |
| Geometry | ABO spin/CO3D (https://github.com/facebookresearch/co3d); OpenCV stereo samples; Scoop | 10 groups × 2–8 views for exploratory tracking | Public OpenCV geometry diagnostic done. CO3D/ABO views do not establish phone motion sync; prefer actual camera poses when available. |
| Physical recapture research | https://zenodo.org/records/16748852 Scoop (CC BY 4.0 record, depth-sensor approach) | no mandatory download | Latest metadata verified: dataset.tar.gz 36,757,421,207 bytes; Android app 381,831 bytes and viewer 13,725,050 bytes. Study 78 scenarios; no assertion artifact has all V4 log fields. No full data replay. |
| Document print/screen | https://zenodo.org/records/7467004 DLC-2021 (CC BY-SA 2.5), part 1 https://zenodo.org/records/6792397 | only if independently accessible subset | Metadata verified; screen archive split ~38.5 GB; original + color copy archives ~33.9 GB; no decode; no critical path. |
| Parcel geometry/damage | https://a-nau.github.io/parcel3d/ (13k synthetic 2D/3D annotations, academic only); https://www.kaggle.com/datasets/ongkingu1/express-parcel-recognition-epr-dataset | EPR 50 damaged +50 intact, license check, class map; Parcel3D optional | EPR 3 image-label file pairs decoded. Parcel3D 45.84GB single ZIP, not downloaded; synthetic labels useful for math, not genuine capture. |
| Damage Anchor, segmentation | EPR boxes + ABO/CO3D masks; MediaPipe interactive segmenter https://developers.google.com/edge/mediapipe/solutions/vision/interactive_segmenter | 30 mask/ROI cases | No segmenter inference yet; manual boxes first; GT mask required for IoU. |
| OCR/barcode | generated toy order labels + public barcode images e.g. https://github.com/BenSouchet/barcode-datasets; ML Kit bundled | 20 known fields + 10 unreadable/mismatch, 20 barcodes | OpenCV QR 10/10 on clean toy codes; actual ML Kit not tested. Do not interpret barcode match as unique item unless unique serial present. |
| Quality, duplicates, EXIF | same public images + controlled transforms | 50 base + 4 variants + 50 lookalike negative examples | pHash 40 variants worked; quality diagnostic; cropped/hard negatives, malformed images and Android parity untested. |
| Motion and capture freshness | timestamps/IMU live, controlled simulated fixtures only for math | no public substitute | Must observe actual phone timing and sensor data; absent => NOT_MEASURABLE. |
| Historical merchant records / missing items / food / nonfunctional item | fictional signed merchant requests and mock before/after evidence; appropriate visual examples | 20 cases across claim types | No claim-causation or refund label. Real retailer evidence required in production. |
| Planner, evidence graph, signature, privacy, host SDK, LLM | structured cases + signed package fixtures | 50 policy, >=20 invalid/valid package, 50 optional LLM outputs | 4 planner cases and 6 verifier fixtures tested; no Android/SDK security audit, no local LLM inference. Deterministic templates first; keep optional LLM only for guidance. |

## 4. Proposed zero-custom-training implementation

1. Freeze public dataset registry with revision, hash, license, source grouping, class mapping and scope. A download is not a valid benchmark. Read and visually inspect candidate examples. Record exclusions before inference. For now select small batches, not complete multi-GB collections. Use split by parent ID and generator/scene as applicable; no transform or related recapture across groups. Report actual n, not target n.
2. Live capture probe: verify torch state and stable camera exposure using actual metadata; capture baseline OFF slots; reject unusable/noisy/overexposed frames. No universal device lag or same clock assumption. If unsupported, continue with manual/other evidence, report unavailable.
3. Within-session Light Witness: use randomized on/off slots, matched exposure, stable pose, frame registration and spatial validity. Estimate OFF–OFF noise/drift from current session and repeatability across verified transitions. Compare paired on/off maps in claim and suitable reference separately; record median, absolute change distribution, correlation, coverage and signal/noise. If both respond, state a measured response; if not, do not infer fake. No externally learned damage/recapture thresholds. Keep current V4 thresholds as DEVELOPMENT only until independent verification. Never fabricate lamp timestamps in paired data.
4. Within-session Geometry Witness: track manually selected object, claim and same-face clean reference; fit homography on reference fit subset; assess held-out reference residual and claim residual, motion/rotation and adequate coverage. Use measured reference noise as session context. Classify suitability/compatibility and describe local deviation; flat genuine objects or screens are not distinguishable by geometry alone, a curved genuine item may have deviation without damage. On poor track/pose/invalid reference: unmeasurable and bounded retry. Keep constant frame resolution and coordinate transforms.
5. Damage Anchor: preserve ROI links and track continuity; if occlusion or switch occurs, new attempt not seamless. Import-only and public replay never satisfy live capture obligations. Policy reports observations, not score averaging. No detection of historical timing/cause without merchant data.
6. Package signed receipt; offline no cloud or required LLM. Advisory passive AI score may be shown as experimental, but cannot pass or reject. Fixed guidance from deterministic policy. Bundle QR/OCR and segmentation assets only if Android smoke tests pass. No network permission offline flavor. Explicit consent, safe fallback, data retention.
7. Actual target-phone commissioning, no training dataset: clean offline install, inspect supported state/timebase, record a short device behavior test, capture 1 ordinary textured real 3D object, 1 legitimate flat printed package, 1 screen presentation, a cancellation or poor lighting test. This is a minimal hardware test (roughly 15–30 minutes after installation, planning estimate) and not accuracy evidence. A teammate may perform it. If forbidding even this, publish only replay/desktop status. Repeat on event phone when available. No total accuracy promise.
8. Acceptance: deterministic fixture tests green; invalid states never mislabeled pass; live capture never emitted by replay; actual camera path produces real measured outputs, handles cancel reliably; verify signed bytes independently; offline test; measure cold and warm latency, frame drops and thermal; map uncertainty. Physical classification and commercial pilot gate separately on independently observed presentations. No use of invented metrics or same-sample threshold tuning.

## 5. Sprint estimates and gates (not measured delivery times)

- Day 1: freeze schemas and assets, implement lab and native camera/device probe in parallel. Stop if Android build or actual metadata incapable; retain safe partial observations. 3–5h vision/public-data work; 4–8h native capture work if toolchain already installed.
- Day 2: native local maps, tracking, geometry reference, policy, capture/export integration; signed receipt and import handling. Test from actual phone, not just desktop. 6–10h per developer estimated depending existing code.
- Day 3: stability, airplane-mode tests, capture cancellation and offline asset checks; review/submit honest results. 4–6h each estimated. Full V4 with all optional features, full datasets and production SDK is not guaranteed by Dec 20. Deadline does not alter acceptance.

Do not prioritize 36–46 GB data archives; the useful 60-image engineering run demonstrated access and concrete failures. More data improves confidence only if relevant labels and field parity exist. No neural training needed for this build. Do not train a classifier on 5–10 images or claim that public data can validate unseen hardware. After a failed passive classifier, timebox one alternate model and compare on the same calibration split, then freeze before fresh product holdout. If no model passes operational criteria, display NOT_VALIDATED rather than a misleading result. Physical Witness, not passive ML or a local LLM, is the core.

## 6. Reproduction code

The following scripts are the actual lightweight exploratory programs used against the original blueprint. They are not product implementation. Run inside a separate dev workspace with the master blueprint at `outputs/AsliShot_V4_Master_Implementation_Blueprint.md`, and create `work/` before running. Use Python 3.14+ matching installed packages or adapt dependency versions with logs. `requests numpy pillow opencv-python`, `onnxruntime==1.32.0` when available, `flatbuffers`. Remote assets require one-time network during development, not device runtime. Pin model and dataset revisions; do not assume mutable remote downloads will reproduce indefinitely. Source license and intended use remain your responsibility. The scripts do not save public image bytes or send user data to remote inference. Some dataset sources are research-only. A subsequent dataset version may differ; record hashes and IDs. The model smoke test writes measured rows, not performance guarantees.

### 6.1 Public image probe

```python
import requests, concurrent.futures, pathlib, random, io, time, re, json, hashlib, numpy as np, cv2
from PIL import Image
p=pathlib.Path('outputs/AsliShot_V4_Master_Implementation_Blueprint.md'); s=p.read_text(); ns={}
for block in re.findall(r'```python\n(.*?)\n```',s,re.S):
 if any(('def '+f+'(') in block for f in ['quality_metrics','corners','light_maps','geom_summary','phash64','preprocess_rgb']):
  exec(block.replace('from .tracking import homography, reprojection_residual',''),ns)
root=pathlib.Path('work/probe_data'); root.mkdir(exist_ok=True)
def get_tree(repo):
 j=requests.get(f'https://api.github.com/repos/{repo}/git/trees/HEAD?recursive=1',timeout=15); j.raise_for_status(); return j.json()
def get_img(repo,rev,path):
 url=f'https://raw.githubusercontent.com/{repo}/{rev}/{requests.utils.quote(path,safe="/")}'
 r=requests.get(url,timeout=20); r.raise_for_status(); data=r.content
 a=np.array(Image.open(io.BytesIO(data)).convert('RGB')); return a, len(data), hashlib.sha256(data).hexdigest()
def gray(a):return cv2.cvtColor(a,cv2.COLOR_RGB2GRAY)
# Exact reference math fixtures, no simulated science claims.
m=np.ones((64,64),bool); states=[0,1,0,1,0,1]
l,err=ns['light_maps'](np.array([np.full(m.shape,80+24*x) for x in states]),states,m)
print('SYNTH_LIGHT',l['metrics'],err,flush=True)
print('SYNTH_CLIP',ns['light_maps'](np.full((6,64,64),255),states,m)[1],flush=True)
print('SYNTH_NO_REF',ns['compare_reference'](l,None),flush=True)
ref=np.array([(x,y) for x in range(20,100,15) for y in range(20,100,15)],np.float32); val=ref[1::3]; fit=np.delete(ref,np.arange(1,len(ref),3),axis=0); cl=ref[:15]+100; trans=np.float32([15,0]);
for delta in [0,3]:
 v=ns['compare_local_geometry'](fit,fit+trans,val,val+trans,cl,cl+trans+np.float32([0,delta])); print('SYNTH_GEOM',delta,v,flush=True)
# public named data: sample 12 each across a predetermined sorted candidate list, no tuning or classification.
repo='iamthejahid/recaptured-image-recognition'; j=get_tree(repo); rev=j['sha']; rng=random.Random(42); tasks=[]
for label,prefix in [('original','recapture_dataset/original/'),('recapture','recapture_dataset/recapture /')]:
 candidates=sorted([t['path'] for t in j['tree'] if t['path'].startswith(prefix) and t['path'].lower().endswith(('.jpg','.jpeg','.png'))]); print('REPO_COUNT',label,len(candidates),flush=True)
 for path in rng.sample(candidates,min(10,len(candidates))):tasks.append((repo,rev,path,label))
# Public real planar two-view geometry example and actual multi-light example.
rev2=get_tree('dwang0721/Photometric-Stereo')['sha'];
for obj in ['cone','sphere']:
 for i in [1,2,3]:tasks.append(('dwang0721/Photometric-Stereo',rev2,f'Photostereo_RealImages/{obj}-lamp{i}.tif','lighting'))
rev3=get_tree('opencv/opencv')['sha'];
for path in ['box.png','box_in_scene.png','aloeL.jpg','aloeR.jpg']:
 tasks.append(('opencv/opencv',rev3,'samples/data/'+path,'geometry'))
def work(t):
 try:
  a,nb,h=get_img(*t[:3]); return t,a,nb,h,None
 except Exception as e:return t,None,0,None,str(e)
results={};start=time.time()
with concurrent.futures.ThreadPoolExecutor(max_workers=8) as ex:
 for t,a,nb,h,e in ex.map(work,tasks):
  if e:print('FAIL',t[2],e,flush=True);continue
  results[t[2]]=(t,a,nb,h);print('DECODE',t[3],a.shape,nb,h[:10],flush=True)
print('DOWNLOAD_TOTAL',len(results),sum(r[2] for r in results.values()),round(time.time()-start,2),flush=True)
# uncalibrated FFT: inspect periodic peak descriptive statistic, not a repo classifier or accuracy.
for label in ['original','recapture']:
 vals=[]; qualities=[]; ph=[]
 for t,a,nb,h in results.values():
  if t[3]!=label:continue
  y=cv2.resize(gray(a),(640,480),interpolation=cv2.INTER_AREA); q=ns['quality_metrics'](y,np.ones(y.shape,bool)); qualities.append(q['laplacian_variance']);
  z=y.astype(np.float32); z-=cv2.GaussianBlur(z,(0,0),3); z*=np.outer(np.hanning(480),np.hanning(640)); f=np.abs(np.fft.fftshift(np.fft.fft2(z))); yy,xx=np.ogrid[-240:240,-320:320]; band=f[(xx**2+yy**2>40**2)&(xx**2+yy**2<220**2)];vals.append(float(np.quantile(band,.999)/max(np.median(band),1e-8)))
  im=Image.fromarray(a); base=ns['phash64'](im); buf=io.BytesIO();im.save(buf,format='JPEG',quality=65); jpeg=Image.open(buf);small=im.resize((max(1,im.width//2),max(1,im.height//2))); ph.append([ns['hamming_hex'](base,ns['phash64'](jpeg)),ns['hamming_hex'](base,ns['phash64'](small))]);
 print('PUBLIC_SCREEN_DIAGNOSTIC',label,'n',len(vals),'FFT statistic range',np.round(vals,2).tolist(),'laplacian median',round(float(np.median(qualities)),2) if qualities else None,'pHash JPEG65/half distances',ph,flush=True)
# Real data under different lamp positions: compute paired raw response on center area (NOT a measured torch challenge).
for obj in ['cone','sphere']:
 arr=[results.get(f'Photostereo_RealImages/{obj}-lamp{i}.tif') for i in [1,2,3]]
 if any(x is None for x in arr):continue
 g=[gray(x[1]) for x in arr]; h,w=g[0].shape; mask=np.zeros((h,w),bool);mask[h//4:3*h//4,w//4:3*w//4]=True
 for j in [1,2]:
  valid=mask&(g[0]>10)&(g[0]<250)&(g[j]>10)&(g[j]<250); d=g[j].astype(float)-g[0]; print('PUBLIC_LIGHT_PAIR',obj,1,j+1,'valid',int(valid.sum()),'median_delta',float(np.median(d[valid])),'median_abs_delta',float(np.median(np.abs(d[valid]))),flush=True)
# ORB on different viewpoints, using existing V4 homography and residual functions.
for x,y in [('box.png','box_in_scene.png'),('aloeL.jpg','aloeR.jpg')]:
 a=results.get('samples/data/'+x); b=results.get('samples/data/'+y)
 if a is None or b is None:continue
 orb=cv2.ORB_create(1500); ka,da=orb.detectAndCompute(gray(a[1]),None); kb,db=orb.detectAndCompute(gray(b[1]),None); matcher=cv2.BFMatcher(cv2.NORM_HAMMING); pairs=matcher.knnMatch(da,db,k=2); good=[m for m,n in pairs if m.distance<.75*n.distance]; src=np.float32([ka[m.queryIdx].pt for m in good]);dst=np.float32([kb[m.trainIdx].pt for m in good]); H,inl=ns['homography'](src,dst); print('PUBLIC_GEOMETRY',x,y,'matches',len(good),'inlier_frac',float(inl.mean()) if inl is not None else None,'summary',ns['geom_summary'](src,dst,H) if H is not None else None,flush=True)

```

### 6.2 Model probe

```python
import sys, pathlib, re, time, requests, hashlib, io, csv,gzip, random,concurrent.futures, numpy as np, json
from PIL import Image
sys.path.insert(0,'work/probe_deps')
import onnxruntime as ort
ns={};s=pathlib.Path('outputs/AsliShot_V4_Master_Implementation_Blueprint.md').read_text()
for block in re.findall(r'```python\n(.*?)\n```',s,re.S):
 if 'def preprocess_rgb(' in block:exec(block,ns)
repo='TensorFold/detectra-v1'; expected='1414b9aafaa01a644ed706224973f09b53a1388282104409862df9893b1b962b';path=pathlib.Path('work/detectra-probe.onnx')
api=requests.get(f'https://huggingface.co/api/models/{repo}',timeout=25); api.raise_for_status();rev=api.json()['sha'];print('MODEL_REV',rev,flush=True)
if not path.exists():
 with requests.get(f'https://huggingface.co/{repo}/resolve/{rev}/model.onnx',timeout=45,stream=True) as r:
  r.raise_for_status();
  with path.open('wb') as f:
   for chunk in r.iter_content(1<<20):f.write(chunk)
sha=hashlib.sha256(path.read_bytes()).hexdigest();print('MODEL',path.stat().st_size,sha,'expected_match',sha==expected,flush=True)
if sha!=expected:raise RuntimeError('upstream hash mismatch')
start=time.monotonic();sess=ns['load_detector'](path);print('CPU_SESSION_LOAD_S',round(time.monotonic()-start,3),'ONNX',ort.__version__,flush=True)
# Viewer rows, explicit fixed sample small. No trained thresholds.
base='https://datasets-server.huggingface.co/rows'
items=[]
for offset in [0,800,2400,3500,4500]:
 try:
  r=requests.get(base,params={'dataset':'JoyCN/ai-generated-ecommerce-images','config':'default','split':'train','offset':offset,'length':2},timeout=25); r.raise_for_status();j=r.json()
  for a in j['rows']:
   row=a['row'];items.append(('ecommerce_fake',str(a['row_idx']),row['image']['src'],str(row['label'])))
 except Exception as e:print('ROW_FAIL',offset,repr(e),flush=True)
try:
 r=requests.get('https://datasets-server.huggingface.co/first-rows',params={'dataset':'ComplexDataLab/OpenFake','config':'core','split':'test'},timeout=25);r.raise_for_status(); rows=r.json()['rows'];
 # Deterministic subset of non-personal subjects from prompts, not a random population benchmark.
 keywords=['tree','flower','bird','animal','building','mountain','car','table','bottle','forest','landscape']; personal=['person','people','woman','man ','boy','girl','face','portrait','celebrity','politician','child']
 for lbl in ['real','fake']:
  chosen=[]
  for a in rows:
   row=a['row'];prompt=row['prompt'].lower()
   if row['label']==lbl and any(k in prompt for k in keywords) and not any(k in prompt for k in personal):chosen.append(a)
  for a in chosen[:5]:
   row=a['row'];items.append(('openfake_'+lbl,str(a['row_idx']),row['image']['src'],row['model']))
except Exception as e: print('OPENFAKE_FAIL',repr(e),flush=True)
# real product photos from official ABO original catalog if metadata available, sample non-low-res images from full metadata deterministically.
try:
 host='https://amazon-berkeley-objects.s3.amazonaws.com'; readme=requests.get(host+'/images/README.md',timeout=20).text; print('ABO_IMAGE_README',readme[:2500],flush=True)
 r=requests.get(host+'/images/metadata/images.csv.gz',timeout=25); r.raise_for_status(); rs=csv.DictReader(io.StringIO(gzip.decompress(r.content).decode()));print('ABO_FIELDS',rs.fieldnames,flush=True)
 rr=random.Random(42); sample=[]
 for i,a in enumerate(rs):
  if len(sample)<10:sample.append(a)
  else:
   k=rr.randrange(i+1)
   if k<10:sample[k]=a
 for a in sample:
  p=a['path'];items.append(('abo_catalog',a.get('image_id',p),host+'/images/original/'+p,'catalog'))
except Exception as e:print('ABO_FAIL',repr(e),flush=True)
def load(item):
 try:
  rr=requests.get(item[2],timeout=30);rr.raise_for_status();data=rr.content;im=Image.open(io.BytesIO(data)); im.load();return item,im,hashlib.sha256(data).hexdigest(),None
 except Exception as e:return item,None,None,str(e)
results=[]
with concurrent.futures.ThreadPoolExecutor(max_workers=8) as ex:
 for item,im,h,err in ex.map(load,items):
  if err:print('IMAGE_FAIL',item[:2],err,flush=True);continue
  t=time.monotonic();v=ns['detector_score'](sess,im);sec=time.monotonic()-t; row={'group':item[0],'id':item[1],'category':item[3],'score':v['raw_score'],'sec':sec,'hash':h};results.append(row); print('SCORE',row,flush=True)
for group in sorted(set(r['group'] for r in results)):
 sub=[r for r in results if r['group']==group]; print('GROUP',group,len(sub),'flagged',sum(r['score']>=.65 for r in sub),'median_s',round(float(np.median([r['sec'] for r in sub])),3),flush=True)
if results:pathlib.Path('work/model_probe_results.json').write_text(json.dumps(results,indent=2))

```
