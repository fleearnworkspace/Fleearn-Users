package com.example.core.crypto

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * End-to-End Encryption manager for Discover messaging.
 * Uses KeyProperties.PURPOSE_AGREE_KEY on Android 12+ (API 31+), and an
 * AndroidKeyStore AES-GCM wrapped EC identity keypair on Android 7–11 (API 24–30)
 * so Android 8/9/10/11 devices never crash with KeyStore exceptions.
 */
object E2ECryptoManager {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "fleearn_e2e_ec_identity"
    private const val LEGACY_WRAP_ALIAS = "fleearn_e2e_wrap_aes_v1"
    private const val LEGACY_PREFS = "fleearn_e2e_legacy_identity"
    private const val PREF_PUB = "pub_b64"
    private const val PREF_WRAPPED_PRIV = "wrapped_priv_b64"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun getOrCreatePublicKeyBase64(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return runCatching {
                val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
                if (!keyStore.containsAlias(KEY_ALIAS)) {
                    val kpg = KeyPairGenerator.getInstance(
                        KeyProperties.KEY_ALGORITHM_EC,
                        KEYSTORE_PROVIDER
                    )
                    val spec = KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_AGREE_KEY
                    )
                        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .build()
                    kpg.initialize(spec)
                    kpg.generateKeyPair()
                }
                val cert = keyStore.getCertificate(KEY_ALIAS)
                Base64.encodeToString(cert.publicKey.encoded, Base64.NO_WRAP)
            }.getOrElse {
                getOrCreateLegacyKeyPair().first
            }
        }
        return getOrCreateLegacyKeyPair().first
    }

    private fun getPrivateKey(): PrivateKey {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val keystorePriv = runCatching {
                getOrCreatePublicKeyBase64()
                val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
                keyStore.getKey(KEY_ALIAS, null) as? PrivateKey
            }.getOrNull()
            if (keystorePriv != null) return keystorePriv
        }
        return getOrCreateLegacyKeyPair().second
    }

    @Synchronized
    private fun getOrCreateLegacyKeyPair(): Pair<String, PrivateKey> {
        val ctx = appContext
        if (ctx != null) {
            val prefs = ctx.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
            val savedPub = prefs.getString(PREF_PUB, null)
            val savedWrappedPriv = prefs.getString(PREF_WRAPPED_PRIV, null)
            if (!savedPub.isNullOrBlank() && !savedWrappedPriv.isNullOrBlank()) {
                val unwrapped = runCatching { unwrapBytesWithKeystore(savedWrappedPriv) }.getOrNull()
                if (unwrapped != null) {
                    val priv = runCatching {
                        KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(unwrapped))
                    }.getOrNull()
                    if (priv != null) return savedPub to priv
                }
            }
        }

        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        val kp = kpg.generateKeyPair()
        val pubB64 = Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)
        if (ctx != null) {
            val wrapped = runCatching { wrapBytesWithKeystore(kp.private.encoded) }.getOrNull()
            if (!wrapped.isNullOrBlank()) {
                ctx.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(PREF_PUB, pubB64)
                    .putString(PREF_WRAPPED_PRIV, wrapped)
                    .apply()
            }
        }
        return pubB64 to kp.private
    }

    private fun getOrCreateWrapKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(LEGACY_WRAP_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            LEGACY_WRAP_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun wrapBytesWithKeystore(plain: ByteArray): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateWrapKey())
        val iv = cipher.iv
        val enc = cipher.doFinal(plain)
        val packed = ByteBuffer.allocate(4 + iv.size + enc.size)
            .putInt(iv.size)
            .put(iv)
            .put(enc)
            .array()
        return Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    private fun unwrapBytesWithKeystore(b64: String): ByteArray {
        val packed = Base64.decode(b64, Base64.NO_WRAP)
        val buf = ByteBuffer.wrap(packed)
        val ivLen = buf.int
        require(ivLen in 12..32)
        val iv = ByteArray(ivLen)
        buf.get(iv)
        val enc = ByteArray(buf.remaining())
        buf.get(enc)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateWrapKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(enc)
    }

    private fun deriveSharedAesKey(peerPublicKeyBase64: String): SecretKey {
        val peerBytes = Base64.decode(peerPublicKeyBase64, Base64.NO_WRAP)
        val peerPublicKey: PublicKey = KeyFactory.getInstance("EC")
            .generatePublic(X509EncodedKeySpec(peerBytes))
        val keyAgreement = KeyAgreement.getInstance("ECDH")
        keyAgreement.init(getPrivateKey())
        keyAgreement.doPhase(peerPublicKey, true)
        val rawSecret = keyAgreement.generateSecret()
        val digest = MessageDigest.getInstance("SHA-256").digest(rawSecret)
        return SecretKeySpec(digest, "AES")
    }

    fun encryptMessage(plaintext: String, peerPublicKeyBase64: String): String {
        val aesKey = deriveSharedAesKey(peerPublicKeyBase64)
        val iv = ByteArray(GCM_IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptMessage(payloadBase64: String, peerPublicKeyBase64: String): String {
        val combined = Base64.decode(payloadBase64, Base64.NO_WRAP)
        require(combined.size > GCM_IV_BYTES) { "Invalid encrypted payload" }
        val iv = combined.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = combined.copyOfRange(GCM_IV_BYTES, combined.size)
        val aesKey = deriveSharedAesKey(peerPublicKeyBase64)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintextBytes = cipher.doFinal(ciphertext)
        return String(plaintextBytes, Charsets.UTF_8)
    }
}
