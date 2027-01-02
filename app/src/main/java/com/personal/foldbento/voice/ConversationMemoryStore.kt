package com.personal.foldbento.voice

import android.content.Context
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.LocalDate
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
    val assistantText: String,
    val pinned: Boolean = false,
    /** A lasting fact the user wants remembered (stored in [userText]), not a conversation turn. */
    val fact: Boolean = false,
    /** Who heard it. Null: nobody in particular (older memories), so every character knows it. */
    val who: AvatarCharacter? = null
) {
    /** Facts are shared by all characters; a conversation belongs to the one who had it. */
    fun knownTo(character: AvatarCharacter?): Boolean = character == null || fact || who == null || who == character

    /** Said to [character], so "forget what I just said" may remove it. */
    fun saidTo(character: AvatarCharacter?): Boolean = character == null || who == null || who == character
}

@Serializable
private data class ConversationMemoryFile(
    val entries: List<ConversationMemoryEntry> = emptyList()
)

/** How the memory list in the settings is divided. Every memory is in [ALL] and in exactly one of the others. */
enum class MemoryFilter(val who: AvatarCharacter?) {
    ALL(null), MORI(AvatarCharacter.MORI), DOYUN(AvatarCharacter.DOYUN),
    /** Known to both: what was asked to be remembered, and talk that belongs to neither of them. */
    SHARED(null);

    fun accepts(entry: ConversationMemoryEntry): Boolean = when (this) {
        ALL -> true
        SHARED -> entry.fact || entry.who == null
        else -> !entry.fact && entry.who == who
    }
}

data class ForgetResult(val deleted: Int, val matched: Int)

interface ConversationMemoryRepository {
    /** Every stored memory, oldest first. Nothing expires. */
    fun listMemories(): List<ConversationMemoryEntry>
    // `who` below is the character taking part; null sees and changes everything.
    fun recordTurn(userText: String, assistantText: String, nowMillis: Long = System.currentTimeMillis(), who: AvatarCharacter? = null)
    fun remember(fact: String, nowMillis: Long = System.currentTimeMillis(), who: AvatarCharacter? = null): Boolean
    /** Best matches first. A blank query lists the newest memories inside the date range. */
    fun search(query: String, from: LocalDate? = null, to: LocalDate? = null, limit: Int = 6, who: AvatarCharacter? = null): List<ConversationMemoryEntry>
    /** Deletes memories containing every word of [query], but nothing when more than [maxDelete] match. */
    fun forget(query: String, maxDelete: Int = 3, who: AvatarCharacter? = null): ForgetResult
    fun togglePin(id: String): Boolean
    fun deleteById(id: String): Boolean
    /** Returns how many were deleted. */
    fun deleteAll(ids: Collection<String>): Int
    fun clearRecent(count: Int = 1, who: AvatarCharacter? = null): Int
    fun clearAll(): Int
    /** Adds memories from a backup; what is already known stays as it is. Returns how many were new. */
    fun merge(entries: List<ConversationMemoryEntry>): Int
    fun buildPromptContext(recentTurns: Int = 12, who: AvatarCharacter? = null): String
    fun buildLocalContext(query: String, maxChars: Int = 140, who: AvatarCharacter? = null): String
    fun describe(entry: ConversationMemoryEntry): String
}

/**
 * Long-term conversation memory shared between local file storage & JVM tests.
 * - Nothing is ever removed automatically: only the user deletes memories (voice or Settings).
 * - The prompt stays small by selecting memories; older ones are found with [search].
 * - Scrubs API key patterns so credentials can never leak into memory.
 */
abstract class BaseConversationMemoryStore(
    private val zoneId: ZoneId = ZoneId.of("Asia/Seoul")
) : ConversationMemoryRepository {

    companion object {
        const val TOOL_NAME = "manage_memory"
        private const val MAX_TEXT = 400
        private const val PINNED_PROMPT_CHARS = 2_000
        private val SECRET_REGEX = Regex("(AIza[0-9A-Za-z_-]{10,}|sk-[0-9A-Za-z_-]{10,})")
        private val WORD = Regex("[0-9A-Za-z가-힣]+")
        private val PARTICLES = listOf(
            "이라고", "에서", "으로", "이랑", "한테", "에게", "까지", "부터", "처럼", "라고", "하고",
            "은", "는", "이", "가", "을", "를", "에", "의", "도", "로", "와", "과", "랑", "만"
        )
        private val STOP_WORDS = setOf(
            "기억", "기억나", "기억해", "얘기", "이야기", "대화", "지난번", "예전", "전에", "저번", "우리", "내가", "네가", "너가",
            "언제", "어디", "무엇", "뭐라", "뭐라고", "뭐였지", "했던", "했지", "말했", "말했던", "말한", "그거", "그때", "사용자", "관련", "대한"
        )
    }

    protected abstract fun readRawEntries(): List<ConversationMemoryEntry>
    protected abstract fun writeRawEntries(entries: List<ConversationMemoryEntry>)

    private val lock = Any()

    override fun listMemories(): List<ConversationMemoryEntry> = synchronized(lock) { readRawEntries() }

    override fun recordTurn(userText: String, assistantText: String, nowMillis: Long, who: AvatarCharacter?) {
        val cleanUser = sanitize(userText)
        val cleanAssistant = sanitize(assistantText)
        if (cleanUser.isBlank() && cleanAssistant.isBlank()) return
        append(nowMillis) { ConversationMemoryEntry(it, nowMillis, cleanUser, cleanAssistant, who = who) }
    }

    override fun remember(fact: String, nowMillis: Long, who: AvatarCharacter?): Boolean {
        val clean = sanitize(fact)
        if (clean.isBlank()) return false
        synchronized(lock) {
            if (readRawEntries().any { it.fact && it.userText == clean }) return true
            append(nowMillis) { ConversationMemoryEntry(it, nowMillis, clean, "", pinned = true, fact = true, who = who) }
        }
        return true
    }

    private fun append(nowMillis: Long, make: (String) -> ConversationMemoryEntry) = synchronized(lock) {
        val all = readRawEntries()
        val ids = all.mapTo(HashSet()) { it.id }
        var n = all.size
        while ("mem_${nowMillis}_$n" in ids) n++
        writeRawEntries(all + make("mem_${nowMillis}_$n"))
    }

    override fun search(query: String, from: LocalDate?, to: LocalDate?, limit: Int, who: AvatarCharacter?): List<ConversationMemoryEntry> {
        val inRange = listMemories().filter { it.knownTo(who) }.filter { e ->
            val day = Instant.ofEpochMilli(e.createdAtMillis).atZone(zoneId).toLocalDate()
            (from == null || day >= from) && (to == null || day <= to)
        }
        val terms = terms(query)
        if (terms.isEmpty()) {
            // A query made only of filler words matches nothing unless a date range narrows it.
            return if (query.isBlank() || from != null || to != null) inRange.takeLast(limit).reversed() else emptyList()
        }
        return inRange.map { e ->
            val text = searchable(e)
            e to terms.sumOf { if (text.contains(it)) it.length else 0 }
        }.filter { it.second > 0 }
            .sortedWith(
                compareByDescending<Pair<ConversationMemoryEntry, Int>> { it.second }
                    .thenByDescending { it.first.fact }
                    .thenByDescending { it.first.createdAtMillis }
            )
            .take(limit).map { it.first }
    }

    override fun forget(query: String, maxDelete: Int, who: AvatarCharacter?): ForgetResult = synchronized(lock) {
        val terms = terms(query)
        if (terms.isEmpty()) return ForgetResult(0, 0)
        val all = readRawEntries()
        val hits = all.filter { it.knownTo(who) }.filter { e -> searchable(e).let { text -> terms.all { text.contains(it) } } }
        if (hits.isEmpty() || hits.size > maxDelete) return ForgetResult(0, hits.size)
        writeRawEntries(all - hits.toSet())
        ForgetResult(hits.size, hits.size)
    }

    private fun searchable(e: ConversationMemoryEntry) = (e.userText + e.assistantText).replace(" ", "").lowercase()

    private fun terms(query: String): List<String> = WORD.findAll(query.lowercase()).map { m ->
        val word = m.value
        val particle = PARTICLES.firstOrNull { word.length - it.length >= 2 && word.endsWith(it) }
        if (particle == null) word else word.dropLast(particle.length)
    }.filter { it.length >= 2 && it !in STOP_WORDS }.distinct().toList()

    override fun togglePin(id: String): Boolean = synchronized(lock) {
        val raw = readRawEntries()
        if (raw.none { it.id == id }) return false
        writeRawEntries(raw.map { if (it.id == id) it.copy(pinned = !it.pinned) else it })
        true
    }

    override fun deleteById(id: String): Boolean = deleteAll(listOf(id)) > 0

    override fun deleteAll(ids: Collection<String>): Int = synchronized(lock) {
        val gone = ids.toSet()
        val raw = readRawEntries()
        val next = raw.filterNot { it.id in gone }
        if (next.size != raw.size) writeRawEntries(next)
        raw.size - next.size
    }

    /** Removes the last [count] turns together with facts saved during them. */
    override fun clearRecent(count: Int, who: AvatarCharacter?): Int = synchronized(lock) {
        val all = readRawEntries()
        val mine = all.indices.filter { all[it].saidTo(who) }
        if (mine.isEmpty()) return 0
        val turns = mine.filter { !all[it].fact }
        val start = when {
            turns.isEmpty() -> mine[(mine.size - count.coerceAtLeast(1)).coerceAtLeast(0)]
            turns.size <= count -> turns.first()
            else -> turns[turns.size - count.coerceAtLeast(1) - 1] + 1
        }
        val gone = mine.filter { it >= start }.toSet()
        writeRawEntries(all.filterIndexed { i, _ -> i !in gone })
        gone.size
    }

    override fun merge(entries: List<ConversationMemoryEntry>): Int = synchronized(lock) {
        val now = readRawEntries()
        val ids = now.map { it.id }.toSet()
        val facts = now.filter { it.fact }.map { it.userText }.toSet()
        val fresh = entries.distinctBy { it.id }.filter { it.id !in ids && !(it.fact && it.userText in facts) }
        if (fresh.isNotEmpty()) writeRawEntries((now + fresh).sortedBy { it.createdAtMillis })
        fresh.size
    }

    override fun clearAll(): Int = synchronized(lock) {
        val count = readRawEntries().size
        writeRawEntries(emptyList())
        count
    }

    override fun buildPromptContext(recentTurns: Int, who: AvatarCharacter?): String {
        val all = listMemories().filter { it.knownTo(who) }
        if (all.isEmpty()) return ""
        var budget = PINNED_PROMPT_CHARS
        val pinned = all.filter { it.pinned }.asReversed().takeWhile { e ->
            budget -= describe(e).length
            budget >= 0
        }
        val recent = all.filterNot { it.pinned }.takeLast(recentTurns)
        val shown = (pinned + recent).sortedBy { it.createdAtMillis }
        val older = all.size - shown.size
        return shown.joinToString("\n") { "- " + describe(it) } +
            if (older > 0) "\n- (이 밖에 더 오래된 기억 ${older}건이 있다. 예전 이야기가 나오면 manage_memory의 search로 찾아본다.)" else ""
    }

    /** The on-device model has very little room: the best match first, then the last turn. */
    override fun buildLocalContext(query: String, maxChars: Int, who: AvatarCharacter?): String {
        val last = listMemories().lastOrNull { !it.fact && it.knownTo(who) }
        val picked = (search(query, limit = 2, who = who) + listOfNotNull(last)).distinctBy { it.id }
        val each = if (picked.isEmpty()) 0 else maxChars / picked.size - 1
        return picked.joinToString("\n") { e ->
            (if (e.fact) e.userText else listOf(e.userText, e.assistantText).filter { it.isNotBlank() }.joinToString(" → ")).take(each)
        }
    }

    override fun describe(entry: ConversationMemoryEntry): String {
        val ts = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm").withZone(zoneId).format(Instant.ofEpochMilli(entry.createdAtMillis))
        if (entry.fact) return "[기억할 것] [$ts] ${entry.userText.take(180)}"
        val u = if (entry.userText.isNotBlank()) "사용자: ${entry.userText.take(140)}" else ""
        val a = if (entry.assistantText.isNotBlank()) "답변: ${entry.assistantText.take(180)}" else ""
        return (if (entry.pinned) "[고정] " else "") + "[$ts] " + listOf(u, a).filter { it.isNotBlank() }.joinToString(" / ")
    }

    private fun sanitize(text: String): String =
        text.replace(SECRET_REGEX, "[REDACTED]")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_TEXT)
}

class InMemoryConversationMemoryStore(
    zoneId: ZoneId = ZoneId.of("Asia/Seoul")
) : BaseConversationMemoryStore(zoneId) {
    private var items: List<ConversationMemoryEntry> = emptyList()
    override fun readRawEntries(): List<ConversationMemoryEntry> = items
    override fun writeRawEntries(entries: List<ConversationMemoryEntry>) {
        items = entries
    }
}

/**
 * JSON file storage. Each write replaces the file atomically, so a crash cannot leave half a file,
 * and an unreadable file is set aside instead of being overwritten by an empty memory.
 */
open class FileConversationMemoryStore(private val fileProvider: () -> File) : BaseConversationMemoryStore() {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private var cache: List<ConversationMemoryEntry>? = null

    private fun sibling(suffix: String) = fileProvider().let { File(it.parentFile, it.name + suffix) }

    override fun readRawEntries(): List<ConversationMemoryEntry> = cache ?: load().also { cache = it }

    private fun load(): List<ConversationMemoryEntry> {
        val file = fileProvider()
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString(ConversationMemoryFile.serializer(), file.readText()).entries
        }.getOrElse {
            val aside = sibling(".damaged")
            if (!aside.exists()) runCatching { Files.copy(file.toPath(), aside.toPath()) }
            emptyList()
        }
    }

    override fun writeRawEntries(entries: List<ConversationMemoryEntry>) {
        cache = entries
        runCatching {
            if (entries.isEmpty()) {
                // "Delete everything" must leave no copy behind.
                fileProvider().delete()
                sibling(".damaged").delete()
                sibling(".tmp").delete()
            } else {
                val tmp = sibling(".tmp")
                tmp.writeText(json.encodeToString(ConversationMemoryFile(entries)))
                Files.move(tmp.toPath(), fileProvider().toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            }
        }
    }
}

/** On-device only: `noBackupFilesDir` is excluded from cloud backup and removed when the app is uninstalled. */
class LocalFileConversationMemoryStore(context: Context) :
    FileConversationMemoryStore({ File(context.noBackupFilesDir, "voice_conversation_memory.json") })

/** Recognizes complete spoken memory commands. Deleting long-term memory must never hinge on a stray word. */
object MemoryCommands {
    private val CLEAR_ALL = Regex(
        "^(.{0,6}?)(지금까지|그동안)?(저장된|저장한)?(" +
            "((대화)?(기억|기록|메모리|내용)(을|를|은|는)?|대화한?(거|것)(을|를)?)(싹|전부|모두|다|전체)+" +
            "|(전체|모든)(대화)?(기억|기록|메모리)(을|를)?(싹|전부|모두|다)?" +
            "|대화(기억|기록)(을|를)?" +
            ")(지워|삭제|초기화|없애)(해|시켜)?(줘|줄래|주세요|줘요|라|버려|버려줘|요)?$"
    )
    private val RESET = Regex("^.{0,6}?(대화)?(기억|메모리)(을|를)?초기화(해|시켜)?(줘|줄래|주세요|줘요|라)?$")
    private val PARTIAL = Regex("방금|최근|어제|오늘|아까|지난|마지막|말고|빼고")
    private val REMEMBER = Regex("^(.{4,}?)[,.]?(꼭|좀|잘)?\\s*기억\\s*(해줘|해둬|해 줘|해 둬|해주세요|해 주세요|해줄래)[.!~]*$")
    private val RECALL = Regex("(는지|은지|인지|뭔지)\\s*$")
    private val REMEMBER_TAIL = Regex("\\s*(이라고|라고|다고|라는 거|다는 거|는 거|것|거)?\\s*(꼭|좀|잘)?\\s*$")

    fun isClearAll(text: String): Boolean {
        val compact = text.replace(Regex("[\\s.,!?~]"), "")
        if (PARTIAL.containsMatchIn(compact)) return false
        return CLEAR_ALL.matches(compact) || RESET.matches(compact)
    }

    /** "나 땅콩 알레르기 있어 기억해 줘" -> "나 땅콩 알레르기 있어". Null when it is not such a request. */
    fun factToRemember(text: String): String? {
        val body = REMEMBER.find(text.trim())?.groupValues?.get(1)?.trim() ?: return null
        if (RECALL.containsMatchIn(body)) return null
        return body.replace(REMEMBER_TAIL, "").trim(' ', ',').takeIf { it.length >= 3 }
    }
}
