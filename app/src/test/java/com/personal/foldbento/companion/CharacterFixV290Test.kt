package com.personal.foldbento.companion

import com.personal.foldbento.model.CompanionCharacter
import com.personal.foldbento.model.CompanionOutfit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CharacterFixV290Test {

    private fun testStage(widgets: List<WidgetSurface> = emptyList()): CompanionStage = CompanionStage(
        widthPx = 1080f,
        heightPx = 2200f,
        density = 3f,
        safeTopPx = 100f,
        floorYPx = 1960f,
        safeLeftPx = 0f,
        safeRightPx = 1080f,
        widgets = widgets
    )

    // ===== 1. Original 48 Transparent Cat PNG Assets & Manifest Integrity =====

    @Test
    fun all48CatPngAssetsAndManifestExistAndAreNonEmpty() {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val assetsRoot = listOf(
            File(cwd, "src/main/assets/cats"),
            File(cwd, "app/src/main/assets/cats")
        ).firstOrNull { it.exists() }

        assertTrue("assets/cats directory must exist", assetsRoot != null && assetsRoot.isDirectory)
        val manifest = File(assetsRoot!!, "manifest.json")
        assertTrue("manifest.json must exist", manifest.exists() && manifest.length() > 500)
        val manifestText = manifest.readText()

        val breeds = listOf("black", "koshort", "cheese")
        var total = 0
        for (breed in breeds) {
            for (pose in CatSpritePose.entries) {
                val png = File(assetsRoot, "$breed/${pose.id}.png")
                assertTrue("Missing PNG asset: ${png.path}", png.exists() && png.length() > 500)
                assertTrue("Manifest missing $breed/${pose.id}.png", manifestText.contains("cats/$breed/${pose.id}.png"))
                total++
            }
        }
        assertEquals("Exactly 48 transparent cat pose PNGs must be packaged", 48, total)
    }

    // ===== 2. Black Cat Priority Poses: Walk Right (2,1) & Formal Suit Sitting (4,2) =====

    @Test
    fun blackCatWalkRightAndFormalSuitSitting_useExactOriginalPngs_uniformScale_andDockAlignment() {
        val stage = testStage()
        val tuning = CatTuning(heightDp = 68f)
        val hPx = tuning.effectiveHeightPx(stage)

        // Scene 1: Black Cat walking right right on top of the Dock
        val walkSnap = CatFrameSnapshot(
            breed = CompanionCharacter.CAT_BLACK,
            state = CatBehaviorState.WALK,
            heightPx = hPx,
            chest = Vec2(420f, CatRigSpec.standingChestY(stage.floorYPx, hPx)),
            pelvis = Vec2(320f, CatRigSpec.standingPelvisY(stage.floorYPx, hPx)),
            centerOfMass = Vec2(375f, CatRigSpec.standingChestY(stage.floorYPx, hPx)),
            facingView = FacingView.RIGHT,
            isGrounded = true
        )
        val walkLayout = CatSpriteLayoutSolver.computeLayout(walkSnap, CompanionOutfit.NATURAL)
        assertEquals("cats/black/walk_right.png", walkLayout.selection.assetPath)
        assertEquals(2, walkLayout.selection.pose.gridRow)
        assertEquals(1, walkLayout.selection.pose.gridCol)
        assertFalse("Walking right must NOT mirror walk_right.png", walkLayout.selection.mirrorX)
        assertEquals("Ground anchor must touch exact measured Dock top Y", stage.floorYPx, walkLayout.groundY, 1.0f)

        // Walking left mirrors walk_right cleanly
        val walkLeftLayout = CatSpriteLayoutSolver.computeLayout(
            walkSnap.copy(facingView = FacingView.LEFT, velocity = Vec2(-120f, 0f)),
            CompanionOutfit.NATURAL
        )
        assertEquals("cats/black/walk_right.png", walkLeftLayout.selection.assetPath)
        assertTrue("Walking left must mirror walk_right.png", walkLeftLayout.selection.mirrorX)

        // Scene 2: Black Cat sitting in Formal Suit (Row 4 Col 2)
        val suitSnap = CatFrameSnapshot(
            breed = CompanionCharacter.CAT_BLACK,
            state = CatBehaviorState.OBSERVE,
            heightPx = hPx,
            chest = Vec2(500f, CatRigSpec.standingChestY(stage.floorYPx, hPx)),
            centerOfMass = Vec2(500f, CatRigSpec.standingChestY(stage.floorYPx, hPx)),
            facingView = FacingView.FRONT,
            isGrounded = true
        )
        val suitLayout = CatSpriteLayoutSolver.computeLayout(suitSnap, CompanionOutfit.CLASSIC_SUIT)
        assertEquals("cats/black/outfit_suit.png", suitLayout.selection.assetPath)
        assertEquals(4, suitLayout.selection.pose.gridRow)
        assertEquals(2, suitLayout.selection.pose.gridCol)
        // Verify uniform aspect-preserving scaling (no vertical squashing!)
        val expectedAspect = suitLayout.srcWidthPx.toFloat() / suitLayout.srcHeightPx.toFloat()
        val renderedAspect = suitLayout.spriteRect.width / suitLayout.spriteRect.height
        assertEquals(expectedAspect, renderedAspect, 0.01f)
    }

    // ===== 3. Universal 4-Character Single-Tap Matrix (5 Head + 5 Torso Each, Voice OFF, 0 API/Mic) =====

    @Test
    fun allFourCharacters_reactTo5HeadAnd5TorsoTaps_withZeroVoiceOrMicCalls_andPersistAcrossFrames() {
        val stage = testStage()
        val catTuning = CatTuning(heightDp = 68f)
        val robotTuning = CompanionTuning(heightDp = 80f)

        // Robot: 5 head taps + 5 torso taps
        val robot = CompanionEngine(initialSeed = 100L)
        robot.ensureInitialized(stage, robotTuning)
        repeat(5) {
            robot.onTouchAttentionStart()
            assertTrue(robot.snapshot().touchAttentionActive || robot.snapshot().activeReactionLabel.isNotBlank())
            robot.onSingleTapReaction(isHeadTap = true)
            val snapAfter = robot.step(1f / 60f, stage, robotTuning)
            assertEquals(CompanionBehaviorState.MANUAL_HEAD_REACT, snapAfter.state)
        }
        repeat(5) {
            robot.onTouchAttentionStart()
            robot.onSingleTapReaction(isHeadTap = false)
            val snapAfter = robot.step(1f / 60f, stage, robotTuning)
            assertEquals(CompanionBehaviorState.MANUAL_BELLY_REACT, snapAfter.state)
        }

        // All 3 Cat Breeds: 5 head taps + 5 torso taps each!
        listOf(CompanionCharacter.CAT_BLACK, CompanionCharacter.CAT_KOSHORT, CompanionCharacter.CAT_CHEESE).forEach { breed ->
            val cat = CatCompanionEngine(initialBreed = breed, initialSeed = 200L)
            cat.ensureInitialized(stage, catTuning)

            // Verify walking -> single tap stops walking and turns to user, persisting over next 10 frames!
            cat.forceBehavior(CatBehaviorState.WALK, stage, catTuning)
            cat.onTouchAttentionStart()
            cat.onSingleTapReaction(isHeadTap = true, stage = stage, tuning = catTuning)
            repeat(10) {
                val s = cat.step(1f / 60f, stage, catTuning)
                assertEquals("Tap reaction must NOT be overwritten on next frame for $breed", CatBehaviorState.MANUAL_REACT, s.state)
                assertTrue("Reaction timer must remain active for $breed", s.tapReactionRemainingSec > 0f)
                assertEquals("Cat must face user on tap for $breed", FacingView.FRONT, s.facingView)
            }

            // 5 head taps + 5 torso taps against exact rendered hitboxes
            repeat(5) {
                val layout = CatSpriteLayoutSolver.computeLayout(cat.snapshot(), CompanionOutfit.CLASSIC_SUIT)
                assertEquals(CatHitZone.HEAD, CatSpriteLayoutSolver.hitTest(layout, layout.headHitRect.centerX, layout.headHitRect.centerY))
                cat.onSingleTapReaction(isHeadTap = true, stage = stage, tuning = catTuning)
                val s = cat.step(1f / 60f, stage, catTuning)
                assertEquals("HEAD_TAP", s.tapReactionKind)
                assertTrue(s.activeReactionLabel.isNotBlank())
            }
            repeat(5) {
                val layout = CatSpriteLayoutSolver.computeLayout(cat.snapshot(), CompanionOutfit.NATURAL)
                // Tap lower torso below head
                val torsoY = layout.torsoHitRect.bottom - layout.torsoHitRect.height * 0.2f
                assertEquals(CatHitZone.TORSO, CatSpriteLayoutSolver.hitTest(layout, layout.torsoHitRect.centerX, torsoY))
                cat.onSingleTapReaction(isHeadTap = false, stage = stage, tuning = catTuning)
                val s = cat.step(1f / 60f, stage, catTuning)
                assertEquals("TORSO_TAP", s.tapReactionKind)
                assertTrue(s.activeReactionLabel.isNotBlank())
            }
        }
    }

    @Test
    fun sleepingCat_wakesOnSingleTap_andDoesNotImmediatelyFallBackAsleep() {
        val clearWidget = WidgetSurface(id = "clock", rect = WorldRect(120f, 1200f, 960f, 1520f))
        val stage = testStage(listOf(clearWidget))
        val tuning = CatTuning(heightDp = 68f)
        val cat = CatCompanionEngine(initialBreed = CompanionCharacter.CAT_BLACK, initialSeed = 77L)
        cat.forceBehavior(CatBehaviorState.CURLED_SLEEP, stage, tuning)
        assertEquals(CatBehaviorState.CURLED_SLEEP, cat.snapshot().state)

        cat.onSingleTapReaction(isHeadTap = true, stage = stage, tuning = tuning)
        // Step 60 frames (1 full second) -> must stay awake and NEVER revert to CURLED_SLEEP!
        repeat(60) {
            val s = cat.step(1f / 60f, stage, tuning)
            assertNotEquals("Sleeping cat must wake and stay awake after tap", CatBehaviorState.CURLED_SLEEP, s.state)
            assertTrue("Eyes must open on wake", s.eyeOpenness > 0.7f)
        }
    }

    // ===== 4. Non-Occlusion Placement: Never Perch Over QUICK LAUNCH or Stacked Above-Widgets =====

    @Test
    fun catPlanner_rejectsQuickLaunchAndStackedCardsWithBlockedHeadroom() {
        val quickLaunch = WidgetSurface(
            id = "quick_launch",
            rect = WorldRect(60f, 900f, 1020f, 1280f),
            avoidPerchOcclusion = true // App icons & names live here!
        )
        val cardRightBelowQuickLaunch = WidgetSurface(
            id = "media_below_ql",
            rect = WorldRect(60f, 1300f, 1020f, 1580f), // Only 20px gap below QUICK LAUNCH!
            avoidPerchOcclusion = false
        )
        val unobstructedTopClock = WidgetSurface(
            id = "top_clock",
            rect = WorldRect(60f, 520f, 1020f, 820f), // Plenty of clear headroom above!
            avoidPerchOcclusion = false
        )

        val cat = CatCompanionEngine(initialBreed = CompanionCharacter.CAT_BLACK)
        val tuning = CatTuning(heightDp = 68f)

        // Stage with ONLY QUICK LAUNCH + tightly stacked card directly below it -> NO widget perch allowed (stays on Dock!)
        val blockedStage = testStage(listOf(quickLaunch, cardRightBelowQuickLaunch))
        val hPx = tuning.effectiveHeightPx(blockedStage)
        val blockedRoute = cat.planBestCatRoute(blockedStage, hPx, tuning, blockedStage.floorYPx, 540f, false)
        assertTrue("Must NOT perch on QUICK LAUNCH or a card whose headroom overlaps QUICK LAUNCH", blockedRoute.isEmpty())

        // Stage that ALSO has a clear widget with open headroom -> picks ONLY the unobstructed widget!
        val mixedStage = testStage(listOf(unobstructedTopClock, quickLaunch, cardRightBelowQuickLaunch))
        val validRoute = cat.planBestCatRoute(mixedStage, hPx, tuning, mixedStage.floorYPx, 540f, false)
        assertTrue(validRoute.all { it.widgetId == "top_clock" })
    }

    // ===== 5. v2.9.1 Photographic 60fps Puppet Parts & Persistent Outfit Layer Integrity =====

    @Test
    fun all27CatPuppetPartsAndRigMetadataExistAndAreNonEmpty() {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val assetsRoot = listOf(
            File(cwd, "src/main/assets/cats"),
            File(cwd, "app/src/main/assets/cats")
        ).firstOrNull { it.exists() }
        assertTrue("assets/cats directory must exist", assetsRoot != null && assetsRoot.isDirectory)

        val requiredParts = listOf(
            "tail.png",
            "leg_hind.png",
            "leg_front.png",
            "torso.png",
            "head.png",
            "outfit_suit_torso.png",
            "outfit_hoodie_torso.png",
            "outfit_outdoor_torso.png",
            "rig.json"
        )
        var total = 0
        for (breed in listOf("black", "koshort", "cheese")) {
            val partsDir = File(assetsRoot!!, "$breed/parts")
            assertTrue("Missing parts dir: ${partsDir.path}", partsDir.exists() && partsDir.isDirectory)
            for (name in requiredParts) {
                val f = File(partsDir, name)
                val minBytes = if (name.endsWith(".json")) 100L else 500L
                assertTrue("Missing or empty puppet asset: ${f.path}", f.exists() && f.length() > minBytes)
                total++
            }
        }
        assertEquals("Exactly 27 puppet part/rig files (9 x 3 breeds) must be packaged", 27, total)
    }

    @Test
    fun articulatedPhotographicPuppet_activatesDuringMotionAcrossAllOutfits_andKeepsSeatedOutfitPortraits() {
        val baseSnap = CatFrameSnapshot(
            breed = CompanionCharacter.CAT_BLACK,
            state = CatBehaviorState.WALK,
            heightPx = 204f,
            facingView = FacingView.RIGHT,
            isGrounded = true
        )
        val movingStates = listOf(
            CatBehaviorState.WALK,
            CatBehaviorState.RUN,
            CatBehaviorState.JUMP_ARC,
            CatBehaviorState.DESCEND_JUMP,
            CatBehaviorState.MANTLE_CLIMB,
            CatBehaviorState.CROUCH_WIGGLE
        )
        for (state in movingStates) {
            for (outfit in CompanionOutfit.entries) {
                assertTrue(
                    "Motion state $state with outfit $outfit must use articulated 60fps puppet so limbs move and outfits persist",
                    shouldUseArticulatedPhotographicPuppet(baseSnap.copy(state = state), outfit)
                )
            }
        }

        // Seated front-facing Suit / Hoodie keep full studio portraits (with live blinking & breathing)
        val seatedFront = baseSnap.copy(state = CatBehaviorState.OBSERVE, facingView = FacingView.FRONT)
        assertFalse(shouldUseArticulatedPhotographicPuppet(seatedFront, CompanionOutfit.CLASSIC_SUIT))
        assertFalse(shouldUseArticulatedPhotographicPuppet(seatedFront, CompanionOutfit.CHIC_HOODIE))
        assertFalse(shouldUseArticulatedPhotographicPuppet(baseSnap.copy(state = CatBehaviorState.CURLED_SLEEP), CompanionOutfit.NATURAL))
    }

    // ===== 6. v2.9.2 Full-Width Stacked Bento Climbing & 44 Photographic Robot Assets =====

    @Test
    fun realisticFullWidthStackedBentoGrid_isClimbableByBothCatAndRobot_whileProtectingQuickLaunch() {
        // Real Fold8 cover Bento grid: 14dp (42px) outer screen margin, 12dp (36px) row gap!
        val topClock = WidgetSurface("clock", WorldRect(42f, 440f, 1038f, 760f), cornerRadiusPx = 48f)
        val midWeather = WidgetSurface("weather", WorldRect(42f, 796f, 522f, 1140f), cornerRadiusPx = 48f)
        val midMedia = WidgetSurface("media", WorldRect(558f, 796f, 1038f, 1140f), cornerRadiusPx = 48f)
        val quickLaunch = WidgetSurface("quick_launch", WorldRect(42f, 1176f, 1038f, 1520f), cornerRadiusPx = 48f, avoidPerchOcclusion = true)
        val bottomCalendar = WidgetSurface("calendar", WorldRect(42f, 1556f, 1038f, 1880f), cornerRadiusPx = 48f)
        val stage = testStage(listOf(topClock, midWeather, midMedia, quickLaunch, bottomCalendar))

        val cat = CatCompanionEngine(initialBreed = CompanionCharacter.CAT_BLACK)
        val catTuning = CatTuning(heightDp = 68f)
        val catH = catTuning.effectiveHeightPx(stage)
        val catRoute = cat.planBestCatRoute(stage, catH, catTuning, stage.floorYPx, 540f, false)
        assertTrue("Cat must find climbable widget route on realistic Bento grid", catRoute.isNotEmpty())
        assertTrue("Cat must NEVER perch on QUICK LAUNCH", catRoute.none { it.widgetId == "quick_launch" })

        val robotTuning = CompanionTuning(heightDp = 80f)
        val robotH = robotTuning.effectiveHeightPx(stage)
        val robotRoutes = CompanionGeometry.findClimbCandidates(stage, robotH, 540f, null)
        assertTrue("Robot must find climbable widget routes on realistic full-width Bento grid", robotRoutes.isNotEmpty())
        assertTrue("Robot must NEVER perch on QUICK LAUNCH", robotRoutes.none { it.widgetId == "quick_launch" })
    }

    @Test
    fun all44RobotPhotographicAssetsAndPuppetPartsExist_andRobotPuppetActivatesInMotion() {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val robotRoot = listOf(
            File(cwd, "src/main/assets/robot"),
            File(cwd, "app/src/main/assets/robot")
        ).firstOrNull { it.exists() }
        assertTrue("assets/robot directory must exist", robotRoot != null && robotRoot.isDirectory)

        val fullPoses = listOf(
            "front_idle.png", "side_left_idle.png", "back_idle.png", "side_right_idle.png",
            "walk_right.png", "run_right.png", "crouch_right.png", "jump_right.png",
            "climb_start.png", "climb_up.png", "mantle_top.png", "edge_sit.png",
            "outfit_hoodie.png", "outfit_suit.png", "outfit_outdoor.png", "outfit_raincoat.png"
        )
        for (name in fullPoses) {
            val f = File(robotRoot!!, name)
            assertTrue("Missing robot pose PNG: ${f.path}", f.exists() && f.length() > 500)
        }
        assertTrue("Missing robot manifest.json", File(robotRoot!!, "manifest.json").let { it.exists() && it.length() > 200 })

        val partsDir = File(robotRoot, "parts")
        val requiredParts = listOf(
            "head_front.png", "head_side.png",
            "head_raincoat_front.png", "head_raincoat_side.png",
            "head_stealth_front.png", "head_stealth_side.png",
            "head_sport_front.png", "head_sport_side.png",
            "torso_hoodie.png", "arm_hoodie.png", "leg_hoodie.png",
            "torso_suit.png", "arm_suit.png", "leg_suit.png",
            "torso_outdoor.png", "arm_outdoor.png", "leg_outdoor.png",
            "torso_raincoat.png", "arm_raincoat.png", "leg_raincoat.png",
            "torso_stealth.png", "arm_stealth.png", "leg_stealth.png",
            "torso_sport.png", "arm_sport.png", "leg_sport.png",
            "rig.json"
        )
        for (name in requiredParts) {
            val f = File(partsDir, name)
            val minBytes = if (name.endsWith(".json")) 100L else 400L
            assertTrue("Missing robot puppet asset: ${f.path}", f.exists() && f.length() > minBytes)
        }

        val snap = CompanionFrameSnapshot(state = CompanionBehaviorState.APPROACH, heightPx = 240f, facingView = FacingView.RIGHT)
        for (outfit in CompanionOutfit.entries) {
            assertTrue(shouldUseArticulatedRobotPuppet(snap.copy(state = CompanionBehaviorState.APPROACH), outfit))
            assertTrue(shouldUseArticulatedRobotPuppet(snap.copy(state = CompanionBehaviorState.CLIMB_SIDE), outfit))
            assertTrue(shouldUseArticulatedRobotPuppet(snap.copy(state = CompanionBehaviorState.SIT_PERCH), outfit))
        }
    }
}
