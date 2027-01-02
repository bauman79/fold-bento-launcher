package com.personal.foldbento

import androidx.compose.ui.graphics.Color
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.CardStyle
import com.personal.foldbento.model.ClockDisplayStyle
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.MatrixBackground
import com.personal.foldbento.model.StyleMode
import com.personal.foldbento.model.ThemePreset
import com.personal.foldbento.model.TodoDisplayStyle
import com.personal.foldbento.model.WidgetPoint
import com.personal.foldbento.theme.contrast
import com.personal.foldbento.theme.onPoint
import com.personal.foldbento.theme.paletteFor
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V461Test {
    private val json = Json { ignoreUnknownKeys = true }
    private fun block(type: BlockType) =
        DashboardBlock(id = "a", foldMode = FoldMode.COVER, tabId = "home", widthSpan = 2, type = type)

    @Test
    fun clockAndPlayerStartCalmAndTheOthersWithTheirPoint() {
        for (type in BlockType.entries) {
            val b = block(type)
            val calm = type == BlockType.CLOCK_DATE || type == BlockType.MEDIA_PLAYER
            assertEquals(type.name, b.hasPoint && !calm, b.pointOn)
            assertEquals(type.name, b.hasPoint, b.copy(point = WidgetPoint.COLOR).pointOn)
            assertFalse(type.name, b.copy(point = WidgetPoint.CALM).pointOn)
        }
        assertTrue(block(BlockType.CLOCK_DATE).hasPoint && block(BlockType.MEDIA_PLAYER).hasPoint)
    }

    @Test
    fun stylesWithoutASpotOfferNoChoice() {
        assertFalse(block(BlockType.CLOCK_DATE).copy(widthSpan = 1).hasPoint)
        assertFalse(block(BlockType.CLOCK_DATE).copy(clockDisplayStyle = ClockDisplayStyle.FLIP_DATE).hasPoint)
        assertFalse(block(BlockType.TODO_CARD).copy(todoDisplayStyle = TodoDisplayStyle.COMPACT_SLIP).hasPoint)
        assertFalse(block(BlockType.PROJECT_TRACKER).copy(cardStyle = CardStyle.ACCENT).hasPoint)
    }

    @Test
    fun widgetsSavedBeforeLoadAndTheChoiceIsKept() {
        val old = json.decodeFromString<DashboardBlock>("""{"id":"a","foldMode":"COVER","tabId":"home","type":"CLOCK_DATE"}""")
        assertNull(old.point)
        val chosen = old.copy(point = WidgetPoint.COLOR)
        assertEquals(chosen, json.decodeFromString<DashboardBlock>(json.encodeToString(chosen)))
    }

    @Test
    fun thePointCanBeSeenOnEveryCardAndReadOn() {
        for (preset in ThemePreset.entries) for (dark in listOf(false, true)) for (style in StyleMode.entries) {
            val c = paletteFor(style, MatrixBackground.entries.first(), preset, dark)
            for (card in listOf(c.surface, c.darkCard)) {
                val point = c.pointOn(card)
                val name = "$style $preset dark=$dark card=$card"
                assertTrue(name, contrast(point, card.copy(alpha = 1f)) >= 2.8f)
                assertTrue(name, contrast(onPoint(point), point) >= 3f)
            }
        }
        val matrix = paletteFor(StyleMode.MATRIX, MatrixBackground.entries.first(), ThemePreset.FOREST, false)
        assertEquals(matrix.signalRed, matrix.pointOn(matrix.surface))
        assertEquals(Color.White, onPoint(matrix.signalRed))
    }
}
