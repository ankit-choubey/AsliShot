"""Materialize the shared synthetic light session for reproducible local tests."""
import argparse
import json
from pathlib import Path

import numpy as np
from PIL import Image
from aslishot_lab.schema import ROOT, read_json


def create_fixture(destination: Path) -> None:
    destination.mkdir(parents=True, exist_ok=True)
    if any(destination.iterdir()):
        raise FileExistsError("fixture destination must be empty")
    metadata=read_json(ROOT/"fixtures/synthetic-light-session.json")
    y,x=np.indices((192,192))
    base=(65+(x*73+y*151+(x*y*13)%256)%35).astype(np.uint8)
    full=np.full_like(base,255)
    claim=np.zeros_like(base)
    claim[:,:96]=255
    for name,image in (("obj",full),("claim",claim),("ref",255-claim)):
        Image.fromarray(image).save(destination/f"{name}.png")
    Image.fromarray(base).save(destination/"main.jpg")
    for frame in metadata["frames"]:
        Image.fromarray(base+(24 if frame["actual_torch"] else 0)).save(destination/frame["path"])
    (destination/"session.json").write_text(json.dumps(metadata,indent=2)+"\n")


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out",type=Path,required=True)
    args=parser.parse_args()
    create_fixture(args.out)


if __name__=="__main__": main()
