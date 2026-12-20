package com.aslishot.app.capture

import com.aslishot.engine.CvPrimitives
import com.aslishot.engine.GrayImage
import com.aslishot.engine.Point
import com.aslishot.engine.Track
import java.util.WeakHashMap
import kotlin.math.sqrt

/**
 * Evens out the light before points are followed from one frame to the next. In a dim room the torch
 * changes the picture so much that the tracker loses the item at the frame where it switches, and every
 * later check then fails. Only tracking sees these copies; light and quality are still measured on the
 * real frames.
 */
class SteadyLight(private val base: CvPrimitives) : CvPrimitives by base {
    /** The engine walks the same frames once per region. Copies are dropped with the frames themselves. */
    private val levelled = WeakHashMap<GrayImage, GrayImage>()

    override fun track(from: GrayImage, to: GrayImage, points: List<Point>, maxBackwardError: Double): List<Track> =
        base.track(cached(from), cached(to), points, maxBackwardError)

    private fun cached(image: GrayImage): GrayImage = synchronized(levelled) {
        levelled.getOrPut(image) { level(image) }
    }

    companion object {
        private const val RADIUS = 7
        private const val FLOOR = 8.0
        private const val SPREAD = 48.0

        /** Each pixel relative to the average and contrast of its 15 x 15 neighbourhood. */
        fun level(image: GrayImage): GrayImage {
            val w = image.size.width
            val h = image.size.height
            // Running sums, one larger than the image on each side, give any box total in four reads.
            val sum = LongArray((w + 1) * (h + 1))
            val squares = LongArray((w + 1) * (h + 1))
            for (y in 0 until h) {
                var row = 0L
                var rowSquares = 0L
                for (x in 0 until w) {
                    val v = image[y * w + x].toLong()
                    row += v
                    rowSquares += v * v
                    val at = (y + 1) * (w + 1) + x + 1
                    sum[at] = sum[at - (w + 1)] + row
                    squares[at] = squares[at - (w + 1)] + rowSquares
                }
            }
            val out = ByteArray(w * h)
            for (y in 0 until h) {
                val top = maxOf(0, y - RADIUS)
                val bottom = minOf(h, y + RADIUS + 1)
                for (x in 0 until w) {
                    val left = maxOf(0, x - RADIUS)
                    val right = minOf(w, x + RADIUS + 1)
                    val a = top * (w + 1) + left
                    val b = top * (w + 1) + right
                    val c = bottom * (w + 1) + left
                    val d = bottom * (w + 1) + right
                    val n = ((bottom - top) * (right - left)).toDouble()
                    val mean = (sum[d] - sum[b] - sum[c] + sum[a]) / n
                    val variance = (squares[d] - squares[b] - squares[c] + squares[a]) / n - mean * mean
                    val value = (image[y * w + x] - mean) / (sqrt(maxOf(variance, 0.0)) + FLOOR) * SPREAD + 128
                    out[y * w + x] = value.toInt().coerceIn(0, 255).toByte()
                }
            }
            return GrayImage(image.size, out)
        }
    }
}
