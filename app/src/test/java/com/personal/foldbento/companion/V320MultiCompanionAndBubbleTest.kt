package com.personal.foldbento.companion

import com.personal.foldbento.model.CompanionCharacter
import com.personal.foldbento.model.LauncherState
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V320MultiCompanionAndBubbleTest {

    private fun overlapArea(a: WorldRect, b: WorldRect): Float {
        val ox = (minOf(a.right, b.right) - maxOf(a.left, b.left)).coerceAtLeast(0f)
        val oy = (minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)).coerceAtLeast(0f)
        return ox * oy
    }

    @Test
    fun voiceBubbleNeverOverlapsSpeakerAtFloorTopOrMiddleEvenWhenExpanded() {
        val safeLeft = 0f
        val safeRight = 1080f
        val minTopY = 120f
        val maxBottomY = 2040f
        val bubbleW = 740f
        val clearance = 54f
        val margin = 36f

        val scenarios = listOf(
            // (speakerRect, bubbleHeightPx, label)
            Triple(WorldRect(360f, 1780f, 560f, 2040f), 320f, "floor normal"),
            Triple(WorldRect(360f, 1780f, 560f, 2040f), 580f, "floor expanded grounding"),
            Triple(WorldRect(360f, 140f, 560f, 400f), 340f, "top widget normal"),
            Triple(WorldRect(360f, 140f, 560f, 400f), 580f, "top widget expanded grounding"),
            Triple(WorldRect(400f, 940f, 600f, 1200f), 420f, "middle widget")
        )

        for ((speaker, bubbleH, label) in scenarios) {
            val placed = computeNonOverlappingVoiceBubblePlacement(
                speakerRect = speaker,
                allCharacterRects = listOf(speaker),
                bubbleWidthPx = bubbleW,
                bubbleHeightPx = bubbleH,
                safeLeftPx = safeLeft,
                safeRightPx = safeRight,
                minTopY = minTopY,
                maxBottomY = maxBottomY,
                marginPx = margin,
                clearancePx = clearance
            )
            val bubbleRect = WorldRect(
                left = placed.leftPx,
                top = placed.topPx,
                right = placed.leftPx + bubbleW,
                bottom = placed.topPx + bubbleH
            )
            val overlap = overlapArea(bubbleRect, speaker)
            assertEquals("Voice bubble must have ZERO overlap with speaker ($label)", 0f, overlap, 0.01f)
            assertTrue("Bubble top inside safe bounds ($label)", bubbleRect.top >= minTopY - 0.5f)
            assertTrue("Bubble bottom inside safe bounds ($label)", bubbleRect.bottom <= maxBottomY + 0.5f)
            assertTrue("Bubble left inside safe bounds ($label)", bubbleRect.left >= safeLeft + margin - 0.5f)
            assertTrue("Bubble right inside safe bounds ($label)", bubbleRect.right <= safeRight - margin + 0.5f)
        }
    }

    @Test
    fun launcherStateMultiCharacterSelectionBackwardsCompatibleAndSerializable() {
        val json = Json { ignoreUnknownKeys = true }

        // Legacy single-character state (empty companionCharacters list)
        val legacy = LauncherState(companionCharacter = CompanionCharacter.CAT_BLACK)
        assertEquals(listOf(CompanionCharacter.CAT_BLACK), legacy.activeCompanionCharacters())

        // Multi-character selection with deduplication & JSON persistence
        val multi = LauncherState(
            companionCharacter = CompanionCharacter.BAUMAN_BOT,
            companionCharacters = listOf(
                CompanionCharacter.BAUMAN_BOT,
                CompanionCharacter.CAT_BLACK,
                CompanionCharacter.CAT_CHEESE,
                CompanionCharacter.CAT_BLACK
            )
        )
        assertEquals(
            listOf(CompanionCharacter.BAUMAN_BOT, CompanionCharacter.CAT_BLACK, CompanionCharacter.CAT_CHEESE),
            multi.activeCompanionCharacters()
        )

        val encoded = json.encodeToString(multi)
        val decoded = json.decodeFromString<LauncherState>(encoded)
        assertEquals(
            listOf(CompanionCharacter.BAUMAN_BOT, CompanionCharacter.CAT_BLACK, CompanionCharacter.CAT_CHEESE),
            decoded.activeCompanionCharacters()
        )
    }

    @Test
    fun fourSimultaneousCharactersSpawnAtDistinctPositions() {
        val stage = CompanionStage(
            widthPx = 1080f,
            heightPx = 2340f,
            density = 3.0f,
            safeTopPx = 120f,
            floorYPx = 2060f,
            safeLeftPx = 0f,
            safeRightPx = 1080f,
            hingeBand = null,
            widgets = emptyList()
        )
        val robot = CompanionEngine(2026L)
        val black = CatCompanionEngine(CompanionCharacter.CAT_BLACK, 3037L)
        val koshort = CatCompanionEngine(CompanionCharacter.CAT_KOSHORT, 4049L)
        val cheese = CatCompanionEngine(CompanionCharacter.CAT_CHEESE, 5051L)

        robot.ensureInitialized(stage, CompanionTuning())
        black.ensureInitialized(stage, CatTuning())
        koshort.ensureInitialized(stage, CatTuning())
        cheese.ensureInitialized(stage, CatTuning())

        val xs = listOf(
            robot.snapshot().pelvis.x,
            black.snapshot().chest.x,
            koshort.snapshot().chest.x,
            cheese.snapshot().chest.x
        ).sorted()

        for (i in 0 until xs.lastIndex) {
            val gap = xs[i + 1] - xs[i]
            assertTrue("Adjacent characters should spawn well-separated (gap=$gap)", gap >= 120f)
        }
    }
}
