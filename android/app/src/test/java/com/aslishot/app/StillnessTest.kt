package com.aslishot.app

import com.aslishot.app.capture.DetailCheck
import com.aslishot.app.capture.Stillness
import com.aslishot.engine.SensorSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StillnessTest {
    private fun gyro(count: Int, rate: (Int) -> Double) =
        (0 until count).map { SensorSample(1_000_000_000L + it * 10_000_000L, rate(it), 0.0, 0.0, 3, "GYROSCOPE") }

    @Test fun netTurnCountsDriftButNotBackAndForthShake() {
        assertEquals(5.73, Stillness.netTurnDegrees(gyro(101) { 0.1 }, 1_000_000_000L)!!, 0.01)
        assertTrue(Stillness.netTurnDegrees(gyro(101) { if (it % 2 == 0) 0.1 else -0.1 }, 1_000_000_000L)!! < 0.1)
        assertNull(Stillness.netTurnDegrees(emptyList(), 0L))
    }

    @Test fun stillOnlyWithACoveredAndQuietWindow() {
        val now = 2_000_000_000L
        assertTrue(Stillness.isStill(gyro(101) { 0.005 }, now))
        assertFalse(Stillness.isStill(gyro(101) { 0.2 }, now))
        // Samples that start inside the window cannot show that the phone was still for all of it.
        assertFalse(Stillness.isStill(gyro(101) { 0.0 }.filter { it.timestampNs > 1_700_000_000L }, now))
    }

    @Test fun detailWarningOnlyWhenTooFewOrBunchedPoints() {
        assertNull(DetailCheck.warning("item", 60, spread = true, needed = 60))
        assertTrue(DetailCheck.warning("item", 20, spread = true, needed = 60)!!.contains("20 of 60"))
        assertTrue(DetailCheck.warning("damaged area", 80, spread = false, needed = 12)!!.contains("damaged area"))
    }
}
