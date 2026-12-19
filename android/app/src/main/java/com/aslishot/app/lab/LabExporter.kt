package com.aslishot.app.lab

import com.aslishot.app.capture.AssembledSession
import com.aslishot.engine.AnalysisResult
import com.aslishot.engine.EvidenceDigests
import com.aslishot.engine.Wire
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File

/**
 * Writes a raw session folder for Ankit's Python lab (V4 §5.3, DEVRAJ-INTEGRATION §6):
 * session.json, frame PNGs (8-bit Y), region mask PNGs, main.jpg, sensor CSVs and native-run.json.
 * Load it with: python -m aslishot_lab.cli probe-session <folder>
 */
object LabExporter {
    fun export(root: File, assembled: AssembledSession, result: AnalysisResult, configSha256: String): File {
        val session = assembled.session
        val folder = File(root, session.sessionId)
        require(!folder.exists()) { "export already exists" }
        val temp = File(root, session.sessionId + ".partial").apply { deleteRecursively(); mkdirs() }
        for (path in Wire.sessionPaths(session)) {
            val target = File(temp, path)
            target.parentFile?.mkdirs()
            target.writeBytes(assembled.exportBytes(path))
        }
        val sessionSha = EvidenceDigests.sessionSha256(session) { path -> File(temp, path).inputStream() }
        val wrapper = buildJsonObject {
            put("config_sha256", configSha256)
            put("session_sha256", sessionSha)
            put("result", Wire.json.encodeToJsonElement(AnalysisResult.serializer(), result))
        }
        File(temp, "native-run.json").writeText(Wire.json.encodeToString(wrapper))
        check(temp.renameTo(folder)) { "could not finish export" }
        return folder
    }

    /** Zips one exported folder for sharing (files only, no directory entries). */
    fun zip(folder: File, target: File): File {
        target.parentFile?.mkdirs()
        java.util.zip.ZipOutputStream(target.outputStream()).use { out ->
            folder.walkTopDown().filter { it.isFile }.sortedBy { it.relativeTo(folder).invariantSeparatorsPath }.forEach { file ->
                out.putNextEntry(java.util.zip.ZipEntry(folder.name + "/" + file.relativeTo(folder).invariantSeparatorsPath))
                file.inputStream().use { it.copyTo(out) }
                out.closeEntry()
            }
        }
        return target
    }
}
