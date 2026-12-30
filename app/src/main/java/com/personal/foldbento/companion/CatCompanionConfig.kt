package com.personal.foldbento.companion

import com.personal.foldbento.model.CompanionCharacter
import com.personal.foldbento.model.CompanionOutfit

/**
 * Per-breed initial personality & visual identity (Spec Section 2).
 */
data class CatBreedProfile(
    val character: CompanionCharacter,
    val defaultName: String,
    val defaultActivityLevel: Float, // 1.0 - restGoal (Black: 0.20, Koshort: 0.40, Cheese: 0.15)
    val prefersHighLedge: Boolean,
    val prefersWideLedge: Boolean,
    val blinkSpeedScale: Float
) {
    companion object {
        fun forCharacter(c: CompanionCharacter): CatBreedProfile = when (c) {
            CompanionCharacter.CAT_BLACK -> CatBreedProfile(
                character = c,
                defaultName = "검둥이",
                defaultActivityLevel = 0.20f, // 80% calm observe & rest
                prefersHighLedge = true,
                prefersWideLedge = false,
                blinkSpeedScale = 0.72f
            )
            CompanionCharacter.CAT_KOSHORT -> CatBreedProfile(
                character = c,
                defaultName = "코숏",
                defaultActivityLevel = 0.40f, // 60% calm observe & rest
                prefersHighLedge = false,
                prefersWideLedge = false,
                blinkSpeedScale = 1.05f
            )
            CompanionCharacter.CAT_CHEESE -> CatBreedProfile(
                character = c,
                defaultName = "노랭이",
                defaultActivityLevel = 0.15f, // 85% calm observe & rest
                prefersHighLedge = false,
                prefersWideLedge = true,
                blinkSpeedScale = 0.80f
            )
            else -> CatBreedProfile(
                character = CompanionCharacter.CAT_KOSHORT,
                defaultName = "코숏",
                defaultActivityLevel = 0.30f,
                prefersHighLedge = false,
                prefersWideLedge = false,
                blinkSpeedScale = 1.0f
            )
        }
    }
}

/**
 * Centralized tunable physics & animation constants for all 3 quadruped cats (Spec Section 4).
 * Standing height H = floor to ear tips (default 68dp, user adjustable 48..100dp).
 */
data class CatTuning(
    val heightDp: Float = 68f,             // Floor to ear tips (48..100dp, default 68dp)
    val walkSpeedH: Float = 1.05f,         // Quadruped walk speed (H/sec)
    val runSpeedH: Float = 2.35f,          // Bounding gallop speed (H/sec)
    val gravityH: Float = 11.5f,           // Free-flight gravity (+Y down, H/sec^2)
    val lowStepMaxH: Float = 0.72f,        // Low ledge threshold: forepaws step up while hind paws stay grounded
    val maxDirectJumpH: Float = 2.45f,     // Max vertical height for single parabolic leap
    val crouchWiggleSec: Float = 0.65f,    // Anticipation crouch + rump wiggle before leap
    val contactErrorToleranceDp: Float = 2.0f, // Spec Section 6 target: <= 2dp pinned paw slip
    val activityLevel: Float = 0.25f,
    val reducedMotion: Boolean = false
) {
    fun effectiveHeightPx(stage: CompanionStage): Float {
        val clampedDp = heightDp.coerceIn(48f, 100f)
        val rawPx = clampedDp * stage.density
        val maxAllowed = (stage.heightPx * 0.17f).coerceAtLeast(44f * stage.density)
        return rawPx.coerceAtMost(maxAllowed)
    }
}

/**
 * Shared Quadruped Skeleton & Contact Anchor Specification across ALL 3 cat breeds and ALL 4 outfits.
 * All fractions are relative to standing floor-to-ear-tip height H.
 * Swapping outfits (Natural / Suit / Knit Hoodie / Travel Vest+Backpack) NEVER shifts paw pad heights!
 */
object CatRigSpec {
    // Horizontal shoulder-to-rump body length in side profile
    const val BODY_LENGTH_H: Float = 0.86f
    const val HALF_BODY_H: Float = BODY_LENGTH_H * 0.5f

    // Standing joint heights above floor sole
    const val CHEST_ABOVE_SOLE_H: Float = 0.43f
    const val PELVIS_ABOVE_SOLE_H: Float = 0.42f
    const val PAW_RADIUS_H: Float = 0.048f

    // 2-bone leg lengths (shoulder->elbow->paw and hip->knee->paw)
    // Total reach = 0.470H > standing ankle height (0.43 - 0.048 = 0.382H), giving natural feline joint bend with 0.0px IK error!
    const val UPPER_LEG_H: Float = 0.235f
    const val LOWER_LEG_H: Float = 0.235f

    // Front-view lateral paw spacing
    const val FRONT_STANCE_HALF_SPAN_H: Float = 0.145f
    const val HIND_STANCE_HALF_SPAN_H: Float = 0.160f

    // Head & ear proportions (total standing height = 0.43 + 0.27 + 0.28 = 0.98H..1.00H)
    const val HEAD_WIDTH_H: Float = 0.47f
    const val HEAD_HEIGHT_H: Float = 0.41f
    const val HEAD_ABOVE_CHEST_H: Float = 0.27f
    const val EAR_HEIGHT_H: Float = 0.24f

    // Resting contact heights above widget top ledge (zero floating gap!)
    const val LOAF_CHEST_ABOVE_LEDGE_H: Float = 0.155f
    const val DANGLE_CHEST_ABOVE_LEDGE_H: Float = 0.145f
    const val CURLED_CENTER_ABOVE_LEDGE_H: Float = 0.195f

    // Tail length across 5 articulated joints
    const val TAIL_SEGMENT_H: Float = 0.145f
    const val TAIL_JOINT_COUNT: Int = 5

    fun standingChestY(soleY: Float, hPx: Float): Float = soleY - CHEST_ABOVE_SOLE_H * hPx
    fun standingPelvisY(soleY: Float, hPx: Float): Float = soleY - PELVIS_ABOVE_SOLE_H * hPx
    fun standingSoleYFromChest(chestY: Float, hPx: Float): Float = chestY + CHEST_ABOVE_SOLE_H * hPx

    /** Guaranteed outfit-invariant paw pad height (verified in JVM unit tests!). */
    @Suppress("UNUSED_PARAMETER")
    fun pawPadOffsetFromChestPx(outfit: CompanionOutfit, hPx: Float): Float = CHEST_ABOVE_SOLE_H * hPx
}

/**
 * Quadruped Feline Behavior States (Spec Sections 1, 2, 4, 5).
 */
enum class CatBehaviorState(val labelKr: String) {
    OBSERVE("관찰 · 귀 기울이기"),
    WALK("사족 보행"),
    RUN("달리기"),
    CROUCH_WIGGLE("웅크림 · 엉덩이 흔들기"),
    JUMP_ARC("포물선 도약"),
    LOW_STEP_UP("낮은 턱 앞발 짚기"),
    MANTLE_CLIMB("앞발 고정 · 올라오기"),
    EDGE_DANGLE("가장자리 앞발 늘어뜨리기"),
    LOAF_REST("식빵 자세 · 졸기"),
    CURLED_SLEEP("몸 말고 잠들기"),
    KNEAD("꾹꾹이"),
    STRETCH("기지개"),
    PAW_POKE("모서리 앞발 톡톡"),
    DESCEND_LOOK("아래 살피기"),
    DESCEND_JUMP("내려뛰기"),
    FALL_RECOVER("낙하 · 안전 착지"),
    MANUAL_DRAG("직접 이동"),
    MANUAL_REACT("쓰다듬기 반응")
}

/**
 * Multi-hop or direct quadruped climb/perch route step.
 */
data class CatRouteStep(
    val widgetId: String,
    val widgetRect: WorldRect,
    val cornerRadiusPx: Float,
    val approachSide: Int,        // -1 = approach from left side of widget, +1 = from right side
    val takeoffFloorX: Float,     // Chest X at jump/step takeoff
    val takeoffFloorY: Float,     // Floor or intermediate ledge Y
    val landingForepawX: Float,   // Target forepaw landing X on widget top edge
    val ledgeTopY: Float,
    val perchCenterX: Float,      // Safe resting center X past corner radii & hinge
    val validMinX: Float,
    val validMaxX: Float,
    val riseHeightPx: Float,
    val isLowStep: Boolean
)

/**
 * Immutable frame snapshot produced by CatCompanionEngine for 2.5D rendering and JVM test verification.
 */
data class CatFrameSnapshot(
    val breed: CompanionCharacter = CompanionCharacter.CAT_KOSHORT,
    val state: CatBehaviorState = CatBehaviorState.OBSERVE,
    val stateElapsed: Float = 0f,
    val demoActive: Boolean = false,
    val demoElapsed: Float = 0f,
    val heightPx: Float = 204f,
    val chest: Vec2 = Vec2.Zero,
    val waist: Vec2 = Vec2.Zero,
    val pelvis: Vec2 = Vec2.Zero,
    val headPos: Vec2 = Vec2.Zero,
    val centerOfMass: Vec2 = Vec2.Zero,
    val velocity: Vec2 = Vec2.Zero,
    val facingView: FacingView = FacingView.FRONT,
    val yawDeg: Float = 0f,                // 0=FRONT, +90=RIGHT, -90=LEFT, ±180=BACK
    val gazeTarget: Vec2? = null,
    val headYawDeg: Float = 0f,
    val headPitchDeg: Float = 0f,
    val headTiltDeg: Float = 0f,           // Black cat curious head tilt!
    val leftEarAngleDeg: Float = 0f,       // Independent ear swivel BEFORE body turns!
    val rightEarAngleDeg: Float = 0f,
    val eyeOpenness: Float = 1f,           // 1 = open, 0.05 = closed/sleeping
    val pupilDilate: Float = 0.55f,        // Dilates during crouch/pounce!
    val spineFlex: Float = 0f,             // Positive = arched/tucked, negative = extended
    val breathPhase: Float = 0f,           // Subtle chest breathing in loaf/curled sleep
    val buttWiggle: Float = 0f,            // Side-to-side rump wiggle during CROUCH_WIGGLE
    val pawTuckLeft: Float = 0f,           // 0..1 sequential front paw tuck into LOAF_REST
    val pawTuckRight: Float = 0f,
    val packLag: Vec2 = Vec2.Zero,         // Travel backpack secondary landing lag
    val frontLeftLeg: LimbIKState = LimbIKState(),
    val frontRightLeg: LimbIKState = LimbIKState(),
    val backLeftLeg: LimbIKState = LimbIKState(),
    val backRightLeg: LimbIKState = LimbIKState(),
    val tailPoints: List<Vec2> = emptyList(), // 5-joint curved tail from root -> tip
    val predictedArc: List<Vec2> = emptyList(), // Debug HUD jump trajectory preview
    val chestPinned: Boolean = false,
    val chestContact: Vec2 = Vec2.Zero,
    val supportWidgetId: String? = null,
    val supportRelativeX: Float = 0.5f,    // Preserved across Fold/Unfold when widget remains valid!
    val targetWidgetId: String? = null,
    val maxContactErrorPx: Float = 0f,
    val isGrounded: Boolean = true,
    val touchAttentionActive: Boolean = false,
    val tapReactionKind: String = "",
    val tapReactionRemainingSec: Float = 0f,
    val tapReactionProgress: Float = 0f,
    val activeReactionLabel: String = "",
    val gaitPhaseRad: Float = 0f,
    val gaitBlend: Float = 0f,
    val trampolineScale: Float = 0f,     // 0..1 pop-in/out scale for mini trampoline
    val trampolineX: Float = 0f,
    val trampolineY: Float = 0f,
    val trampolineFlex: Float = 0f,      // + = depressed under paws, - = spring rebound
    val miniEmoticon: String? = null,    // Situational mini emoticon bubble (e.g. "><", "ㅡㅡ;;", "♪")
    val miniEmoticonAlpha: Float = 0f,
    val clock: Float = 0f
)
