"""AsliShot reference command line."""
import argparse
import json
import sys
from pathlib import Path

from jsonschema import ValidationError

from .io import load_session


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    probe = commands.add_parser("probe-session", help="validate a V4 export")
    probe.add_argument("session", type=Path)
    args = parser.parse_args(argv)
    try:
        session = load_session(args.session)
        print(json.dumps({"status": "VALID", "analysis_source": "REPLAY_LAB", "input_source": session.metadata["source"],
                          "session_id": session.metadata["session_id"], "frames": len(session.metadata["frames"]),
                          "regions": sorted(session.masks), "sensor_counts": {k: len(v) for k, v in session.sensors.items()},
                          "input_sha256": session.input_sha256}, allow_nan=False))
        return 0
    except (ValueError, OSError, ValidationError) as error:
        print(json.dumps({"status": "INVALID", "reason": str(error)}), file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
