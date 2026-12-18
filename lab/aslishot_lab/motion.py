"""Motion opportunity and sensor timing without treating rotation as translation."""
import math

import numpy as np


def rotation_degrees(samples, start_ns, end_ns, max_gap_ns=150_000_000):
    if end_ns <= start_ns or len(samples) < 2 or samples[0].timestamp_ns > start_ns or samples[-1].timestamp_ns < end_ns:
        return None
    if any(s.source!="GYROSCOPE" or not all(math.isfinite(v) for v in (s.x,s.y,s.z)) or s.timestamp_ns<0 or s.accuracy not in (-1,0,1,2,3) for s in samples) or any(b.timestamp_ns<=a.timestamp_ns for a,b in zip(samples,samples[1:])):
        return None
    total = 0.0
    for a, b in zip(samples, samples[1:]):
        left, right = max(start_ns, a.timestamp_ns), min(end_ns, b.timestamp_ns)
        if right <= left:
            continue
        interval = b.timestamp_ns - a.timestamp_ns
        if interval <= 0 or interval > max_gap_ns or min(a.accuracy,b.accuracy) <= 0:
            return None
        va, vb = np.array([a.x,a.y,a.z]), np.array([b.x,b.y,b.z])
        first = va+(vb-va)*((left-a.timestamp_ns)/interval)
        last = va+(vb-va)*((right-a.timestamp_ns)/interval)
        total += (np.linalg.norm(first)+np.linalg.norm(last))*.5*(right-left)/1e9
    return math.degrees(total)


def direction_check(src, dst, direction, rotation_deg, min_flow=12., max_rotation=5.):
    src, dst = np.asarray(src,float), np.asarray(dst,float)
    if rotation_deg is None or not math.isfinite(rotation_deg) or rotation_deg<0:
        return {"state":"NOT_MEASURABLE","reason":"ROTATION_UNKNOWN"}
    if rotation_deg > max_rotation:
        return {"state":"NOT_MEASURABLE","reason":"ROTATION_EXCESSIVE","rotation_deg":rotation_deg}
    if src.shape != dst.shape or src.ndim != 2 or src.shape[1] != 2 or len(src) < 12:
        return {"state":"NOT_MEASURABLE","reason":"INSUFFICIENT_TRACKS","rotation_deg":rotation_deg}
    flow = dst-src
    if not np.isfinite(flow).all():
        return {"state":"NOT_MEASURABLE","reason":"INVALID_FLOW","rotation_deg":rotation_deg}
    dx, dy = np.median(flow,axis=0)
    if abs(dx)<min_flow or abs(dx)<abs(dy):
        return {"state":"NOT_MEASURABLE","reason":"INSUFFICIENT_LATERAL_MOTION","median_dx_px":float(dx),"median_dy_px":float(dy),"rotation_deg":rotation_deg}
    if direction not in ("LEFT","RIGHT"):
        return {"state":"NOT_MEASURABLE","reason":"NO_DIRECTION_REQUEST","rotation_deg":rotation_deg}
    matches = dx > 0 if direction == "LEFT" else dx < 0
    return {"state":"MATCHES" if matches else "MISMATCH", "median_dx_px":float(dx),"median_dy_px":float(dy),"rotation_deg":rotation_deg}


def timing_summary(vision_times, vision_energy, accel_samples, clock_source):
    if clock_source != "REALTIME":
        return {"state":"NOT_MEASURABLE","reason":"UNKNOWN_TIMEBASE"}
    times = np.asarray(vision_times,dtype=np.int64)
    energy = np.asarray(vision_energy,dtype=float)
    if len(times)<4 or energy.shape != (len(times)-1,) or not np.isfinite(energy).all() or np.any(energy<0) or np.any(np.diff(times)<=0):
        return {"state":"NOT_MEASURABLE","reason":"INSUFFICIENT_TIMING_SAMPLES"}
    if not accel_samples or any(s.source!="LINEAR_ACCELERATION" for s in accel_samples):
        return {"state":"NOT_MEASURABLE","reason":"LINEAR_ACCELERATION_UNAVAILABLE"}
    if any(not all(math.isfinite(v) for v in (s.x,s.y,s.z)) or s.timestamp_ns<0 or s.accuracy not in (-1,0,1,2,3) for s in accel_samples) or any(b.timestamp_ns<=a.timestamp_ns for a,b in zip(accel_samples,accel_samples[1:])):
        return {"state":"NOT_MEASURABLE","reason":"INVALID_SENSOR_DATA"}
    bins=[]
    for a,b in zip(times,times[1:]):
        values=[math.sqrt(s.x*s.x+s.y*s.y+s.z*s.z) for s in accel_samples if a<=s.timestamp_ns<b and s.accuracy>0]
        if not values:
            return {"state":"NOT_MEASURABLE","reason":"INSUFFICIENT_SENSOR_COVERAGE"}
        bins.append(float(np.median(values)))
    if min(np.std(energy), np.std(bins))<1e-6:
        return {"state":"NOT_MEASURABLE","reason":"LOW_TIMING_VARIANCE"}
    eo=int(np.flatnonzero(energy>=.2*max(energy))[0]); so=int(np.flatnonzero(np.asarray(bins)>=.2*max(bins))[0])
    return {"state":"MEASURED_DESCRIPTION","energy_correlation":float(np.corrcoef(energy,bins)[0,1]),"onset_difference_ms":float(abs(int(times[eo])-int(times[so]))/1e6)}
