"""Check the exact identity of a locally supplied Gemma or imdet artifact."""
import argparse
import json
from pathlib import Path

from aslishot_lab.model_assets import verify_asset
from aslishot_lab.schema import ROOT, read_json


def main(argv: list[str] | None = None) -> int:
    identities = read_json(ROOT / "models/vision-identities.json")
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("model", choices=sorted(identities))
    parser.add_argument("path", type=Path)
    args = parser.parse_args(argv)
    try:
        result = verify_asset(args.path, identities[args.model])
    except (OSError, ValueError) as error:
        parser.exit(1, f"Model verification failed: {error}\n")
    print(json.dumps(result))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
