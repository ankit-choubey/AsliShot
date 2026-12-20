package com.aslishot.app

import com.aslishot.app.capture.SteadyLight
import com.aslishot.engine.GrayImage
import com.aslishot.engine.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SteadyLightTest {
    private val size = Size(64, 48)

    /** A textured picture, mid-grey so that brightening it does not clip. */
    private fun picture(gain: Double = 1.0, add: Int = 0) = GrayImage(size, ByteArray(size.pixels) { i ->
        val x = i % size.width
        val y = i / size.width
        val value = 60 + (x * 37 + y * 91 + x * y * 13) % 80
        (value * gain + add).toInt().coerceIn(0, 255).toByte()
    })

    private fun difference(a: GrayImage, b: GrayImage) =
        (0 until size.pixels).sumOf { abs((a.pixels[it].toInt() and 255) - (b.pixels[it].toInt() and 255)) } / size.pixels.toDouble()

    @Test fun theTorchComingOnBarelyChangesWhatTheTrackerSees() {
        val dim = picture()
        val lit = picture(gain = 1.25, add = 20)
        assertTrue(difference(dim, lit) > 40)
        assertTrue(difference(SteadyLight.level(dim), SteadyLight.level(lit)) < 4)
    }

    @Test fun detailStaysAndSizeIsUnchanged() {
        val levelled = SteadyLight.level(picture())
        assertEquals(size, levelled.size)
        val values = levelled.pixels.map { it.toInt() and 255 }
        assertTrue(values.max() - values.min() > 100)
    }

    @Test fun aFlatPictureStaysFlat() {
        val flat = SteadyLight.level(GrayImage(size, ByteArray(size.pixels) { 90 }))
        assertTrue(flat.pixels.all { (it.toInt() and 255) == 128 })
    }
}
