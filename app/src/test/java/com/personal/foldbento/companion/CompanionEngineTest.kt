package com.personal.foldbento.companion

import com.personal.foldbento.model.CompanionOutfit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Automated JVM verification suite for CompanionEngine, CompanionGeometry, and CompanionRigSpec
 * covering every invariant in Antigravity_Launcher_Companion.md Section 7.
 */
class CompanionEngineTest {

    private fun foldCoverStage(widgets: List<WidgetSurface>): CompanionStage = CompanionStage(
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

    private fun defaultTuning(): CompanionTuning = CompanionTuning(heightDp = 80f)

    @Test
    fun testSafePathSelectionEdgeCases() {
        val tuning = defaultTuning()
        val emptyStage = foldCoverStage(emptyList())
        val hPx = tuning.effectiveHeightPx(emptyStage) // 240px

        // 1. No widgets -> no climb candidates, demo stays safely grounded
        assertTrue(CompanionGeometry.findClimbCandidates(emptyStage, hPx, 540f, null).isEmpty())
        val engine = CompanionEngine(101L)
        assertFalse(engine.startDemo(emptyStage, tuning))
        repeat(120) { engine.step(CompanionEngine.FIXED_DT, emptyStage, tuning) }
        assertTrue(engine.snapshot().isGrounded)

        // 2. Insufficient top headroom (< 1.12H = 268.8px below safeTop=120 -> top < 388.8)
        val tooHighWidget = WidgetSurface(
            id = "too_high",
            rect = WorldRect(left = 40f, top = 260f, right = 420f, bottom = 520f),
            cornerRadiusPx = 36f
        )
        // 3. Sandwiched widget with narrow gaps (< 0.52H = 124.8px on BOTH sides)
        val leftBlocker = WidgetSurface(
            id = "left_blocker",
            rect = WorldRect(left = 20f, top = 1100f, right = 340f, bottom = 1520f),
            cornerRadiusPx = 24f
        )
        val sandwiched = WidgetSurface(
            id = "sandwiched",
            rect = WorldRect(left = 400f, top = 1100f, right = 700f, bottom = 1520f),
            cornerRadiusPx = 24f
        )
        val rightBlocker = WidgetSurface(
            id = "right_blocker",
            rect = WorldRect(left = 760f, top = 1100f, right = 1060f, bottom = 1520f),
            cornerRadiusPx = 24f
        )
        // 4. Transparent / excluded widget
        val excludedWidget = WidgetSurface(
            id = "excluded_transparent",
            rect = WorldRect(left = 260f, top = 1540f, right = 820f, bottom = 1760f),
            cornerRadiusPx = 36f,
            excluded = true
        )
        // 5. Valid low widget (with >= 1.12H headroom below sandwiched.bottom=1520) & valid higher widget (unblocked headroom)
        val validLow = WidgetSurface(
            id = "valid_low",
            rect = WorldRect(left = 300f, top = 1810f, right = 780f, bottom = 2000f),
            cornerRadiusPx = 42f
        )
        val validHigh = WidgetSurface(
            id = "valid_high",
            rect = WorldRect(left = 500f, top = 660f, right = 940f, bottom = 980f),
            cornerRadiusPx = 42f
        )

        val stage = foldCoverStage(
            listOf(tooHighWidget, leftBlocker, sandwiched, rightBlocker, excludedWidget, validLow, validHigh)
        )
        val candidates = CompanionGeometry.findClimbCandidates(stage, hPx, 200f, null)
        val ids = candidates.map { it.widgetId }.toSet()

        assertFalse("Widget without headroom must be rejected", "too_high" in ids)
        assertFalse("Sandwiched widget with narrow gaps must be rejected", "sandwiched" in ids)
        assertFalse("Excluded transparent widget must be rejected", "excluded_transparent" in ids)
        assertTrue("Valid low widget must be accepted", "valid_low" in ids)
        assertTrue("Valid high widget must be accepted", "valid_high" in ids)

        // Verify seatX is safely inset inside rounded corners
        candidates.forEach { c ->
            assertTrue(c.seatX >= c.validSeatMinX - 0.1f)
            assertTrue(c.seatX <= c.validSeatMaxX + 0.1f)
        }
    }

    @Test
    fun testTwentySecondDemoContactAccuracyAndStates() {
        val tuning = defaultTuning()
        val targetCard = WidgetSurface(
            id = "demo_card",
            rect = WorldRect(left = 360f, top = 1500f, right = 940f, bottom = 1920f),
            cornerRadiusPx = 48f
        )
        val stage = foldCoverStage(listOf(targetCard))
        val engine = CompanionEngine(20261229L)
        val started = engine.startDemo(stage, tuning, demoSeed = 20261229L)
        assertTrue("20s Demo should find target widget", started)

        val visitedStates = mutableSetOf<CompanionBehaviorState>()
        var worstContactErrPx = 0f
        var worstContactState: CompanionBehaviorState? = null
        var worstSeatGapPx = 0f
        val tolerancePx = tuning.contactErrorToleranceDp * stage.density // 2dp * 3 = 6px

        // Run 20.0 seconds (1200 fixed ticks at 1/60s)
        repeat(1200) { tick ->
            val snap = engine.step(CompanionEngine.FIXED_DT, stage, tuning)
            visitedStates += snap.state

            assertFalse("Pelvis X must be finite at tick $tick", snap.pelvis.x.isNaN() || snap.pelvis.x.isInfinite())
            assertFalse("Pelvis Y must be finite at tick $tick", snap.pelvis.y.isNaN() || snap.pelvis.y.isInfinite())
            assertTrue(
                "Pelvis must remain inside horizontal screen bounds at tick $tick (${snap.pelvis.x})",
                snap.pelvis.x in 0f..stage.widthPx
            )
            assertTrue(
                "Pelvis must remain inside vertical screen bounds at tick $tick (${snap.pelvis.y})",
                snap.pelvis.y in 0f..stage.floorYPx
            )

            if (snap.maxContactErrorPx > worstContactErrPx) {
                worstContactErrPx = snap.maxContactErrorPx
                worstContactState = snap.state
            }
            if (snap.state == CompanionBehaviorState.SIT_PERCH || snap.state == CompanionBehaviorState.DOZE_REST) {
                val seatGap = abs(CompanionRigSpec.seatedHipContactY(snap.pelvis.y, snap.heightPx) - targetCard.physicalRect.top)
                if (seatGap > worstSeatGapPx) worstSeatGapPx = seatGap
            }
        }

        val expectedSequence = listOf(
            CompanionBehaviorState.OBSERVE,
            CompanionBehaviorState.APPROACH,
            CompanionBehaviorState.CROUCH,
            CompanionBehaviorState.JUMP_TO_WALL,
            CompanionBehaviorState.CLIMB_SIDE,
            CompanionBehaviorState.HANG_EDGE,
            CompanionBehaviorState.MANTLE_UP,
            CompanionBehaviorState.TURN_FRONT,
            CompanionBehaviorState.SIT_PERCH,
            CompanionBehaviorState.DOZE_REST
        )
        expectedSequence.forEach { expected ->
            assertTrue("20s Demo should visit $expected, visited=$visitedStates", expected in visitedStates)
        }

        assertTrue(
            "Pinned hand/foot/seat contact error must stay <= ${tolerancePx}px (2dp), actual=${worstContactErrPx}px in $worstContactState",
            worstContactErrPx <= tolerancePx
        )
        assertTrue(
            "Seated hip contact gap must be <= 1dp (3px), actual=${worstSeatGapPx}px",
            worstSeatGapPx <= 1.0f * stage.density
        )
    }

    @Test
    fun testDynamicWidgetDeletionAndFoldResizeSafety() {
        val tuning = defaultTuning()
        val widget = WidgetSurface(
            id = "removable_card",
            rect = WorldRect(left = 360f, top = 1480f, right = 900f, bottom = 1900f),
            cornerRadiusPx = 42f
        )
        val stageWithWidget = foldCoverStage(listOf(widget))
        val engine = CompanionEngine(77L)
        engine.ensureInitialized(stageWithWidget, tuning)

        // Scenario A: Widget deleted mid-climb -> must release, fall cleanly, and land on floor
        engine.forceBehavior(CompanionBehaviorState.CLIMB_SIDE, stageWithWidget, tuning)
        repeat(15) { engine.step(CompanionEngine.FIXED_DT, stageWithWidget, tuning) }
        assertEquals(CompanionBehaviorState.CLIMB_SIDE, engine.snapshot().state)

        val stageDeleted = foldCoverStage(emptyList())
        val afterDeleteSnap = engine.step(CompanionEngine.FIXED_DT, stageDeleted, tuning)
        assertEquals(CompanionBehaviorState.FALL_RECOVER, afterDeleteSnap.state)

        repeat(180) { engine.step(CompanionEngine.FIXED_DT, stageDeleted, tuning) }
        val landedSnap = engine.snapshot()
        assertTrue("Character must recover and stand on floor after widget deletion", landedSnap.isGrounded)
        assertEquals(
            stageDeleted.floorYPx,
            CompanionRigSpec.standingFootSoleY(landedSnap.pelvis.y, landedSnap.heightPx),
            2.0f
        )

        // Scenario B: Fold/Unfold screen resize while sitting on wide inner display -> narrow cover display
        val wideWidget = WidgetSurface(
            id = "fold_card",
            rect = WorldRect(left = 1400f, top = 1300f, right = 1960f, bottom = 1740f),
            cornerRadiusPx = 42f
        )
        val unfoldedStage = CompanionStage(
            widthPx = 2160f,
            heightPx = 1968f,
            density = 3.0f,
            safeTopPx = 100f,
            floorYPx = 1860f,
            widgets = listOf(wideWidget)
        )
        engine.forceBehavior(CompanionBehaviorState.SIT_PERCH, unfoldedStage, tuning)
        repeat(10) { engine.step(CompanionEngine.FIXED_DT, unfoldedStage, tuning) }
        assertEquals(CompanionBehaviorState.SIT_PERCH, engine.snapshot().state)

        // Fold closed to narrow cover screen where wideWidget shifts far left
        val foldedStage = foldCoverStage(
            listOf(
                WidgetSurface(
                    id = "fold_card",
                    rect = WorldRect(left = 180f, top = 1300f, right = 740f, bottom = 1740f),
                    cornerRadiusPx = 42f
                )
            )
        )
        repeat(180) { engine.step(CompanionEngine.FIXED_DT, foldedStage, tuning) }
        val foldedSnap = engine.snapshot()
        assertTrue("Must remain strictly inside cover screen after fold", foldedSnap.pelvis.x in 0f..foldedStage.widthPx)
        assertTrue("Must land cleanly after fold jump", foldedSnap.isGrounded)
    }

    @Test
    fun testOutfitSwapMaintainsIdenticalContacts() {
        val hPx = 240f
        val baseline = CompanionRigSpec.soleOffsetFromPelvisPx(CompanionOutfit.NATURAL, hPx)
        CompanionOutfit.entries.forEach { outfit ->
            val offset = CompanionRigSpec.soleOffsetFromPelvisPx(outfit, hPx)
            assertEquals("Outfit $outfit must share identical foot sole anchor", baseline, offset, 0.0001f)
        }
    }

    @Test
    fun testSweptLandingPreventsThinLedgeTunneling() {
        val thinLedge = WidgetSurface(
            id = "thin_card",
            rect = WorldRect(left = 200f, top = 1600f, right = 800f, bottom = 1640f),
            cornerRadiusPx = 18f
        )
        val stage = foldCoverStage(listOf(thinLedge))
        val hPx = 240f

        // High-speed single tick jumping from Y=1580 to Y=1680 (skipping past top=1600)
        val hit = CompanionGeometry.findSweptLandingLedge(
            prevSoleY = 1580f,
            currSoleY = 1680f,
            pelvisX = 500f,
            hPx = hPx,
            stage = stage
        )
        assertNotNull("Swept landing check must catch thin ledge without tunneling", hit)
        assertEquals("thin_card", hit?.id)

        // Ignored widget ID must be skipped
        val ignoredHit = CompanionGeometry.findSweptLandingLedge(
            prevSoleY = 1580f,
            currSoleY = 1680f,
            pelvisX = 500f,
            hPx = hPx,
            stage = stage,
            ignoreWidgetId = "thin_card"
        )
        assertNull(ignoredHit)
    }

    @Test
    fun testPassivePointerTracksGazeAndDodgesPolitely() {
        val tuning = defaultTuning()
        val stage = foldCoverStage(emptyList())
        val engine = CompanionEngine(99L)
        engine.ensureInitialized(stage, tuning)
        val startPelvis = engine.snapshot().pelvis

        // Tap directly over resting character -> politely steps aside without consuming touches
        engine.onPassivePointerEvent(startPelvis, isTapDown = true, stage = stage, tuning = tuning)
        val snap = engine.step(CompanionEngine.FIXED_DT, stage, tuning)
        assertEquals(CompanionBehaviorState.DODGE_ASIDE, snap.state)
        assertNotNull(snap.gazeTarget)
    }

    @Test
    fun testRobotFrontViewArmsBendOutwardAndStayVisible() {
        val tuning = defaultTuning()
        val card = WidgetSurface("front_card", WorldRect(300f, 1500f, 840f, 1920f), cornerRadiusPx = 36f)
        val stage = foldCoverStage(listOf(card))
        val engine = CompanionEngine(12L)
        engine.ensureInitialized(stage, tuning)

        // In FRONT OBSERVE (hands in pockets), left elbow MUST bow outward left (< root.x) and right elbow outward right (> root.x)!
        val obs = engine.step(CompanionEngine.FIXED_DT, stage, tuning)
        assertEquals(FacingView.FRONT, obs.facingView)
        assertTrue("Left elbow must bend OUTWARD left in OBSERVE (${obs.leftArm.mid.x} < ${obs.leftArm.root.x})", obs.leftArm.mid.x < obs.leftArm.root.x)
        assertTrue("Right elbow must bend OUTWARD right in OBSERVE (${obs.rightArm.mid.x} > ${obs.rightArm.root.x})", obs.rightArm.mid.x > obs.rightArm.root.x)

        // In FRONT SIT_PERCH, both elbows and hands MUST sit visibly outside the torso!
        engine.forceBehavior(CompanionBehaviorState.SIT_PERCH, stage, tuning)
        val sit = engine.step(CompanionEngine.FIXED_DT, stage, tuning)
        assertTrue("Left elbow must bend OUTWARD left in SIT_PERCH", sit.leftArm.mid.x < sit.leftArm.root.x)
        assertTrue("Right elbow must bend OUTWARD right in SIT_PERCH", sit.rightArm.mid.x > sit.rightArm.root.x)
        assertTrue("Seated hand contact error must remain <= 2dp", sit.maxContactErrorPx <= 2.0f * stage.density)
    }
}
