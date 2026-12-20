package com.aslishot.app.upload

import kotlin.math.exp
import kotlin.math.roundToInt

/** Input and output handling for the detector, matching the model's own config.json. */
object DetectorMath {
    const val SIZE = 256

    /** Shorter side becomes [SIZE], keeping the shape; the centre square is then cut out. */
    fun scaledSize(width: Int, height: Int): Pair<Int, Int> {
        val scale = SIZE.toDouble() / minOf(width, height)
        return maxOf(SIZE, (width * scale).roundToInt()) to maxOf(SIZE, (height * scale).roundToInt())
    }

    /** All red values, then green, then blue, each 0–1. */
    fun planes(argb: IntArray): FloatArray {
        val n = argb.size
        val out = FloatArray(n * 3)
        for (i in 0 until n) {
            val c = argb[i]
            out[i] = ((c shr 16) and 0xFF) / 255f
            out[n + i] = ((c shr 8) and 0xFF) / 255f
            out[2 * n + i] = (c and 0xFF) / 255f
        }
        return out
    }

    /** Softmax of the two logits; index 0 is the model's "fake" class. */
    fun aiScore(logits: FloatArray): Float {
        require(logits.size == 2)
        return (1.0 / (1.0 + exp((logits[1] - logits[0]).toDouble()))).toFloat()
    }
}
