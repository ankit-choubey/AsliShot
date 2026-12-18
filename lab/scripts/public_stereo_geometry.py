"""Bounded CPU research benchmark of actual stereo disparity and local residuals.

Run in the approved private Kaggle kernel. Ground-truth depth selects diagnostic
regions; this is an oracle-assisted numerical test, not automatic dent detection.
"""
import hashlib
import io
import json
import os
import subprocess
import sys
import tarfile
import tempfile
import urllib.request
from pathlib import Path

REVISION = os.environ.get("ASLISHOT_SOURCE_REVISION", "920035cd9afcb61e75dd396ca61677277286d589")
PATCH_SELECTION = os.environ.get("ASLISHOT_PATCH_SELECTION", "adaptive_nearest")
REGION_RECOVERY = os.environ.get("ASLISHOT_REGION_RECOVERY", "1") == "1"
URL = "https://vision.middlebury.edu/stereo/data/scenes2006/ThirdSize"
SCENES = ("Aloe", "Bowling1", "Cloth1", "Cloth3", "Monopoly", "Plastic", "Rocks1", "Wood1")


def download(url, cap, report):
    with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "AsliShot research benchmark"}), timeout=25) as response:
        raw = response.read(cap + 1)
    if len(raw) > cap:
        raise ValueError("download cap exceeded")
    report["downloads"].append({"url": url, "bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest()})
    return raw


def run(report, root):
    subprocess.run([sys.executable, "-m", "pip", "install", "--quiet",
                    "numpy==2.2.6", "opencv-python-headless==4.12.0.88"], check=True, timeout=180)
    import cv2
    import numpy as np

    source = download(f"https://codeload.github.com/ankit-choubey/AsliShot/tar.gz/{REVISION}", 10 << 20, report)
    with tarfile.open(fileobj=io.BytesIO(source)) as archive:
        for member in archive.getmembers():
            relative = Path(*Path(member.name).parts[1:])
            if member.isfile() and str(relative).startswith("lab/aslishot_lab/"):
                target = root / relative
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(archive.extractfile(member).read())
    sys.path.insert(0, str(root / "lab"))
    from aslishot_lab.geometry import compare_local_geometry, split_reference
    from aslishot_lab.tracking import continuous_tracks, corners, track_pair

    report["environment"] = {"python": sys.version.split()[0], "numpy": np.__version__, "opencv": cv2.__version__}
    def image(scene, name):
        relative = f"Illum1/Exp2/{name}" if name.startswith("view") else name
        raw = download(f"{URL}/{scene}/{relative}", 2 << 20, report)
        return cv2.imdecode(np.frombuffer(raw, np.uint8), cv2.IMREAD_GRAYSCALE)

    for scene in SCENES:
        result = {"scene": scene}
        report["scenes"].append(result)
        try:
            left, right, disparity, reverse = [image(scene, name) for name in ("view1.png", "view5.png", "disp1.png", "disp5.png")]
            sequence = [left] + [image(scene, f"view{index}.png") for index in (2, 3, 4)] + [right]
            h, w = left.shape
            # Official third-size encoded disparity divided by three. Crosscheck
            # left-to-right and right-to-left disparity to exclude occlusions.
            d = disparity.astype(np.float32) / 3
            yy, xx = np.indices((h, w))
            target_x = np.rint(xx - d).astype(int)
            valid = (disparity > 0) & (target_x >= 0) & (target_x < w)
            valid &= np.abs(reverse[yy, target_x.clip(0, w - 1)] / 3 - d) <= 1
            def patches_for(size, stride):
                references, claims = [], []
                for y in range(8, h-size-8, stride):
                    for x in range(8, w-size-8, stride):
                        mask = np.zeros_like(left, dtype=np.uint8)
                        mask[y:y+size, x:x+size] = valid[y:y+size, x:x+size] * 255
                        values = d[mask > 0]
                        if len(values) < (3000 if size == 64 else .73*size*size) or np.median(values) < 12:
                            continue
                        points = corners(left, mask)
                        patch = (float(np.median(values)), x, y, points)
                        if len(points) >= 12:
                            claims.append(patch)
                        if len(points) >= 24 and np.ptp(np.quantile(values, [.1, .9])) <= 2:
                            references.append(patch)
                return references, claims

            def nonoverlapping(refs, claims, size):
                return [(a,b) for a in refs for b in claims
                        if abs(a[1]-b[1]) >= size or abs(a[2]-b[2]) >= size]

            size = 64
            patches, _ = patches_for(size, 48)
            result["eligible_reference_patches"] = len(patches)
            # Preserve the v8 patch pair and tie ordering exactly when available.
            pairs = [(a, b) for i, a in enumerate(patches) for b in patches[i+1:]
                     if abs(a[1]-b[1]) >= size or abs(a[2]-b[2]) >= size]
            if not pairs and PATCH_SELECTION == "adaptive_nearest":
                attempts = []
                for size in (64, 56, 48, 40):
                    refs, claims = patches_for(size, size//2)
                    pairs = nonoverlapping(refs, claims, size)
                    attempts.append({"size": size, "references": len(refs), "claims": len(claims), "pairs": len(pairs)})
                    if pairs:
                        break
                result["adaptive_region_attempts"] = attempts
            if not pairs:
                result["status"] = "NO_COMPARABLE_PATCH_PAIR"
                continue
            result["patch_size_px"] = size
            if PATCH_SELECTION == "largest_disparity":
                reference, claim = max(pairs, key=lambda pair: abs(pair[0][0]-pair[1][0]))
            else:
                reference, claim = min(pairs, key=lambda pair: (
                    (pair[0][1]-pair[1][1])**2 + (pair[0][2]-pair[1][2])**2,
                    -abs(pair[0][0]-pair[1][0]),
                ))
            result["patch_center_distance_px"] = float(np.hypot(reference[1]-claim[1], reference[2]-claim[2]))
            result["ground_truth_disparity_difference_px"] = abs(reference[0]-claim[0])
            tracks = []
            sequential = []
            for label, patch in (("reference", reference), ("claim", claim)):
                points = patch[3]
                estimated, retained = track_pair(left, right, points)
                truth = points.copy()
                truth[:, 0] -= d[points[:, 1].astype(int), points[:, 0].astype(int)]
                error = np.linalg.norm(estimated[retained] - truth[retained], axis=1)
                result[label] = {"corners": len(points), "retained": int(retained.sum()),
                                 "within_2px": int((error <= 2).sum()),
                                 "mean_epe_px": float(error.mean()) if len(error) else None}
                tracks.append((points, truth, estimated, retained))
                start, end, _, _ = continuous_tracks(sequence, points)
                expected = start.copy()
                expected[:, 0] -= d[start[:, 1].astype(int), start[:, 0].astype(int)]
                seq_error = np.linalg.norm(end - expected, axis=1)
                result[label]["sequential"] = {
                    "retained": len(start), "within_2px": int((seq_error <= 2).sum()),
                    "mean_epe_px": float(seq_error.mean()) if len(seq_error) else None
                }
                sequential.append((start, end, expected))
            ref, cl = tracks
            truth_result = compare_local_geometry(*split_reference(ref[0], ref[1]), cl[0], cl[1])
            result["ground_truth_geometry"] = truth_result
            retained_ref, retained_cl = ref[3], cl[3]
            estimated_result = compare_local_geometry(*split_reference(ref[0][retained_ref], ref[2][retained_ref]),
                                                     cl[0][retained_cl], cl[2][retained_cl])
            result["estimated_geometry"] = estimated_result
            if "median_residual_delta_px" in truth_result and "median_residual_delta_px" in estimated_result:
                result["residual_delta_error_px"] = abs(truth_result["median_residual_delta_px"] - estimated_result["median_residual_delta_px"])
            seq_ref, seq_claim = sequential
            seq_geometry = compare_local_geometry(*split_reference(seq_ref[0], seq_ref[1]),
                                                  seq_claim[0], seq_claim[1])
            seq_truth = compare_local_geometry(*split_reference(seq_ref[0], seq_ref[2]),
                                               seq_claim[0], seq_claim[2])
            result["sequential_geometry"] = seq_geometry
            result["sequential_matched_truth_geometry"] = seq_truth
            if "median_residual_delta_px" in seq_geometry and "median_residual_delta_px" in seq_truth:
                result["sequential_residual_delta_error_px"] = abs(
                    seq_geometry["median_residual_delta_px"] - seq_truth["median_residual_delta_px"])
            result["status"] = "EVALUATED"
            if REGION_RECOVERY and seq_geometry.get("state") != "MEASURED_DESCRIPTION":
                # Diagnostic retry: hold the chosen claim fixed and vary only
                # reference placement. A second, explicitly different-region
                # diagnostic tests whether the scene has measurable data at all.
                # Neither retry uses ground-truth error to choose the result.
                cache = {}

                def measured(patch, patch_size):
                    key = (patch_size, patch[1], patch[2])
                    if key not in cache:
                        start, end, _, _ = continuous_tracks(sequence, patch[3])
                        cache[key] = start, end
                    return cache[key]

                def separate(a, sa, b, sb):
                    return (a[1]+sa <= b[1] or b[1]+sb <= a[1]
                            or a[2]+sa <= b[2] or b[2]+sb <= a[2])

                def distance(a, sa, b, sb):
                    return np.hypot(a[1]+sa/2-b[1]-sb/2, a[2]+sa/2-b[2]-sb/2)

                def truth_for(start):
                    expected = start.copy()
                    expected[:, 0] -= d[start[:, 1].astype(int), start[:, 0].astype(int)]
                    return expected

                def attempt(ref_patch, ref_size, claim_patch, claim_size):
                    ref_start, ref_end = measured(ref_patch, ref_size)
                    cl_start, cl_end = measured(claim_patch, claim_size)
                    if len(ref_start) < 20 or len(cl_start) < 12:
                        return None
                    return compare_local_geometry(*split_reference(ref_start, ref_end), cl_start, cl_end)

                def selected_result(ref_patch, ref_size, claim_patch, claim_size, estimate):
                    ref_start, _ = measured(ref_patch, ref_size)
                    cl_start, _ = measured(claim_patch, claim_size)
                    truth = compare_local_geometry(*split_reference(ref_start, truth_for(ref_start)),
                                                   cl_start, truth_for(cl_start))
                    item = {"reference_rect": [ref_patch[1],ref_patch[2],ref_size,ref_size],
                            "claim_rect": [claim_patch[1],claim_patch[2],claim_size,claim_size],
                            "estimated_geometry": estimate, "ground_truth_geometry": truth}
                    if "median_residual_delta_px" in truth:
                        item["error_px"] = abs(estimate["median_residual_delta_px"] - truth["median_residual_delta_px"])
                    return item

                alternatives = [(patch_size, *patches_for(patch_size, patch_size//2)) for patch_size in (64,56,48,40)]
                retry = {"fixed_claim_attempts": 0, "alternate_region_attempts": 0}
                result["region_recovery_diagnostic"] = retry
                if len(seq_claim[0]) >= 12:
                    ref_candidates = [(r, sz) for sz, refs, _ in alternatives for r in refs
                                      if separate(r,sz,claim,size) and (r[1],r[2],sz) != (reference[1],reference[2],size)]
                    ref_candidates.sort(key=lambda item: distance(item[0],item[1],claim,size))
                    for candidate, candidate_size in ref_candidates[:24]:
                        retry["fixed_claim_attempts"] += 1
                        estimate = attempt(candidate,candidate_size,claim,size)
                        if estimate and estimate["state"] == "MEASURED_DESCRIPTION":
                            retry["fixed_claim"] = selected_result(candidate,candidate_size,claim,size,estimate)
                            break
                if "fixed_claim" not in retry:
                    candidates = []
                    for sz, refs, claims in alternatives:
                        # Rank observed point retention first, so a single poor
                        # reference cannot occupy the entire bounded search.
                        # Ground-truth correspondence error remains unseen.
                        ref_options = sorted(refs, key=lambda p: -len(p[3]))[:16]
                        claim_options = sorted(claims, key=lambda p: -len(p[3]))[:24]
                        valid_refs = [p for p in ref_options if len(measured(p,sz)[0]) >= 20]
                        valid_claims = [p for p in claim_options if len(measured(p,sz)[0]) >= 12]
                        candidates.extend((a,b,sz) for a,b in nonoverlapping(valid_refs,valid_claims,sz))
                    candidates.sort(key=lambda item: (
                        distance(item[0],item[2],item[1],item[2]),
                        -len(measured(item[0],item[2])[0]), -len(measured(item[1],item[2])[0]), -item[2]))
                    for a,b,sz in candidates[:80]:
                        retry["alternate_region_attempts"] += 1
                        estimate = attempt(a,sz,b,sz)
                        if estimate and estimate["state"] == "MEASURED_DESCRIPTION":
                            retry["different_claim_region"] = selected_result(a,sz,b,sz,estimate)
                            break

        except Exception as error:
            result["status"] = "FAILED"
            result["error"] = f"{type(error).__name__}: {error}"[:250]


if __name__ == "__main__":
    report = {"level": "PUBLIC_STEREO_DIAGNOSTIC_NOT_LIVE", "source_revision": REVISION,
              "oracle_region_selection": True, "patch_selection": PATCH_SELECTION, "region_recovery_diagnostic": REGION_RECOVERY, "downloads": [], "scenes": []}
    try:
        with tempfile.TemporaryDirectory() as temporary:
            run(report, Path(temporary))
    except Exception as error:
        report["error"] = f"{type(error).__name__}: {error}"[:250]
    finally:
        Path("/kaggle/working/stereo-geometry.json").write_text(json.dumps(report, indent=2) + "\n")
        print(json.dumps({"scenes": len(report["scenes"]), "error": report.get("error")}))
