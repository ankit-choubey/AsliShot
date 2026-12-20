package com.aslishot.app

import com.aslishot.app.capture.CaptureLog
import com.aslishot.app.capture.CaptureRecording
import com.aslishot.app.capture.DeviceInfo
import com.aslishot.app.capture.FrameMeta
import com.aslishot.app.capture.FrameTag
import com.aslishot.app.capture.MotionDirection
import com.aslishot.app.capture.RecordedFrame
import com.aslishot.app.capture.TorchCommand
import com.aslishot.engine.SensorSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureLogTest {
    private fun gyro(rate: Double, count: Int, start: Long = 1_000_000_000L) =
        (0 until count).map { SensorSample(start + it * 10_000_000L, 0.0, rate, 0.0, 3, "GYROSCOPE") }

    @Test fun turnAddsUpRotationSinceThePrompt() {
        // 0.1 rad/s for 1 s after the prompt is 5.73 degrees; the first second before it does not count.
        assertEquals(5.73, CaptureLog.turnDegrees(gyro(0.1, 201), 2_000_000_000L)!!, 0.01)
        assertNull(CaptureLog.turnDegrees(emptyList(), 2_000_000_000L))
    }

    @Test fun tiltIsZeroLookingDownAndNinetyLookingAhead() {
        assertEquals(0.0, CaptureLog.tiltDegrees(0.0, 0.0, 9.81)!!, 0.01)
        assertEquals(90.0, CaptureLog.tiltDegrees(0.0, 9.81, 0.0)!!, 0.01)
        assertNull(CaptureLog.tiltDegrees(0.0, 0.0, 0.0))
    }

    private fun recording(): CaptureRecording {
        fun frame(t: Long, tag: FrameTag, value: Int) = RecordedFrame(t, t, tag, ByteArray(16) { value.toByte() }, null)
        val frames = listOf(
            frame(1_000_000_000L, FrameTag.MAIN, 50),
            frame(1_100_000_000L, FrameTag.torch(0, false), 50), // before the torch settled: ignored
            frame(1_300_000_000L, FrameTag.torch(0, false), 60),
            frame(1_700_000_000L, FrameTag.torch(1, true), 200),
            frame(2_100_000_000L, FrameTag.MOTION, 60),
            frame(3_000_000_000L, FrameTag.MOTION, 60),
        )
        val torch = listOf(
            TorchCommand(0, false, 1_090_000_000L, 1_100_000_000L, false, "OBSERVED"),
            TorchCommand(1, true, 1_500_000_000L, 1_510_000_000L, true, "OBSERVED"),
        )
        val metas = frames.associate { it.timestampNs to FrameMeta(10_000_000L, 400, 3, 3, 6.5f, 2) }
        val gravity = listOf(
            SensorSample(1_000_000_000L, 0.0, 0.0, 9.81, 3, "GRAVITY"),
            SensorSample(2_900_000_000L, 0.0, 9.81, 9.81, 3, "GRAVITY"),
        )
        return CaptureRecording(
            device = DeviceInfo("Test", "Android", "0", "FULL", "REALTIME", true, true, true, true, true),
            width = 4, height = 4, frames = frames, torch = torch,
            motion = MotionDirection.LEFT, motionPromptNs = 2_000_000_000L,
            gyro = gyro(0.1, 201), accel = emptyList(), gravity = gravity,
            metaFor = metas::get, errors = emptyList(), torchSkipped = false,
        )
    }

    @Test fun logRecordsTorchSlotsTiltAndTurn() {
        val log = CaptureLog.of(recording(), turnLimitDeg = 5.0)
        assertEquals(2, log.torchSlots.size)
        assertEquals(60.0, log.torchSlots[0].meanBrightness!!, 0.01)
        assertEquals(200.0, log.torchSlots[1].meanBrightness!!, 0.01)
        assertEquals(400, log.torchSlots[1].iso)
        assertEquals(6.5, log.torchSlots[1].focusMax!!, 0.01)
        assertEquals("LEFT", log.slideRequested)
        // Same window as the movement check: first to last frame of the slide.
        assertEquals(5.16, log.turnDeg!!, 0.01)
        assertEquals(4.01, log.lightDriftDeg!!, 0.01)
        assertEquals(0.0, log.tiltStartDeg!!, 0.01)
        assertEquals(45.0, log.tiltEndDeg!!, 0.01)
        val rows = log.rows().toMap()
        assertTrue(rows.getValue("Turned while sliding").contains("5.2°"))
        assertTrue(rows.getValue("Turned while sliding").contains("more than"))
        assertTrue(rows.getValue("Torch step 2").startsWith("ON"))
    }

    @Test fun packageKeepsALogAndTheSensorsOfEveryAttempt() {
        val files = CaptureLog.packageFiles(listOf(recording(), recording()), 5.0)
        assertEquals(
            setOf("capture_log.json", "sensors/gyro.csv", "sensors/gravity.csv", "sensors/attempt_1/gyro.csv", "sensors/attempt_1/gravity.csv"),
            files.keys,
        )
        assertEquals(2, CaptureLog.parse(files.getValue("capture_log.json")).size)
    }

    @Test fun sensorFilesIncludeGravity() {
        val files = CaptureLog.sensorFiles(recording())
        assertEquals(setOf("sensors/gyro.csv", "sensors/gravity.csv"), files.keys)
    }
}
