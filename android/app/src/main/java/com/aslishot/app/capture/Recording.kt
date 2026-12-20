package com.aslishot.app.capture

import com.aslishot.engine.GrayImage
import com.aslishot.engine.SensorSample

/** Phase label written into the engine's Frame.phase (V4 §5.3). */
data class FrameTag(val phase: String, val pose: Int, val slot: Int?) {
    companion object {
        val MAIN = FrameTag("MAIN", 0, null)
        val OTHER = FrameTag("OTHER", 0, null)
        val MOTION = FrameTag("MOTION", 0, null)
        fun torch(slot: Int, on: Boolean) = FrameTag(if (on) "POSE1_ON" else "POSE1_OFF", 1, slot)
    }
}

/** One analysis frame copied off the camera thread: upright Y plus optional colour for keyframes. */
class RecordedFrame(
    val timestampNs: Long,
    val arrivalNs: Long,
    val tag: FrameTag,
    val luma: ByteArray,
    val argb: IntArray?,
)

/** Camera2 capture-result values matched to a frame by exact sensor timestamp. */
data class FrameMeta(
    val exposureNs: Long?,
    val iso: Int?,
    val aeState: Int?,
    val awbState: Int?,
    val focusDiopters: Float?,
    val flashState: Int?,
)

/** One requested torch slot and what the camera actually reported. */
data class TorchCommand(
    val slot: Int,
    val requested: Boolean,
    val commandNs: Long,
    val completedNs: Long?,
    val reportedOn: Boolean?,
    val status: String, // OBSERVED, TIMEOUT, UNAVAILABLE, UNKNOWN
)

/** Real device facts read from Camera2 characteristics; unknown values stay null (V4 §6.1). */
data class DeviceInfo(
    val model: String,
    val os: String,
    val cameraId: String,
    val hardwareLevel: String?,
    val timestampSource: String, // REALTIME or UNKNOWN
    val flashAvailable: Boolean,
    val aeLockAvailable: Boolean?,
    val awbLockAvailable: Boolean?,
    val hasGyroscope: Boolean,
    val hasLinearAcceleration: Boolean,
)

/** Everything recorded during one live capture attempt, before the user marks regions. */
class CaptureRecording(
    val device: DeviceInfo,
    val width: Int,
    val height: Int,
    val frames: List<RecordedFrame>,
    val torch: List<TorchCommand>,
    val motion: MotionDirection?,
    val motionPromptNs: Long?,
    val gyro: List<SensorSample>,
    val accel: List<SensorSample>,
    val metaFor: (Long) -> FrameMeta?,
    val errors: List<String>,
    val torchSkipped: Boolean,
    /** Gravity samples (m/s²), used only to report how the phone was tilted. */
    val gravity: List<SensorSample> = emptyList(),
) {
    val anchor: RecordedFrame get() = frames.first()
    val anchorGray: GrayImage get() = GrayImage(com.aslishot.engine.Size(width, height), anchor.luma)
    /** Up to four colour frames from the move step, for the reviewer's extra views. */
    val viewFrames: List<RecordedFrame> get() = frames.drop(1).filter { it.argb != null }.take(4)
}

/** User-confirmed regions on the anchor frame, in analysis upright coordinates. */
class RegionMasks(
    val objectMask: GrayImage,
    val claimMask: GrayImage,
    val referenceMask: GrayImage?,
    val objectMethod: String, // SEGMENTER or MANUAL_ROI
)
