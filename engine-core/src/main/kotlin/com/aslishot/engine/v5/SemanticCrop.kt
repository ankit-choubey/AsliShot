package com.aslishot.engine.v5

/** Half-open pixel edges in the upright analysis image. */
data class PixelBox(val left: Int, val top: Int, val right: Int, val bottom: Int)

enum class TargetKind { SURFACE, BOUNDARY, EXPECTED_COMPONENT, CONTEXT }

data class InspectionTarget(val kind: TargetKind, val box: PixelBox)

/** Maps an upright analysis target to a crop of the original stored pixels. */
object SemanticCrop {
    fun originalBox(
        target: InspectionTarget, analysisWidth: Int, analysisHeight: Int,
        originalWidth: Int, originalHeight: Int, clockwiseToUpright: Int,
    ): PixelBox {
        require(analysisWidth > 0 && analysisHeight > 0 && originalWidth > 0 && originalHeight > 0)
        require(clockwiseToUpright in listOf(0, 90, 180, 270))
        val rotated = clockwiseToUpright == 90 || clockwiseToUpright == 270
        val width = if (rotated) originalHeight else originalWidth
        val height = if (rotated) originalWidth else originalHeight
        require(width.toLong() * analysisHeight == height.toLong() * analysisWidth) {
            "Expected a full-frame, aspect-preserving analysis image"
        }
        val (left, top, right, bottom) = target.box
        val clipped = PixelBox(
            left.coerceIn(0, analysisWidth), top.coerceIn(0, analysisHeight),
            right.coerceIn(0, analysisWidth), bottom.coerceIn(0, analysisHeight),
        )
        require(clipped.left < clipped.right && clipped.top < clipped.bottom) { "Empty target" }
        fun lower(edge: Int, extent: Int, from: Int) = (edge.toLong() * extent / from).toInt()
        fun upper(edge: Int, extent: Int, from: Int) =
            ((edge.toLong() * extent + from - 1) / from).toInt()
        val l = lower(clipped.left, width, analysisWidth)
        val t = lower(clipped.top, height, analysisHeight)
        val r = upper(clipped.right, width, analysisWidth)
        val b = upper(clipped.bottom, height, analysisHeight)
        return when (clockwiseToUpright) {
            0 -> PixelBox(l, t, r, b)
            90 -> PixelBox(t, originalHeight - r, b, originalHeight - l)
            180 -> PixelBox(originalWidth - r, originalHeight - b, originalWidth - l, originalHeight - t)
            else -> PixelBox(originalWidth - b, l, originalWidth - t, r)
        }
    }
}
