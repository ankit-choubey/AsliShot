"""Private Kaggle runner for pinned VisA and CIFAKE development diagnostics."""
import csv
import hashlib
import io
import json
import os
from pathlib import Path
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

import numpy as np
from PIL import Image

VISA = "https://huggingface.co/datasets/imaadd05/visa-anomaly-detection/resolve/912ae1aa35ac0791e64524a42342850af1605363/"
CIFAKE = "https://huggingface.co/datasets/batgre/CIFAKE/resolve/f7c10159fb15f0deb2a4e302c7916a0f9cae4a4d/"
IMDET = "https://huggingface.co/Deckard618/imdet/resolve/17e493fd263f9195999d01dde1eee78ea8956638/pe_small/model.onnx"
IMDET_DIGEST = "7c65b8ec821821c298e995db8e2efffe31b4b2293fc72f7be2c7af2432ce9d91"
OUTPUT = Path("/kaggle/working/v5-public-benchmark.json")


def sha(raw):
    return hashlib.sha256(raw).hexdigest()


def get(url, limit=2500000):
    for attempt in range(3):
        try:
            with urllib.request.urlopen(url, timeout=25) as response:
                raw = response.read(limit + 1)
            if len(raw) > limit:
                raise ValueError("Download exceeds fixed limit")
            return raw
        except (urllib.error.URLError, TimeoutError, ConnectionResetError) as error:
            if isinstance(error, urllib.error.HTTPError) and error.code not in {429, 500, 502, 503, 504}:
                raise
            if attempt == 2:
                raise
            time.sleep(attempt + 1)


def image_from(base, path, *, mode="RGB"):
    raw = get(base + urllib.parse.quote(path, safe="/"))
    with Image.open(io.BytesIO(raw)) as image:
        return image.convert(mode), sha(raw)


def select(rows, n, key):
    return sorted(rows, key=lambda r: sha(key(r).encode()))[:n]


def auc(scores, positive):
    pos = np.asarray(scores)[np.asarray(positive, dtype=bool)]
    neg = np.asarray(scores)[~np.asarray(positive, dtype=bool)]
    if not len(pos) or not len(neg):
        raise ValueError("Both labels are required")
    return float(((pos[:, None] > neg).sum() + .5*(pos[:, None] == neg).sum()) / (len(pos)*len(neg)))


def patch_vectors(image):
    rgb = np.asarray(image.resize((112, 112), Image.Resampling.BILINEAR), dtype=np.float32) / 255
    gray = rgb.mean(axis=2)
    gx = np.abs(np.diff(gray, axis=1, append=gray[:, -1:]))
    gy = np.abs(np.diff(gray, axis=0, append=gray[-1:]))
    values = np.dstack((rgb, gx, gy))
    patches = values.reshape(7, 16, 7, 16, 5).transpose(0, 2, 1, 3, 4).reshape(49, 256, 5)
    local = np.concatenate([patches.mean(1), patches.std(1)], axis=1)
    return np.column_stack([local, np.full(len(local), .1)])


def visa(report, cache, *, categories=("candle", "capsules", "pcb1"), pretrained=None, ensemble=False):
    from aslishot_lab.v5.anomaly import nearest_normal_distance

    rows = list(csv.DictReader(get(VISA + "split_csv/1cls.csv", 4000000).decode().splitlines()))
    for category in categories:
        data = [row for row in rows if row["object"] == category]
        normal = select([r for r in data if r["split"] == "train" and r["label"] == "normal"], 20, lambda r: r["image"])
        heldout = [r for label in ("normal", "anomaly") for r in select(
            [r for r in data if r["split"] == "test" and r["label"].lower() in (label, "anomalous" if label == "anomaly" else label)],
            16, lambda r: r["image"])]
        case = {"category": category, "reference": [], "heldout": [], "errors": []}
        report.append(case)
        banks = []
        pretrained_banks = []
        global_banks = []
        learned_globals = []
        scales = None
        for row in normal + heldout:
            try:
                image, digest = image_from(VISA, row["image"])
                if digest in cache:
                    raise ValueError("Duplicate source image bytes")
                cache.add(digest)
                item = {"path": row["image"], "sha256": digest, "label": row["label"]}
                is_ref = row in normal
                vectors = patch_vectors(image)
                learned = pretrained(image) if pretrained is not None else None
                if is_ref:
                    case["reference"].append(item)
                    banks.append(vectors)
                    global_banks.append(vectors.mean(axis=0))
                    if learned is not None:
                        pretrained_banks.append(learned)
                        learned_globals.append(learned.mean(axis=0))
                elif banks:
                    item["global_score"] = float(nearest_normal_distance(np.asarray(banks).mean(axis=1), vectors.mean(axis=0)[None])[0])
                    distances = nearest_normal_distance(np.concatenate(banks), vectors)
                    item["patch_score"] = float(distances.max())
                    if learned is not None:
                        learned_distances = nearest_normal_distance(np.concatenate(pretrained_banks), learned)
                        item["pretrained_score"] = float(learned_distances.max())
                        if ensemble:
                            if scales is None:
                                if len(global_banks) < 2:
                                    raise ValueError("Need at least two normal references")
                                scales = []
                                for bank in (np.asarray(global_banks), np.asarray(learned_globals)):
                                    loo = np.array([nearest_normal_distance(
                                        np.delete(bank, i, axis=0), row[None],
                                    )[0] for i, row in enumerate(bank)])
                                    center = np.median(loo)
                                    scales.append((center, max(float(np.quantile(loo,.9)-center), .001)))
                            learned_global = float(nearest_normal_distance(np.asarray(learned_globals), learned.mean(axis=0)[None])[0])
                            item["pretrained_global_score"] = learned_global
                            item["ensemble_score"] = float(np.mean([
                                (score - center)/scale for score,(center,scale) in
                                zip((item["global_score"], learned_global), scales)
                            ]))
                    if row["mask"]:
                        mask, mask_hash = image_from(VISA, row["mask"], mode="L")
                        grid = np.asarray(mask.resize((112,112), Image.Resampling.NEAREST)) > 0
                        occupied = grid.reshape(7,16,7,16).any(axis=(1,3)).reshape(-1)
                        if learned is not None:
                            item["pretrained_top_patch_hits_annotation"] = bool(occupied[learned_distances.argmax()])
                        item["mask_sha256"] = mask_hash
                        item["top_patch_hits_annotation"] = bool(occupied[distances.argmax()])
                    case["heldout"].append(item)
            except Exception as error:
                case["errors"].append({"path": row["image"], "error": str(error)})
        measured = case["heldout"]
        labels = [item["label"] != "normal" for item in measured]
        if any(labels) and not all(labels):
            case["global_auc"] = auc([item["global_score"] for item in measured], labels)
            case["patch_auc"] = auc([item["patch_score"] for item in measured], labels)
            if pretrained is not None:
                case["pretrained_auc"] = auc([item["pretrained_score"] for item in measured], labels)
            if ensemble:
                case["pretrained_global_auc"] = auc([item["pretrained_global_score"] for item in measured], labels)
                case["ensemble_auc"] = auc([item["ensemble_score"] for item in measured], labels)



def pretrained_visa(report, *, ensemble=False):
    import torch
    import torchvision
    from torchvision.models import ResNet18_Weights, resnet18

    torch.set_num_threads(2)
    weights = ResNet18_Weights.IMAGENET1K_V1
    raw = get(weights.url, 50_000_000)
    digest = sha(raw)
    if digest != "f37072fd47e89c5e827621c5baffa7500819f7896bbacec160b1a16c560e07ec":
        raise ValueError("Unexpected resnet18 checkpoint")
    model = resnet18(weights=None)
    model.load_state_dict(torch.load(io.BytesIO(raw), map_location="cpu", weights_only=True))
    features = torch.nn.Sequential(*list(model.children())[:7]).eval()
    mean = torch.tensor([.485,.456,.406]).view(1,3,1,1)
    std = torch.tensor([.229,.224,.225]).view(1,3,1,1)
    def encode(image):
        square = np.asarray(image.resize((112,112), Image.Resampling.BILINEAR), dtype=np.float32)
        tensor = torch.from_numpy(square.transpose(2,0,1)[None] / 255)
        with torch.inference_mode():
            grid = features((tensor - mean) / std)[0]
            if tuple(grid.shape[1:]) != (7,7):
                raise ValueError("Unexpected feature grid")
            return grid.permute(1,2,0).reshape(49,-1).numpy()
    report["resnet18"] = {"source": weights.url, "sha256": digest, "weights_bytes": len(raw),
                          "torch": torch.__version__, "torchvision": torchvision.__version__,
                          "extractor": "112x112 RGB resized, ImageNet normalized, layer3, 7x7"}
    categories = ("cashew", "macaroni2", "pcb3") if ensemble else ("fryum", "macaroni1", "pcb2")
    visa(report["visa"], set(), categories=categories, pretrained=encode, ensemble=ensemble)

def forensics(report):
    import onnxruntime as ort
    from aslishot_lab.v5.regional_forensics import fake_score, imdet_input, region_plan

    model = get(IMDET, 48000000)
    if len(model) != 47477440 or sha(model) != IMDET_DIGEST:
        raise ValueError("Model identity mismatch")
    options = ort.SessionOptions()
    options.intra_op_num_threads = 2
    session = ort.InferenceSession(model, sess_options=options, providers=["CPUExecutionProvider"])
    report["model_sha256"] = sha(model)
    report["onnxruntime"] = ort.__version__
    paths = json.loads(get("https://huggingface.co/api/datasets/batgre/CIFAKE/revision/f7c10159fb15f0deb2a4e302c7916a0f9cae4a4d", 30000000))
    paths = [item["rfilename"] for item in paths["siblings"] if item["rfilename"].startswith("CIFAKE/test/")]
    real = select([p for p in paths if "/REAL/" in p], 24, str)
    fake = select([p for p in paths if "/FAKE/" in p], 24, str)
    items = report["cases"] = []
    errors = report["errors"] = []
    def score(image):
        return [fake_score(session.run(None, {session.get_inputs()[0].name: imdet_input(image, reg)[None]})[0][0])
                for reg in region_plan(*image.size)]
    images = {}
    hashes = set()
    for path in real + fake:
        try:
            image, digest = image_from(CIFAKE, path)
            if digest in hashes:
                raise ValueError("Duplicate source image")
            hashes.add(digest)
            images[path] = image
            scores = score(image)
            items.append({"label": "FAKE" if "/FAKE/" in path else "REAL", "path": path, "sha256": digest,
                          "center_score": scores[0], "regional_max": max(scores)})
        except Exception as error:
            errors.append({"path": path, "error": str(error)})
    if any(x["label"] == "FAKE" for x in items) and any(x["label"] == "REAL" for x in items):
        report["whole_image_auc"] = auc([x["center_score"] for x in items], [x["label"] == "FAKE" for x in items])
    pairs = []
    for source, generated in zip(real, fake):
        if source not in images or generated not in images:
            continue
        try:
            real_image = images[source].resize((128,128), Image.Resampling.BILINEAR)
            changed = real_image.copy()
            changed.paste(images[generated].resize((64,64), Image.Resampling.BILINEAR), (0,0))
            comparison = {}
            for label, sample in (("control", real_image), ("regional_insert", changed)):
                scores = score(sample)
                comparison[label] = {"center_score": scores[0], "regional_max": max(scores), "regions": scores}
            pairs.append({"real": source, "generated": generated, **comparison})
        except Exception as error:
            errors.append({"path": source, "error": str(error)})
    report["synthetic_region_pairs"] = pairs
    if pairs:
        labels = [i % 2 == 1 for i in range(2*len(pairs))]
        for field in ("center_score", "regional_max"):
            report["synthetic_region_" + field + "_auc"] = auc(
                [pair[k][field] for pair in pairs for k in ("control", "regional_insert")], labels)


def main():
    started = time.monotonic()
    report = {"revision": os.getenv("ASLISHOT_SOURCE_REVISION"), "visa": [], "forensics": {}, "errors": {}}
    mode = os.getenv("ASLISHOT_BENCHMARK_MODE", "initial")
    report["mode"] = mode
    report["numpy"] = np.__version__
    tasks = (("pretrained_visa", lambda: pretrained_visa(report, ensemble=mode == "ensemble")),) if mode in ("pretrained", "ensemble") else (
        ("visa", lambda: visa(report["visa"], set())), ("forensics", lambda: forensics(report["forensics"])),
    )
    for name, task in tasks:
        try:
            task()
        except Exception as error:
            report["errors"][name] = repr(error)
        finally:
            report["elapsed_s"] = time.monotonic() - started
            OUTPUT.write_text(json.dumps(report, indent=2, allow_nan=False) + "\n")
    print(json.dumps({"errors": report["errors"], "elapsed_s": report["elapsed_s"]}))


if __name__ == "__main__":
    main()
