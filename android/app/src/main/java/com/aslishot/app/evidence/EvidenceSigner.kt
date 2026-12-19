package com.aslishot.app.evidence

import com.aslishot.engine.EvidenceDigests
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/** Signs exact manifest bytes with ECDSA P-256 / SHA-256 (DER), as lab/aslishot_lab/verify.py expects. */
interface EvidenceSigner {
    /** DER SubjectPublicKeyInfo of the signing key. */
    val publicKeyDer: ByteArray
    /** Where the private key lives, reported honestly: STRONGBOX, TEE, SOFTWARE or UNKNOWN. */
    val securityLevel: String
    fun sign(data: ByteArray): ByteArray

    /** V4 §10.1: key ID = SHA-256 of the DER SubjectPublicKeyInfo. */
    val keyId: String get() = EvidenceDigests.sha256(publicKeyDer)

    val publicKeyPem: String get() = buildString {
        append("-----BEGIN PUBLIC KEY-----\n")
        Base64.getEncoder().encodeToString(publicKeyDer).chunked(64).forEach { append(it).append('\n') }
        append("-----END PUBLIC KEY-----\n")
    }
}

object EcdsaVerify {
    fun publicKey(der: ByteArray): PublicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(der))

    fun verify(publicKeyDer: ByteArray, data: ByteArray, signature: ByteArray): Boolean = try {
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(publicKey(publicKeyDer))
            update(data)
            verify(signature)
        }
    } catch (_: Exception) {
        false
    }
}
