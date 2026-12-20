"""Compare independent native and reference observations on the same session."""
import math


def _result(document):
    return document.get("result",document)


def metric_tolerance(key):
    if "correlation" in key: return .01
    if "residual" in key and key.endswith("_px"): return .2
    if "relative" in key or "normalized" in key or "fraction" in key or "coverage" in key: return .01
    if key.endswith("_px"): return .2
    if key.endswith("_deg"): return .1
    if key.endswith("_ms"): return 1.0
    if key.endswith("_code"): return .5
    if key=="laplacian_variance": return .5
    if key=="snr_proxy": return .5
    return 0.0


def compare(android, python, config, *, expected_config_sha256=None):
    native, reference=_result(android),_result(python)
    native_observations=native.get("observations",[]); reference_observations=reference.get("observations",[])
    left={o["id"]:o for o in native_observations}; right={o["id"]:o for o in reference_observations}
    differences=[]
    def mismatch(id,field,a,b): differences.append({"id":id,"field":field,"android":a,"python":b})
    if expected_config_sha256 is not None:
        for label,doc in (("android",android),("python",python)):
            if doc.get("config_sha256")!=expected_config_sha256:mismatch("session",f"{label}_config_sha256",doc.get("config_sha256"),expected_config_sha256)
        session_sha=python.get("session_sha256")
        if not isinstance(session_sha,str) or len(session_sha)!=64 or any(c not in "0123456789abcdef" for c in session_sha) or android.get("session_sha256")!=session_sha:
            mismatch("session","session_sha256",android.get("session_sha256"),session_sha)
        if native.get("source")!=reference.get("input_source"):
            mismatch("session","input_source",native.get("source"),reference.get("input_source"))
    if not left or not right: mismatch("session","observations","nonempty required","nonempty required")
    if len(left)!=len(native_observations) or len(right)!=len(reference_observations): mismatch("session","duplicate_ids",len(left),len(right))
    if set(left)!=set(right): mismatch("session","observation_ids",sorted(left),sorted(right))
    for id in sorted(set(left)&set(right)):
        a,b=left[id],right[id]
        for field in ("state","kind","scope_region_id","source_session_id","config_version","method_version","units"):
            if a.get(field)!=b.get(field):mismatch(id,field,a.get(field),b.get(field))
        if a.get("config_version")!=config["config_version"]:mismatch(id,"expected_config_version",a.get("config_version"),config["config_version"])
        for field in ("reason_codes","capture_ids","depends_on"):
            if sorted(a.get(field,[]))!=sorted(b.get(field,[])):mismatch(id,field,a.get(field),b.get(field))
        am,bm=a.get("metrics",{}),b.get("metrics",{})
        for key in sorted(set(am)|set(bm)):
            if key not in am or key not in bm: mismatch(id,key,am.get(key),bm.get(key)); continue
            x,y=am[key],bm[key]
            if type(x) in (int,float) and type(y) in (int,float):
                if not math.isfinite(x) or not math.isfinite(y) or abs(x-y)>metric_tolerance(key)+1e-10:mismatch(id,key,x,y)
            elif x!=y:mismatch(id,key,x,y)
    same_source = native.get("source") == reference.get("source")
    # A bound replay checks the engine outcome for the same captured session.
    # Live and replay policy reason codes describe different provenance modes.
    if same_source or expected_config_sha256 is not None:
        if native.get("outcome") != reference.get("outcome"):
            mismatch("session", "outcome", native.get("outcome"), reference.get("outcome"))
    if same_source and native.get("reason_codes") != reference.get("reason_codes"):
        mismatch("session", "reason_codes", native.get("reason_codes"), reference.get("reason_codes"))
    return {"status":"PASS" if not differences else "FAIL","observations_compared":len(set(left)&set(right)),"differences":differences}
