package com.personal.foldbento

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.personal.foldbento.data.BackupContent
import com.personal.foldbento.data.LockedBackup
import com.personal.foldbento.data.SafeTextFile
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.LauncherState
import com.personal.foldbento.ui.DropRow
import com.personal.foldbento.ui.DropSpot
import com.personal.foldbento.ui.edgeScrollSpeed
import com.personal.foldbento.ui.findDropSpot
import com.personal.foldbento.ui.withWidgetDropped
import com.personal.foldbento.voice.AvatarCharacter
import com.personal.foldbento.voice.InMemoryConversationMemoryStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class V451Test {
    private fun block(id: String, order: Int, column: Int = 0, fold: FoldMode = FoldMode.MAIN, tab: String = "t") =
        DashboardBlock(id = id, foldMode = fold, tabId = tab, type = BlockType.MEMO_CARD, title = id, column = column, order = order)

    // a (full, 0..100), then b | c (110..210), then d (full, 220..320); 200 wide
    private val rows = listOf(
        DropRow(listOf("a"), listOf(Rect(0f, 0f, 200f, 100f)), true),
        DropRow(listOf("b", "c"), listOf(Rect(0f, 110f, 95f, 210f), Rect(105f, 110f, 200f, 210f)), false),
        DropRow(listOf("d"), listOf(Rect(0f, 220f, 200f, 320f)), true)
    )

    private fun spot(id: String, full: Boolean, x: Float, y: Float) =
        findDropSpot(rows, 0, id, full, Offset(x, y), 10f, Rect.Zero)?.let { it.anchorId to it.before }

    @Test fun theLineIsWhereTheFingerPoints() {
        assertEquals("a" to true, spot("d", true, 50f, 20f))
        assertEquals("a" to false, spot("d", true, 50f, 90f))
        assertEquals("b" to true, spot("d", true, 180f, 130f))     // a full card goes above or below a pair
        assertEquals("b" to true, spot("x", false, 10f, 160f))     // a half card goes between them
        assertEquals("c" to true, spot("x", false, 120f, 160f))
        assertEquals("c" to false, spot("x", false, 190f, 160f))
        assertEquals("d" to false, spot("a", true, 50f, 900f))
        assertEquals("a" to true, spot("d", true, 50f, -500f))
    }

    @Test fun placesThatChangeNothingAreNotOffered() {
        assertNull(spot("a", true, 50f, 50f))
        assertNull(spot("a", true, 50f, 120f))      // directly before the next row
        assertNull(spot("b", false, 110f, 160f))
        assertEquals("c" to false, spot("b", false, 190f, 160f))
        assertNull(spot("d", true, 50f, 200f))
    }

    @Test fun anEmptyColumnTakesACard() {
        val s = findDropSpot(emptyList(), 1, "a", true, Offset(5f, 5f), 10f, Rect(1f, 2f, 3f, 2f))!!
        val blocks = listOf(block("a", 0), block("b", 1)).withWidgetDropped("a", s)
        assertEquals(listOf(1 to 0, 0 to 1), blocks.map { it.column to it.order })
    }

    @Test fun droppingChangesOnlyItsColumnOnce() {
        fun at(anchor: String, before: Boolean, column: Int) = DropSpot(anchor, before, column, Offset.Zero, Offset.Zero)
        val all = listOf(block("a", 0), block("b", 1), block("c", 2), block("r", 0, 1), block("s", 1, 1), block("o", 7, tab = "other"))
        fun order(l: List<DashboardBlock>, c: Int) = l.filter { it.column == c && it.tabId == "t" }.sortedBy { it.order }.map { it.id }
        val down = all.withWidgetDropped("a", at("c", false, 0))
        assertEquals(listOf("b", "c", "a"), order(down, 0))
        val across = all.withWidgetDropped("b", at("s", true, 1))
        assertEquals(listOf("a", "c"), order(across, 0))
        assertEquals(listOf("r", "b", "s"), order(across, 1))
        assertEquals(all.last(), across.last())
        // The folded screen shows one list even if old blocks still carry a column.
        val cover = listOf(block("a", 0, 0, FoldMode.COVER), block("b", 1, 1, FoldMode.COVER), block("c", 2, 0, FoldMode.COVER))
        assertEquals(listOf("b", "a", "c"), cover.withWidgetDropped("a", at("b", false, 0)).sortedBy { it.order }.map { it.id })
    }

    @Test fun thePageScrollsOnlyNearItsEdges() {
        fun v(y: Float) = edgeScrollSpeed(y, 100f, 1100f, 100f, 800f)
        assertEquals(0f, v(600f)); assertEquals(0f, v(205f))
        assertEquals(-400f, v(150f)); assertEquals(800f, v(1400f))
    }

    @Test fun aDamagedFileFallsBackAndIsKept() {
        val dir = Files.createTempDirectory("safe").toFile()
        val f = dir.resolve("s.json")
        val parse = { s: String -> s.takeIf { it.startsWith("ok") } }
        SafeTextFile(f).write("ok1")
        assertEquals("ok1", SafeTextFile(f).read(parse))
        SafeTextFile(f).write("ok2")
        f.writeText("broken")
        val again = SafeTextFile(f)
        assertEquals("ok1", again.read(parse))
        assertTrue(again.recovered)
        assertEquals("broken", dir.resolve("s.json.damaged").readText())
        assertEquals("ok1", f.readText())
        // Both gone: nothing is invented, and the content is still there to rescue.
        f.writeText("broken2"); dir.resolve("s.json.bak").writeText("x")
        assertNull(SafeTextFile(f).read(parse))
        assertEquals("broken2", dir.resolve("s.json.damaged").readText())
        dir.deleteRecursively()
    }

    @Test fun theSpareCopyFollowsDuringALongRun() {
        val dir = Files.createTempDirectory("safe").toFile()
        val s = SafeTextFile(dir.resolve("s"))
        s.write("1"); s.write("2")
        s.write("3", System.currentTimeMillis() + 2 * 60 * 60 * 1000L)
        assertEquals("2", dir.resolve("s.bak").readText())
        dir.deleteRecursively()
    }

    @Test fun aLockedBackupOpensOnlyWithItsPassword() {
        val memory = InMemoryConversationMemoryStore().apply {
            recordTurn("바다에 갔어", "좋았겠다", 1, AvatarCharacter.DOYUN)
            remember("동생 이름은 민수", 2)
        }
        val state = LauncherState(blocks = listOf(block("a", 0)))
        val file = LockedBackup.lock(BackupContent(state, memory.listMemories()), "correct horse")
        assertTrue(LockedBackup.isLocked(file))
        assertFalse("민수" in file || "바다" in file || "correct" in file)
        assertNull(LockedBackup.unlock(file, "correct horsf"))
        assertNull(LockedBackup.unlock(file.replace("\"data\":\"", "\"data\":\"AAAA"), "correct horse"))
        val open = LockedBackup.unlock(file, "correct horse")!!
        assertEquals(state.blocks, open.state.blocks)
        assertEquals(memory.listMemories(), open.memories)
        assertFalse(LockedBackup.isLocked("""{"tabs":[],"blocks":[]}"""))
    }

    @Test fun restoringAddsMemoriesWithoutDoublingThem() {
        val m = InMemoryConversationMemoryStore().apply { recordTurn("하나", "응", 1); remember("민수", 3) }
        val old = m.listMemories()
        val other = InMemoryConversationMemoryStore().apply { recordTurn("둘", "응", 2, AvatarCharacter.MORI); remember("민수", 9) }.listMemories()
        assertEquals(1, m.merge(old + other))
        assertEquals(listOf("하나", "둘", "민수"), m.listMemories().map { it.userText })
        assertEquals(0, m.merge(other + old))
    }
}
