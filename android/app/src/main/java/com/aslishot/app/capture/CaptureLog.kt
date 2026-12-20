package com.aslishot.app.capture

import com.aslishot.engine.Motion
import com.aslishot.engine.SensorSample
import com.aslishot.engine.Wire
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.util.Locale
import kotlin.math.acos
import kotlin.math.sqrt

/** What one torch step asked for and what the camera saw. */
@Serializable
data class TorchSlotLog(
    val slot: Int,
    val requestedOn: Boolean,
    val reportedOn: Boolean?,
    val status: String,
    val frames: Int,
    val meanBrightness: Double?,
    val focusMin: Double?,
    val focusMax: Double?,
    val iso: Int?,
    val exposureMs: Double?,
)

/** Plain record of how a capture was taken. Values that were not measured stay null. */
@Serializable
data class CaptureLog(
    val frames: Int,
    val torchSlots: List<TorchSlotLog>,
    val slideRequested: String?,
    val turnDeg: Double?,
    val turnLimitDeg: Double,
    val tiltStartDeg: Double?,
    val tiltEndDeg: Double?,
    val tiltMinDeg: Double?,
    val tiltMaxDeg: Double?,
    val gyroSamples: Int,
    val accelSamples: Int,
    val gravitySamples: Int,
    /** Net turn from the first photo to the end of the torch steps. */
    val lightDriftDeg: Double? = null,
) {
    fun rows(): List<Pair<String, String>> = buildList {
        add(
            "Camera angle" to if (tiltStartDeg == null) "Not recorded"
            else "${one(tiltStartDeg)}° at start, ${one(tiltEndDeg!!)}° at end (0° = looking straight down)",
        )
        add(
            "Turned while sliding" to if (turnDeg == null) "Not measured"
            else "${one(turnDeg)}° (${if (turnDeg > turnLimitDeg) "more than" else "within"} the ${one(turnLimitDeg)}° allowed)",
        )
        add("Asked to slide" to (slideRequested ?: "Not asked"))
        lightDriftDeg?.let { add("Moved during light test" to "${one(it)}°") }
        torchSlots.forEach { s ->
            val parts = listOfNotNull(
                if (s.requestedOn) "ON" else "OFF",
                s.meanBrightness?.let { "brightness ${one(it)}" },
                s.focusMin?.let { "focus ${two(it)}–${two(s.focusMax!!)}" },
                s.iso?.let { "ISO $it" },
                s.exposureMs?.let { "${one(it)} ms" },
            )
            add("Torch step ${s.slot + 1}" to parts.joinToString(" · "))
        }
        if (torchSlots.isEmpty()) add("Torch" to "Not used")
        add("Sensor samples" to "gyroscope $gyroSamples, acceleration $accelSamples, gravity $gravitySamples")
        add("Frames recorded" to frames.toString())
    }

    private fun one(v: Double) = String.format(Locale.US, "%.1f", v)
    private fun two(v: Double) = String.format(Locale.US, "%.2f", v)

    companion object {
        /** Total rotation (path length, not net angle) from [fromNs] to the last sample, as the engine measures it. */
        fun turnDegrees(gyro: List<SensorSample>, fromNs: Long, toNs: Long? = null): Double? {
            val end = toNs ?: gyro.lastOrNull()?.timestampNs ?: return null
            return Motion.rotationDegrees(gyro, fromNs, end)
        }

        /** Angle between the camera axis and straight down, from a gravity sample. */
        fun tiltDegrees(x: Double, y: Double, z: Double): Double? {
            val norm = sqrt(x * x + y * y + z * z)
            if (!norm.isFinite() || norm < 1e-3) return null
            return Math.toDegrees(acos((z / norm).coerceIn(-1.0, 1.0)))
        }

        fun of(recording: CaptureRecording, turnLimitDeg: Double): CaptureLog {
            val slots = recording.torch.map { command ->
                val all = recording.frames.filter { it.tag.pose == 1 && it.tag.slot == command.slot }
                val ready = command.completedNs?.plus(SessionAssembler.SETTLE_NS)
                val used = all.filter { ready != null && it.timestampNs >= ready }.ifEmpty { all }
                val metas = used.mapNotNull { recording.metaFor(it.timestampNs) }
                val focus = metas.mapNotNull { it.focusDiopters?.toDouble() }
                TorchSlotLog(
                    slot = command.slot,
                    requestedOn = command.requested,
                    reportedOn = command.reportedOn,
                    status = command.status,
                    frames = used.size,
                    meanBrightness = used.map(::brightness).takeIf { it.isNotEmpty() }?.average(),
                    focusMin = focus.minOrNull(),
                    focusMax = focus.maxOrNull(),
                    iso = metas.firstNotNullOfOrNull { it.iso },
                    exposureMs = metas.firstNotNullOfOrNull { it.exposureNs }?.let { it / 1e6 },
                )
            }
            val tilts = recording.gravity.mapNotNull { tiltDegrees(it.x, it.y, it.z) }
            // The same window the movement check uses: first to last frame of the slide.
            val slide = recording.frames.filter { f ->
                f.tag.phase == FrameTag.MOTION.phase && recording.motionPromptNs?.let { f.timestampNs >= it } == true
            }
            val lastTorchFrame = recording.frames.lastOrNull { it.tag.pose == 1 }?.timestampNs
            return CaptureLog(
                frames = recording.frames.size,
                torchSlots = slots,
                slideRequested = recording.motion?.name,
                turnDeg = if (slide.size < 2) null else turnDegrees(recording.gyro, slide.first().timestampNs, slide.last().timestampNs),
                turnLimitDeg = turnLimitDeg,
                tiltStartDeg = tilts.firstOrNull(),
                tiltEndDeg = tilts.lastOrNull(),
                tiltMinDeg = tilts.minOrNull(),
                tiltMaxDeg = tilts.maxOrNull(),
                gyroSamples = recording.gyro.size,
                accelSamples = recording.accel.size,
                gravitySamples = recording.gravity.size,
                lightDriftDeg = lastTorchFrame?.let { Stillness.netTurnDegrees(recording.gyro, recording.frames.first().timestampNs, it) },
            )
        }

        /** Raw sensor CSVs for the signed package, one per sensor that produced data. */
        fun sensorFiles(recording: CaptureRecording): Map<String, ByteArray> = listOf(
            "sensors/gyro.csv" to recording.gyro,
            "sensors/accel.csv" to recording.accel,
            "sensors/gravity.csv" to recording.gravity,
        ).filter { it.second.isNotEmpty() }.associate { it.first to SessionAssembler.sensorCsv(it.second) }

        /** capture_log.json plus sensor CSVs. The last attempt's sensors keep the paths its session names. */
        fun packageFiles(recordings: List<CaptureRecording>, turnLimitDeg: Double): Map<String, ByteArray> = buildMap {
            val logs = recordings.map { of(it, turnLimitDeg) }
            put("capture_log.json", Wire.json.encodeToString(logs).toByteArray(Charsets.UTF_8))
            recordings.forEachIndexed { index, recording ->
                val folder = if (index == recordings.lastIndex) "sensors/" else "sensors/attempt_${index + 1}/"
                sensorFiles(recording).forEach { (path, bytes) -> put(folder + path.substringAfter('/'), bytes) }
            }
        }

        fun parse(bytes: ByteArray): List<CaptureLog> = Wire.json.decodeFromString(bytes.toString(Charsets.UTF_8))

        private fun brightness(frame: RecordedFrame): Double =
            frame.luma.sumOf { it.toInt() and 0xFF }.toDouble() / frame.luma.size
    }
}
