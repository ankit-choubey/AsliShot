package com.aslishot.app.evidence

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater

/**
 * Minimal lossless 8-bit grayscale PNG writer (colour type 0, bit depth 8).
 * The Python lab requires frames and masks as PNG mode "L" (lab/aslishot_lab/io.py), which Android's
 * Bitmap API cannot write, so this is implemented directly. No filtering; zlib compressed.
 */
object PngGray {
    private val SIGNATURE = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A, 0x1A, 0x0A)

    fun encode(width: Int, height: Int, pixels: ByteArray, level: Int = 6): ByteArray {
        require(width > 0 && height > 0 && pixels.size == width * height)
        val raw = ByteArray((width + 1) * height)
        for (row in 0 until height) {
            raw[row * (width + 1)] = 0 // filter type: None
            System.arraycopy(pixels, row * width, raw, row * (width + 1) + 1, width)
        }
        val deflater = Deflater(level)
        val compressed = try {
            deflater.setInput(raw)
            deflater.finish()
            val out = ByteArrayOutputStream(raw.size / 2 + 64)
            val buffer = ByteArray(64 * 1024)
            while (!deflater.finished()) {
                val n = deflater.deflate(buffer)
                out.write(buffer, 0, n)
            }
            out.toByteArray()
        } finally {
            deflater.end()
        }

        val png = ByteArrayOutputStream(compressed.size + 128)
        png.write(SIGNATURE)
        val header = ByteArrayOutputStream().also {
            DataOutputStream(it).apply {
                writeInt(width); writeInt(height)
                writeByte(8)  // bit depth
                writeByte(0)  // colour type: grayscale
                writeByte(0); writeByte(0); writeByte(0) // compression, filter, interlace
            }
        }.toByteArray()
        chunk(png, "IHDR", header)
        chunk(png, "IDAT", compressed)
        chunk(png, "IEND", ByteArray(0))
        return png.toByteArray()
    }

    private fun chunk(out: ByteArrayOutputStream, type: String, data: ByteArray) {
        val typeBytes = type.toByteArray(Charsets.US_ASCII)
        val data4 = DataOutputStream(out)
        data4.writeInt(data.size)
        data4.write(typeBytes)
        data4.write(data)
        val crc = CRC32().apply { update(typeBytes); update(data) }
        data4.writeInt(crc.value.toInt())
    }
}
