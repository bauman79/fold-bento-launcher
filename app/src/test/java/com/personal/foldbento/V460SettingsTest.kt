package com.personal.foldbento

import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.DashboardTab
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.LauncherState
import com.personal.foldbento.model.LayoutPresetSlot
import com.personal.foldbento.model.StyleMode
import com.personal.foldbento.model.TabIconKey
import com.personal.foldbento.model.TodoItem
import com.personal.foldbento.model.withLayoutOf
import com.personal.foldbento.settings.SettingsPage
import com.personal.foldbento.voice.AvatarCharacter
import com.personal.foldbento.voice.AvatarCharacter.DOYUN
import com.personal.foldbento.voice.AvatarCharacter.MORI
import com.personal.foldbento.voice.AvatarProfile
import com.personal.foldbento.voice.InMemoryConversationMemoryStore
import com.personal.foldbento.voice.MemoryFilter
import com.personal.foldbento.voice.VoiceTonePreset
import com.personal.foldbento.voice.avatarProfile
import com.personal.foldbento.voice.withAvatarProfile
import com.personal.foldbento.voice.withCharacter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V460SettingsTest {
    private fun talk(id: String, who: AvatarCharacter = MORI, fold: FoldMode = FoldMode.COVER) =
        DashboardBlock(id = id, foldMode = fold, tabId = "home", type = BlockType.MORI_VOICE_CARD).withCharacter(who)

    private val memories = InMemoryConversationMemoryStore().apply {
        recordTurn("수영했어", "좋다", 1_000, MORI)
        recordTurn("야근했어", "고생했어", 2_000, DOYUN)
        remember("땅콩 알레르기", 3_000, MORI)
        recordTurn("예전 이야기", "응", 4_000, null)
    }

    @Test
    fun everyMemoryIsInExactlyOnePartOfTheList() {
        val parts = MemoryFilter.entries - MemoryFilter.ALL
        memories.listMemories().forEach { m -> assertEquals(m.userText, 1, parts.count { it.accepts(m) }) }
        // What both know must match what the AI is given.
        memories.listMemories().filter(MemoryFilter.SHARED::accepts).forEach { m ->
            assertTrue(AvatarCharacter.entries.all { m.knownTo(it) })
        }
        memories.listMemories().filter(MemoryFilter.MORI::accepts).forEach { assertTrue(!it.knownTo(DOYUN)) }
    }

    @Test
    fun clearingOneCharacterKeepsTheOthersAndSharedFacts() {
        val mine = memories.listMemories().filter(MemoryFilter.MORI::accepts).map { it.id }
        assertEquals(1, memories.deleteAll(mine))
        assertEquals(listOf("야근했어", "땅콩 알레르기", "예전 이야기"), memories.listMemories().map { it.userText })
        assertEquals(0, memories.deleteAll(mine))
    }

    @Test
    fun aCharacterIsChangedOnAllWidgetsAndRememberedWhereItIsNotShown() {
        val blocks = listOf(talk("a"), talk("b", fold = FoldMode.MAIN), talk("c", DOYUN))
        val changed = blocks.withAvatarProfile(MORI, AvatarProfile("모모", VoiceTonePreset.CHIC_CAT, "짧게", "Leda"))
        assertEquals(listOf("모모", "모모", "도윤"), changed.map { it.moriPersonaName.ifBlank { it.moriCharacter.defaultName } })
        assertEquals("모모", changed.last().withCharacter(MORI).moriPersonaName)

        val onlyMori = listOf(talk("a")).withAvatarProfile(DOYUN, AvatarProfile("준", voice = "Puck"))
        assertEquals("준", onlyMori.avatarProfile(DOYUN)?.name)
        assertEquals("모리", onlyMori.avatarProfile(MORI)?.name)
        assertEquals("Puck", onlyMori.single().withCharacter(DOYUN).moriVoiceOverride)
        assertNull(emptyList<DashboardBlock>().avatarProfile(MORI))
    }

    @Test
    fun layoutResetTouchesNothingButTabsAndWidgets() {
        val now = LauncherState(
            styleMode = StyleMode.COLOR, todos = listOf(TodoItem(id = "x", title = "내 할 일")),
            layoutPresets = listOf(LayoutPresetSlot(slotId = "A", name = "A", blocks = listOf(talk("p")))),
            tabs = listOf(DashboardTab("mine", "내 탭", TabIconKey.STAR)), blocks = listOf(talk("a").copy(moriPersonaName = "모모"))
        )
        val fresh = LauncherState(blocks = listOf(talk("new")))
        val after = now.withLayoutOf(fresh)
        assertEquals(fresh.tabs, after.tabs)
        assertEquals(listOf("new"), after.blocks.map { it.id })
        assertEquals("모모", after.blocks.single().moriPersonaName)
        assertEquals(now, after.copy(tabs = now.tabs, blocks = now.blocks))
    }

    @Test
    fun backAlwaysEndsAtTheList() {
        SettingsPage.entries.forEach { page ->
            val steps = generateSequence(page) { it.parent }.take(5).toList()
            assertEquals(SettingsPage.LIST, steps.last())
        }
        assertEquals(SettingsPage.LOOK, SettingsPage.CARDS.top)
        assertEquals(SettingsPage.AI, SettingsPage.VOICE.top)
    }
}
