package com.aslishot.app.capture

import java.nio.ByteBuffer

/** A crop window inside a camera plane, in full-resolution luma pixels. */
data class Crop(val left: Int, val top: Int, val width: Int, val height: Int) {
    init { require(left >= 0 && top >= 0 && width > 0 && height > 0) }
}

/** One strided camera plane (Y, U or V of YUV_420_888). */
class Plane(val buffer: ByteBuffer, val rowStride: Int, val pixelStride: Int) {
    init { require(rowStride > 0 && pixelStride > 0) }
    fun at(row: Int, col: Int): Int = buffer.get(row * rowStride + col * pixelStride).toInt() and 0xFF
}

/** Upright output size after rotation and optional integer subsampling. */
data class UprightSize(val width: Int, val height: Int)

/**
 * Converts camera planes to contiguous, upright images.
 *
 * `rotation` is CameraX `imageInfo.rotationDegrees`: the clockwise rotation that makes the image upright.
 * `step` subsamples by an integer factor (1 = full analysis resolution) to respect the engine's frame budget.
 * Row stride, pixel stride and crop are always honoured (V4 §6.2, team-docs/08 §7).
 */
object YuvTools {

    fun uprightSize(crop: Crop, rotation: Int, step: Int = 1): UprightSize {
        require(rotation in setOf(0, 90, 180, 270) && step >= 1)
        val w = crop.width / step
        val h = crop.height / step
        return if (rotation == 90 || rotation == 270) UprightSize(h, w) else UprightSize(w, h)
    }

    /** Maps an upright output pixel to (row, col) in the cropped, subsampled source. */
    private inline fun sourceOf(ox: Int, oy: Int, w: Int, h: Int, rotation: Int, out: (Int, Int) -> Unit) {
        when (rotation) {
            0 -> out(oy, ox)
            90 -> out(h - 1 - ox, oy)
            180 -> out(h - 1 - oy, w - 1 - ox)
            else -> out(ox, w - 1 - oy) // 270
        }
    }

    /** Upright 8-bit luminance. */
    fun uprightLuma(y: Plane, crop: Crop, rotation: Int, step: Int = 1): Pair<UprightSize, ByteArray> {
        val size = uprightSize(crop, rotation, step)
        val w = crop.width / step
        val h = crop.height / step
        val out = ByteArray(size.width * size.height)
        var index = 0
        for (oy in 0 until size.height) for (ox in 0 until size.width) {
            sourceOf(ox, oy, w, h, rotation) { r, c ->
                out[index++] = y.at(crop.top + r * step, crop.left + c * step).toByte()
            }
        }
        return size to out
    }

    /** Upright ARGB (0xFFRRGGBB) using full-range JFIF YCbCr, as produced by Android cameras. */
    fun uprightArgb(y: Plane, u: Plane, v: Plane, crop: Crop, rotation: Int, step: Int = 1): Pair<UprightSize, IntArray> {
        val size = uprightSize(crop, rotation, step)
        val w = crop.width / step
        val h = crop.height / step
        val out = IntArray(size.width * size.height)
        var index = 0
        for (oy in 0 until size.height) for (ox in 0 until size.width) {
            sourceOf(ox, oy, w, h, rotation) { r, c ->
                val row = crop.top + r * step
                val col = crop.left + c * step
                val luma = y.at(row, col).toFloat()
                val cb = u.at(row / 2, col / 2) - 128f
                val cr = v.at(row / 2, col / 2) - 128f
                val red = clamp(luma + 1.402f * cr)
                val green = clamp(luma - 0.344136f * cb - 0.714136f * cr)
                val blue = clamp(luma + 1.772f * cb)
                out[index++] = (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
            }
        }
        return size to out
    }

    /** Packed RGB bytes (R,G,B per pixel) for the engine's segmentation input. */
    fun argbToRgb(argb: IntArray): ByteArray {
        val out = ByteArray(argb.size * 3)
        for (i in argb.indices) {
            val p = argb[i]
            out[i * 3] = (p shr 16 and 0xFF).toByte()
            out[i * 3 + 1] = (p shr 8 and 0xFF).toByte()
            out[i * 3 + 2] = (p and 0xFF).toByte()
        }
        return out
    }

    /** Smallest integer step that keeps width × height within the engine's pixel budget. */
    fun stepFor(crop: Crop, maxPixels: Int): Int {
        var step = 1
        while ((crop.width / step).toLong() * (crop.height / step) > maxPixels) step++
        return step
    }

    private fun clamp(value: Float): Int = value.toInt().coerceIn(0, 255)
}
