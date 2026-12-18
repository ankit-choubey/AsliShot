package com.aslishot.engine

import kotlin.math.max

/** Identical 3x3 erosion and REFLECT_101 four-neighbor Laplacian to the reference lab. */
data class QualityMetrics(
    val pixels: Int, val validFraction: Double, val glareFraction: Double,
    val darkFraction: Double, val laplacianVariance: Double?,
) {
    val valid get() = laplacianVariance != null
    fun reasons(config: Thresholds): List<String> = buildList {
        if (!valid) {
            add(if (pixels == 0) "EMPTY_REGION" else "NO_VALID_PIXELS")
            return@buildList
        }
        if (pixels < config.minRoiPixels) add("ROI_TOO_SMALL")
        if (glareFraction > config.maxGlareFraction) add("GLARE")
        if (darkFraction > config.maxDarkFraction) add("DARK")
        if (validFraction < config.minValidFraction) add("LOW_VALID_COVERAGE")
        if (requireNotNull(laplacianVariance) < config.blurLaplacianMin) add("BLUR")
    }
}

object Quality {
    fun measure(image: GrayImage, mask: GrayImage): QualityMetrics {
        require(image.size == mask.size)
        val (width, height) = image.size
        var count = 0
        var glare = 0
        var dark = 0
        var valid = 0
        var sum = 0.0
        var squares = 0.0
        fun reflect(i: Int, size: Int): Int = when {
            size == 1 -> 0
            i < 0 -> -i
            i >= size -> 2 * size - i - 2
            else -> i
        }
        for (y in 0 until height) for (x in 0 until width) {
            val index = y * width + x
            if (mask[index] == 0) continue
            count++
            val code = image[index]
            if (code >= 250) glare++
            if (code <= 10) dark++
            if (code <= 10 || code >= 250) continue
            var inner = true
            for (dy in -1..1) for (dx in -1..1) {
                val xx = x + dx; val yy = y + dy
                if (xx in 0 until width && yy in 0 until height && mask[yy * width + xx] == 0) inner = false
            }
            if (!inner) continue
            val lap = image[y * width + reflect(x - 1, width)] + image[y * width + reflect(x + 1, width)] +
                image[reflect(y - 1, height) * width + x] + image[reflect(y + 1, height) * width + x] - 4 * code
            valid++
            sum += lap
            squares += lap.toDouble() * lap
        }
        val denominator = max(count, 1).toDouble()
        val variance = if (valid == 0) null else max(0.0, squares / valid - (sum / valid) * (sum / valid))
        return QualityMetrics(count, valid / denominator, glare / denominator, dark / denominator, variance)
    }
}
