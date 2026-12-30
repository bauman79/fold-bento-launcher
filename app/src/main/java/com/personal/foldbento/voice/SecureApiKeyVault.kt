package com.personal.foldbento.voice

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

/**
 * Abstraction for per-provider user API key storage (enables deterministic JVM unit tests).
 */
interface ApiKeyStore {
    fun setKey(provider: VoiceProvider, rawKey: String, persistOnDevice: Boolean)
    fun getKey(provider: VoiceProvider): String?
    fun hasKey(provider: VoiceProvider): Boolean
    fun clearKey(provider: VoiceProvider)
    fun clearAllPersistedKeys()
    fun isPersistedOnDevice(provider: VoiceProvider): Boolean
}

/**
 * In-memory test double / memory-only fallback key store.
 */
class InMemoryApiKeyStore : ApiKeyStore {
    private val keys = ConcurrentHashMap<VoiceProvider, String>()
    private val persistedFlags = ConcurrentHashMap<VoiceProvider, Boolean>()

    override fun setKey(provider: VoiceProvider, rawKey: String, persistOnDevice: Boolean) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            clearKey(provider)
            return
        }
        keys[provider] = trimmed
        persistedFlags[provider] = persistOnDevice
    }

    override fun getKey(provider: VoiceProvider): String? = keys[provider]
    override fun hasKey(provider: VoiceProvider): Boolean = !keys[provider].isNullOrBlank()
    override fun clearKey(provider: VoiceProvider) {
        keys.remove(provider)
        persistedFlags.remove(provider)
    }

    override fun clearAllPersistedKeys() {
        persistedFlags.clear()
    }

    override fun isPersistedOnDevice(provider: VoiceProvider): Boolean = persistedFlags[provider] == true
}

/**
 * Secure per-provider API key vault (Spec Section 2):
 * - Keys are kept strictly in memory by default (persistOnDevice == false).
 * - Only when the user explicitly opts into "이 기기에 저장", keys are encrypted via
 *   a non-exportable Android Keystore AES-256-GCM key with a fresh random 12-byte IV per write
 *   and stored inside context.noBackupFilesDir (excluded from Auto Backup & device transfer).
 * - Never logs keys, never copies keys across providers, and never writes plaintext to LauncherState.
 */
class SecureApiKeyVault(private val context: Context) : ApiKeyStore {

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "foldbento_voice_api_vault_aes_gcm_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val VAULT_FILENAME = "voice_vault.bin"
    }

    private val memoryKeys = ConcurrentHashMap<VoiceProvider, String>()
    private val persistedProviders = ConcurrentHashMap<VoiceProvider, Boolean>()
    private val lock = Any()

    init {
        loadPersistedVaultIntoMemory()
    }

    override fun setKey(provider: VoiceProvider, rawKey: String, persistOnDevice: Boolean) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            clearKey(provider)
            return
        }
        synchronized(lock) {
            memoryKeys[provider] = trimmed
            if (persistOnDevice) {
                persistedProviders[provider] = true
                writeEncryptedVault()
            } else {
                persistedProviders.remove(provider)
                writeEncryptedVault()
            }
        }
    }

    override fun getKey(provider: VoiceProvider): String? = memoryKeys[provider]

    override fun hasKey(provider: VoiceProvider): Boolean = !memoryKeys[provider].isNullOrBlank()

    override fun clearKey(provider: VoiceProvider) {
        synchronized(lock) {
            memoryKeys.remove(provider)
            persistedProviders.remove(provider)
            writeEncryptedVault()
        }
    }

    override fun clearAllPersistedKeys() {
        synchronized(lock) {
            persistedProviders.clear()
            runCatching { vaultFile().delete() }
        }
    }

    override fun isPersistedOnDevice(provider: VoiceProvider): Boolean =
        persistedProviders[provider] == true && hasKey(provider)

    private fun vaultFile(): File = File(context.noBackupFilesDir, VAULT_FILENAME)

    private fun getOrCreateSecretKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun writeEncryptedVault() {
        val file = vaultFile()
        val toPersist = persistedProviders.keys.mapNotNull { p ->
            val key = memoryKeys[p]
            if (persistedProviders[p] == true && !key.isNullOrBlank()) p to key else null
        }
        if (toPersist.isEmpty()) {
            runCatching { if (file.exists()) file.delete() }
            return
        }
        runCatching {
            val json = JSONObject()
            toPersist.forEach { (p, v) -> json.put(p.name, v) }
            val plaintext = json.toString().toByteArray(StandardCharsets.UTF_8)

            // Fresh random IV is guaranteed automatically by AndroidKeyStore randomized encryption
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext)

            val output = ByteArray(1 + iv.size + ciphertext.size)
            output[0] = iv.size.toByte()
            System.arraycopy(iv, 0, output, 1, iv.size)
            System.arraycopy(ciphertext, 0, output, 1 + iv.size, ciphertext.size)

            file.parentFile?.mkdirs()
            file.writeBytes(output)
        }
    }

    private fun loadPersistedVaultIntoMemory() {
        val file = vaultFile()
        if (!file.exists()) return
        runCatching {
            val raw = file.readBytes()
            if (raw.size < 14) return
            val ivLen = raw[0].toInt() and 0xFF
            if (ivLen <= 0 || raw.size <= 1 + ivLen) return
            val iv = raw.copyOfRange(1, 1 + ivLen)
            val ciphertext = raw.copyOfRange(1 + ivLen, raw.size)

            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val entry = ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry ?: return
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, entry.secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plaintext = cipher.doFinal(ciphertext).toString(StandardCharsets.UTF_8)

            val json = JSONObject(plaintext)
            VoiceProvider.entries.forEach { p ->
                val v = json.optString(p.name, "").trim()
                if (v.isNotEmpty()) {
                    memoryKeys[p] = v
                    persistedProviders[p] = true
                }
            }
        }.onFailure {
            // Corrupted or invalidated keystore blob -> wipe cleanly without crashing
            runCatching { file.delete() }
        }
    }
}
