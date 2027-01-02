package com.personal.foldbento

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.ui.actionBarPlace
import com.personal.foldbento.ui.canSwapColumn
import com.personal.foldbento.ui.sizeActionLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V460Test {
    private val page = Size(900f, 700f)
    private val bar = Size(180f, 50f)
    private fun place(card: Rect) = actionBarPlace(card, bar, page, endInset = 80f, margin = 10f, overlap = 14f)

    private fun block(span: Int) =
        DashboardBlock(id = "a", foldMode = FoldMode.MAIN, tabId = "home", column = 0, order = 0, widthSpan = span, type = BlockType.MEMO_CARD, title = "")

    @Test
    fun barSitsUnderTheCardAndCentred() {
        val at = place(Rect(100f, 100f, 500f, 300f))!!
        assertEquals(210f, at.x, 0.01f)
        assertEquals(286f, at.y, 0.01f)
    }

    @Test
    fun barStaysInsideThePageForNarrowCardsAtTheEdges() {
        assertEquals(10f, place(Rect(10f, 100f, 90f, 200f))!!.x, 0.01f)
        assertEquals(900f - 80f - 180f, place(Rect(740f, 100f, 820f, 200f))!!.x, 0.01f)
    }

    @Test
    fun barMovesAboveACardAtTheBottomAndStaysVisibleOnAVeryTallOne() {
        assertEquals(500f + 14f - 50f, place(Rect(100f, 500f, 500f, 690f))!!.y, 0.01f)
        assertEquals(640f, place(Rect(100f, -50f, 500f, 900f))!!.y, 0.01f)
    }

    @Test
    fun barHidesWithACardScrolledAway() {
        assertNull(place(Rect(100f, -300f, 500f, -10f)))
        assertNull(place(Rect(100f, 710f, 500f, 900f)))
    }

    @Test
    fun actionsFitTheCard() {
        assertEquals("넓게", sizeActionLabel(block(0)))
        assertEquals("넓게", sizeActionLabel(block(1)))
        assertEquals("좁게", sizeActionLabel(block(2)))
        assertTrue(canSwapColumn(block(2), FoldMode.MAIN))
        assertFalse(canSwapColumn(block(1), FoldMode.MAIN))
        assertFalse(canSwapColumn(block(2), FoldMode.COVER))
    }
}
