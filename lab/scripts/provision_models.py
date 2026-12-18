"""Run with the project Python environment before an Android build."""
import argparse
import json
from pathlib import Path

from aslishot_lab.model_assets import inspect_magictouch, provision, verify_asset
from aslishot_lab.schema import ROOT, read_json, validate


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--destination",type=Path,required=True)
    parser.add_argument("--offline",action="store_true")
    args=parser.parse_args()
    manifest=read_json(ROOT/"models/manifest.json")
    validate("model-manifest",manifest)
    for asset in manifest["assets"]:
        path=provision(asset,args.destination,allow_network=not args.offline)
        result=verify_asset(path,asset)
        result["bundle"]=inspect_magictouch(path)
        print(json.dumps(result,indent=2))


if __name__=="__main__":
    main()
