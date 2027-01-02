package com.personal.foldbento

import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.DashboardTab
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.LauncherState
import com.personal.foldbento.model.TabIconKey
import com.personal.foldbento.model.canDeleteTab
import com.personal.foldbento.model.on
import com.personal.foldbento.model.withTabOn
import com.personal.foldbento.model.withoutTab
import com.personal.foldbento.theme.isDdayUrgent
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V460TabsTest {
    private val cover = FoldMode.COVER
    private val main = FoldMode.MAIN
    private fun block(id: String, fold: FoldMode, tab: String) = DashboardBlock(id = id, foldMode = fold, tabId = tab, type = BlockType.MEMO_CARD)
    private val state = LauncherState(
        blocks = listOf(block("c", cover, "diary"), block("m", main, "diary"), block("h", main, "home"))
    )
    private fun LauncherState.ids(fold: FoldMode) = tabs.on(fold).map { it.id }

    @Test
    fun deletingATabWhenUnfoldedLeavesTheFoldedScreenAlone() {
        val after = state.withoutTab("diary", main)
        assertEquals(listOf("home", "focus", "apps"), after.ids(main))
        assertEquals(listOf("home", "diary", "focus", "apps"), after.ids(cover))
        assertEquals(listOf("c", "h"), after.blocks.map { it.id })
    }

    @Test
    fun aTabDeletedOnBothScreensIsGone() {
        val after = state.withoutTab("diary", main).withoutTab("diary", cover)
        assertFalse(after.tabs.any { it.id == "diary" })
        assertEquals(listOf("h"), after.blocks.map { it.id })
    }

    @Test
    fun deletingWhereTheTabIsNotShownChangesNothing() {
        val once = state.withoutTab("diary", main)
        assertEquals(once, once.withoutTab("diary", main))
    }

    @Test
    fun eachScreenKeepsTheDrawerAndOneTab() {
        val two = state.withoutTab("diary", main).withoutTab("focus", main)
        assertFalse(two.canDeleteTab("home", main))
        assertTrue(two.canDeleteTab("home", cover))
        assertFalse(state.canDeleteTab("apps", cover))
    }

    @Test
    fun copyingATabToTheOtherScreenShowsItThere() {
        val back = state.withoutTab("diary", main).withTabOn("diary", main)
        assertEquals(listOf("home", "diary", "focus", "apps"), back.ids(main))
    }

    @Test
    fun tabsSavedByOlderVersionsAreOnBothScreens() {
        val old = Json.decodeFromString<DashboardTab>("""{"id":"x","title":"X","iconKey":"${TabIconKey.HOME.name}"}""")
        assertTrue(old.isOn(cover) && old.isOn(main))
    }

    @Test
    fun theDdayIsAWarningOnlyInTheLastThreeDays() {
        assertEquals(listOf(false, true, true, false), listOf(4L, 3L, 0L, -1L).map(::isDdayUrgent))
    }
}
