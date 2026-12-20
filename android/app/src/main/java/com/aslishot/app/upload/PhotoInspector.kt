package com.aslishot.app.upload

import com.aslishot.engine.EvidenceDigests
import kotlinx.serialization.Serializable
import java.util.Locale

enum class AiMarker { GENERATED, EDITED, NONE }

/** The few EXIF fields the check reads; the Android layer fills them in. */
data class ExifFacts(
    val make: String? = null,
    val model: String? = null,
    val software: String? = null,
    val dateTime: String? = null,
    val description: String? = null,
    val userComment: String? = null,
)

/** One earlier upload, kept on the phone to notice a reused photo. */
@Serializable
data class CheckedPhoto(val sha256: String, val dhash: Long, val name: String, val checkedAtMs: Long)

data class PhotoFindings(
    val marker: AiMarker,
    val evidence: List<String>,
    val camera: String?,
    val software: String?,
    val sha256: String,
    val dhash: Long,
    val earlier: CheckedPhoto?,
    val identical: Boolean,
    /** The detector's 0–1 lean towards AI-made; null when it did not run. */
    val aiScore: Float? = null,
)

/**
 * Reads what an uploaded file says about itself. A marker is a declaration inside the file; its absence
 * proves nothing, because screenshots and many apps remove it. Signatures on markers are not checked.
 */
object PhotoInspector {
    /** IPTC digital source types and vendor text that declare AI involvement. Matching is case sensitive. */
    private val generatedText = listOf("trainedAlgorithmicMedia", "trainedAlgorithmicData", "Made with Google AI")
    private val editedText = listOf("compositeWithTrainedAlgorithmicMedia", "compositeSynthetic")
    private val pngKeys = setOf("parameters", "prompt", "workflow")
    private val toolNames = Regex("midjourney|stable ?diffusion|firefly|gemini|comfyui|dall[-·]?e|chatgpt|openai", RegexOption.IGNORE_CASE)
    private const val SIMILAR_BITS = 4
    /** Uncalibrated. Set high so that fewer camera photos are sent for checking. */
    private const val DETECTOR_SUSPECT = 0.8f

    fun inspect(bytes: ByteArray, exif: ExifFacts, dhash: Long, history: List<CheckedPhoto>): PhotoFindings {
        val text = String(bytes, Charsets.ISO_8859_1)
        val evidence = mutableListOf<String>()
        var marker = AiMarker.NONE
        fun found(kind: AiMarker, what: String) {
            evidence += what
            // A fully generated declaration outranks an edited one.
            if (marker != AiMarker.GENERATED) marker = kind
        }
        editedText.filter { it in text }.forEach { found(AiMarker.EDITED, "The file declares \"$it\"") }
        generatedText.filter { it in text }.forEach { found(AiMarker.GENERATED, "The file declares \"$it\"") }
        pngTextKeys(bytes).filter { it in pngKeys }.distinct().forEach { found(AiMarker.GENERATED, "PNG holds AI generator settings (\"$it\")") }
        listOf("Software" to exif.software, "Description" to exif.description, "Comment" to exif.userComment).forEach { (field, value) ->
            value?.let(toolNames::find)?.let { found(AiMarker.GENERATED, "$field field names ${it.value}") }
        }

        val sha = EvidenceDigests.sha256(bytes)
        val exact = history.firstOrNull { it.sha256 == sha }
        val similar = exact ?: history.minByOrNull { java.lang.Long.bitCount(it.dhash xor dhash) }
            ?.takeIf { java.lang.Long.bitCount(it.dhash xor dhash) <= SIMILAR_BITS }
        val camera = listOfNotNull(exif.make, exif.model).joinToString(" ").trim().takeIf { it.isNotEmpty() }
            ?.let { name -> if (exif.dateTime == null) name else "$name, taken ${exif.dateTime}" }
        return PhotoFindings(marker, evidence, camera, exif.software?.takeIf { it.isNotBlank() }, sha, dhash, similar, exact != null)
    }

    /** Keywords of PNG text chunks; empty for other formats. */
    private fun pngTextKeys(bytes: ByteArray): List<String> {
        if (bytes.size < 8 || bytes[1] != 'P'.code.toByte() || bytes[2] != 'N'.code.toByte() || bytes[3] != 'G'.code.toByte()) return emptyList()
        val keys = mutableListOf<String>()
        var at = 8L
        while (at + 8 <= bytes.size) {
            val i = at.toInt()
            var length = 0L
            for (k in 0 until 4) length = (length shl 8) or (bytes[i + k].toLong() and 0xFF)
            val type = String(bytes, i + 4, 4, Charsets.ISO_8859_1)
            if (type == "tEXt" || type == "iTXt" || type == "zTXt") {
                val from = i + 8
                val limit = minOf(bytes.size.toLong(), from + minOf(length, 80L)).toInt()
                var end = from
                while (end < limit && bytes[end] != 0.toByte()) end++
                keys += String(bytes, from, end - from, Charsets.ISO_8859_1)
            }
            at += 12 + length
        }
        return keys
    }

    /** 64-bit difference hash of a 9×8 grey image; small edits and re-saving change few bits. */
    fun dHash(gray9x8: IntArray): Long {
        require(gray9x8.size == 72)
        var hash = 0L
        var bit = 0
        for (y in 0 until 8) for (x in 0 until 8) {
            if (gray9x8[y * 9 + x] > gray9x8[y * 9 + x + 1]) hash = hash or (1L shl bit)
            bit++
        }
        return hash
    }

    fun headline(findings: PhotoFindings): String = when {
        findings.marker == AiMarker.GENERATED -> "Flagged: this file is marked as AI-generated"
        findings.marker == AiMarker.EDITED -> "Flagged: this file is marked as edited with AI"
        findings.identical -> "This exact file was checked before"
        findings.earlier != null -> "This looks like a photo checked before"
        leansAi(findings) -> "Suspicious: the AI detector leans towards AI-made"
        else -> "No AI marker found"
    }

    fun details(findings: PhotoFindings): List<String> = buildList {
        when (findings.marker) {
            AiMarker.GENERATED -> add("The person uploaded a photo that the file itself marks as made by AI.")
            AiMarker.EDITED -> add("The person uploaded a photo that the file itself marks as changed with AI.")
            AiMarker.NONE -> add("This does not prove the photo is real. Screenshots and many apps remove AI markers.")
        }
        addAll(findings.evidence)
        findings.aiScore?.let { score ->
            val shown = String.format(Locale.US, "%.2f", score)
            add(
                if (score >= DETECTOR_SUSPECT) "AI detector (experimental): $shown on a 0 to 1 scale. It can be wrong, so a person should check."
                else "AI detector (experimental): $shown on a 0 to 1 scale. A low score proves nothing; it misses many AI images.",
            )
        }
        findings.earlier?.let { add("${if (findings.identical) "Same file as" else "Very similar to"} \"${it.name}\", checked earlier.") }
        add(findings.camera?.let { "Camera: $it" } ?: "No camera details in the file. It may be a screenshot, a download or an edited copy.")
        findings.software?.let { add("Saved by software: $it") }
    }

    fun leansAi(findings: PhotoFindings) = (findings.aiScore ?: 0f) >= DETECTOR_SUSPECT

    fun report(findings: PhotoFindings, name: String, checkedAt: String): String = buildString {
        appendLine("AsliShot uploaded photo check")
        appendLine("File: $name")
        appendLine("Checked: $checkedAt")
        appendLine("SHA-256: ${findings.sha256}")
        appendLine()
        appendLine(headline(findings))
        details(findings).forEach { appendLine("- $it") }
    }
}
