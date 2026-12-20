package com.aslishot.app.evidence

import com.aslishot.engine.AnalysisResult
import com.aslishot.engine.CaptureSession
import com.aslishot.engine.EvidenceDigests
import com.aslishot.engine.EvidenceManifest
import com.aslishot.engine.Receipt
import com.aslishot.engine.ReceiptBuilder
import com.aslishot.engine.Source
import com.aslishot.engine.Wire
import kotlinx.serialization.encodeToString
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PackagedEvidence(val zipBytes: ByteArray, val receipt: Receipt, val manifestBytes: ByteArray)

/**
 * Builds the signed evidence ZIP described in V4 §10.1 and checked by lab/aslishot_lab/verify.py:
 * mandatory receipt.json, main.jpg, config_snapshot.json, manifest.json, manifest.sig.
 * The exact manifest bytes are written once and signed; they are never re-serialised.
 */
object EvidencePackager {
    const val POLICY_VERSION = "policy-v1"

    fun build(
        claimId: String,
        receiptId: String,
        attempts: List<Pair<CaptureSession, AnalysisResult>>,
        mainJpeg: ByteArray,
        extraFiles: Map<String, ByteArray>,
        configBytes: ByteArray,
        modelManifestBytes: ByteArray?,
        signer: EvidenceSigner,
        localTimestamp: String?,
    ): PackagedEvidence {
        require(attempts.isNotEmpty())
        val sessions = attempts.map { it.first }
        val receipt = ReceiptBuilder.build(
            receiptId = receiptId,
            sessions = sessions,
            results = attempts.map { it.second },
            configSha256 = EvidenceDigests.sha256(configBytes),
            signerKeyId = signer.keyId,
        )
        val files = linkedMapOf<String, ByteArray>()
        files["receipt.json"] = Wire.json.encodeToString(receipt).toByteArray(Charsets.UTF_8)
        files["main.jpg"] = mainJpeg
        files["config_snapshot.json"] = configBytes
        receipt.modelManifestSha256?.let { expected ->
            val bytes = requireNotNull(modelManifestBytes) { "model manifest bytes required" }
            require(EvidenceDigests.sha256(bytes) == expected) { "model manifest hash mismatch" }
            files["model_manifest.json"] = bytes
        }
        for ((path, bytes) in extraFiles) {
            require(path !in files && path != "manifest.json" && path != "manifest.sig") { "duplicate path $path" }
            files[Wire.safePath(path)] = bytes
        }

        val manifest = EvidenceManifest(
            claimId = claimId,
            receiptId = receiptId,
            signerKeyId = signer.keyId,
            files = EvidenceDigests.manifestFiles(files.keys.toList()) { ByteArrayInputStream(files.getValue(it)) },
            requestSha256 = null,
            configVersion = receipt.configVersion,
            policyVersion = POLICY_VERSION,
            captureSource = Source.LIVE_CAMERA,
            localTimestamp = localTimestamp,
        )
        val manifestBytes = Wire.json.encodeToString(manifest).toByteArray(Charsets.UTF_8)
        val signature = signer.sign(manifestBytes)

        val zip = ByteArrayOutputStream()
        ZipOutputStream(zip).use { out ->
            fun put(name: String, bytes: ByteArray) {
                out.putNextEntry(ZipEntry(name))
                out.write(bytes)
                out.closeEntry()
            }
            put("manifest.json", manifestBytes)
            put("manifest.sig", signature)
            for ((path, bytes) in files) put(path, bytes)
        }
        return PackagedEvidence(zip.toByteArray(), receipt, manifestBytes)
    }
}
