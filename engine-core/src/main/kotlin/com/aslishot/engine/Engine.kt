package com.aslishot.engine

/** Bytes are contiguous, upright, 8-bit Y, or binary mask 0/255. */
data class GrayImage(val size: Size, val pixels: ByteArray) {
    init { require(pixels.size == size.pixels) }
    operator fun get(index: Int): Int = pixels[index].toInt() and 255
}

interface FrameSource {
    fun readGray(relativePath: String): GrayImage
    fun readMask(relativePath: String): GrayImage
}

data class Point(val x: Double, val y: Double)
data class Track(val start: Point, val end: Point, val valid: Boolean, val forwardBackwardError: Double)
data class Homography(val matrix: DoubleArray, val inliers: BooleanArray)
data class RegisteredFrame(val image: GrayImage, val validMask: GrayImage)

/** Device OpenCV adapter implements primitives; engine owns selection, eligibility and numerical policy. */
interface CvPrimitives {
    fun corners(image: GrayImage, mask: GrayImage, maximum: Int): List<Point>
    fun track(from: GrayImage, to: GrayImage, points: List<Point>, maxBackwardError: Double): List<Track>
    fun homography(from: List<Point>, to: List<Point>, thresholdPx: Double): Homography?
    fun warpToAnchor(image: GrayImage, anchorToImage: DoubleArray, target: Size): RegisteredFrame?
}

data class AnalysisResult(val observations: List<Observation>, val outcome: Outcome, val reasonCodes: List<String>)

class Engine(private val cv: CvPrimitives? = null) {
    fun analyze(session: CaptureSession, frames: FrameSource, config: Thresholds): AnalysisResult {
        // Safe initial behavior until numerical analyzers are wired.
        val reason = if (session.configVersion != config.configVersion) "CONFIG_MISMATCH" else "NOT_IMPLEMENTED"
        return AnalysisResult(emptyList(), Outcome.INCONCLUSIVE, listOf(reason))
    }
}
