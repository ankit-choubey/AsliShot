package com.aslishot.app.ai

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import java.io.InputStream

/**
 * Gemma 4 E2B run fully on the phone with LiteRT-LM. The model file is added by the user and kept in
 * the app's private storage. It is loaded for one question and closed again, to leave memory for the camera.
 */
object GemmaModel {
    private const val FILE = "gemma-4-E2B-it.litertlm"
    private const val MIN_BYTES = 2_000_000_000L
    private const val TAG = "AsliShotAI"

    fun file(context: Context): File = context.filesDir.resolve("models/$FILE")

    fun installed(context: Context): Boolean = file(context).length() >= MIN_BYTES

    /** Copies a model the user picked into private storage; a partial copy is never left behind. */
    fun install(context: Context, source: InputStream) {
        val target = file(context)
        target.parentFile?.mkdirs()
        val part = File(target.path + ".part")
        try {
            part.outputStream().use { source.copyTo(it, 1 shl 20) }
            check(part.length() >= MIN_BYTES) { "That file is too small to be the model." }
            check(part.renameTo(target)) { "The model could not be saved." }
        } finally {
            part.delete()
        }
    }

    /** Slow: run off the main thread. */
    @Synchronized
    fun ask(context: Context, photoJpeg: ByteArray, prompt: String): String {
        check(installed(context)) { "The AI model is not installed." }
        // The GPU is much faster, but not every phone's driver accepts it.
        return runCatching { run(context, photoJpeg, prompt, Backend.GPU()) }
            .onFailure { Log.w(TAG, "GPU failed, using CPU", it) }
            .getOrElse { run(context, photoJpeg, prompt, Backend.CPU()) }
    }

    private fun run(context: Context, photoJpeg: ByteArray, prompt: String, chip: Backend): String {
        val config = EngineConfig(
            modelPath = file(context).path,
            backend = chip,
            visionBackend = chip,
            maxNumImages = 1,
            cacheDir = context.cacheDir.path,
        )
        val engine = Engine(config)
        // Closing an engine that never started throws, which would hide the real error.
        engine.initialize()
        engine.use {
            val sampling = SamplerConfig(topK = 1, topP = 0.95, temperature = 0.1)
            engine.createConversation(ConversationConfig(samplerConfig = sampling)).use { conversation ->
                return conversation.sendMessage(Contents.of(Content.ImageBytes(photoJpeg), Content.Text(prompt))).toString()
            }
        }
    }
}
