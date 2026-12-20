package com.aslishot.app.upload

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aslishot.engine.Wire
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.ByteArrayInputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class UploadResult(val name: String, val preview: Bitmap, val findings: PhotoFindings, val report: String)

data class UploadUi(val busy: Boolean = false, val result: UploadResult? = null, val error: String? = null)

/** Reads one picked file's original bytes, checks it and remembers its hashes on this phone only. */
class UploadViewModel(app: Application) : AndroidViewModel(app) {
    private val historyFile = File(app.filesDir, "checked_photos.json")
    private val _ui = MutableStateFlow(UploadUi())
    val ui: StateFlow<UploadUi> = _ui

    fun check(uri: Uri) {
        if (_ui.value.busy) return
        _ui.value = UploadUi(busy = true)
        viewModelScope.launch {
            _ui.value = try {
                UploadUi(result = withContext(Dispatchers.IO) { checkBlocking(uri) })
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                UploadUi(error = e.message)
            } catch (e: Exception) {
                UploadUi(error = "Could not read this file.")
            } catch (e: OutOfMemoryError) {
                UploadUi(error = "This file is too large to check on this phone.")
            }
        }
    }

    fun clearHistory() {
        historyFile.delete()
        _ui.value = UploadUi()
    }

    private fun checkBlocking(uri: Uri): UploadResult {
        val resolver = getApplication<Application>().contentResolver
        val bytes = requireNotNull(resolver.openInputStream(uri)) { "Could not open this file." }.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                require(out.size() + n <= MAX_BYTES) { "This file is larger than 24 MB." }
                out.write(buffer, 0, n)
            }
            out.toByteArray()
        }
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "photo"
        val preview = requireNotNull(decode(bytes)) { "This file is not a readable picture." }
        val history = runCatching { Wire.json.decodeFromString<List<CheckedPhoto>>(historyFile.readText()) }.getOrDefault(emptyList())
        val findings = PhotoInspector.inspect(bytes, exif(bytes), differenceHash(preview), history)
            .copy(aiScore = AiDetector.score(getApplication(), preview))
        if (!findings.identical) {
            val entry = CheckedPhoto(findings.sha256, findings.dhash, name, System.currentTimeMillis())
            historyFile.writeText(Wire.json.encodeToString((history + entry).takeLast(HISTORY_LIMIT)))
        }
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        return UploadResult(name, preview, findings, PhotoInspector.report(findings, name, time))
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > PREVIEW_SIZE) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun differenceHash(bitmap: Bitmap): Long {
        val small = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        val grey = IntArray(72) { i ->
            val c = small.getPixel(i % 9, i / 9)
            (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
        }
        return PhotoInspector.dHash(grey)
    }

    private fun exif(bytes: ByteArray): ExifFacts = runCatching {
        val e = ExifInterface(ByteArrayInputStream(bytes))
        fun read(tag: String) = e.getAttribute(tag)?.trim()?.takeIf { it.isNotEmpty() }
        ExifFacts(
            make = read(ExifInterface.TAG_MAKE),
            model = read(ExifInterface.TAG_MODEL),
            software = read(ExifInterface.TAG_SOFTWARE),
            dateTime = read(ExifInterface.TAG_DATETIME_ORIGINAL) ?: read(ExifInterface.TAG_DATETIME),
            description = read(ExifInterface.TAG_IMAGE_DESCRIPTION),
            userComment = read(ExifInterface.TAG_USER_COMMENT),
        )
    }.getOrDefault(ExifFacts())

    private companion object {
        const val MAX_BYTES = 24 * 1024 * 1024
        const val PREVIEW_SIZE = 1024
        const val HISTORY_LIMIT = 500
    }
}
