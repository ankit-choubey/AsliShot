package com.aslishot.engine

import kotlin.math.abs
import kotlin.math.sqrt

data class SensorSample(val timestampNs: Long, val x: Double, val y: Double, val z: Double, val accuracy: Int, val source: String)
data class DirectionResult(val state: String, val reason: String?, val medianDx: Double? = null, val medianDy: Double? = null, val rotationDeg: Double? = null)
data class TimingResult(val correlation: Double?, val onsetDifferenceMs: Double?, val reason: String?)

object Motion {
    fun rotationDegrees(samples: List<SensorSample>, start: Long, end: Long, maxGap: Long = 150_000_000): Double? {
        if (end <= start || samples.size < 2 || samples.first().timestampNs > start || samples.last().timestampNs < end) return null
        if (samples.any { it.source!="GYROSCOPE" || it.timestampNs<0 || it.accuracy !in -1..3 || !it.x.isFinite() || !it.y.isFinite() || !it.z.isFinite() } || samples.zipWithNext().any { (a,b) -> b.timestampNs <= a.timestampNs }) return null
        var radians = 0.0
        for ((a,b) in samples.zipWithNext()) {
            val left=maxOf(start,a.timestampNs); val right=minOf(end,b.timestampNs)
            if (right<=left) continue
            val dt=b.timestampNs-a.timestampNs
            if (dt>maxGap || minOf(a.accuracy,b.accuracy)<=0) return null
            fun magnitude(time: Long): Double {
                val f=(time-a.timestampNs).toDouble()/dt
                val x=a.x+(b.x-a.x)*f; val y=a.y+(b.y-a.y)*f; val z=a.z+(b.z-a.z)*f
                return sqrt(x*x+y*y+z*z)
            }
            radians += (magnitude(left)+magnitude(right))*.5*(right-left)/1e9
        }
        return Math.toDegrees(radians).takeIf { it.isFinite() }
    }

    fun direction(matches: Correspondences, direction: String?, rotation: Double?, minFlow: Double, maxRotation: Double): DirectionResult {
        fun unavailable(reason: String) = DirectionResult("NOT_MEASURABLE",reason, rotationDeg=rotation)
        if (rotation == null || !rotation.isFinite() || rotation<0) return DirectionResult("NOT_MEASURABLE","ROTATION_UNKNOWN")
        if (rotation>maxRotation) return unavailable("ROTATION_EXCESSIVE")
        if (matches.source.size<12) return unavailable("INSUFFICIENT_TRACKS")
        val dx=DoubleArray(matches.source.size) { matches.target[it].x-matches.source[it].x }
        val dy=DoubleArray(matches.source.size) { matches.target[it].y-matches.source[it].y }
        if (dx.any { !it.isFinite() } || dy.any { !it.isFinite() }) return unavailable("INVALID_FLOW")
        val x=median(dx); val y=median(dy)
        if (abs(x)<minFlow || abs(x)<abs(y)) return DirectionResult("NOT_MEASURABLE","INSUFFICIENT_LATERAL_MOTION",x,y,rotation)
        if (direction !in listOf("LEFT","RIGHT")) return unavailable("NO_DIRECTION_REQUEST")
        val matchesDirection=if (direction=="LEFT") x>0 else x<0
        return DirectionResult(if (matchesDirection) "MATCHES" else "MISMATCH",null,x,y,rotation)
    }

    fun timing(times: List<Long>, energy: DoubleArray, acceleration: List<SensorSample>, clock: String): TimingResult {
        fun unavailable(reason: String)=TimingResult(null,null,reason)
        if (clock!="REALTIME") return unavailable("UNKNOWN_TIMEBASE")
        if (times.size<4 || energy.size!=times.size-1 || times.zipWithNext().any { (a,b) -> b<=a } || energy.any { !it.isFinite() || it<0 }) return unavailable("INSUFFICIENT_TIMING_SAMPLES")
        if (acceleration.isEmpty() || acceleration.any { it.source!="LINEAR_ACCELERATION" }) return unavailable("LINEAR_ACCELERATION_UNAVAILABLE")
        if(acceleration.any { it.timestampNs<0 || it.accuracy !in -1..3 || !it.x.isFinite() || !it.y.isFinite() || !it.z.isFinite() } || acceleration.zipWithNext().any { (a,b)->b.timestampNs<=a.timestampNs }) return unavailable("INVALID_SENSOR_DATA")
        val bins=DoubleArray(energy.size)
        for (i in bins.indices) {
            val values=acceleration.filter { it.timestampNs>=times[i] && it.timestampNs<times[i+1] && it.accuracy>0 }.map { sqrt(it.x*it.x+it.y*it.y+it.z*it.z) }.toDoubleArray()
            if (values.isEmpty()) return unavailable("INSUFFICIENT_SENSOR_COVERAGE")
            bins[i]=median(values)
        }
        val corr=correlation(energy,bins) ?: return unavailable("LOW_TIMING_VARIANCE")
        val visionOnset=energy.indexOfFirst { it>=.2*energy.max() }
        val sensorOnset=bins.indexOfFirst { it>=.2*bins.max() }
        return TimingResult(corr,abs(times[visionOnset]-times[sensorOnset])/1e6,null)
    }
}

object Anchor {
    fun reason(session: CaptureSession, frameIds: List<String>, retention: List<Double>, minimum: Double, imageLinkVerified: Boolean = false): String? {
        val regions=session.regionSet ?: return "REGIONS_UNCONFIRMED"
        if (!regions.userConfirmed) return "REGIONS_UNCONFIRMED"
        val photo=session.mainPhoto ?: return "ORIGINAL_LINK_UNPROVEN"
        if (photo.continuityStatus!="LINKED" || photo.analysisFrameId!=regions.anchorFrameId) return "ORIGINAL_LINK_UNPROVEN"
        if (frameIds.firstOrNull()!=regions.anchorFrameId || retention.size!=frameIds.size-1) return "ANCHOR_SEQUENCE_INCOMPLETE"
        val frames=session.frames.associateBy { it.id }
        if (frameIds.any { it !in frames }) return "ANCHOR_SEQUENCE_INCOMPLETE"
        if (photo.timestampNs!=frames.getValue(frameIds.first()).timestampNs && !imageLinkVerified) return "ORIGINAL_LINK_UNPROVEN"
        val times=frameIds.map { Wire.timestamp(frames.getValue(it).timestampNs) }
        if (times.zipWithNext().any { (a,b)-> b<=a || b-a>500_000_000 }) return "FRAME_GAP"
        if (session.sessionErrors.any { it in setOf("LENS_SWITCH","CAMERA_REBIND","OBJECT_SWAP","OCCLUSION") }) return "CAPTURE_INTERRUPTED"
        if (frameIds.size<2 || retention.any { !it.isFinite() || it<minimum }) return "TRACK_LOST"
        return null
    }
}
