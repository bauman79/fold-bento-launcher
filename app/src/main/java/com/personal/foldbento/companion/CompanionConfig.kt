package com.personal.foldbento.companion

import com.personal.foldbento.model.CompanionOutfit
import kotlin.math.hypot

/**
 * Pure Kotlin 2D vector in overlay local pixel space (+X right, +Y down).
 */
data class Vec2(val x: Float = 0f, val y: Float = 0f) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(s: Float) = Vec2(x * s, y * s)
    fun len(): Float = hypot(x, y)
    fun distTo(o: Vec2): Float = hypot(x - o.x, y - o.y)
    fun normalized(): Vec2 {
        val l = len()
        return if (l > 1e-5f) Vec2(x / l, y / l) else Vec2(0f, 0f)
    }

    companion object {
        val Zero = Vec2(0f, 0f)
        fun lerp(a: Vec2, b: Vec2, t: Float): Vec2 {
            val k = t.coerceIn(0f, 1f)
            return Vec2(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k)
        }
    }
}

/**
 * Axis-aligned bounding rect in overlay local pixel coordinates (+Y down).
 */
data class WorldRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f

    fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom
}

/**
 * Physical launcher card/widget registered from the home screen into overlay local coordinates.
 */
data class WidgetSurface(
    val id: String,
    val rect: WorldRect,
    val cornerRadiusPx: Float = 0f,
    val insetPaddingPx: Float = 0f,
    val excluded: Boolean = false,
    val avoidPerchOcclusion: Boolean = false
) {
    /** Effective solid physical rect after applying optional inset padding (for unknown/transparent borders). */
    val physicalRect: WorldRect
        get() = WorldRect(
            left = rect.left + insetPaddingPx,
            top = rect.top + insetPaddingPx,
            right = (rect.right - insetPaddingPx).coerceAtLeast(rect.left + insetPaddingPx),
            bottom = (rect.bottom - insetPaddingPx).coerceAtLeast(rect.top + insetPaddingPx)
        )
}

/**
 * Environment bounds for the active launcher page in overlay local pixels.
 */
data class CompanionStage(
    val widthPx: Float,
    val heightPx: Float,
    val density: Float,
    val safeTopPx: Float,
    val floorYPx: Float, // Top edge of bottom dock or safe screen bottom
    val safeLeftPx: Float = 0f,
    val safeRightPx: Float = widthPx,
    val hingeBand: WorldRect? = null, // Optional Fold center hinge / cutout exclusion zone
    val widgets: List<WidgetSurface> = emptyList()
)

/**
 * Centralized tunable physics & animation parameters (Spec Section 5 & 6).
 * Every speed/length is expressed in terms of standing height H so scaling 56..112dp stays proportional.
 */
data class CompanionTuning(
    val heightDp: Float = 80f,           // Standing height H (Spec range: 56..112dp, default 80dp)
    val walkSpeedH: Float = 0.88f,       // Walking speed in H/sec (Spec: 0.7..1.1H)
    val runSpeedH: Float = 1.85f,        // Running speed in H/sec (Spec: 1.6..2.2H)
    val gravityH: Float = 10.0f,         // Downward acceleration g in H/sec^2 (Spec: 10H)
    val crouchDurationSec: Float = 0.20f,// Jump anticipation crouch (Spec: ~0.2s)
    val climbStepH: Float = 0.22f,       // Max single hand/foot climb reach (short chibi limbs!)
    val climbStepDurationSec: Float = 0.34f,
    val maxReachableJumpH: Float = 1.05f,// Max vertical jump height without climbing
    val contactErrorToleranceDp: Float = 2.0f, // Spec Section 7 #2 target: <= 2dp
    val activityLevel: Float = 0.30f,    // Default ~30% active / 70% calm observe & rest (Spec Section 6)
    val reducedMotion: Boolean = false
) {
    fun effectiveHeightPx(stage: CompanionStage): Float {
        val clampedDp = heightDp.coerceIn(56f, 112f)
        val rawPx = clampedDp * stage.density
        // Restrict gracefully on compact screens so character never overwhelms viewport
        val maxAllowed = (stage.heightPx * 0.19f).coerceAtLeast(48f * stage.density)
        return rawPx.coerceAtMost(maxAllowed)
    }
}

/**
 * Shared Skeleton & Contact Anchor Specification across ALL outfits (Spec Section 3 #1-3).
 * All coordinates are normalized fractions of standing height H, relative to Pelvis Origin (0, 0).
 *
 * Coordinate convention:
 * - Pelvis Origin = (0, 0)
 * - Standing floor sole Y = +pelvisHeightFromSoleH * H  (so foot sole is always at pelvis.y + pelvisHeightFromSoleH * H!)
 * - Head center is above pelvis (-Y)
 * - Every outfit (Knit Hoodie, Charcoal Suit, Travel Explorer, Yellow Raincoat) uses this EXACT rig so
 *   swapping outfits NEVER changes foot sole height, palm contact points, or seated hip contact height!
 */
object CompanionRigSpec {
    // Pelvis height above floor when standing upright (fraction of H)
    const val PELVIS_FROM_SOLE_H: Float = 0.245f
    // Seat contact offset below pelvis when sitting on a widget top ledge (fraction of H)
    const val SEAT_BELOW_PELVIS_H: Float = 0.055f

    // Head & Antenna proportions (faithful to 4x4 reference sheet: large rounded chibi head ~48% of H!)
    const val HEAD_WIDTH_H: Float = 0.56f
    const val HEAD_HEIGHT_H: Float = 0.45f
    const val HEAD_CENTER_ABOVE_PELVIS_H: Float = 0.44f
    const val ANTENNA_BASE_X_H: Float = 0.195f // Anatomical LEFT side of character (+X in FRONT view, -X in BACK view!)
    const val ANTENNA_LENGTH_H: Float = 0.20f

    // Torso proportions
    const val TORSO_WIDTH_H: Float = 0.35f
    const val TORSO_HEIGHT_H: Float = 0.27f
    const val SHOULDER_ABOVE_PELVIS_H: Float = 0.215f
    const val SHOULDER_HALF_SPAN_H: Float = 0.185f

    // 2-Bone Arm lengths (short expressive chibi limbs matching sheet)
    const val UPPER_ARM_H: Float = 0.135f
    const val FOREARM_H: Float = 0.130f
    const val HAND_RADIUS_H: Float = 0.044f

    // 2-Bone Leg lengths (hip -> knee -> ankle -> sole)
    const val HIP_HALF_SPAN_H: Float = 0.088f
    const val THIGH_H: Float = 0.115f
    const val SHIN_H: Float = 0.105f
    const val SOLE_BELOW_ANKLE_H: Float = 0.036f // Consistent across sneakers, dress shoes, hiking boots, rain boots!

    fun standingFootSoleY(pelvisY: Float, hPx: Float): Float = pelvisY + PELVIS_FROM_SOLE_H * hPx
    fun pelvisYForStandingSole(soleY: Float, hPx: Float): Float = soleY - PELVIS_FROM_SOLE_H * hPx
    fun seatedHipContactY(pelvisY: Float, hPx: Float): Float = pelvisY + SEAT_BELOW_PELVIS_H * hPx
    fun pelvisYForSeatedLedge(ledgeTopY: Float, hPx: Float): Float = ledgeTopY - SEAT_BELOW_PELVIS_H * hPx

    /** Guaranteed identical sole height regardless of outfit (verified in unit tests!). */
    @Suppress("UNUSED_PARAMETER")
    fun soleOffsetFromPelvisPx(outfit: CompanionOutfit, hPx: Float): Float = PELVIS_FROM_SOLE_H * hPx
}

enum class FacingView {
    FRONT,       // Row 1 Col 1 — wide black glass visor + 2 glowing pink eyes, antenna on viewer right
    LEFT,        // Row 1 Col 2 — left profile, ear-cap centered, visor peeking left
    BACK,        // Row 1 Col 3 — NO eyes, back of knit hood, antenna on viewer left!
    RIGHT        // Row 1 Col 4 — right profile, ear-cap centered, visor peeking right
}

/**
 * Full 12-state physical behavior cycle (Spec Sections 1 & 6).
 */
enum class CompanionBehaviorState(val labelKr: String) {
    OBSERVE("관찰 · 대기"),
    APPROACH("위젯 접근"),
    CROUCH("점프 준비"),
    JUMP_TO_WALL("측면 도약"),
    CLIMB_SIDE("측면 등반"),
    HANG_EDGE("윗변 매달리기"),
    MANTLE_UP("무릎 얹고 올라서기"),
    TURN_FRONT("정면 방향 전환"),
    SIT_PERCH("걸터앉기"),
    DOZE_REST("졸기 · 휴식"),
    STAND_UP("일어나기"),
    DESCEND_HOP("내려오기 (점프)"),
    DESCEND_CLIMB("내려오기 (매달려 하강)"),
    FALL_RECOVER("낙하 · 착지"),
    DODGE_ASIDE("터치 비켜나기"),
    MANUAL_DRAG("직접 이동"),
    MANUAL_SLIDE("밀려 미끄러짐"),
    MANUAL_HEAD_REACT("머리 반응"),
    MANUAL_BELLY_REACT("배 반응")
}

/**
 * World-space solved 2-bone limb state (shoulder->elbow->hand or hip->knee->ankle/sole).
 */
data class LimbIKState(
    val root: Vec2 = Vec2.Zero,
    val mid: Vec2 = Vec2.Zero,       // Elbow or Knee
    val end: Vec2 = Vec2.Zero,       // Palm or Ankle/Sole
    val pinned: Boolean = false,     // True when locked onto a real surface contact
    val pinnedContact: Vec2 = Vec2.Zero,
    val inPocket: Boolean = false    // Hoodie hands-in-pocket state
)

/**
 * Immutable frame snapshot emitted by CompanionEngine for rendering and automated verification.
 */
data class CompanionFrameSnapshot(
    val state: CompanionBehaviorState = CompanionBehaviorState.OBSERVE,
    val stateElapsed: Float = 0f,
    val demoActive: Boolean = false,
    val demoElapsed: Float = 0f,
    val heightPx: Float = 220f,
    val pelvis: Vec2 = Vec2.Zero,
    val velocity: Vec2 = Vec2.Zero,
    val facingView: FacingView = FacingView.FRONT,
    val yawDeg: Float = 0f,              // 0=FRONT, +90=RIGHT, -90=LEFT, ±180=BACK
    val gazeTarget: Vec2? = null,        // Where eyes/head are looking in world space
    val headYawDeg: Float = 0f,
    val headPitchDeg: Float = 0f,        // Negative = looking up, positive = nodding down
    val torsoLeanDeg: Float = 0f,
    val shoulderYawDeg: Float = 0f,
    val squashX: Float = 1f,
    val squashY: Float = 1f,
    val eyeOpenness: Float = 1f,         // 1f = normal oval, 0.25f = drowsy/squint, 0.05f = blink
    val eyeGlowBoost: Float = 0f,        // 0 = soft pink, >0 = excited/alert
    val angryFactor: Float = 0f,         // 0..1 when belly poked (only if interactive ON)
    val shyFactor: Float = 0f,           // 0..1 when head tapped
    val fiddleCamera: Float = 0f,        // Travel outfit camera fidget
    val antennaLag: Vec2 = Vec2.Zero,
    val cordLag: Vec2 = Vec2.Zero,
    val packLag: Vec2 = Vec2.Zero,
    val leftArm: LimbIKState = LimbIKState(),
    val rightArm: LimbIKState = LimbIKState(),
    val leftLeg: LimbIKState = LimbIKState(),
    val rightLeg: LimbIKState = LimbIKState(),
    val seatPinned: Boolean = false,
    val seatContact: Vec2 = Vec2.Zero,
    val supportWidgetId: String? = null,
    val targetWidgetId: String? = null,
    val moveTarget: Vec2? = null,
    val maxContactErrorPx: Float = 0f,
    val isGrounded: Boolean = true,
    val climbWallSide: Int = 0,          // -1 = widget on left, +1 = widget on right, 0 = none
    val renderInFrontOfWidget: Boolean = true,
    val touchAttentionActive: Boolean = false,
    val activeReactionLabel: String = "",
    val walkPhaseRad: Float = 0f,
    val gaitBlend: Float = 0f,
    val ladderStage: RobotLadderStage = RobotLadderStage.NONE,
    val ladderProgress: Float = 0f,      // 0..1 unfold / climb / stow progress
    val ladderX: Float = 0f,
    val ladderBottomY: Float = 0f,
    val ladderTopY: Float = 0f,
    val ladderTired: Boolean = false,
    val miniEmoticon: String? = null,    // Situational mini emoticon bubble (e.g. "><", "ㅡㅡ;;", "♪")
    val miniEmoticonAlpha: Float = 0f,
    val clock: Float = 0f
)

enum class RobotLadderStage {
    NONE,
    PULL_OUT,   // Pulling folding pocket ladder out & setting it against widget
    CLIMBING,   // Climbing rungs on the ladder
    STOW_BACK   // Folding ladder and putting it back in pocket at widget top
}
