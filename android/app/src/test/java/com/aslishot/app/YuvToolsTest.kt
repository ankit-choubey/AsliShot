package com.aslishot.app

import com.aslishot.app.capture.Crop
import com.aslishot.app.capture.Plane
import com.aslishot.app.capture.UprightSize
import com.aslishot.app.capture.YuvTools
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer

class YuvToolsTest {
    // 3 x 2 image, row stride 5 (2 bytes padding), values 1..6:
    // 1 2 3
    // 4 5 6
    private fun plane(pixelStride: Int = 1): Plane {
        val rowStride = 3 * pixelStride + 2
        val data = ByteArray(rowStride * 2)
        var v = 1
        for (r in 0 until 2) for (c in 0 until 3) data[r * rowStride + c * pixelStride] = (v++).toByte()
        return Plane(ByteBuffer.wrap(data), rowStride, pixelStride)
    }

    private val crop = Crop(0, 0, 3, 2)

    @Test fun rotation0KeepsOrderAndSkipsPadding() {
        val (size, out) = YuvTools.uprightLuma(plane(), crop, 0)
        assertEquals(UprightSize(3, 2), size)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5, 6), out)
    }

    @Test fun rotation90IsClockwise() {
        // Clockwise: left column becomes the top row, read bottom-to-top.
        val (size, out) = YuvTools.uprightLuma(plane(), crop, 90)
        assertEquals(UprightSize(2, 3), size)
        assertArrayEquals(byteArrayOf(4, 1, 5, 2, 6, 3), out)
    }

    @Test fun rotation180() {
        val (_, out) = YuvTools.uprightLuma(plane(), crop, 180)
        assertArrayEquals(byteArrayOf(6, 5, 4, 3, 2, 1), out)
    }

    @Test fun rotation270IsCounterClockwise() {
        val (size, out) = YuvTools.uprightLuma(plane(), crop, 270)
        assertEquals(UprightSize(2, 3), size)
        assertArrayEquals(byteArrayOf(3, 6, 2, 5, 1, 4), out)
    }

    @Test fun honoursPixelStrideAndCrop() {
        val (size, out) = YuvTools.uprightLuma(plane(pixelStride = 2), Crop(1, 0, 2, 2), 0)
        assertEquals(UprightSize(2, 2), size)
        assertArrayEquals(byteArrayOf(2, 3, 5, 6), out)
    }

    @Test fun neutralChromaGivesGray() {
        val y = Plane(ByteBuffer.wrap(ByteArray(4) { 100 }), 2, 1)
        val chroma = Plane(ByteBuffer.wrap(byteArrayOf(128.toByte())), 1, 1)
        val (_, argb) = YuvTools.uprightArgb(y, chroma, chroma, Crop(0, 0, 2, 2), 0)
        assertEquals(0xFF646464.toInt(), argb[0])
        assertArrayEquals(byteArrayOf(100, 100, 100), YuvTools.argbToRgb(intArrayOf(argb[0])))
    }

    @Test fun stepKeepsEngineBudget() {
        assertEquals(1, YuvTools.stepFor(Crop(0, 0, 640, 480), 640 * 480))
        assertEquals(2, YuvTools.stepFor(Crop(0, 0, 1280, 960), 640 * 480))
    }
}
