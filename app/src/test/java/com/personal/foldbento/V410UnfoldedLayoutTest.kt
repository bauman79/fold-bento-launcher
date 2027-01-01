package com.personal.foldbento

import com.personal.foldbento.ui.BentoRowSpec
import com.personal.foldbento.ui.balanceBentoColumns
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Values in dp, taken from the Fold8 main screen where the problem was reported. */
class V410UnfoldedLayoutTest {
    private val gap = 13
    private val screen = 620
    private fun IntArray.total() = sum() + (size - 1) * gap

    @Test
    fun homeTabColumnsMeetWithoutCuttingAnything() {
        val left = listOf(BentoRowSpec(190, grow = 36), BentoRowSpec(125, grow = 36))
        val right = listOf(BentoRowSpec(134, grow = 36), BentoRowSpec(226, grow = 60))
        val (l, r) = balanceBentoColumns(left, right, gap, screen, 110)
        assertEquals(l.total(), r.total())
        assertTrue(l[0] >= 190 && l[1] >= 125)
        assertArrayEquals(intArrayOf(134, 226), r)
    }

    @Test
    fun scheduleIsNotCutWhileTheScreenHasRoom() {
        val left = listOf(BentoRowSpec(134, grow = 36), BentoRowSpec(450, floor = 360, grow = 220))
        val right = listOf(BentoRowSpec(166, grow = 90))
        val (l, r) = balanceBentoColumns(left, right, gap, screen, 110)
        assertArrayEquals(intArrayOf(134, 450), l)
        assertArrayEquals(intArrayOf(256), r)
    }

    @Test
    fun longScheduleIsCutToTheScreenOnly() {
        val left = listOf(BentoRowSpec(134), BentoRowSpec(1400, floor = 360, grow = 220))
        val (l, _) = balanceBentoColumns(left, listOf(BentoRowSpec(166, grow = 90)), gap, screen, 110)
        assertEquals(screen, l.total())
    }

    @Test
    fun rigidRowsAreNeverCut() {
        val rows = List(6) { BentoRowSpec(200) }
        val (l, r) = balanceBentoColumns(rows, rows.take(1), gap, screen, 110)
        assertTrue(l.all { it == 200 } && r.all { it == 200 })
    }

    @Test
    fun smallRemainderIsAbsorbedAndEmptyColumnIsSafe() {
        val (l, r) = balanceBentoColumns(listOf(BentoRowSpec(300)), listOf(BentoRowSpec(200, grow = 12)), gap, screen, 110)
        assertEquals(l.total(), r.total())
        assertEquals(0, balanceBentoColumns(listOf(BentoRowSpec(300)), emptyList(), gap, screen, 110).second.size)
    }
}
