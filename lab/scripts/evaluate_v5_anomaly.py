"""Evaluate versioned, local V5 descriptor fixtures without fitting on held-out data."""
import argparse
import json
from pathlib import Path

from aslishot_lab.v5.anomaly_evaluation import evaluate


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("manifest", type=Path)
    parser.add_argument("--threshold", type=float, required=True)
    args = parser.parse_args()
    try:
        result = evaluate(args.manifest, threshold=args.threshold)
    except (OSError, ValueError) as error:
        parser.exit(1, f"Anomaly evaluation failed: {error}\n")
    print(json.dumps(result, allow_nan=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
