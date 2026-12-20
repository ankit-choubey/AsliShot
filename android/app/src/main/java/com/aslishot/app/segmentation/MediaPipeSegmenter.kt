package com.aslishot.app.segmentation

import android.content.Context
import android.graphics.Bitmap
import com.aslishot.engine.ConfidenceMask
import com.aslishot.engine.EvidenceDigests
import com.aslishot.engine.RgbImage
import com.aslishot.engine.SegmentationRuntime
import com.aslishot.engine.Size
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.tasks.components.containers.NormalizedKeypoint
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.interactivesegmenter.InteractiveSegmenter
import com.google.mediapipe.tasks.vision.interactivesegmenter.InteractiveSegmenterOptions
import com.google.mediapipe.tasks.vision.interactivesegmenter.Stroke
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** Whether the pinned MagicTouch task file is present and byte-identical to models/manifest.json. */
sealed interface ModelStatus {
    data object Checking : ModelStatus
    data class Verified(val filename: String, val bytes: Long) : ModelStatus
    data class Unavailable(val reason: String) : ModelStatus
}

object ModelAssets {
    /** Verifies byte count and SHA-256 of the bundled asset before it is ever loaded (no download). */
    fun verify(context: Context, manifestBytes: ByteArray): ModelStatus = try {
        val asset = Json.parseToJsonElement(manifestBytes.toString(Charsets.UTF_8)).jsonObject["assets"]!!.jsonArray.first().jsonObject
        val filename = asset["filename"]!!.jsonPrimitive.content
        val bytes = asset["bytes"]!!.jsonPrimitive.long
        val sha = asset["sha256"]!!.jsonPrimitive.content
        val present = runCatching { context.assets.open(filename).close(); true }.getOrDefault(false)
        when {
            !present -> ModelStatus.Unavailable("MODEL_NOT_BUNDLED")
            EvidenceDigests.verifyAsset(context.assets.open(filename), bytes, sha) -> ModelStatus.Verified(filename, bytes)
            else -> ModelStatus.Unavailable("MODEL_HASH_MISMATCH")
        }
    } catch (_: Exception) {
        ModelStatus.Unavailable("MODEL_MANIFEST_INVALID")
    }
}

/**
 * Android runtime for the engine's SegmentationRuntime, following DEVRAJ-INTEGRATION §4:
 * setImage on one upright RGB still, one POSITIVE completed stroke at the tap, float confidence mask out.
 * The engine (Segmentation.fromTap) validates the mask and keeps only the component under the tap.
 */
class MediaPipeSegmenter(context: Context, filename: String) : SegmentationRuntime, AutoCloseable {
    private val segmenter: InteractiveSegmenter = InteractiveSegmenter.createFromOptions(
        context,
        InteractiveSegmenterOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(filename).build())
            .build(),
    )

    @Synchronized
    override fun segment(image: RgbImage, normalizedX: Float, normalizedY: Float): ConfidenceMask? {
        val w = image.size.width
        val h = image.size.height
        val pixels = IntArray(w * h) { i ->
            val r = image.rgb[i * 3].toInt() and 255
            val g = image.rgb[i * 3 + 1].toInt() and 255
            val b = image.rgb[i * 3 + 2].toInt() and 255
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val bitmap = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        val mpImage = BitmapImageBuilder(bitmap).build()
        return try {
            segmenter.setImage(mpImage)
            val stroke = Stroke.builder()
                .setBrushMode(Stroke.BrushMode.POSITIVE)
                .setPoints(listOf(NormalizedKeypoint.create(normalizedX, normalizedY)))
                .setCompleted(true)
                .build()
            val mask = segmenter.segment(listOf(stroke))
            try {
                val buffer = ByteBufferExtractor.extract(mask).asFloatBuffer()
                val count = mask.width * mask.height
                if (count <= 0 || buffer.remaining() != count) return null
                val values = FloatArray(count).also { buffer.get(it) }
                ConfidenceMask(Size(mask.width, mask.height), values)
            } finally {
                mask.close()
            }
        } finally {
            mpImage.close()
            bitmap.recycle()
        }
    }

    override fun close() = segmenter.close()
}
