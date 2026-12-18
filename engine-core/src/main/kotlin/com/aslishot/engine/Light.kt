package com.aslishot.engine

import kotlin.math.abs
import kotlin.math.max

data class LightSlot(val on: Boolean, val size: Size, val values: FloatArray, val valid: BooleanArray) {
    init { require(values.size == size.pixels && valid.size == size.pixels) }
}

data class LightMetrics(
    val coverage: Double, val correlation: Double?, val deltaCode: Double,
    val relativeChange: Double, val pixelRelativeMedian: Double, val noiseCode: Double,
    val snrProxy: Double, val validPixels: Int, val transitionCount: Int,
    val transitionPositiveFraction: Double,
)

data class LightMeasurement(val metrics: LightMetrics?, val reason: String?, val difference: FloatArray? = null, val ratio: FloatArray? = null)

object Light {
    fun slot(on: Boolean, registered: List<RegisteredFrame>): LightSlot {
        require(registered.size >= 2)
        val size = registered.first().image.size
        require(registered.all { it.image.size == size && it.validMask.size == size })
        val values = FloatArray(size.pixels)
        val valid = BooleanArray(size.pixels)
        val work = DoubleArray(registered.size)
        for (index in values.indices) {
            valid[index] = registered.all { it.validMask[index] != 0 }
            registered.forEachIndexed { i, frame -> work[i] = frame.image[index].toDouble() }
            values[index] = median(work).toFloat()
        }
        return LightSlot(on, size, values, valid)
    }

    fun measure(slots: List<LightSlot>, mask: GrayImage, epsilon: Double = 8.0): LightMeasurement {
        require(epsilon > 0.0 && slots.all { it.size == mask.size })
        val on = slots.indices.filter { slots[it].on }
        val off = slots.indices.filter { !slots[it].on }
        if (on.size < 2 || off.size < 2) return LightMeasurement(null, "INSUFFICIENT_STABLE_SLOTS")
        val rises = (1 until slots.size).filter { !slots[it - 1].on && slots[it].on }
        val falls = (1 until slots.size).filter { slots[it - 1].on && !slots[it].on }
        if (rises.isEmpty() || falls.isEmpty()) return LightMeasurement(null, "INSUFFICIENT_TRANSITIONS")
        val selected = IntArray(mask.size.pixels)
        var count = 0
        var regionPixels = 0
        for (i in selected.indices) {
            if (mask[i] == 0) continue
            regionPixels++
            if (slots.all { it.valid[i] && it.values[i].isFinite() && it.values[i] > 10 && it.values[i] < 250 }) {
                selected[count++] = i
            }
        }
        if (count < 12) return LightMeasurement(null, "INSUFFICIENT_PIXELS")
        val differences = FloatArray(mask.size.pixels) { Float.NaN }
        val ratios = FloatArray(mask.size.pixels) { Float.NaN }
        val validRatios = DoubleArray(count)
        val onWork = DoubleArray(on.size); val offWork = DoubleArray(off.size)
        for (i in 0 until count) {
            val p = selected[i]
            on.forEachIndexed { j, index -> onWork[j] = slots[index].values[p].toDouble() }
            off.forEachIndexed { j, index -> offWork[j] = slots[index].values[p].toDouble() }
            val baseline = median(offWork)
            val delta = median(onWork) - baseline
            val relative = delta / max(baseline, epsilon)
            differences[p] = delta.toFloat()
            ratios[p] = relative.toFloat()
            validRatios[i] = relative
        }
        val brightness = DoubleArray(slots.size) { s ->
            median(DoubleArray(count) { i -> slots[s].values[selected[i]].toDouble() })
        }
        val offBrightness = DoubleArray(off.size) { brightness[off[it]] }
        val baseline = median(offBrightness.copyOf())
        val delta = median(DoubleArray(on.size) { brightness[on[it]] }) - baseline
        val noise = 1.4826 * median(DoubleArray(off.size) { abs(offBrightness[it] - baseline) })
        val transitionCount = rises.size + falls.size
        val positiveCount = rises.count { brightness[it] > brightness[it - 1] } + falls.count { brightness[it] < brightness[it - 1] }
        val metrics = LightMetrics(count.toDouble() / regionPixels, correlation(brightness, DoubleArray(slots.size) { if (slots[it].on) 1.0 else 0.0 }),
            delta, delta / max(baseline, epsilon), median(validRatios), noise, abs(delta) / max(noise, 1.0), count,
            transitionCount, positiveCount.toDouble() / transitionCount)
        return LightMeasurement(metrics, null, differences, ratios)
    }
}
