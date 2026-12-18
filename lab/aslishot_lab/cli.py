"""AsliShot reference command line."""
import argparse
import hashlib
import time
import json
import sys
from pathlib import Path

from jsonschema import ValidationError

from .io import load_session
from .analysis import analyze_session
from .schema import read_json


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    probe = commands.add_parser("probe-session", help="validate a V4 export")
    probe.add_argument("session", type=Path)
    replay = commands.add_parser("replay", help="analyze a recorded session offline")
    replay.add_argument("--session", type=Path, required=True)
    replay.add_argument("--config", type=Path, required=True)
    replay.add_argument("--out", type=Path, required=True)
    args = parser.parse_args(argv)
    try:
        started = time.monotonic()
        session = load_session(args.session)
        if args.command == "replay":
            config = read_json(args.config)
            result = analyze_session(session, config)
            args.out.mkdir(parents=True, exist_ok=False)
            run = {"status": "SUCCESS", "mode": "replay", "elapsed_s": time.monotonic()-started, "session_sha256": session.input_sha256, "config_sha256": hashlib.sha256(args.config.read_bytes()).hexdigest(), "result": result}
            (args.out / "run.json").write_text(json.dumps(run, indent=2, allow_nan=False)+"\n")
            print(json.dumps({"status": "SUCCESS", "outcome": result["outcome"], "output": str(args.out)}))
            return 0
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
