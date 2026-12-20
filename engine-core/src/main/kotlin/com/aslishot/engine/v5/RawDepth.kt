package com.aslishot.engine.v5

data class DepthSummary(
    val reason: String,
    val targetPixels: Int = 0,
    val acceptedPixels: Int = 0,
    val medianMm: Double? = null,
)

object RawDepth {
    /** Packed D_16 and Y8 in the native depth raster. The caller maps the binary target onto that raster. */
    fun summarize(
        width: Int, height: Int, depthLe: ByteArray, confidence: ByteArray, target: ByteArray,
        frameNs: Long, depthNs: Long, confidenceNs: Long, previousDepthNs: Long?,
        minConfidence: Int, minSamples: Int, minCoverage: Double,
    ): DepthSummary {
        val size = width.toLong() * height
        require(width > 0 && height > 0 && size <= 1_048_576)
        require(depthLe.size.toLong() == 2 * size && confidence.size.toLong() == size && target.size.toLong() == size)
        require(minConfidence in 1..255 && minSamples > 0 && minCoverage > 0 && minCoverage <= 1)
        if (frameNs <= 0 || frameNs != depthNs || depthNs != confidenceNs ||
            (previousDepthNs != null && depthNs <= previousDepthNs)
        ) return DepthSummary("DEPTH_NOT_FRESH_OR_ALIGNED")
        require(target.all { it == 0.toByte() || it == 255.toByte() }) { "Target mask must be binary" }

        var targetPixels = 0
        var accepted = 0
        val selected = IntArray(size.toInt())
        for (i in target.indices) {
            if (target[i] == 0.toByte()) continue
            targetPixels++
            val mm = (depthLe[2*i].toInt() and 255) or ((depthLe[2*i+1].toInt() and 255) shl 8)
            if (mm != 0 && (confidence[i].toInt() and 255) >= minConfidence) selected[accepted++] = mm
        }
        if (targetPixels == 0) return DepthSummary("EMPTY_TARGET")
        if (accepted < minSamples || accepted.toDouble()/targetPixels < minCoverage) {
            return DepthSummary("INSUFFICIENT_DEPTH", targetPixels, accepted)
        }
        java.util.Arrays.sort(selected, 0, accepted)
        val median = (selected[(accepted-1)/2] + selected[accepted/2])/2.0
        return DepthSummary("DEPTH_MEASURED", targetPixels, accepted, median)
    }
}
