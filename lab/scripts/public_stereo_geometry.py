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

REVISION = os.environ.get("ASLISHOT_SOURCE_REVISION", "6c7b06a075165a26200ba3eb728540614107fe98")
PATCH_SELECTION = os.environ.get("ASLISHOT_PATCH_SELECTION", "nearest")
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
            patches = []
            for y in range(8, h-72, 48):
                for x in range(8, w-72, 48):
                    mask = np.zeros_like(left, dtype=np.uint8)
                    mask[y:y+64, x:x+64] = valid[y:y+64, x:x+64] * 255
                    values = d[mask > 0]
                    if len(values) < 3000 or np.median(values) < 12 or np.ptp(np.quantile(values, [.1, .9])) > 2:
                        continue
                    points = corners(left, mask)
                    if len(points) >= 24:
                        patches.append((float(np.median(values)), x, y, points))
            result["eligible_reference_patches"] = len(patches)
            pairs = [(a, b) for i, a in enumerate(patches) for b in patches[i+1:]
                     if abs(a[1]-b[1]) >= 64 or abs(a[2]-b[2]) >= 64]
            if not pairs:
                result["status"] = "NO_COMPARABLE_PATCH_PAIR"
                continue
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
        except Exception as error:
            result["status"] = "FAILED"
            result["error"] = f"{type(error).__name__}: {error}"[:250]


if __name__ == "__main__":
    report = {"level": "PUBLIC_STEREO_DIAGNOSTIC_NOT_LIVE", "source_revision": REVISION,
              "oracle_region_selection": True, "patch_selection": PATCH_SELECTION, "downloads": [], "scenes": []}
    try:
        with tempfile.TemporaryDirectory() as temporary:
            run(report, Path(temporary))
    except Exception as error:
        report["error"] = f"{type(error).__name__}: {error}"[:250]
    finally:
        Path("/kaggle/working/stereo-geometry.json").write_text(json.dumps(report, indent=2) + "\n")
        print(json.dumps({"scenes": len(report["scenes"]), "error": report.get("error")}))
