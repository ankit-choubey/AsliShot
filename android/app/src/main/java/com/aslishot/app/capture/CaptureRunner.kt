package com.aslishot.app.capture

import android.os.SystemClock
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** What the capture screen shows while a session runs. */
sealed interface CaptureStep {
    data object Ready : CaptureStep
    data object Steady : CaptureStep
    data class Light(val slot: Int, val total: Int, val movedDeg: Double? = null) : CaptureStep
    data class Move(val direction: MotionDirection, val progress: Float, val turnDeg: Double? = null) : CaptureStep
    data object Finishing : CaptureStep
}

class CaptureFailed(val reason: String) : Exception(reason)

/**
 * Runs one live capture (V4 §6.5): anchor frame, six random torch slots, then a random sideways move.
 * Frames are recorded continuously so the engine sees no gap over 0.5 s. The torch is turned off on
 * every exit path, including cancel and errors (V4 rule 7).
 */
class CaptureRunner(
    private val camera: CameraController,
    private val sensors: SensorRecorder,
    private val maxPixels: Int,
) {
    private val _step = MutableStateFlow<CaptureStep>(CaptureStep.Ready)
    val step: StateFlow<CaptureStep> = _step

    private val lock = Any()
    private val frames = ArrayList<RecordedFrame>()
    @Volatile private var tag: FrameTag? = null
    @Volatile private var wantColour = false
    @Volatile private var lastKeptNs = 0L
    @Volatile private var size: UprightSize? = null
    private val errors = mutableListOf<String>()

    private fun onFrame(image: ImageProxy) {
        val currentTag = tag ?: return
        val timestamp = image.imageInfo.timestamp
        val arrival = SystemClock.elapsedRealtimeNanos()
        val colour = wantColour
        synchronized(lock) {
            if (frames.isNotEmpty() && timestamp <= frames.last().timestampNs) return
            if (!colour && frames.isNotEmpty() && timestamp - lastKeptNs < MIN_FRAME_INTERVAL_NS) return
            if (frames.size >= MAX_FRAMES) return
        }
        val crop = image.cropRect.let { Crop(it.left, it.top, it.width(), it.height()) }
        val rotation = image.imageInfo.rotationDegrees
        val step = YuvTools.stepFor(crop, maxPixels)
        val planes = image.planes
        val y = Plane(planes[0].buffer, planes[0].rowStride, planes[0].pixelStride)
        val (frameSize, luma) = YuvTools.uprightLuma(y, crop, rotation, step)
        val argb = if (colour) {
            val u = Plane(planes[1].buffer, planes[1].rowStride, planes[1].pixelStride)
            val v = Plane(planes[2].buffer, planes[2].rowStride, planes[2].pixelStride)
            YuvTools.uprightArgb(y, u, v, crop, rotation, step).second
        } else null
        synchronized(lock) {
            val known = size
            if (known == null) size = frameSize else if (known != frameSize) {
                errors += "CAMERA_REBIND"
                tag = null
                return
            }
            frames.add(RecordedFrame(timestamp, arrival, currentTag, luma, argb))
            lastKeptNs = timestamp
            if (colour) wantColour = false
        }
    }

    /** Waits until at least [count] frames exist, or fails if the camera stalls. */
    private suspend fun awaitFrames(count: Int, timeoutMs: Long = 3_000) {
        withTimeoutOrNull(timeoutMs) {
            while (synchronized(lock) { frames.size } < count) delay(10)
        } ?: throw CaptureFailed("CAMERA_STALLED")
    }

    private fun newestGyroNs() = sensors.snapshot().first.lastOrNull()?.timestampNs

    /** Waits briefly for a still moment so the first photo matches what follows; never stops the capture. */
    private suspend fun awaitStill() {
        withTimeoutOrNull(STILL_TIMEOUT_MS) {
            while (true) {
                val gyro = sensors.snapshot().first
                if (gyro.isNotEmpty() && Stillness.isStill(gyro, gyro.last().timestampNs)) break
                delay(50)
            }
        }
    }

    suspend fun run(useTorch: Boolean): CaptureRecording {
        synchronized(lock) { frames.clear(); size = null; errors.clear(); lastKeptNs = 0 }
        val torch = mutableListOf<TorchCommand>()
        var device = camera.deviceInfo()
        val torchUsable = useTorch && device.flashAvailable
        var direction: MotionDirection? = null
        var promptNs: Long? = null
        var locked = false
        try {
            _step.value = CaptureStep.Steady
            sensors.start()
            camera.frameListener = ::onFrame
            if (device.hasGyroscope) awaitStill()
            if (device.aeLockAvailable != false) {
                locked = runCatching { camera.lockExposure(true) }.isSuccess
            }
            delay(SETTLE_MS)
            if (runCatching { camera.lockFocus() }.getOrDefault(false)) {
                locked = true
                delay(FOCUS_SETTLE_MS)
            }

            if (device.hasGyroscope) awaitStill()

            // Anchor: the first recorded frame. Its colour copy becomes main.jpg (identical timestamp).
            wantColour = true
            tag = FrameTag.MAIN
            awaitFrames(1)
            tag = FrameTag.OTHER
            val anchorGyroNs = newestGyroNs()

            if (torchUsable) {
                val pattern = TorchPattern.random()
                for ((slot, on) in pattern.withIndex()) {
                    _step.value = CaptureStep.Light(slot + 1, pattern.size)
                    tag = FrameTag.torch(slot, on)
                    val command = SystemClock.elapsedRealtimeNanos()
                    val completed = withTimeoutOrNull(TORCH_TIMEOUT_MS) {
                        camera.setTorch(on)
                        SystemClock.elapsedRealtimeNanos()
                    }
                    val reported = camera.torchReportedOn()
                    torch += TorchCommand(
                        slot = slot, requested = on, commandNs = command, completedNs = completed,
                        reportedOn = reported,
                        status = when { completed == null -> "TIMEOUT"; reported == null -> "UNKNOWN"; else -> "OBSERVED" },
                    )
                    val slotEnds = SystemClock.elapsedRealtime() + SLOT_MS
                    do {
                        val moved = anchorGyroNs?.let { Stillness.netTurnDegrees(sensors.snapshot().first, it) }
                        _step.value = CaptureStep.Light(slot + 1, pattern.size, moved)
                        delay(50)
                    } while (SystemClock.elapsedRealtime() < slotEnds)
                }
                tag = FrameTag.OTHER
                runCatching { camera.setTorch(false) }
                delay(REST_MS)
            }

            direction = MotionDirection.random()
            val start = SystemClock.elapsedRealtimeNanos()
            promptNs = start
            tag = FrameTag.MOTION
            var nextColour = start + VIEW_INTERVAL_NS
            while (true) {
                val now = SystemClock.elapsedRealtimeNanos()
                val fraction = ((now - start).toFloat() / (MOTION_MS * 1_000_000f)).coerceIn(0f, 1f)
                _step.value = CaptureStep.Move(direction, fraction, CaptureLog.turnDegrees(sensors.snapshot().first, start))
                if (now >= nextColour) { wantColour = true; nextColour += VIEW_INTERVAL_NS }
                if (fraction >= 1f) break
                delay(33)
            }
            tag = null
            _step.value = CaptureStep.Finishing
        } finally {
            withContext(NonCancellable) {
                tag = null
                camera.torchOffNow()
                sensors.stop()
                if (locked) runCatching { camera.lockExposure(false) }
            }
        }

        device = camera.deviceInfo()
        val (gyro, accel) = sensors.snapshot()
        val gravity = sensors.gravitySnapshot()
        val meta = camera.metadata.snapshot()
        val recorded = synchronized(lock) { frames.toList() }
        val frameSize = size ?: throw CaptureFailed("NO_FRAMES")
        if (recorded.size < 3) throw CaptureFailed("TOO_FEW_FRAMES")
        return CaptureRecording(
            device = device,
            width = frameSize.width,
            height = frameSize.height,
            frames = recorded,
            torch = torch,
            motion = direction,
            motionPromptNs = promptNs,
            gyro = gyro,
            accel = accel,
            metaFor = meta::get,
            errors = synchronized(lock) { errors.toList() },
            torchSkipped = !torchUsable,
            gravity = gravity,
        ).also { _step.value = CaptureStep.Ready }
    }

    fun reset() { _step.value = CaptureStep.Ready }

    companion object {
        const val MAX_FRAMES = 200
        const val MIN_FRAME_INTERVAL_NS = 60_000_000L // ≈15 fps kept
        const val SETTLE_MS = 600L
        const val FOCUS_SETTLE_MS = 150L
        const val STILL_TIMEOUT_MS = 3_000L
        const val SLOT_MS = 450L
        const val REST_MS = 250L
        const val MOTION_MS = 4_000L
        const val TORCH_TIMEOUT_MS = 1_500L
        const val VIEW_INTERVAL_NS = 550_000_000L
    }
}
