package com.aslishot.app.capture

import com.aslishot.app.evidence.PngGray
import com.aslishot.engine.CaptureSession
import com.aslishot.engine.Device
import com.aslishot.engine.Frame
import com.aslishot.engine.FrameSource
import com.aslishot.engine.GrayImage
import com.aslishot.engine.MainImage
import com.aslishot.engine.MainPhoto
import com.aslishot.engine.MotionRequest
import com.aslishot.engine.RegionSet
import com.aslishot.engine.SensorSample
import com.aslishot.engine.Size
import com.aslishot.engine.Source
import com.aslishot.engine.TorchEvent
import com.aslishot.engine.Wire
import kotlinx.serialization.encodeToString
import java.util.UUID

/** A frozen session plus an in-memory frame source for the engine and exact bytes for export. */
class AssembledSession(
    val session: CaptureSession,
    val sessionJson: ByteArray,
    val frameSource: FrameSource,
    private val lumaByPath: Map<String, GrayImage>,
    private val maskByPath: Map<String, GrayImage>,
    val mainJpeg: ByteArray,
    val gyroCsv: ByteArray?,
    val accelCsv: ByteArray?,
) {
    /** Exact export bytes for one session-relative path (V4 §5.3 lab export). */
    fun exportBytes(path: String): ByteArray = when {
        path == "session.json" -> sessionJson
        path == session.mainPhoto?.path -> mainJpeg
        path == session.gyroPath -> requireNotNull(gyroCsv)
        path == session.accelPath -> requireNotNull(accelCsv)
        path in lumaByPath -> lumaByPath.getValue(path).let { PngGray.encode(it.size.width, it.size.height, it.pixels) }
        path in maskByPath -> maskByPath.getValue(path).let { PngGray.encode(it.size.width, it.size.height, it.pixels) }
        else -> throw IllegalArgumentException("unknown export path")
    }

    fun maskPng(path: String): ByteArray = maskByPath.getValue(path).let { PngGray.encode(it.size.width, it.size.height, it.pixels) }
}

/**
 * Builds the strict V4 CaptureSession (engine-core Contracts.kt) from real recorded data only.
 * Missing metadata stays null or MISSING; nothing is invented (V4 rule 9).
 */
object SessionAssembler {
    /** A frame counts as settled this long after the torch command's future completed. */
    const val SETTLE_NS = 120_000_000L

    fun assemble(
        recording: CaptureRecording,
        regions: RegionMasks,
        claimId: String,
        attempt: Int,
        configVersion: String,
        modelManifestSha256: String?,
        mainJpeg: ByteArray,
        sessionId: String = UUID.randomUUID().toString(),
    ): AssembledSession {
        require(recording.frames.isNotEmpty()) { "no frames recorded" }
        val size = Size(recording.width, recording.height)
        val completedBySlot = recording.torch.associateBy { it.slot }

        val frameIds = recording.frames.indices.map { "f%03d".format(it) }
        val frames = recording.frames.mapIndexed { index, rec ->
            val meta = recording.metaFor(rec.timestampNs)
            val command = rec.tag.slot?.let { completedBySlot[it] }
            val settled = when {
                index == 0 -> true
                rec.tag.pose == 1 && command?.completedNs != null && meta != null -> rec.timestampNs >= command.completedNs + SETTLE_NS
                else -> false
            }
            Frame(
                id = frameIds[index],
                path = "frames/${frameIds[index]}.png",
                timestampNs = rec.timestampNs.toString(),
                arrivalElapsedNs = rec.arrivalNs.toString(),
                phase = rec.tag.phase,
                pose = rec.tag.pose,
                slot = rec.tag.slot,
                actualTorch = meta?.flashState?.let { it == FLASH_FIRED || it == FLASH_PARTIAL },
                settled = settled,
                exposureNs = meta?.exposureNs?.takeIf { it > 0 }?.toString(),
                iso = meta?.iso?.takeIf { it > 0 },
                aeLocked = meta?.aeState?.let { it == AE_STATE_LOCKED },
                awbLocked = meta?.awbState?.let { it == AWB_STATE_LOCKED },
                focusDiopters = meta?.focusDiopters?.toDouble()?.takeIf { it.isFinite() && it >= 0 },
                flashState = meta?.flashState?.let(::flashName),
                metadataMatch = if (meta != null) "EXACT" else "MISSING",
                rotationDeg = 0,
                reasons = if (meta == null) listOf("METADATA_MISSING") else emptyList(),
            )
        }

        val clock = if (recording.device.timestampSource == "REALTIME") "REALTIME" else "UNKNOWN"
        val torchEvents = recording.torch.map { cmd ->
            val firstStable = frames.firstOrNull { it.pose == 1 && it.slot == cmd.slot && it.settled }?.id
            TorchEvent(
                pose = 1, slot = cmd.slot, requested = cmd.requested,
                commandElapsedNs = cmd.commandNs.toString(),
                futureCompletedElapsedNs = cmd.completedNs?.toString(),
                reportedState = cmd.reportedOn,
                firstStableFrameId = firstStable,
                clockBasis = clock,
                status = cmd.status,
            )
        }

        val objectPath = "regions/object.png"
        val claimPath = "regions/claim.png"
        val referencePath = regions.referenceMask?.let { "regions/reference.png" }
        val gyroPath = recording.gyro.takeIf { it.isNotEmpty() }?.let { "sensors/gyro.csv" }
        val accelPath = recording.accel.takeIf { it.isNotEmpty() }?.let { "sensors/accel.csv" }

        val session = CaptureSession(
            schemaVersion = 4,
            sessionId = sessionId,
            claimId = claimId,
            attempt = attempt,
            source = Source.LIVE_CAMERA,
            device = Device(
                model = recording.device.model,
                os = recording.device.os,
                cameraId = recording.device.cameraId,
                hardwareLevel = recording.device.hardwareLevel,
                timestampSource = clock,
            ),
            frameSize = size,
            // main.jpg is encoded from the anchor frame itself, so the timestamps are identical (exact link).
            mainPhoto = MainPhoto("main.jpg", Source.LIVE_CAMERA, frames.first().timestampNs, frames.first().id, "LINKED"),
            regionSet = RegionSet(
                anchorFrameId = frames.first().id,
                objectMask = objectPath,
                claimMask = claimPath,
                referenceMask = referencePath,
                backgroundMask = null,
                userConfirmed = true,
                referenceComparability = if (referencePath != null) "REVIEWED" else "UNKNOWN",
                coordinateSpace = "ANALYSIS_UPRIGHT",
            ),
            poseCount = if (torchEvents.isEmpty()) 0 else 1,
            frames = frames,
            torchEvents = torchEvents,
            motionRequest = if (recording.motion != null && recording.motionPromptNs != null)
                MotionRequest(recording.motion.name, recording.motionPromptNs.toString()) else null,
            gyroPath = gyroPath,
            accelPath = accelPath,
            configVersion = configVersion,
            modelManifestSha256 = modelManifestSha256,
            capabilityProfileId = null,
            sessionErrors = recording.errors.distinct(),
        )
        Wire.validateSession(session)

        val luma = frames.zip(recording.frames).associate { (f, rec) -> f.path to GrayImage(size, rec.luma) }
        val masks = buildMap {
            put(objectPath, regions.objectMask)
            put(claimPath, regions.claimMask)
            if (referencePath != null && regions.referenceMask != null) put(referencePath, regions.referenceMask)
        }
        val sensors = buildMap {
            if (gyroPath != null) put(gyroPath, recording.gyro)
            if (accelPath != null) put(accelPath, recording.accel)
        }
        val source = object : FrameSource {
            override fun readGray(relativePath: String): GrayImage = luma.getValue(Wire.safePath(relativePath))
            override fun readMask(relativePath: String): GrayImage = masks.getValue(Wire.safePath(relativePath))
            override fun readSensors(relativePath: String): List<SensorSample> = sensors[Wire.safePath(relativePath)].orEmpty()
            override fun readMainGray(relativePath: String): MainImage? = null
        }
        return AssembledSession(
            session = session,
            sessionJson = Wire.json.encodeToString(session).toByteArray(Charsets.UTF_8),
            frameSource = source,
            lumaByPath = luma,
            maskByPath = masks,
            mainJpeg = mainJpeg,
            gyroCsv = gyroPath?.let { sensorCsv(recording.gyro) },
            accelCsv = accelPath?.let { sensorCsv(recording.accel) },
        )
    }

    /** CSV exactly as lab/aslishot_lab/io.py read_sensors expects. */
    fun sensorCsv(samples: List<SensorSample>): ByteArray {
        val text = buildString {
            append("timestamp_ns,x,y,z,accuracy,source\n")
            for (s in samples) append("${s.timestampNs},${s.x},${s.y},${s.z},${s.accuracy},${s.source}\n")
        }
        return text.toByteArray(Charsets.UTF_8)
    }

    private const val FLASH_FIRED = 3
    private const val FLASH_PARTIAL = 4
    private const val AE_STATE_LOCKED = 3
    private const val AWB_STATE_LOCKED = 3

    private fun flashName(state: Int) = when (state) {
        0 -> "UNAVAILABLE"; 1 -> "CHARGING"; 2 -> "READY"; 3 -> "FIRED"; 4 -> "PARTIAL"; else -> "UNKNOWN_$state"
    }
}
