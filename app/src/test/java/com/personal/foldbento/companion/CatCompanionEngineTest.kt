package com.personal.foldbento.companion

import com.personal.foldbento.model.CompanionCharacter
import com.personal.foldbento.model.CompanionOutfit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Automated JVM verification suite for all 3 quadruped cats (Black, Koshort, Cheese)
 * covering every scenario in Antigravity_Launcher_Cats.md Section 6.
 */
class CatCompanionEngineTest {

    private fun coverStage(widgets: List<WidgetSurface>): CompanionStage = CompanionStage(
        widthPx = 1080f,
        heightPx = 2340f,
        density = 3.0f,
        safeTopPx = 120f,
        floorYPx = 2060f,
        safeLeftPx = 0f,
        safeRightPx = 1080f,
        hingeBand = null,
        widgets = widgets
    )

    private fun defaultCatTuning(): CatTuning = CatTuning(heightDp = 68f)

    @Test
    fun testAllThreeBreeds20SecondDemoContactAndStates() {
        val tuning = defaultCatTuning()
        val targetCard = WidgetSurface(
            id = "cat_demo_card",
            rect = WorldRect(left = 360f, top = 1660f, right = 940f, bottom = 1980f),
            cornerRadiusPx = 42f
        )
        val stage = coverStage(listOf(targetCard))
        val tolPx = tuning.contactErrorToleranceDp * stage.density // 2dp * 3 = 6px

        val breeds = listOf(
            CompanionCharacter.CAT_BLACK,
            CompanionCharacter.CAT_KOSHORT,
            CompanionCharacter.CAT_CHEESE
        )

        breeds.forEach { breed ->
            val engine = CatCompanionEngine(initialBreed = breed, initialSeed = 20261229L)
            val started = engine.startDemo(stage, tuning, demoSeed = 20261229L)
            assertTrue("20s cat demo should find valid target for $breed", started)

            val visited = mutableSetOf<CatBehaviorState>()
            var worstErr = 0f
            var worstState: CatBehaviorState? = null

            repeat(1200) { tick ->
                val snap = engine.step(CatCompanionEngine.FIXED_DT, stage, tuning)
                visited += snap.state
                assertFalse("Chest X finite for $breed at $tick", snap.chest.x.isNaN() || snap.chest.x.isInfinite())
                assertFalse("Chest Y finite for $breed at $tick", snap.chest.y.isNaN() || snap.chest.y.isInfinite())
                assertEquals("Tail must always have 5 joints", CatRigSpec.TAIL_JOINT_COUNT, snap.tailPoints.size)
                assertTrue("Chest inside viewport X for $breed at $tick", snap.chest.x in 0f..stage.widthPx)
                assertTrue("Chest inside viewport Y for $breed at $tick", snap.chest.y in 0f..stage.floorYPx)
                if (snap.maxContactErrorPx > worstErr) {
                    worstErr = snap.maxContactErrorPx
                    worstState = snap.state
                }
            }

            val required = listOf(
                CatBehaviorState.WALK,
                CatBehaviorState.OBSERVE,
                CatBehaviorState.CROUCH_WIGGLE,
                CatBehaviorState.JUMP_ARC,
                CatBehaviorState.MANTLE_CLIMB,
                CatBehaviorState.EDGE_DANGLE,
                CatBehaviorState.LOAF_REST
            )
            required.forEach { expected ->
                assertTrue("Cat $breed 20s demo must visit $expected, visited=$visited", expected in visited)
            }
            assertTrue(
                "Cat $breed pinned paw/chest contact error must be <= ${tolPx}px (2dp), actual=${worstErr}px in $worstState",
                worstErr <= tolPx
            )
        }
    }

    @Test
    fun testEdgeCasesNarrowHighAndEmptyWidgets() {
        val tuning = defaultCatTuning()
        val emptyStage = coverStage(emptyList())
        val hPx = tuning.effectiveHeightPx(emptyStage) // 204px
        val engine = CatCompanionEngine(CompanionCharacter.CAT_KOSHORT, 123L)

        // 1. Empty home -> stays safely grounded on floor
        assertFalse(engine.startDemo(emptyStage, tuning))
        repeat(120) { engine.step(CatCompanionEngine.FIXED_DT, emptyStage, tuning) }
        assertTrue(engine.snapshot().isGrounded)

        // 2. Too-narrow widget (< 0.85 * BODY_LENGTH_H) & too-high widget (headroom < 1.08H) rejected
        val narrow = WidgetSurface("narrow", WorldRect(350f, 1720f, 470f, 1960f), cornerRadiusPx = 24f)
        val clipTop = WidgetSurface("clip_top", WorldRect(250f, 220f, 820f, 480f), cornerRadiusPx = 24f)
        val stageInvalid = coverStage(listOf(narrow, clipTop))
        assertTrue(
            "Narrow and top-clipping widgets must be rejected",
            engine.planBestCatRoute(stageInvalid, hPx, tuning, stageInvalid.floorYPx, 540f, false).isEmpty()
        )

        // 3. High widget beyond single jump (> 2.45H = 500px) WITH valid intermediate stepping stone -> 2-hop route!
        val midStone = WidgetSurface("mid_stone", WorldRect(60f, 1640f, 480f, 1920f), cornerRadiusPx = 32f)
        val highTarget = WidgetSurface("high_target", WorldRect(520f, 1220f, 980f, 1480f), cornerRadiusPx = 32f)
        val multiHopStage = coverStage(listOf(midStone, highTarget))
        val blackEngine = CatCompanionEngine(CompanionCharacter.CAT_BLACK, 55L)
        val route = blackEngine.planBestCatRoute(multiHopStage, hPx, tuning, multiHopStage.floorYPx, 200f, false)
        assertTrue("Multi-hop planner must find a valid route", route.isNotEmpty())
        assertTrue("High-preferring Black cat should plan 2-hop route via stepping stone", route.size == 2)
        assertEquals("mid_stone", route[0].widgetId)
        assertEquals("high_target", route[1].widgetId)
    }

    @Test
    fun testWidgetDeletedMidClimbFallsSafely() {
        val tuning = defaultCatTuning()
        val card = WidgetSurface("climb_card", WorldRect(360f, 1620f, 900f, 1960f), cornerRadiusPx = 36f)
        val stageWithCard = coverStage(listOf(card))
        val engine = CatCompanionEngine(CompanionCharacter.CAT_CHEESE, 77L)
        engine.ensureInitialized(stageWithCard, tuning)

        engine.forceBehavior(CatBehaviorState.MANTLE_CLIMB, stageWithCard, tuning)
        repeat(15) { engine.step(CatCompanionEngine.FIXED_DT, stageWithCard, tuning) }
        assertEquals(CatBehaviorState.MANTLE_CLIMB, engine.snapshot().state)

        // Delete widget mid-climb -> must enter FALL_RECOVER and land cleanly on floor
        val stageDeleted = coverStage(emptyList())
        val afterDelete = engine.step(CatCompanionEngine.FIXED_DT, stageDeleted, tuning)
        assertEquals(CatBehaviorState.FALL_RECOVER, afterDelete.state)

        repeat(180) { engine.step(CatCompanionEngine.FIXED_DT, stageDeleted, tuning) }
        val landed = engine.snapshot()
        assertTrue("Cat must recover and land on floor", landed.isGrounded)
        assertEquals(
            stageDeleted.floorYPx,
            CatRigSpec.standingSoleYFromChest(landed.chest.y, landed.heightPx),
            2.5f
        )
    }

    @Test
    fun testFoldUnfoldDuringLoafRestPreservesWidgetRelativePos() {
        val tuning = defaultCatTuning()
        val coverCard = WidgetSurface("loaf_card", WorldRect(240f, 1600f, 840f, 1920f), cornerRadiusPx = 36f)
        val coverSt = coverStage(listOf(coverCard))
        val engine = CatCompanionEngine(CompanionCharacter.CAT_BLACK, 88L)
        engine.ensureInitialized(coverSt, tuning)

        engine.forceBehavior(CatBehaviorState.LOAF_REST, coverSt, tuning)
        repeat(20) { engine.step(CatCompanionEngine.FIXED_DT, coverSt, tuning) }
        val beforeSnap = engine.snapshot()
        assertEquals(CatBehaviorState.LOAF_REST, beforeSnap.state)
        assertEquals("loaf_card", beforeSnap.supportWidgetId)
        val relBefore = beforeSnap.supportRelativeX

        // Unfold Fold8 to wide inner screen: same widget ID shifts right & widens!
        val mainCard = WidgetSurface("loaf_card", WorldRect(1120f, 1420f, 1980f, 1780f), cornerRadiusPx = 36f)
        val unfoldedSt = CompanionStage(
            widthPx = 2160f,
            heightPx = 1968f,
            density = 3.0f,
            safeTopPx = 100f,
            floorYPx = 1860f,
            widgets = listOf(mainCard)
        )
        repeat(15) { engine.step(CatCompanionEngine.FIXED_DT, unfoldedSt, tuning) }
        val afterSnap = engine.snapshot()
        assertEquals("Cat should remain peacefully in LOAF_REST on same widget after unfold", CatBehaviorState.LOAF_REST, afterSnap.state)
        assertEquals("loaf_card", afterSnap.supportWidgetId)
        assertEquals(relBefore, afterSnap.supportRelativeX, 0.05f)
        assertEquals(mainCard.physicalRect.top, afterSnap.chestContact.y, 1.5f)
        assertTrue("Cat chest must move cleanly onto unfolded widget X", afterSnap.chest.x in mainCard.physicalRect.left..mainCard.physicalRect.right)
    }

    @Test
    fun testCatOutfitSwapPreservesPawAnchorsAndPassivePointerOnlyMovesEarsEyes() {
        val hPx = 204f
        val baseline = CatRigSpec.pawPadOffsetFromChestPx(CompanionOutfit.NATURAL, hPx)
        listOf(
            CompanionOutfit.NATURAL,
            CompanionOutfit.CLASSIC_SUIT,
            CompanionOutfit.CHIC_HOODIE,
            CompanionOutfit.WARM_OUTING
        ).forEach { outfit ->
            assertEquals("Cat outfit $outfit must preserve identical paw pad height", baseline, CatRigSpec.pawPadOffsetFromChestPx(outfit, hPx), 0.0001f)
        }

        // Passive pointer moves only ears/eyes without changing grounded position or triggering click!
        val tuning = defaultCatTuning()
        val stage = coverStage(emptyList())
        val engine = CatCompanionEngine(CompanionCharacter.CAT_KOSHORT, 19L)
        engine.ensureInitialized(stage, tuning)
        val posBefore = engine.snapshot().chest
        engine.onPassivePointerEvent(posBefore + Vec2(160f, -80f), stage, tuning)
        repeat(20) { engine.step(CatCompanionEngine.FIXED_DT, stage, tuning) }
        val snap = engine.snapshot()
        assertNotNull(snap.gazeTarget)
        assertTrue("Right ear should swivel toward pointer on the right", snap.rightEarAngleDeg > 5f)
        assertEquals("Passive pointer must not move cat off its resting spot", posBefore.x, snap.chest.x, 1.0f)
    }
}
