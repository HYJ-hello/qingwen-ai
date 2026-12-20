package com.qingwen.ai.security

import android.annotation.SuppressLint
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SecretStore {
    fun save(providerId: String, secret: String)
    fun read(providerId: String): String?
    fun delete(providerId: String)
    fun contains(providerId: String): Boolean
}

/**
 * API keys are encrypted with a non-exportable AES-256-GCM key held by
 * Android Keystore. Only the random IV + ciphertext are kept in app-private
 * SharedPreferences. No key material is ever written to logs, backups or files.
 */
class KeystoreSecretStore(context: Context) : SecretStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    @SuppressLint("ApplySharedPref")
    override fun save(providerId: String, secret: String) {
        val plain = secret.trim()
        require(plain.isNotEmpty()) { "API Key 不能为空" }
        require(plain.length <= 4096) { "API Key 过长" }
        require(plain.none { it.code < 0x20 || it.code == 0x7f }) { "API Key 格式无效" }

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        val blob = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, blob, 0, iv.size)
        System.arraycopy(ciphertext, 0, blob, iv.size, ciphertext.size)
        val encoded = Base64.encodeToString(blob, Base64.NO_WRAP)
        if (!prefs.edit().putString(providerId, encoded).commit()) {
            throw IllegalStateException("无法保存加密密钥")
        }
    }

    @Synchronized
    override fun read(providerId: String): String? {
        val encoded = prefs.getString(providerId, null) ?: return null
        return runCatching {
            val blob = Base64.decode(encoded, Base64.NO_WRAP)
            require(blob.size > IV_SIZE + 16)
            val iv = blob.copyOfRange(0, IV_SIZE)
            val ciphertext = blob.copyOfRange(IV_SIZE, blob.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8).takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    @Synchronized
    @SuppressLint("ApplySharedPref")
    override fun delete(providerId: String) {
        prefs.edit().remove(providerId).commit()
    }

    @Synchronized
    override fun contains(providerId: String): Boolean = prefs.contains(providerId)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "qingwen_ai_master_key_v1"
        const val PREFS_NAME = "qingwen_secrets_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }
}
