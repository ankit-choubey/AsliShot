package com.aslishot.app

import com.aslishot.app.capture.TorchPattern
import com.aslishot.app.evidence.PngGray
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.util.zip.CRC32
import java.util.zip.InflaterInputStream

class PngGrayTest {
    /** Independent decoder: checks signature, chunk CRCs, IHDR fields and the unfiltered pixel rows. */
    private fun decode(png: ByteArray): Triple<Int, Int, ByteArray> {
        val input = DataInputStream(ByteArrayInputStream(png))
        val signature = ByteArray(8).also { input.readFully(it) }
        assertArrayEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10), signature)
        var width = 0; var height = 0
        val idat = ByteArrayOutputStream()
        while (true) {
            val length = input.readInt()
            val type = ByteArray(4).also { input.readFully(it) }
            val data = ByteArray(length).also { input.readFully(it) }
            val crc = input.readInt()
            assertEquals(CRC32().apply { update(type); update(data) }.value.toInt(), crc)
            when (String(type)) {
                "IHDR" -> DataInputStream(ByteArrayInputStream(data)).run {
                    width = readInt(); height = readInt()
                    assertEquals(8, readUnsignedByte()); assertEquals(0, readUnsignedByte())
                }
                "IDAT" -> idat.write(data)
                "IEND" -> break
            }
        }
        val raw = InflaterInputStream(ByteArrayInputStream(idat.toByteArray())).readBytes()
        assertEquals((width + 1) * height, raw.size)
        val pixels = ByteArray(width * height)
        for (row in 0 until height) {
            assertEquals(0, raw[row * (width + 1)].toInt())
            System.arraycopy(raw, row * (width + 1) + 1, pixels, row * width, width)
        }
        return Triple(width, height, pixels)
    }

    @Test fun losslessEightBitGray() {
        val w = 7; val h = 5
        val pixels = ByteArray(w * h) { (it * 37 % 256).toByte() }
        val (dw, dh, decoded) = decode(PngGray.encode(w, h, pixels))
        assertEquals(w, dw); assertEquals(h, dh)
        assertArrayEquals(pixels, decoded)
    }

    @Test fun torchPatternsFollowV4() {
        assertEquals(18, TorchPattern.allowed.size)
        for (p in TorchPattern.allowed) {
            assertEquals(3, p.count { it })
            assertTrue(p.zipWithNext().any { (a, b) -> !a && b } && p.zipWithNext().any { (a, b) -> a && !b })
        }
    }
}
