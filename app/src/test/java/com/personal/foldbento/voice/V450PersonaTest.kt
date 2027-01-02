package com.personal.foldbento.voice

import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.voice.AvatarCharacter.DOYUN
import com.personal.foldbento.voice.AvatarCharacter.MORI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class V450PersonaTest {
    private fun card(id: String, fold: FoldMode = FoldMode.MAIN) =
        DashboardBlock(id = id, foldMode = fold, tabId = "t", type = BlockType.MORI_VOICE_CARD, title = "모리 · 음성 대화")

    private fun memory() = InMemoryConversationMemoryStore().apply {
        recordTurn("예전에 제주도 갔어", "좋았겠다", 1)
        recordTurn("모리야 오늘 수영했어", "멋지다", 2, MORI)
        recordTurn("도윤아 도면 검토 끝났어", "고생했어", 3, DOYUN)
        remember("이름은 바우만이다", 4, MORI)
    }

    @Test fun talksAreSeparateAndFactsAreShared() {
        val m = memory()
        val mori = m.buildPromptContext(who = MORI)
        val doyun = m.buildPromptContext(who = DOYUN)
        assertTrue("수영" in mori && "도면" !in mori)
        assertTrue("도면" in doyun && "수영" !in doyun)
        listOf(mori, doyun).forEach { assertTrue("바우만" in it && "제주도" in it) }
        assertTrue(m.search("수영", who = DOYUN).isEmpty())
        assertEquals(1, m.search("수영", who = MORI).size)
        assertFalse("수영" in m.buildLocalContext("수영", who = DOYUN))
        assertEquals(4, m.buildPromptContext().lines().size)
    }

    @Test fun oneCharacterCannotForgetTheOthersTalk() {
        val m = memory()
        assertEquals(0, m.forget("수영", who = DOYUN).matched)
        assertEquals(1, m.clearRecent(1, DOYUN))
        assertEquals(listOf<Long>(1, 2, 4), m.listMemories().map { it.createdAtMillis })
        assertEquals(2, m.clearRecent(1, MORI))
        assertEquals(listOf<Long>(1), m.listMemories().map { it.createdAtMillis })
    }

    @Test fun oldMemoryFilesStayReadable() {
        val f = File.createTempFile("mem", ".json")
        f.writeText("""{"entries":[{"id":"a","createdAtMillis":1,"userText":"안녕","assistantText":"응"}]}""")
        val store = object : FileConversationMemoryStore({ f }) {}
        assertNull(store.listMemories().single().who)
        store.recordTurn("새 대화", "좋아", 2, DOYUN)
        assertEquals(DOYUN, object : FileConversationMemoryStore({ f }) {}.listMemories().last().who)
        f.delete()
    }

    @Test fun eachWidgetHasItsOwnFaceButACharacterIsOnePerson() {
        val start = listOf(card("a"), card("b"), card("c", FoldMode.COVER))
        val mixed = start.withAvatarUpdate(start[1].withCharacter(DOYUN))
        assertEquals(listOf(MORI, DOYUN, MORI), mixed.map { it.moriCharacter })
        val named = mixed.withAvatarUpdate(mixed[0].copy(moriPersonaName = "모모", moriVoiceOverride = "Leda"))
        assertEquals(listOf("모모", "도윤", "모모"), named.map { it.avatarName })
        assertEquals("Leda", named[1].withCharacter(MORI).moriVoiceOverride)
        val resized = named.withAvatarUpdate(named[0].copy(widthSpan = 1))
        assertEquals(named.drop(1), resized.drop(1))
        // Taking up a face brings the settings in use, even when this widget remembers older ones.
        val stale = listOf(card("a").copy(moriPersonaName = "모모"), card("b").withCharacter(DOYUN))
        assertEquals("모모", stale.withAvatarUpdate(stale[1].withCharacter(MORI))[1].avatarName)
    }

    @Test fun eachFriendKnowsItsGenderAndAge() {
        listOf(MORI to "20대 여성", DOYUN to "20대 남성").forEach { (who, self) ->
            val other = if (who == MORI) "남성" else "여성"
            listOf(AvatarPersona.cloudClause(character = who), AvatarPersona.localClause(null, who)).forEach {
                assertTrue(it, self in it && other !in it)
            }
            // Being a character does not change the honest answer about being an AI.
            assertTrue("AI 친구라고 솔직히" in AvatarPersona.cloudClause(character = who))
        }
    }

    @Test fun aNewWidgetBringsTheMissingFriend() {
        val one = listOf(card("a").copy(moriPersonaName = "모모"))
        assertEquals(DOYUN, one.characterForNewWidget(FoldMode.MAIN))
        assertEquals(MORI, one.characterForNewWidget(FoldMode.COVER))
        assertEquals(MORI, emptyList<DashboardBlock>().characterForNewWidget(FoldMode.MAIN))
        assertEquals("모모", one.dressed(card("n"), MORI).avatarName)
        assertEquals("모모", one.dressed(card("n"), DOYUN).let { listOf(one[0], it) }.let { it.withAvatarUpdate(it[1].withCharacter(MORI)) }[1].avatarName)
    }

    @Test fun undoMovesWidgetsButKeepsWhatWasWritten() {
        val memo = card("m").copy(type = BlockType.MEMO_CARD, memoText = "old", order = 0)
        val before = listOf(card("a").copy(order = 1), memo)
        val now = listOf(card("a").withCharacter(DOYUN).copy(order = 0, column = 1), card("new"))
        val undone = restoreLayout(before, now.take(1) + memo.copy(memoText = "new", order = 5))
        assertEquals(listOf(1, 0), undone.map { it.order })
        assertEquals(0, undone[0].column)
        assertEquals(DOYUN, undone[0].moriCharacter)
        assertEquals("new", undone[1].memoText)
        assertEquals(before[1], restoreLayout(before, now)[1])
    }

    @Test fun onlyKnownMaleVoicesAreUsed() {
        assertEquals("ko-kr-x-koc-local", LocalVoicePick.male(listOf("ko-kr-x-ism-local", "ko-kr-x-kod-local", "ko-kr-x-koc-local")))
        assertNull(LocalVoicePick.male(listOf("ko-kr-x-ism-local", "ko-KR-language", "ko-female-1", "ko-KR-SMTf00")))
        assertTrue(DOYUN.male && !MORI.male)
    }

    @Test fun thePromptExplainsSeparateMemories() {
        fun prompt(avatar: Boolean) = VoiceSystemPromptBuilder.build(
            characterName = "도윤", scheduleEnabled = false, shareScheduleWithCloud = false, webSearchEnabled = false,
            defaultWeatherRegion = "서울", memoryEnabled = true, memorySummaryBlock = "- 기억", avatarPersona = avatar, character = DOYUN
        )
        assertTrue("다른 캐릭터와 나눈 대화" in prompt(true) && "- 기억" in prompt(true))
        assertFalse("다른 캐릭터와 나눈 대화" in prompt(false))
    }
}
