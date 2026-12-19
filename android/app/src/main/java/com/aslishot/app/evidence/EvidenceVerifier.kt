package com.aslishot.app.evidence

import com.aslishot.engine.EvidenceDigests
import com.aslishot.engine.EvidenceManifest
import com.aslishot.engine.Receipt
import com.aslishot.engine.Wire
import kotlinx.serialization.decodeFromString
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

/** Result of checking a package against a key the reviewer already trusts. */
data class IntegrityCheck(val valid: Boolean, val reason: String) {
    companion object { val OK = IntegrityCheck(true, "VALID_UNDER_SUPPLIED_KEY") }
}

/**
 * In-app integrity check for the Review screen, mirroring lab/aslishot_lab/verify.py:
 * signature over exact manifest bytes, signer key ID, exact file list, sizes and SHA-256, receipt binding.
 * Trust comes from the supplied key, never from anything inside the archive.
 */
object EvidenceVerifier {
    private const val MAX_ENTRIES = 200
    private const val MAX_TOTAL = 128L * 1024 * 1024
    private const val MAX_ENTRY = 32L * 1024 * 1024
    private val MANDATORY = setOf("manifest.json", "manifest.sig", "receipt.json", "main.jpg", "config_snapshot.json")

    fun verify(zipBytes: ByteArray, trustedPublicKeyDer: ByteArray): IntegrityCheck {
        val entries = try { readEntries(zipBytes) } catch (e: IllegalArgumentException) { return IntegrityCheck(false, e.message ?: "UNSAFE_ARCHIVE") }
        if (!entries.keys.containsAll(MANDATORY)) return IntegrityCheck(false, "MISSING_REQUIRED_ENTRY")
        val manifestBytes = entries.getValue("manifest.json")
        val signature = entries.getValue("manifest.sig")
        if (signature.size > 128 || !EcdsaVerify.verify(trustedPublicKeyDer, manifestBytes, signature)) return IntegrityCheck(false, "SIGNATURE_INVALID")
        val manifest = try { Wire.json.decodeFromString<EvidenceManifest>(manifestBytes.toString(Charsets.UTF_8)) } catch (_: Exception) { return IntegrityCheck(false, "MANIFEST_INVALID") }
        if (manifest.format != "asli-shot-evidence/4") return IntegrityCheck(false, "UNSUPPORTED_FORMAT")
        if (manifest.signerKeyId != EvidenceDigests.sha256(trustedPublicKeyDer)) return IntegrityCheck(false, "WRONG_SIGNER")
        val declared = manifest.files.map { it.path }
        if (declared.toSet().size != declared.size || declared.toSet() != entries.keys - setOf("manifest.json", "manifest.sig")) return IntegrityCheck(false, "FILE_LIST_MISMATCH")
        for (file in manifest.files) {
            val bytes = entries.getValue(file.path)
            if (bytes.size.toLong() != file.size || EvidenceDigests.sha256(bytes) != file.sha256) return IntegrityCheck(false, "PAYLOAD_MISMATCH")
        }
        val receipt = try { Wire.json.decodeFromString<Receipt>(entries.getValue("receipt.json").toString(Charsets.UTF_8)) } catch (_: Exception) { return IntegrityCheck(false, "RECEIPT_INVALID") }
        if (receipt.signerKeyId != manifest.signerKeyId) return IntegrityCheck(false, "RECEIPT_SIGNER_MISMATCH")
        if (receipt.claimId != manifest.claimId || receipt.receiptId != manifest.receiptId) return IntegrityCheck(false, "RECEIPT_BINDING_MISMATCH")
        if (EvidenceDigests.sha256(entries.getValue("config_snapshot.json")) != receipt.configSha256) return IntegrityCheck(false, "CONFIG_MISMATCH")
        return IntegrityCheck.OK
    }

    /** Reads entries with the same safety limits as the Python verifier; rejects unsafe archives. */
    fun readEntries(zipBytes: ByteArray): Map<String, ByteArray> {
        val result = linkedMapOf<String, ByteArray>()
        var total = 0L
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                require(!entry.isDirectory) { "UNSAFE_ENTRY" }
                require(runCatching { Wire.safePath(name) }.isSuccess && !name.startsWith("/")) { "UNSAFE_PATH" }
                require(name !in result) { "DUPLICATE_ENTRIES" }
                require(!name.lowercase().endsWith(".zip") && !name.lowercase().endsWith(".apk")) { "NESTED_ARCHIVE" }
                require(result.size < MAX_ENTRIES) { "TOO_MANY_ENTRIES" }
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(64 * 1024)
                var size = 0L
                while (true) {
                    val n = zip.read(buffer)
                    if (n < 0) break
                    size += n; total += n
                    require(size <= MAX_ENTRY && total <= MAX_TOTAL) { "ARCHIVE_LIMITS" }
                    out.write(buffer, 0, n)
                }
                result[name] = out.toByteArray()
            }
        }
        return result
    }
}
