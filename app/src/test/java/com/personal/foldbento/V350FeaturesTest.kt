package com.personal.foldbento

import com.personal.foldbento.companion.CatBehaviorState
import com.personal.foldbento.companion.CatCompanionEngine
import com.personal.foldbento.companion.CompanionBehaviorState
import com.personal.foldbento.companion.CompanionEngine
import com.personal.foldbento.companion.CompanionFrameSnapshot
import com.personal.foldbento.companion.RobotLadderStage
import com.personal.foldbento.companion.computeRobotLimbJoints
import com.personal.foldbento.model.CompanionCharacter
import com.personal.foldbento.voice.NearbyPlaceQueryEngine
import com.personal.foldbento.voice.VoiceProvider
import com.personal.foldbento.voice.VoiceSettings
import com.personal.foldbento.voice.VoiceSystemPromptBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V350FeaturesTest {

    @Test
    fun nearbyPlaceEngine_parsesGroundedJsonAndBuildsPopup() {
        val fakeModelOutput = """
            ```json
            {"places":[
              {"name":"을밀대 강남점","category":"평양냉면","distance_hint":"역삼역 도보 6분","highlight":"진한 육수와 메밀면이 깔끔한 대표 냉면집","address":"서울 강남구 테헤란로4길"},
              {"name":"테라로사 포스코센터점","category":"카페","distance_hint":"선릉역 도보 5분","highlight":"넓은 좌석과 드립 커피가 좋은 로스터리","address":"서울 강남구 테헤란로 440"}
            ]}
            ```
        """.trimIndent()

        val engine = NearbyPlaceQueryEngine(
            locationResolverOverride = { "강남구 역삼동" },
            searchExecutorOverride = { _, _, _, _ -> fakeModelOutput }
        )

        val res = engine.executeToolCall(
            argumentsJson = """{"query":"점심 맛집"}""",
            provider = VoiceProvider.GEMINI_LIVE,
            apiKey = "test-key",
            settings = VoiceSettings()
        )

        assertEquals("ok", res.status)
        assertNotNull(res.popup)
        assertEquals("강남구 역삼동", res.popup!!.regionName)
        assertEquals(2, res.popup!!.items.size)
        assertEquals("을밀대 강남점", res.popup!!.items[0].name)
        assertTrue(res.payloadJson.contains("popup_shown"))
    }

    @Test
    fun voiceSystemPrompt_includesNearbyPlacesToolGuidance() {
        val prompt = VoiceSystemPromptBuilder.build(
            characterName = "바우만",
            scheduleEnabled = true,
            shareScheduleWithCloud = false,
            webSearchEnabled = true,
            defaultWeatherRegion = "서울",
            memoryEnabled = true,
            scheduleWriteEnabled = true
        )
        assertTrue(prompt.contains("recommend_nearby_places"))
    }

    @Test
    fun robotArticulatedLimbJoints_bendKneesAndElbowsDuringWalkAndClimb() {
        val walkSnap = CompanionFrameSnapshot(
            state = CompanionBehaviorState.APPROACH,
            walkPhaseRad = 0f, // cos(0) == 1 -> near leg swing peak!
            gaitBlend = 1f,
            heightPx = 220f
        )
        val walkJoints = computeRobotLimbJoints(
            snap = walkSnap,
            isSeated = false,
            isClimbing = false,
            isAirborne = false,
            isMoving = true
        )
        assertTrue("Swing leg knee must bend naturally (> 25 deg)", walkJoints.nearKneeBendDeg > 25f)
        assertTrue("Stance leg knee should stay nearly straight (< 12 deg)", walkJoints.farKneeBendDeg < 12f)
        assertTrue("Elbow must bend forward (negative deg)", walkJoints.nearElbowBendDeg < -8f)

        val climbSnap = CompanionFrameSnapshot(
            state = CompanionBehaviorState.CLIMB_SIDE,
            clock = 0.25f,
            heightPx = 220f
        )
        val climbJoints = computeRobotLimbJoints(
            snap = climbSnap,
            isSeated = false,
            isClimbing = true,
            isAirborne = false,
            isMoving = false
        )
        assertTrue("Climbing knees must flex sharply (> 30 deg)", climbJoints.nearKneeBendDeg > 30f)
        assertTrue("Climbing elbows must pull strongly (< -40 deg)", climbJoints.nearElbowBendDeg < -40f)
    }

    @Test
    fun robotAndCatSnapshots_exposeLadderTrampolineAndMiniEmoticonDefaults() {
        val robotSnap = CompanionEngine().snapshot()
        assertEquals(RobotLadderStage.NONE, robotSnap.ladderStage)
        assertEquals(0f, robotSnap.miniEmoticonAlpha, 0.001f)

        val catSnap = CatCompanionEngine(CompanionCharacter.CAT_BLACK).snapshot()
        assertEquals(0f, catSnap.trampolineScale, 0.001f)
        assertEquals(CatBehaviorState.OBSERVE, catSnap.state)
    }
}
