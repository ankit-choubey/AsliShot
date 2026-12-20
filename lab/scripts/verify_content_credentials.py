"""Report optional C2PA status for an original asset without submitting it online."""
import argparse
from dataclasses import asdict
import json
from pathlib import Path

from aslishot_lab.v5.content_credentials import inspect


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("asset", type=Path)
    parser.add_argument("--trust-anchors", type=Path)
    args = parser.parse_args()
    result = inspect(args.asset, trust_anchors=args.trust_anchors)
    print(json.dumps(asdict(result)))
    return 0 if result.status == "VALID" else 1


if __name__ == "__main__":
    raise SystemExit(main())
