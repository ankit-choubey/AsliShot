"""Stage the public V5 diagnostic for a private Kaggle CPU kernel."""
import argparse
import json
from pathlib import Path
import re

_LAUNCHER = '''
import os
import subprocess
import sys
import tempfile
import urllib.request
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile

if not Path("/kaggle/working").is_dir():
    raise RuntimeError("Run this launcher on the authorized Kaggle worker")
url = f"https://codeload.github.com/ankit-choubey/AsliShot/zip/{REVISION}"
with urllib.request.urlopen(url, timeout=30) as response:
    raw = response.read(10000001)
if len(raw) > 10000000:
    raise ValueError("Repository archive too large")
with tempfile.TemporaryDirectory() as temporary:
    checkout = Path(temporary)
    with ZipFile(BytesIO(raw)) as archive:
        for name in archive.namelist():
            relative = Path(*Path(name).parts[1:])
            if relative.parts[:1] == ("lab",) and not name.endswith("/") and ".." not in relative.parts:
                target = checkout / relative
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(archive.read(name))
    if MODE == "initial":
        subprocess.run([sys.executable, "-m", "pip", "install", "-q", "onnxruntime==1.22.1"],
                       check=True, timeout=120)
    env = dict(os.environ, ASLISHOT_SOURCE_REVISION=REVISION, ASLISHOT_BENCHMARK_MODE=MODE)
    subprocess.run([sys.executable, "-m", "scripts.v5_public_benchmark"], cwd=checkout/"lab",
                   env=env, check=True, timeout=900)
'''


def prepare(out: Path, kernel: str, revision: str, mode: str):
    if not re.fullmatch(r"[A-Za-z0-9_-]+/[A-Za-z0-9_-]+", kernel):
        raise ValueError("Expected a Kaggle owner/slug")
    if not re.fullmatch(r"[0-9a-f]{40}", revision):
        raise ValueError("Pin an exact source commit")
    if mode not in ("initial", "pretrained", "ensemble"):
        raise ValueError("Unknown benchmark mode")
    out.mkdir(parents=True)
    (out/"run_v5.py").write_text(f"REVISION = {revision!r}\nMODE = {mode!r}\n" + _LAUNCHER)
    (out/"kernel-metadata.json").write_text(json.dumps({
        "id": kernel, "title": kernel.split("/")[1].replace("-", " "), "code_file": "run_v5.py",
        "language": "python", "kernel_type": "script", "is_private": True, "enable_gpu": False,
        "enable_internet": True, "dataset_sources": [], "competition_sources": [], "kernel_sources": [],
    }, indent=2) + "\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--kernel", required=True)
    parser.add_argument("--revision", required=True)
    parser.add_argument("--mode", choices=("initial", "pretrained", "ensemble"), required=True)
    args = parser.parse_args()
    prepare(args.out, args.kernel, args.revision, args.mode)


if __name__ == "__main__":
    main()
