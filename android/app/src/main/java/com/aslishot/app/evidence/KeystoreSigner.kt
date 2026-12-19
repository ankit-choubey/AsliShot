package com.aslishot.app.evidence

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * Demo evidence signer in Android Keystore (V4 §10.1). The private key never leaves the device.
 * Tries StrongBox first, then the TEE; the actual level is reported, never assumed.
 * This is a local demo signer: trust requires a registered key in production.
 */
class KeystoreSigner private constructor(private val privateKey: PrivateKey, override val publicKeyDer: ByteArray) : EvidenceSigner {

    override val securityLevel: String by lazy { describeLevel(privateKey) }

    override fun sign(data: ByteArray): ByteArray = Signature.getInstance("SHA256withECDSA").run {
        initSign(privateKey)
        update(data)
        sign()
    }

    companion object {
        private const val ALIAS = "aslishot-evidence-signer-v1"
        private const val PROVIDER = "AndroidKeyStore"

        fun loadOrCreate(): KeystoreSigner {
            val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
            if (!store.containsAlias(ALIAS)) generate()
            val entry = store.getEntry(ALIAS, null) as KeyStore.PrivateKeyEntry
            return KeystoreSigner(entry.privateKey, entry.certificate.publicKey.encoded)
        }

        private fun spec(strongBox: Boolean) = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setIsStrongBoxBacked(strongBox)
            .build()

        private fun generate() {
            val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, PROVIDER)
            try {
                generator.initialize(spec(strongBox = true))
                generator.generateKeyPair()
            } catch (_: StrongBoxUnavailableException) {
                generator.initialize(spec(strongBox = false))
                generator.generateKeyPair()
            } catch (_: Exception) {
                generator.initialize(spec(strongBox = false))
                generator.generateKeyPair()
            }
        }

        private fun describeLevel(key: PrivateKey): String = try {
            val info = KeyFactory.getInstance(key.algorithm, PROVIDER).getKeySpec(key, KeyInfo::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                when (info.securityLevel) {
                    KeyProperties.SECURITY_LEVEL_STRONGBOX -> "STRONGBOX"
                    KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> "TEE"
                    KeyProperties.SECURITY_LEVEL_SOFTWARE -> "SOFTWARE"
                    else -> "UNKNOWN"
                }
            } else {
                @Suppress("DEPRECATION")
                if (info.isInsideSecureHardware) "TEE" else "SOFTWARE"
            }
        } catch (_: Exception) {
            "UNKNOWN"
        }
    }
}
