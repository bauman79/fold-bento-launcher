package com.personal.foldbento.voice

import android.content.Context
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ConversationMemoryEntry(
    val id: String,
    val createdAtMillis: Long,
    val userText: String,
    val assistantText: String
)

@Serializable
private data class ConversationMemoryFile(
    val entries: List<ConversationMemoryEntry> = emptyList()
)

interface ConversationMemoryRepository {
    fun listValidMemories(nowMillis: Long = System.currentTimeMillis()): List<ConversationMemoryEntry>
    fun recordTurn(userText: String, assistantText: String, nowMillis: Long = System.currentTimeMillis())
    fun clearRecent(count: Int = 1, nowMillis: Long = System.currentTimeMillis()): Int
    fun clearAll(): Int
    fun buildPromptContext(nowMillis: Long = System.currentTimeMillis(), maxEntries: Int = 12): String
}

/**
 * Pure-Kotlin 30-day rolling conversation memory core shared between local file storage & JVM tests.
 * - Strictly enforces 30-day automatic expiry on every read, write, and prompt build.
 * - Scrubs API key patterns so credentials can never leak into memory.
 */
abstract class BaseConversationMemoryStore(
    private val retentionDays: Long = 30L,
    private val maxStoredEntries: Int = 60,
    private val zoneId: ZoneId = ZoneId.of("Asia/Seoul")
) : ConversationMemoryRepository {

    companion object {
        const val TOOL_NAME = "manage_memory"
        private const val MS_PER_DAY = 86_400_000L
        private val SECRET_REGEX = Regex("(AIza[0-9A-Za-z_-]{10,}|sk-[0-9A-Za-z_-]{10,})")
    }

    protected abstract fun readRawEntries(): List<ConversationMemoryEntry>
    protected abstract fun writeRawEntries(entries: List<ConversationMemoryEntry>)

    private val lock = Any()

    override fun listValidMemories(nowMillis: Long): List<ConversationMemoryEntry> = synchronized(lock) {
        val raw = readRawEntries()
        val cutoff = nowMillis - retentionDays * MS_PER_DAY
        val valid = raw.filter { it.createdAtMillis >= cutoff }
        if (valid.size != raw.size) {
            writeRawEntries(valid)
        }
        valid
    }

    override fun recordTurn(userText: String, assistantText: String, nowMillis: Long) {
        val cleanUser = sanitize(userText).take(140)
        val cleanAssistant = sanitize(assistantText).take(180)
        if (cleanUser.isBlank() && cleanAssistant.isBlank()) return
        synchronized(lock) {
            val cutoff = nowMillis - retentionDays * MS_PER_DAY
            val kept = readRawEntries().filter { it.createdAtMillis >= cutoff }.toMutableList()
            kept.add(
                ConversationMemoryEntry(
                    id = "mem_${nowMillis}_${kept.size}",
                    createdAtMillis = nowMillis,
                    userText = cleanUser,
                    assistantText = cleanAssistant
                )
            )
            val trimmed = if (kept.size > maxStoredEntries) kept.takeLast(maxStoredEntries) else kept
            writeRawEntries(trimmed)
        }
    }

    override fun clearRecent(count: Int, nowMillis: Long): Int = synchronized(lock) {
        val valid = listValidMemories(nowMillis)
        if (valid.isEmpty()) return 0
        val dropN = count.coerceIn(1, valid.size)
        writeRawEntries(valid.dropLast(dropN))
        dropN
    }

    override fun clearAll(): Int = synchronized(lock) {
        val count = readRawEntries().size
        writeRawEntries(emptyList())
        count
    }

    override fun buildPromptContext(nowMillis: Long, maxEntries: Int): String {
        val valid = listValidMemories(nowMillis).takeLast(maxEntries)
        if (valid.isEmpty()) return ""
        val fmt = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(zoneId)
        return valid.joinToString("\n") { e ->
            val ts = fmt.format(Instant.ofEpochMilli(e.createdAtMillis))
            val u = if (e.userText.isNotBlank()) "사용자: ${e.userText}" else ""
            val a = if (e.assistantText.isNotBlank()) "답변: ${e.assistantText}" else ""
            "- [$ts] ${listOf(u, a).filter { it.isNotBlank() }.joinToString(" / ")}"
        }
    }

    private fun sanitize(text: String): String =
        text.replace(SECRET_REGEX, "[REDACTED]")
            .replace("\n", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}

class InMemoryConversationMemoryStore(
    retentionDays: Long = 30L,
    zoneId: ZoneId = ZoneId.of("Asia/Seoul")
) : BaseConversationMemoryStore(retentionDays = retentionDays, zoneId = zoneId) {
    private var items: List<ConversationMemoryEntry> = emptyList()
    override fun readRawEntries(): List<ConversationMemoryEntry> = items
    override fun writeRawEntries(entries: List<ConversationMemoryEntry>) {
        items = entries
    }
}

/**
 * On-device local-only conversation memory persisted inside `noBackupFilesDir` (excluded from cloud backup).
 * Automatically prunes records older than 30 days and supports clearing via Settings OR voice conversation.
 */
class LocalFileConversationMemoryStore(
    private val context: Context
) : BaseConversationMemoryStore(retentionDays = 30L) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun memoryFile(): File = File(context.noBackupFilesDir, "voice_conversation_memory.json")

    override fun readRawEntries(): List<ConversationMemoryEntry> {
        val file = memoryFile()
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString(ConversationMemoryFile.serializer(), file.readText()).entries
        }.getOrDefault(emptyList())
    }

    override fun writeRawEntries(entries: List<ConversationMemoryEntry>) {
        val file = memoryFile()
        runCatching {
            if (entries.isEmpty()) {
                if (file.exists()) file.delete()
            } else {
                file.writeText(json.encodeToString(ConversationMemoryFile(entries)))
            }
        }
    }
}
