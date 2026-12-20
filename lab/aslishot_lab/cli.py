"""AsliShot reference command line."""
import argparse
import hashlib
import time
import platform
import subprocess
from datetime import datetime, timezone

import cv2
import json
import sys
from pathlib import Path

from jsonschema import ValidationError

from .io import load_session
from .analysis import analyze_session
from .schema import read_json, ROOT
from .verify import verify_archive
from .parity import compare
from .calibration import calibrate, evaluate, freeze_reviewed_config


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    probe = commands.add_parser("probe-session", help="validate a V4 export")
    probe.add_argument("session", type=Path)
    replay = commands.add_parser("replay", help="analyze a recorded session offline")
    replay.add_argument("--session", type=Path, required=True)
    replay.add_argument("--config", type=Path, required=True)
    replay.add_argument("--out", type=Path, required=True)
    verify = commands.add_parser("verify", help="independently verify signed evidence ZIP")
    verify.add_argument("--zip", type=Path, required=True)
    verify.add_argument("--trusted-key", type=Path, required=True)
    verify.add_argument("--expected-claim")
    verify.add_argument("--expected-request-sha256")
    parity = commands.add_parser("parity", help="compare native and Python session observations")
    parity.add_argument("--android",type=Path,required=True); parity.add_argument("--python",type=Path,required=True); parity.add_argument("--config",type=Path,required=True)
    for name in ("calibrate","eval-physical"):
        command=commands.add_parser(name)
        command.add_argument("--manifest",type=Path,required=True); command.add_argument("--config",type=Path,required=True); command.add_argument("--out",type=Path,required=True)
        if name=="eval-physical": command.add_argument("--calibration-report",type=Path,required=True)
    freeze=commands.add_parser("freeze-config",help="freeze a reviewed descriptive config using the exact calibration report")
    freeze.add_argument("--config",type=Path,required=True); freeze.add_argument("--calibration-report",type=Path,required=True); freeze.add_argument("--out",type=Path,required=True)
    args = parser.parse_args(argv)
    try:
        if args.command == "freeze-config":
            print(json.dumps(freeze_reviewed_config(args.config,args.calibration_report,args.out),allow_nan=False))
            return 0
        if args.command == "parity":
            result=compare(read_json(args.android),read_json(args.python),read_json(args.config),expected_config_sha256=hashlib.sha256(args.config.read_bytes()).hexdigest())
            print(json.dumps(result,allow_nan=False))
            return 0 if result["status"]=="PASS" else 1
        if args.command in ("calibrate","eval-physical"):
            result=calibrate(args.manifest,args.config,args.out) if args.command=="calibrate" else evaluate(args.manifest,args.config,args.calibration_report,args.out)
            print(json.dumps({"status":result["status"],"summary":result["summary"]},allow_nan=False))
            return 0 if result["status"] in ("CANDIDATE_REVIEW_REQUIRED","MEASURED_DESCRIPTIVE") else 1
        if args.command == "verify":
            with args.trusted_key.open("rb") as key_file:
                key = key_file.read(8193)
            result = verify_archive(args.zip, key, expected_claim=args.expected_claim, expected_request_sha256=args.expected_request_sha256)
            print(json.dumps(result, allow_nan=False))
            return 0 if result["integrity"] == "VALID_UNDER_SUPPLIED_KEY" else 1
        started = time.monotonic()
        session = load_session(args.session)
        if args.command == "replay":
            config = read_json(args.config)
            result = analyze_session(session, config)
            args.out.mkdir(parents=True, exist_ok=False)
            revision=subprocess.run(["git","rev-parse","HEAD"],cwd=ROOT,capture_output=True,text=True,check=False).stdout.strip() or None
            run = {"status": "SUCCESS", "mode": "replay", "utc": datetime.now(timezone.utc).isoformat(), "elapsed_s": time.monotonic()-started,
                   "git_revision": revision, "python_version": platform.python_version(), "opencv_version": cv2.__version__,
                   "session_sha256": session.input_sha256, "config_sha256": hashlib.sha256(args.config.read_bytes()).hexdigest(),
                   "model_manifest_sha256": session.metadata["model_manifest_sha256"], "result": result}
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
