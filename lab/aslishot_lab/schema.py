"""Strict V4 JSON decoding and shared wire schema validation."""
import json
import math
from functools import lru_cache
from pathlib import Path, PurePosixPath
from typing import Any

from jsonschema import Draft202012Validator

ROOT = Path(__file__).resolve().parents[2]
MAX_JSON_BYTES = 2 * 1024 * 1024
MAX_NS = (1 << 63) - 1


def _unique_object(pairs: list[tuple[str, Any]]) -> dict[str, Any]:
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"duplicate JSON key: {key}")
        result[key] = value
    return result


def _reject_constant(value: str):
    raise ValueError(f"nonfinite JSON value: {value}")


def _finite_float(value: str) -> float:
    number=float(value)
    if not math.isfinite(number):raise ValueError("nonfinite JSON number")
    return number


def strict_json(raw: bytes, *, max_bytes: int = MAX_JSON_BYTES) -> Any:
    if len(raw) > max_bytes:
        raise ValueError("JSON exceeds size limit")
    try:
        return json.loads(raw.decode("utf-8"),object_pairs_hook=_unique_object,parse_constant=_reject_constant,parse_float=_finite_float)
    except RecursionError as error:
        raise ValueError("JSON nesting exceeds limit") from error


def read_json(path: Path) -> Any:
    with path.open("rb") as source:
        return strict_json(source.read(MAX_JSON_BYTES + 1))


@lru_cache(maxsize=8)
def validator(name: str) -> Draft202012Validator:
    if name not in {"session", "observation", "receipt", "thresholds", "model-manifest", "evidence-manifest", "v5/vision-inspection"}:
        raise ValueError("unknown contract")
    schema = read_json(ROOT / "contracts" / f"{name}.schema.json")
    Draft202012Validator.check_schema(schema)
    return Draft202012Validator(schema)


def validate(name: str, data: Any) -> None:
    # Fail JSON-unsafe nonfinite values even for callers bypassing strict_json.
    json.dumps(data, allow_nan=False)
    validator(name).validate(data)
    if name=="thresholds" and data["analysis_width"]*data["analysis_height"]>4_194_304:
        raise ValueError("analysis dimensions exceed limit")


def timestamp_ns(value: str) -> int:
    if not isinstance(value, str) or not value.isascii() or not value.isdecimal():
        raise ValueError("timestamp must be a decimal string")
    if len(value) > 19 or (len(value) > 1 and value[0] == "0"):
        raise ValueError("noncanonical timestamp")
    number = int(value)
    if number > MAX_NS:
        raise ValueError("timestamp exceeds signed 64-bit range")
    return number


def safe_relative(name: str) -> PurePosixPath:
    if not isinstance(name, str) or not name or any(c in "\\:" or ord(c)<32 or ord(c)==127 for c in name):
        raise ValueError("unsafe relative path")
    if any(part in ("", ".", "..") for part in name.split("/")):
        raise ValueError("unsafe relative path")
    return PurePosixPath(name)


def validate_graph(observations: list[dict]) -> None:
    graph = {}
    for obs in observations:
        validate("observation", obs)
        key = obs["id"]
        if key in graph:
            raise ValueError(f"duplicate observation id: {key}")
        graph[key] = obs
    pending = set(graph)
    resolved = set()
    while pending:
        ready = {key for key in pending if set(graph[key]["depends_on"]) <= resolved}
        if not ready:
            raise ValueError("cyclic or missing observation dependency")
        for key in ready:
            observation = graph[key]
            if observation["state"] == "SUPPORTED" and any(graph[dep]["state"] != "SUPPORTED" for dep in observation["depends_on"]):
                raise ValueError("supported observation has unresolved dependency")
        pending -= ready
        resolved |= ready
