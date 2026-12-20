package com.aslishot.app.evidence

import com.aslishot.engine.Outcome
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class ClaimSummary(
    @SerialName("claim_id") val claimId: String,
    @SerialName("receipt_id") val receiptId: String,
    @SerialName("created_at_ms") val createdAtMs: Long,
    val outcome: Outcome,
    @SerialName("reason_codes") val reasonCodes: List<String>,
    val attempts: Int,
    @SerialName("supported_checks") val supportedChecks: Int,
    @SerialName("total_checks") val totalChecks: Int,
    @SerialName("signer_level") val signerLevel: String,
    /** Item name and headline, shown in the report list; empty for reports saved before these existed. */
    val item: String = "",
    val headline: String = "",
)

/** App-private storage, one folder per claim (team-docs/03 §4). Nothing leaves the app unless shared. */
class ClaimStore(private val root: File) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    private fun dir(claimId: String) = File(root, claimId).also { require(it.parentFile == root) }

    fun save(summary: ClaimSummary, zip: ByteArray, thumbnailJpeg: ByteArray) {
        val folder = dir(summary.claimId).apply { mkdirs() }
        atomicWrite(File(folder, "evidence.zip"), zip)
        atomicWrite(File(folder, "thumb.jpg"), thumbnailJpeg)
        atomicWrite(File(folder, "summary.json"), json.encodeToString(summary).toByteArray())
    }

    fun list(): List<ClaimSummary> = (root.listFiles() ?: emptyArray())
        .filter { it.isDirectory }
        .mapNotNull { folder -> runCatching { json.decodeFromString<ClaimSummary>(File(folder, "summary.json").readText()) }.getOrNull() }
        .sortedByDescending { it.createdAtMs }

    fun summary(claimId: String): ClaimSummary? = runCatching { json.decodeFromString<ClaimSummary>(File(dir(claimId), "summary.json").readText()) }.getOrNull()
    fun zipFile(claimId: String): File = File(dir(claimId), "evidence.zip")
    fun thumbnail(claimId: String): File = File(dir(claimId), "thumb.jpg")

    fun delete(claimId: String) { dir(claimId).deleteRecursively() }
    fun deleteAll() { root.listFiles()?.forEach { it.deleteRecursively() } }

    private fun atomicWrite(target: File, bytes: ByteArray) {
        val temp = File(target.parentFile, target.name + ".tmp")
        temp.writeBytes(bytes)
        if (!temp.renameTo(target)) { target.delete(); check(temp.renameTo(target)) { "could not save ${target.name}" } }
    }
}
