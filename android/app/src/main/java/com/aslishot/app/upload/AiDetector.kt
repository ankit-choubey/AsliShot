package com.aslishot.app.upload

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import java.nio.FloatBuffer

/** The bundled imdet PE-Core Small model, run offline with ONNX Runtime. See assets/detector/SOURCE.txt. */
object AiDetector {
    private const val ASSET = "detector/imdet_pe_small.onnx"
    private var session: OrtSession? = null

    /** The 0–1 lean towards AI-made, or null if the model cannot run on this phone. */
    @Synchronized
    fun score(context: Context, picture: Bitmap): Float? = runCatching {
        val environment = OrtEnvironment.getEnvironment()
        val model = session ?: environment.createSession(context.assets.open(ASSET).use { it.readBytes() }).also { session = it }
        val size = DetectorMath.SIZE
        val input = DetectorMath.planes(centreSquare(picture))
        OnnxTensor.createTensor(environment, FloatBuffer.wrap(input), longArrayOf(1, 3, size.toLong(), size.toLong())).use { tensor ->
            model.run(mapOf(model.inputNames.first() to tensor)).use { result ->
                @Suppress("UNCHECKED_CAST")
                DetectorMath.aiScore((result.get(0).value as Array<FloatArray>)[0])
            }
        }
    }.onFailure { android.util.Log.w("AsliShotDetector", "detector unavailable", it) }.getOrNull()

    private fun centreSquare(picture: Bitmap): IntArray {
        val size = DetectorMath.SIZE
        val (width, height) = DetectorMath.scaledSize(picture.width, picture.height)
        // Halve first: one large bilinear step would skip pixels and invent patterns.
        var source = picture
        while (source.width >= width * 2 && source.height >= height * 2) {
            source = Bitmap.createScaledBitmap(source, source.width / 2, source.height / 2, true)
        }
        val scaled = Bitmap.createScaledBitmap(source, width, height, true)
        val pixels = IntArray(size * size)
        scaled.getPixels(pixels, 0, size, (width - size) / 2, (height - size) / 2, size, size)
        return pixels
    }
}
