package com.personal.foldbento.data

import com.personal.foldbento.model.LauncherState
import com.personal.foldbento.voice.ConversationMemoryEntry
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Everything a new phone needs. API keys are never part of it. */
@Serializable
internal data class BackupContent(val state: LauncherState, val memories: List<ConversationMemoryEntry> = emptyList())

@Serializable
private data class Envelope(val format: String, val rounds: Int, val salt: String, val iv: String, val data: String)

/** A backup file that opens only with the user's password (PBKDF2-HMAC-SHA256, AES-256-GCM). */
internal object LockedBackup {
    const val MIN_PASSWORD = 8
    private const val FORMAT = "fold-bento-locked-backup-1"
    private const val ROUNDS = 310_000
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun isLocked(raw: String): Boolean = envelope(raw) != null

    fun lock(content: BackupContent, password: String): String {
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(12).also(random::nextBytes)
        val data = cipher(Cipher.ENCRYPT_MODE, password, salt, iv, ROUNDS).doFinal(json.encodeToString(content).toByteArray())
        val b64 = Base64.getEncoder()
        return json.encodeToString(Envelope(FORMAT, ROUNDS, b64.encodeToString(salt), b64.encodeToString(iv), b64.encodeToString(data)))
    }

    /** Null when the password is wrong or the file was changed. */
    fun unlock(raw: String, password: String): BackupContent? = runCatching {
        val e = envelope(raw) ?: return null
        val b64 = Base64.getDecoder()
        val plain = cipher(Cipher.DECRYPT_MODE, password, b64.decode(e.salt), b64.decode(e.iv), e.rounds).doFinal(b64.decode(e.data))
        json.decodeFromString<BackupContent>(String(plain))
    }.getOrNull()

    private fun envelope(raw: String): Envelope? = runCatching { json.decodeFromString<Envelope>(raw) }.getOrNull()
        ?.takeIf { it.format == FORMAT && it.rounds in 1..2_000_000 }

    private fun cipher(mode: Int, password: String, salt: ByteArray, iv: ByteArray, rounds: Int): Cipher {
        val spec = PBEKeySpec(password.toCharArray(), salt, rounds, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv)) }
    }
}
