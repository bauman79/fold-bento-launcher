package com.personal.foldbento.companion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure Kotlin Fixed-Timestep Physics, 2-Bone IK Contact Locker & 12-State Behavior Engine.
 * Strictly separates simulation from Android Views / Compose rendering so every invariant
 * (<=2dp contact pin error, zero seat gap, swept landing, fold/delete safety, 20s demo)
 * is deterministically testable on the JVM.
 */
class CompanionEngine(initialSeed: Long = 20261229L) {

    companion object {
        const val FIXED_DT: Float = 1f / 60f
        const val MAX_ACCUM_DT: Float = 0.10f
    }

    var seed: Long = initialSeed
        private set
    private var rng = Random(initialSeed)

    private var accumulator: Float = 0f
    private var clock: Float = 0f
    private var initialized: Boolean = false

    // Core body kinematics (world coordinates in overlay local pixels)
    private var pelvis = Vec2(200f, 800f)
    private var velocity = Vec2.Zero
    private var prevPelvis = Vec2(200f, 800f)

    // Orientation & sequential turn chain (gaze -> head -> shoulder -> pelvis, Spec Section 5)
    private var yawDeg: Float = 0f
    private var targetYawDeg: Float = 0f
    private var shoulderYawDeg: Float = 0f
    private var headYawDeg: Float = 0f
    private var headPitchDeg: Float = 0f
    private var torsoLeanDeg: Float = 0f
    private var gazeTarget: Vec2? = null

    // Squash & stretch + secondary follow-through physics (antenna, drawstrings, backpack/camera)
    private var squashX: Float = 1f
    private var squashXVel: Float = 0f
    private var squashY: Float = 1f
    private var squashYVel: Float = 0f
    private var antennaLag = Vec2.Zero
    private var antennaLagVel = Vec2.Zero
    private var cordLag = Vec2.Zero
    private var cordLagVel = Vec2.Zero
    private var packLag = Vec2.Zero
    private var packLagVel = Vec2.Zero

    // Facial & idle micro-expression state (quiet explorer: NO mouth, NO eyebrows!)
    private var eyeOpenness: Float = 1f
    private var blinkTimer: Float = 2.8f
    private var isBlinking: Boolean = false
    private var handsInPockets: Boolean = true
    private var angryFactor: Float = 0f
    private var shyFactor: Float = 0f
    private var fiddleCamera: Float = 0f

    // Behavior state machine
    private var state: CompanionBehaviorState = CompanionBehaviorState.OBSERVE
    private var stateElapsed: Float = 0f
    private var stateDuration: Float = 1.6f
    private var demoActive: Boolean = false
    private var demoElapsed: Float = 0f
    private var lastWidgetId: String? = null
    private var supportWidgetId: String? = null
    private var supportWidgetLastRect: WorldRect? = null
    private var activeRoute: ClimbRouteCandidate? = null
    private var moveTarget: Vec2? = null
    private var ignoreWidgetIdDuringFall: String? = null
    private var isGrounded: Boolean = true
    private var climbWallSide: Int = 0

    // Walking gait state — stance foot stays strictly PINNED to world contact until lift-off!
    private var walkCycleActive: Boolean = false
    private var walkPhaseRad: Float = 0f
    private var gaitBlend: Float = 0f
    private var stanceIsLeft: Boolean = true
    private var stanceFootWorld = Vec2.Zero
    private var swingStartWorld = Vec2.Zero
    private var swingTargetWorld = Vec2.Zero
    private var stepProgress: Float = 0f
    private var stepDuration: Float = 0.34f
    private var isRunning: Boolean = false

    // Climbing contralateral IK contact state — planted hand & foot stay pinned to wall edge!
    private var climbPhaseRightHand: Boolean = true // true: move RightHand + LeftFoot; false: LeftHand + RightFoot
    private var climbStepT: Float = 0f
    private var climbLeftHand = Vec2.Zero
    private var climbRightHand = Vec2.Zero
    private var climbLeftFoot = Vec2.Zero
    private var climbRightFoot = Vec2.Zero
    private var climbLHStart = Vec2.Zero
    private var climbLHTarget = Vec2.Zero
    private var climbRHStart = Vec2.Zero
    private var climbRHTarget = Vec2.Zero
    private var climbLFStart = Vec2.Zero
    private var climbLFTarget = Vec2.Zero
    private var climbRFStart = Vec2.Zero
    private var climbRFTarget = Vec2.Zero

    // Hang & Mantle contact pins
    private var hangLeftHand = Vec2.Zero
    private var hangRightHand = Vec2.Zero
    private var mantleKneeContact = Vec2.Zero
    private var seatContact = Vec2.Zero
    private var seatPinned: Boolean = false

    // Passive finger observation (never consumes launcher touches!)
    private var passiveFingerWorld: Vec2? = null
    private var passiveFingerTimer: Float = 0f

    // Voice AI companion reaction state (zero effect when IDLE)
    private var voiceState: com.personal.foldbento.voice.VoiceSessionState = com.personal.foldbento.voice.VoiceSessionState.IDLE
    private var voiceAmplitude: Float = 0f
    private var doubleTapHoldTimer: Float = 0f

    // Universal local touch attention & single-tap reaction state (works with Voice AI OFF or ON!)
    private var touchAttentionTimer: Float = 0f
    private var activeReactionLabel: String = ""

    // Situational & occasional ambient mini emoticon speech bubble (e.g. "><", "ㅡㅡ;;", "♪", "zZ")
    private var emoticonText: String? = null
    private var emoticonRemainingSec: Float = 0f
    private var emoticonDurationSec: Float = 2.0f
    private var emoticonAmbientCooldownSec: Float = 8.0f
    private var lastEmoticonState: CompanionBehaviorState = CompanionBehaviorState.OBSERVE
    private var ladderTiredTriggeredForClimb: Boolean = false

    // Solved 2-bone IK limbs & contact error metric
    private var leftArm = LimbIKState()
    private var rightArm = LimbIKState()
    private var leftLeg = LimbIKState()
    private var rightLeg = LimbIKState()
    private var maxContactErrorPx: Float = 0f

    private var latestSnapshot: CompanionFrameSnapshot = CompanionFrameSnapshot()

    fun snapshot(): CompanionFrameSnapshot = latestSnapshot

    /**
     * Immediate (<100ms) first-contact attention on pointer-down without breaking climb/hang safety.
     */
    fun onTouchAttentionStart() {
        touchAttentionTimer = 0.48f
        doubleTapHoldTimer = max(doubleTapHoldTimer, 0.42f)
        eyeOpenness = 1f
        if (isGrounded && state != CompanionBehaviorState.CLIMB_SIDE && state != CompanionBehaviorState.HANG_EDGE) {
            targetYawDeg = 0f
        }
        activeReactionLabel = "접촉 주목"
        latestSnapshot = latestSnapshot.copy(
            touchAttentionActive = true,
            activeReactionLabel = activeReactionLabel,
            eyeOpenness = 1f
        )
    }

    fun onTouchAttentionCancel() {
        touchAttentionTimer = 0f
        doubleTapHoldTimer = 0f
        if (state != CompanionBehaviorState.MANUAL_HEAD_REACT && state != CompanionBehaviorState.MANUAL_BELLY_REACT) {
            activeReactionLabel = ""
        }
        latestSnapshot = latestSnapshot.copy(
            touchAttentionActive = false,
            activeReactionLabel = activeReactionLabel
        )
    }

    /**
     * Universal single-tap reaction for Robot (works regardless of Voice AI or interactive setting, 0 mic/network calls).
     */
    fun onSingleTapReaction(isHeadTap: Boolean) {
        touchAttentionTimer = 0f
        eyeOpenness = 1f
        if (state == CompanionBehaviorState.CLIMB_SIDE || state == CompanionBehaviorState.HANG_EDGE) {
            headYawDeg = 0f
            activeReactionLabel = "등반 중 시선 반응"
            return
        }
        if (isHeadTap) {
            activeReactionLabel = "머리 탭 · 수줍은 반응"
            onManualHeadTap()
        } else {
            activeReactionLabel = "배 탭 · 씩씩 반응"
            onManualBellyTap()
        }
    }

    /**
     * Brief grounded hold on first tap so double-tap hits the moving character cleanly without freezing airborne physics.
     */
    fun onVoiceFirstTapHold() {
        onTouchAttentionStart()
    }

    /**
     * Updates robot eye glow, posture hold, and subtle nod from real-time voice conversation state & audio level.
     */
    fun setVoiceReaction(state: com.personal.foldbento.voice.VoiceSessionState, amplitude: Float) {
        voiceState = state
        voiceAmplitude = amplitude.coerceIn(0f, 1f)
        if (state.isActive && isGrounded && this.state != CompanionBehaviorState.CLIMB_SIDE && this.state != CompanionBehaviorState.HANG_EDGE) {
            targetYawDeg = 0f
        }
    }

    fun setSeed(newSeed: Long) {
        seed = newSeed
        rng = Random(newSeed)
    }

    /** Resets frame accumulator after background/pause/hide so no time spike occurs (Spec Section 7). */
    fun resetTiming() {
        accumulator = 0f
    }

    /**
     * Initializes or safely relocates the character onto the safe floor on first boot or fold/resize.
     */
    fun ensureInitialized(stage: CompanionStage, tuning: CompanionTuning) {
        val hPx = tuning.effectiveHeightPx(stage)
        if (!initialized) {
            val startX = CompanionGeometry.findSafeLandingX(
                preferredX = stage.safeLeftPx + (stage.safeRightPx - stage.safeLeftPx) * 0.24f,
                fromY = stage.floorYPx,
                hPx = hPx,
                stage = stage
            )
            pelvis = Vec2(startX, CompanionRigSpec.pelvisYForStandingSole(stage.floorYPx, hPx))
            prevPelvis = pelvis
            velocity = Vec2.Zero
            yawDeg = 0f
            targetYawDeg = 0f
            shoulderYawDeg = 0f
            headYawDeg = 0f
            isGrounded = true
            handsInPockets = true
            state = CompanionBehaviorState.OBSERVE
            stateElapsed = 0f
            stateDuration = 2.6f
            initStandingFeet(hPx, stage.floorYPx)
            initialized = true
            solveAndPublishSnapshot(stage, tuning, hPx)
        }
    }

    /**
     * Starts the exact 20-second choreographed Demo Sequence from Spec Section 1:
     * 0-2s Observe (hands in pockets, blink, gaze -> widget top corner)
     * 2-5s Approach (hands out, walk to side, last 2 steps shorter, look up to gauge height)
     * 5-8s Crouch & Jump to grab wall + alternating contralateral side climb
     * 8-10s Hang on top edge (1 damped swing) + pull up + knee on corner + pelvis over
     * 10-12s Turn to front + hands on top + sit with legs dangling
     * 12-20s Alternate slow leg swing damping to stop + head nods + pink eyes narrow (doze)
     */
    fun startDemo(stage: CompanionStage, tuning: CompanionTuning, demoSeed: Long = seed): Boolean {
        setSeed(demoSeed)
        val hPx = tuning.effectiveHeightPx(stage)
        val candidates = CompanionGeometry.findClimbCandidates(stage, hPx, stage.widthPx * 0.5f, lastWidgetId = null)
        val chosen = candidates.firstOrNull()

        demoActive = true
        demoElapsed = 0f
        supportWidgetId = null
        supportWidgetLastRect = null
        seatPinned = false
        climbWallSide = 0
        velocity = Vec2.Zero
        isGrounded = true
        handsInPockets = true
        angryFactor = 0f
        shyFactor = 0f

        if (chosen != null) {
            activeRoute = chosen
            // Place robot neatly in open dock/floor space ~1.6H away from the chosen widget's climb side
            val startOffset = chosen.climbSide * (hPx * 1.55f)
            val startX = CompanionGeometry.findSafeLandingX(
                preferredX = chosen.approachFloorX + startOffset,
                fromY = stage.floorYPx,
                hPx = hPx,
                stage = stage
            )
            pelvis = Vec2(startX, CompanionRigSpec.pelvisYForStandingSole(stage.floorYPx, hPx))
            gazeTarget = Vec2(chosen.wallX, chosen.ledgeTopY)
        } else {
            activeRoute = null
            val startX = CompanionGeometry.findSafeLandingX(stage.widthPx * 0.5f, stage.floorYPx, hPx, stage)
            pelvis = Vec2(startX, CompanionRigSpec.pelvisYForStandingSole(stage.floorYPx, hPx))
            gazeTarget = null
        }

        prevPelvis = pelvis
        yawDeg = 0f
        targetYawDeg = 0f
        shoulderYawDeg = 0f
        headYawDeg = 0f
        headPitchDeg = 0f
        eyeOpenness = 1f
        initStandingFeet(hPx, stage.floorYPx)
        state = CompanionBehaviorState.OBSERVE
        stateElapsed = 0f
        stateDuration = 2.0f
        initialized = true
        solveAndPublishSnapshot(stage, tuning, hPx)
        return chosen != null
    }

    /**
     * Forces a specific behavior state for Debug / QA verification (Spec Section 7).
     */
    fun forceBehavior(targetState: CompanionBehaviorState, stage: CompanionStage, tuning: CompanionTuning) {
        ensureInitialized(stage, tuning)
        demoActive = false
        val hPx = tuning.effectiveHeightPx(stage)
        val route = activeRoute ?: CompanionGeometry.findClimbCandidates(stage, hPx, pelvis.x, null).firstOrNull()
        activeRoute = route

        when (targetState) {
            CompanionBehaviorState.OBSERVE -> {
                enterState(CompanionBehaviorState.OBSERVE, 4.0f)
                handsInPockets = true
            }
            CompanionBehaviorState.APPROACH -> {
                if (route != null) {
                    if (supportWidgetId != null) {
                        supportWidgetId = null
                        pelvis = Vec2(pelvis.x, CompanionRigSpec.pelvisYForStandingSole(stage.floorYPx, hPx))
                        initStandingFeet(hPx, stage.floorYPx)
                    }
                    enterApproach(route, hPx, stage)
                }
            }
            CompanionBehaviorState.CLIMB_SIDE -> {
                if (route != null) {
                    supportWidgetId = null
                    seatPinned = false
                    pelvis = Vec2(route.approachFloorX, CompanionRigSpec.pelvisYForStandingSole(stage.floorYPx, hPx) - hPx * 0.25f)
                    enterClimbSide(route, hPx)
                }
            }
            CompanionBehaviorState.HANG_EDGE -> {
                if (route != null) {
                    enterHangEdge(route, hPx)
                }
            }
            CompanionBehaviorState.MANTLE_UP -> {
                if (route != null) {
                    enterHangEdge(route, hPx)
                    enterMantleUp(route, hPx)
                }
            }
            CompanionBehaviorState.SIT_PERCH -> {
                if (route != null) {
                    enterSitPerch(route, hPx)
                }
            }
            CompanionBehaviorState.DOZE_REST -> {
                if (route != null && !seatPinned) {
                    enterSitPerch(route, hPx)
                }
                enterState(CompanionBehaviorState.DOZE_REST, 8.0f)
            }
            CompanionBehaviorState.STAND_UP -> {
                if (supportWidgetId != null) enterState(CompanionBehaviorState.STAND_UP, 0.8f)
            }
            CompanionBehaviorState.DESCEND_HOP, CompanionBehaviorState.DESCEND_CLIMB -> {
                if (supportWidgetId != null) {
                    beginDescend(stage, hPx)
                }
            }
            else -> enterState(targetState, 2.0f)
        }
        solveAndPublishSnapshot(stage, tuning, hPx)
    }

    /**
     * Passive pointer observation (Spec Section 6: does NOT consume events!).
     * Turns gaze toward nearby finger and politely steps aside if user taps right on top of the character.
     */
    fun onPassivePointerEvent(worldPos: Vec2, isTapDown: Boolean, stage: CompanionStage, tuning: CompanionTuning) {
        val hPx = tuning.effectiveHeightPx(stage)
        val dist = pelvis.distTo(worldPos)
        if (dist < hPx * 2.6f) {
            passiveFingerWorld = worldPos
            passiveFingerTimer = 1.6f
        }
        // Passive observation turns gaze toward nearby finger; polite dodge when not in an active direct character tap!
        if (isTapDown && !demoActive && touchAttentionTimer <= 0f && doubleTapHoldTimer <= 0f &&
            dist < hPx * 0.58f && state in listOf(
                CompanionBehaviorState.OBSERVE, CompanionBehaviorState.SIT_PERCH, CompanionBehaviorState.DOZE_REST
            )
        ) {
            val dodgeDir = if (worldPos.x >= pelvis.x) -1f else 1f
            val targetX = if (supportWidgetId != null && activeRoute != null) {
                (pelvis.x + dodgeDir * hPx * 0.75f).coerceIn(activeRoute!!.validSeatMinX, activeRoute!!.validSeatMaxX)
            } else {
                CompanionGeometry.findSafeLandingX(pelvis.x + dodgeDir * hPx * 0.95f, stage.floorYPx, hPx, stage)
            }
            if (abs(targetX - pelvis.x) > hPx * 0.25f) {
                seatPinned = false
                handsInPockets = false
                moveTarget = Vec2(targetX, if (supportWidgetId != null) activeRoute!!.ledgeTopY else stage.floorYPx)
                startWalkCycle(targetX, if (supportWidgetId != null) activeRoute!!.ledgeTopY else stage.floorYPx, hPx, fast = true)
                enterState(CompanionBehaviorState.DODGE_ASIDE, 1.4f)
            }
        }
    }

    // Optional interactive touch gestures (ONLY called when user explicitly enables interactive mode!)
    fun onManualHeadTap() {
        demoActive = false
        shyFactor = 1f
        squashXVel += 0.6f
        squashYVel -= 0.6f
        enterState(CompanionBehaviorState.MANUAL_HEAD_REACT, 2.2f)
    }

    fun onManualBellyTap() {
        demoActive = false
        angryFactor = 1f
        squashXVel += 0.9f
        squashYVel -= 0.8f
        enterState(CompanionBehaviorState.MANUAL_BELLY_REACT, 2.4f)
    }

    fun onManualDragStart() {
        demoActive = false
        supportWidgetId = null
        supportWidgetLastRect = null
        seatPinned = false
        climbWallSide = 0
        isGrounded = false
        handsInPockets = false
        enterState(CompanionBehaviorState.MANUAL_DRAG, 30f)
    }

    fun onManualDragMove(worldPelvis: Vec2, dragVel: Vec2, stage: CompanionStage, tuning: CompanionTuning) {
        val hPx = tuning.effectiveHeightPx(stage)
        pelvis = Vec2(
            x = worldPelvis.x.coerceIn(stage.safeLeftPx + hPx * 0.25f, stage.safeRightPx - hPx * 0.25f),
            y = worldPelvis.y.coerceIn(stage.safeTopPx + hPx * 0.65f, CompanionRigSpec.pelvisYForStandingSole(stage.floorYPx, hPx))
        )
        velocity = dragVel
        targetYawDeg = if (dragVel.x > 25f) 35f else if (dragVel.x < -25f) -35f else 0f
    }

    fun onManualDragRelease(releaseVel: Vec2, stage: CompanionStage, tuning: CompanionTuning) {
        val hPx = tuning.effectiveHeightPx(stage)
        // If dropped near a valid widget top edge, seat smoothly onto it!
        val seatY = CompanionRigSpec.seatedHipContactY(pelvis.y, hPx)
        val nearWidget = stage.widgets.filterNot { it.excluded }.firstOrNull { w ->
            val r = w.physicalRect
            val inset = max(w.cornerRadiusPx * 0.8f, hPx * 0.14f)
            pelvis.x in (r.left + inset)..(r.right - inset) &&
                abs(seatY - r.top) < hPx * 0.36f &&
                r.top >= stage.safeTopPx + hPx * 1.05f
        }
        if (nearWidget != null && abs(releaseVel.x) < hPx * 2.5f) {
            val r = nearWidget.physicalRect
            val inset = max(nearWidget.cornerRadiusPx * 0.8f, hPx * 0.14f)
            val route = ClimbRouteCandidate(
                widgetId = nearWidget.id,
                widgetRect = r,
                cornerRadiusPx = nearWidget.cornerRadiusPx,
                climbSide = -1,
                wallX = r.left,
                approachFloorX = r.left - hPx * 0.24f,
                ledgeTopY = r.top,
                seatX = pelvis.x.coerceIn(r.left + inset, r.right - inset),
                validSeatMinX = r.left + inset,
                validSeatMaxX = r.right - inset,
                climbHeightPx = (stage.floorYPx - r.top).coerceAtLeast(0f),
                priorityScore = 1f
            )
            activeRoute = route
            enterSitPerch(route, hPx)
            triggerLandingSquash(0.6f)
        } else {
            velocity = Vec2(
                x = releaseVel.x.coerceIn(-hPx * 5f, hPx * 5f),
                y = releaseVel.y.coerceIn(-hPx * 3f, hPx * 2f)
            )
            enterState(
                if (abs(velocity.x) > hPx * 2.2f) CompanionBehaviorState.MANUAL_SLIDE else CompanionBehaviorState.FALL_RECOVER,
                2.5f
            )
        }
    }

    fun onManualSwipePush(vxPx: Float, stage: CompanionStage, tuning: CompanionTuning) {
        demoActive = false
        val hPx = tuning.effectiveHeightPx(stage)
        supportWidgetId = null
        supportWidgetLastRect = null
        seatPinned = false
        climbWallSide = 0
        isGrounded = false
        handsInPockets = false
        velocity = Vec2(vxPx.coerceIn(-hPx * 5.2f, hPx * 5.2f), -hPx * 1.4f)
        targetYawDeg = if (vxPx >= 0f) 90f else -90f
        enterState(CompanionBehaviorState.MANUAL_SLIDE, 1.8f)
    }

    /**
     * Advances simulation using a fixed 1/60s physics step (Spec Section 7).
     */
    fun step(frameDtSec: Float, stage: CompanionStage, tuning: CompanionTuning): CompanionFrameSnapshot {
        ensureInitialized(stage, tuning)
        val clampedDt = frameDtSec.coerceIn(0f, MAX_ACCUM_DT)
        accumulator += clampedDt
        val hPx = tuning.effectiveHeightPx(stage)

        var steps = 0
        while (accumulator >= FIXED_DT && steps < 6) {
            fixedTick(FIXED_DT, stage, tuning, hPx)
            accumulator -= FIXED_DT
            steps++
        }
        solveAndPublishSnapshot(stage, tuning, hPx)
        return latestSnapshot
    }

    private fun fixedTick(dt: Float, stage: CompanionStage, tuning: CompanionTuning, hPx: Float) {
        clock += dt
        stateElapsed += dt
        if (demoActive) demoElapsed += dt
        prevPelvis = pelvis

        // Passive finger decay
        if (passiveFingerTimer > 0f) {
            passiveFingerTimer -= dt
            if (passiveFingerTimer <= 0f) passiveFingerWorld = null
        }
        if (doubleTapHoldTimer > 0f) {
            doubleTapHoldTimer = (doubleTapHoldTimer - dt).coerceAtLeast(0f)
        }
        if (touchAttentionTimer > 0f) {
            touchAttentionTimer = (touchAttentionTimer - dt).coerceAtLeast(0f)
            if (touchAttentionTimer <= 0f && state != CompanionBehaviorState.MANUAL_HEAD_REACT && state != CompanionBehaviorState.MANUAL_BELLY_REACT) {
                activeReactionLabel = ""
            }
        }

        // Natural blinking & reaction decay
        blinkTimer -= dt
        if (blinkTimer <= 0f) {
            isBlinking = !isBlinking
            blinkTimer = if (isBlinking) 0.13f else (2.6f + rng.nextFloat() * 3.4f)
        }
        angryFactor = expSmooth(angryFactor, if (state == CompanionBehaviorState.MANUAL_BELLY_REACT) 1f else 0f, 10f, dt)
        shyFactor = expSmooth(shyFactor, if (state == CompanionBehaviorState.MANUAL_HEAD_REACT) 1f else 0f, 10f, dt)

        // Validate dynamic layout stability every tick (widget deletion, resize, fold/unfold safety, Spec Section 4 & 7 #3!)
        validateDynamicLayout(stage, hPx)

        // Ensure character never escapes viewport horizontally/vertically
        val minPelvisX = stage.safeLeftPx + hPx * 0.22f
        val maxPelvisX = (stage.safeRightPx - hPx * 0.22f).coerceAtLeast(minPelvisX)
        val floorPelvisY = CompanionRigSpec.pelvisYForStandingSole(stage.floorYPx, hPx)

        val holdGroundedForVoice = (doubleTapHoldTimer > 0f || touchAttentionTimer > 0f || voiceState.isActive) &&
            isGrounded &&
            (state == CompanionBehaviorState.OBSERVE ||
                state == CompanionBehaviorState.APPROACH ||
                state == CompanionBehaviorState.DODGE_ASIDE ||
                state == CompanionBehaviorState.SIT_PERCH ||
                state == CompanionBehaviorState.DOZE_REST)

        // ===== STATE MACHINE STEP =====
        if (holdGroundedForVoice) {
            velocity = Vec2(expSmooth(velocity.x, 0f, 14f, dt), 0f)
            targetYawDeg = 0f
            if (state == CompanionBehaviorState.APPROACH || state == CompanionBehaviorState.DODGE_ASIDE) {
                walkCycleActive = false
                enterState(CompanionBehaviorState.OBSERVE, 3.0f)
            } else if (state == CompanionBehaviorState.DOZE_REST) {
                enterState(CompanionBehaviorState.SIT_PERCH, 4.0f)
            }
        } else {
            when (state) {
                CompanionBehaviorState.OBSERVE -> tickObserve(dt, stage, tuning, hPx, floorPelvisY)
                CompanionBehaviorState.APPROACH -> tickApproach(dt, stage, tuning, hPx, floorPelvisY)
                CompanionBehaviorState.CROUCH -> tickCrouch(dt, stage, tuning, hPx)
                CompanionBehaviorState.JUMP_TO_WALL -> tickJumpToWall(dt, stage, tuning, hPx)
                CompanionBehaviorState.CLIMB_SIDE -> tickClimbSide(dt, stage, tuning, hPx)
                CompanionBehaviorState.HANG_EDGE -> tickHangEdge(dt, stage, tuning, hPx)
                CompanionBehaviorState.MANTLE_UP -> tickMantleUp(dt, stage, tuning, hPx)
                CompanionBehaviorState.TURN_FRONT -> tickTurnFront(dt, hPx)
                CompanionBehaviorState.SIT_PERCH -> tickSitPerch(dt, tuning, hPx)
                CompanionBehaviorState.DOZE_REST -> tickDozeRest(dt, stage, tuning, hPx)
                CompanionBehaviorState.STAND_UP -> tickStandUp(dt, stage, tuning, hPx)
                CompanionBehaviorState.DESCEND_HOP -> tickAirPhysics(dt, stage, tuning, hPx, allowLedgeLand = true)
                CompanionBehaviorState.DESCEND_CLIMB -> tickDescendClimb(dt, stage, hPx, floorPelvisY)
                CompanionBehaviorState.FALL_RECOVER -> tickAirPhysics(dt, stage, tuning, hPx, allowLedgeLand = true)
                CompanionBehaviorState.DODGE_ASIDE -> tickDodgeAside(dt, stage, tuning, hPx)
                CompanionBehaviorState.MANUAL_DRAG -> Unit
                CompanionBehaviorState.MANUAL_SLIDE -> tickAirPhysics(dt, stage, tuning, hPx, allowLedgeLand = false)
                CompanionBehaviorState.MANUAL_HEAD_REACT,
                CompanionBehaviorState.MANUAL_BELLY_REACT -> {
                    velocity = Vec2(expSmooth(velocity.x, 0f, 12f, dt), 0f)
                    if (stateElapsed >= stateDuration) {
                        enterState(if (seatPinned) CompanionBehaviorState.SIT_PERCH else CompanionBehaviorState.OBSERVE, 3.0f)
                    }
                }
            }
        }

        // Clamp safely inside screen horizontally when not climbing a wall outside margin
        if (state != CompanionBehaviorState.CLIMB_SIDE) {
            pelvis = Vec2(pelvis.x.coerceIn(minPelvisX, maxPelvisX), pelvis.y)
        }
        if (pelvis.y > floorPelvisY) {
            pelvis = Vec2(pelvis.x, floorPelvisY)
            if (velocity.y > 0f) velocity = Vec2(velocity.x, 0f)
        }

        // Smooth distance-driven walking phase (monotonic, zero jitter on speed changes!)
        val stepDx = abs(pelvis.x - prevPelvis.x)
        val isWalkingState = state == CompanionBehaviorState.APPROACH || state == CompanionBehaviorState.DODGE_ASIDE
        if (isWalkingState && isGrounded) {
            val stridePx = (hPx * 0.30f).coerceAtLeast(16f)
            walkPhaseRad += (stepDx / stridePx) * PI.toFloat()
            if (walkPhaseRad > 10_000f) walkPhaseRad %= (PI.toFloat() * 2f)
        }
        val targetGaitBlend = if (isWalkingState && isGrounded && stepDx > 0.12f) 1f else 0f
        gaitBlend = expSmooth(gaitBlend, targetGaitBlend, if (targetGaitBlend > 0.5f) 11f else 9f, dt)

        // ===== SITUATIONAL & AMBIENT MINI EMOTICON BUBBLE =====
        if (emoticonRemainingSec > 0f) {
            emoticonRemainingSec = max(0f, emoticonRemainingSec - dt)
            if (emoticonRemainingSec <= 0f) emoticonText = null
        }
        emoticonAmbientCooldownSec = max(0f, emoticonAmbientCooldownSec - dt)
        if (state != CompanionBehaviorState.CLIMB_SIDE) {
            ladderTiredTriggeredForClimb = false
        }
        if (state != lastEmoticonState) {
            lastEmoticonState = state
            when (state) {
                CompanionBehaviorState.MANUAL_HEAD_REACT -> showRobotEmoticon(if (rng.nextBoolean()) "><" else "♥", 1.7f)
                CompanionBehaviorState.MANUAL_BELLY_REACT -> showRobotEmoticon(if (rng.nextBoolean()) "ㅡㅡ#" else ">_<", 1.7f)
                CompanionBehaviorState.MANTLE_UP -> showRobotEmoticon(if (rng.nextBoolean()) "><" else "^▽^", 1.7f)
                CompanionBehaviorState.DESCEND_HOP -> showRobotEmoticon("!!", 1.1f)
                CompanionBehaviorState.DOZE_REST -> showRobotEmoticon("zZ", 2.4f)
                else -> Unit
            }
        }
        val activeClimbRoute = activeRoute
        if (state == CompanionBehaviorState.CLIMB_SIDE && activeClimbRoute != null && !ladderTiredTriggeredForClimb) {
            val routeFloorY = activeClimbRoute.ledgeTopY + activeClimbRoute.climbHeightPx
            val climbSpan = max(activeClimbRoute.climbHeightPx, hPx * 0.4f)
            val climbProg = ((routeFloorY - pelvis.y) / climbSpan).coerceIn(0f, 1f)
            if (climbProg >= 0.46f) {
                ladderTiredTriggeredForClimb = true
                showRobotEmoticon(if (rng.nextBoolean()) "ㅡㅡ;;" else "헉;;", 2.1f)
            }
        }
        if (emoticonRemainingSec <= 0f && emoticonAmbientCooldownSec <= 0f && !voiceState.isActive) {
            val ambientPool = when (state) {
                CompanionBehaviorState.DOZE_REST -> listOf("zZ", "~_~")
                CompanionBehaviorState.SIT_PERCH -> listOf("♪", "•_•", "^▽^", "~_~")
                CompanionBehaviorState.APPROACH -> listOf("♪", "><", "•_•")
                CompanionBehaviorState.OBSERVE -> listOf("•_•?", "><", "♪", "~_~")
                else -> emptyList()
            }
            if (ambientPool.isNotEmpty()) {
                showRobotEmoticon(ambientPool[rng.nextInt(ambientPool.size)], 2.1f)
                emoticonAmbientCooldownSec = 11f + rng.nextFloat() * 11f
            }
        }

        // ===== SEQUENTIAL TURN CHAIN (Gaze -> Head -> Shoulders -> Pelvis, Spec Section 5) =====
        val desiredHeadYaw = computeDesiredHeadYaw()
        headYawDeg = expSmoothAngle(headYawDeg, desiredHeadYaw, 11f, dt)
        shoulderYawDeg = expSmoothAngle(shoulderYawDeg, targetYawDeg, 7.5f, dt)
        yawDeg = expSmoothAngle(yawDeg, targetYawDeg, 5.2f, dt)

        val desiredPitch = computeDesiredHeadPitch()
        headPitchDeg = expSmooth(headPitchDeg, desiredPitch, 7f, dt)

        val desiredLean = computeDesiredTorsoLean(hPx)
        torsoLeanDeg = expSmooth(torsoLeanDeg, desiredLean, 9f, dt)

        // Eye openness (0-2s demo squint-and-open, drowsy doze narrowing, normal blink)
        val targetOpenness = when {
            isBlinking -> 0.06f
            voiceState.isActive || doubleTapHoldTimer > 0f -> 1f
            demoActive && state == CompanionBehaviorState.OBSERVE && stateElapsed in 0.45f..1.05f -> 0.30f
            state == CompanionBehaviorState.DOZE_REST -> (1f - ((stateElapsed - 1.5f) / 4.5f).coerceIn(0f, 0.78f))
            else -> 1f
        }
        eyeOpenness = expSmooth(eyeOpenness, targetOpenness, if (isBlinking) 36f else 6f, dt)

        // Spring-damper squash & stretch
        val targetSqX = when (state) {
            CompanionBehaviorState.CROUCH -> 1.15f
            CompanionBehaviorState.JUMP_TO_WALL, CompanionBehaviorState.FALL_RECOVER, CompanionBehaviorState.DESCEND_HOP ->
                1f - (abs(velocity.y) / (hPx * 10f)).coerceIn(0f, 0.14f)
            CompanionBehaviorState.MANUAL_BELLY_REACT -> 1.08f + sin(clock * 28f) * 0.04f
            else -> 1f
        }
        val targetSqY = when (state) {
            CompanionBehaviorState.CROUCH -> 0.84f
            CompanionBehaviorState.JUMP_TO_WALL, CompanionBehaviorState.FALL_RECOVER, CompanionBehaviorState.DESCEND_HOP ->
                1f + (abs(velocity.y) / (hPx * 10f)).coerceIn(0f, 0.16f)
            CompanionBehaviorState.MANUAL_BELLY_REACT -> 0.94f - sin(clock * 28f) * 0.04f
            else -> 1f
        }
        stepSpring(squashX, squashXVel, targetSqX, 240f, 16f, dt).let { (v, dv) -> squashX = v; squashXVel = dv }
        stepSpring(squashY, squashYVel, targetSqY, 240f, 16f, dt).let { (v, dv) -> squashY = v; squashYVel = dv }

        // Secondary follow-through lag for Antenna, Hoodie Drawstrings, and Travel Backpack/Camera!
        val instVel = Vec2((pelvis.x - prevPelvis.x) / dt, (pelvis.y - prevPelvis.y) / dt)
        val antTarget = Vec2((-instVel.x * 0.022f).coerceIn(-hPx * 0.14f, hPx * 0.14f), (-instVel.y * 0.015f).coerceIn(-hPx * 0.09f, hPx * 0.09f))
        stepVecSpring(antennaLag, antennaLagVel, antTarget, 110f, 10f, dt).let { (p, v) -> antennaLag = p; antennaLagVel = v }

        val cordTarget = Vec2((-instVel.x * 0.016f).coerceIn(-hPx * 0.09f, hPx * 0.09f), (-instVel.y * 0.012f).coerceIn(-hPx * 0.06f, hPx * 0.06f))
        stepVecSpring(cordLag, cordLagVel, cordTarget, 130f, 12f, dt).let { (p, v) -> cordLag = p; cordLagVel = v }

        val packTarget = Vec2((-instVel.x * 0.012f).coerceIn(-hPx * 0.06f, hPx * 0.06f), (-instVel.y * 0.018f).coerceIn(-hPx * 0.08f, hPx * 0.08f))
        stepVecSpring(packLag, packLagVel, packTarget, 150f, 14f, dt).let { (p, v) -> packLag = p; packLagVel = v }
    }

    private fun validateDynamicLayout(stage: CompanionStage, hPx: Float) {
        val watchedId = supportWidgetId ?: activeRoute?.widgetId
        if (watchedId == null) return
        val liveWidget = stage.widgets.firstOrNull { !it.excluded && it.id == watchedId }
        val inWidgetDependentState = state in listOf(
            CompanionBehaviorState.CLIMB_SIDE,
            CompanionBehaviorState.HANG_EDGE,
            CompanionBehaviorState.MANTLE_UP,
            CompanionBehaviorState.TURN_FRONT,
            CompanionBehaviorState.SIT_PERCH,
            CompanionBehaviorState.DOZE_REST,
            CompanionBehaviorState.STAND_UP,
            CompanionBehaviorState.DESCEND_CLIMB
        )

        if (liveWidget == null) {
            if (inWidgetDependentState || supportWidgetId == watchedId) {
                // Supporting widget was deleted or scrolled away -> safely release and fall to valid lower surface!
                releaseSupportToFall(hPx)
            } else if (state == CompanionBehaviorState.APPROACH || state == CompanionBehaviorState.CROUCH || state == CompanionBehaviorState.JUMP_TO_WALL) {
                activeRoute = null
                demoActive = false
                enterState(CompanionBehaviorState.OBSERVE, 2.0f)
            }
            return
        }

        val liveRect = liveWidget.physicalRect
        // If widget scrolled too high (head would clip) or off-screen bottom -> release safely!
        if (inWidgetDependentState && (liveRect.top < stage.safeTopPx + hPx * 0.80f || liveRect.top > stage.floorYPx + 12f)) {
            releaseSupportToFall(hPx)
            return
        }

        // If widget shifted smoothly (e.g., user scrolled the LazyColumn), carry contacts cleanly with delta!
        val prevRect = supportWidgetLastRect ?: activeRoute?.widgetRect
        if (prevRect != null && (abs(liveRect.top - prevRect.top) > 0.5f || abs(liveRect.left - prevRect.left) > 0.5f)) {
            val dx = liveRect.left - prevRect.left
            val dy = liveRect.top - prevRect.top
            // Large discontinuous jump (e.g. Fold/Unfold or widget moved across screen) -> safely fall/relocate!
            if (abs(dx) > hPx * 1.4f || abs(dy) > hPx * 1.4f) {
                releaseSupportToFall(hPx)
                return
            }
            if (inWidgetDependentState) {
                pelvis = pelvis + Vec2(dx, dy)
                seatContact = seatContact + Vec2(dx, dy)
                hangLeftHand = hangLeftHand + Vec2(dx, dy)
                hangRightHand = hangRightHand + Vec2(dx, dy)
                mantleKneeContact = mantleKneeContact + Vec2(dx, dy)
                climbLeftHand = climbLeftHand + Vec2(dx, dy)
                climbRightHand = climbRightHand + Vec2(dx, dy)
                climbLeftFoot = climbLeftFoot + Vec2(dx, dy)
                climbRightFoot = climbRightFoot + Vec2(dx, dy)
                climbLHStart = climbLHStart + Vec2(dx, dy)
                climbLHTarget = climbLHTarget + Vec2(dx, dy)
                climbRHStart = climbRHStart + Vec2(dx, dy)
                climbRHTarget = climbRHTarget + Vec2(dx, dy)
                climbLFStart = climbLFStart + Vec2(dx, dy)
                climbLFTarget = climbLFTarget + Vec2(dx, dy)
                climbRFStart = climbRFStart + Vec2(dx, dy)
                climbRFTarget = climbRFTarget + Vec2(dx, dy)
                stanceFootWorld = stanceFootWorld + Vec2(dx, dy)
                swingStartWorld = swingStartWorld + Vec2(dx, dy)
                swingTargetWorld = swingTargetWorld + Vec2(dx, dy)
            }
            activeRoute = activeRoute?.let { r ->
                r.copy(
                    widgetRect = liveRect,
                    wallX = if (r.climbSide < 0) liveRect.left else liveRect.right,
                    approachFloorX = r.approachFloorX + dx,
                    ledgeTopY = liveRect.top,
                    seatX = r.seatX + dx,
                    validSeatMinX = r.validSeatMinX + dx,
                    validSeatMaxX = r.validSeatMaxX + dx
                )
            }
        }
        supportWidgetLastRect = liveRect
    }

    private fun releaseSupportToFall(hPx: Float) {
        supportWidgetId = null
        supportWidgetLastRect = null
        activeRoute = null
        seatPinned = false
        climbWallSide = 0
        isGrounded = false
        demoActive = false
        velocity = Vec2(0f, hPx * 0.25f)
        enterState(CompanionBehaviorState.FALL_RECOVER, 3.0f)
    }

    // ===== STATE HANDLERS =====

    private fun tickObserve(dt: Float, stage: CompanionStage, tuning: CompanionTuning, hPx: Float, floorPelvisY: Float) {
        isGrounded = true
        velocity = Vec2.Zero
        val standSoleY = if (supportWidgetId != null && activeRoute != null) activeRoute!!.ledgeTopY else stage.floorYPx
        pelvis = Vec2(pelvis.x, CompanionRigSpec.pelvisYForStandingSole(standSoleY, hPx))
        targetYawDeg = 0f

        // Occasional subtle camera fidget in Travel outfit when observing
        fiddleCamera = if (!demoActive && stateElapsed > 1.2f && stateElapsed < 2.6f && rng.nextFloat() < 0.01f) 1f
        else expSmooth(fiddleCamera, 0f, 3f, dt)

        // In 20s Demo (0..2s): hands in pocket, gaze turns smoothly to upper corner of target widget at ~1.0s!
        if (demoActive) {
            handsInPockets = true
            val r = activeRoute
            if (r != null && stateElapsed >= 0.85f) {
                gazeTarget = Vec2(r.wallX, r.ledgeTopY)
            }
            if (stateElapsed >= 2.0f) {
                if (r != null) {
                    enterApproach(r, hPx, stage)
                } else {
                    demoActive = false
                }
            }
            return
        }

        if (stateElapsed >= stateDuration) {
            chooseNextAutonomousAction(stage, tuning, hPx, floorPelvisY)
        }
    }

    private fun chooseNextAutonomousAction(stage: CompanionStage, tuning: CompanionTuning, hPx: Float, floorPelvisY: Float) {
        if (tuning.reducedMotion) {
            // Reduced motion mode: stay calm, occasionally shift gaze or slowly sit on floor
            handsInPockets = true
            gazeTarget = Vec2(stage.widthPx * (0.25f + rng.nextFloat() * 0.5f), stage.floorYPx - hPx * (0.8f + rng.nextFloat() * 1.5f))
            enterState(CompanionBehaviorState.OBSERVE, 6.0f + rng.nextFloat() * 4.0f)
            return
        }

        val act = tuning.activityLevel.coerceIn(0.10f, 0.85f)
        // Responsive scaling: 느긋(0.15)->22%, 차분(0.25)->38%, 탐험(0.40)->64%, 활발(0.60)->88%!
        val moveProb = (act * 1.48f).coerceIn(0.20f, 0.90f)
        val idleScale = (1.35f - act * 1.45f).coerceIn(0.35f, 1.20f)
        val roll = rng.nextFloat()
        if (roll > moveProb) {
            handsInPockets = rng.nextFloat() < 0.72f
            val candidates = CompanionGeometry.findClimbCandidates(stage, hPx, pelvis.x, lastWidgetId)
            gazeTarget = candidates.firstOrNull()?.let { Vec2(it.wallX, it.ledgeTopY) }
                ?: Vec2(stage.widthPx * (0.2f + rng.nextFloat() * 0.6f), stage.floorYPx - hPx)
            enterState(CompanionBehaviorState.OBSERVE, (1.8f + rng.nextFloat() * 2.4f) * idleScale)
            return
        }

        // Active exploration!
        val candidates = CompanionGeometry.findClimbCandidates(stage, hPx, pelvis.x, lastWidgetId)
        if (candidates.isNotEmpty() && rng.nextFloat() < 0.62f) {
            val topPool = candidates.take(min(3, candidates.size))
            val picked = topPool[rng.nextInt(topPool.size)]
            enterApproach(picked, hPx, stage)
        } else {
            // Smooth stroll along the dock/floor (guarantee a meaningful visible stroll distance!)
            val minX = stage.safeLeftPx + hPx * 0.38f
            val maxX = (stage.safeRightPx - hPx * 0.38f).coerceAtLeast(minX + hPx)
            val farHalf = if (pelvis.x > (minX + maxX) * 0.5f) {
                minX + (maxX - minX) * (0.08f + rng.nextFloat() * 0.34f)
            } else {
                minX + (maxX - minX) * (0.58f + rng.nextFloat() * 0.34f)
            }
            val destX = CompanionGeometry.findSafeLandingX(
                preferredX = farHalf,
                fromY = stage.floorYPx,
                hPx = hPx,
                stage = stage
            )
            if (abs(destX - pelvis.x) > hPx * 0.45f) {
                activeRoute = null
                handsInPockets = false
                moveTarget = Vec2(destX, stage.floorYPx)
                startWalkCycle(destX, stage.floorYPx, hPx, fast = act >= 0.50f)
                enterState(CompanionBehaviorState.APPROACH, 6.0f)
            } else {
                enterState(CompanionBehaviorState.OBSERVE, 1.5f * idleScale)
            }
        }
    }

    private fun enterApproach(route: ClimbRouteCandidate, hPx: Float, stage: CompanionStage) {
        activeRoute = route
        supportWidgetLastRect = route.widgetRect
        handsInPockets = false
        gazeTarget = Vec2(route.wallX, route.ledgeTopY)
        moveTarget = Vec2(route.approachFloorX, stage.floorYPx)
        startWalkCycle(route.approachFloorX, stage.floorYPx, hPx, fast = false)
        enterState(CompanionBehaviorState.APPROACH, 6.0f)
    }

    private fun tickApproach(dt: Float, stage: CompanionStage, tuning: CompanionTuning, hPx: Float, floorPelvisY: Float) {
        val target = moveTarget
        if (target == null) {
            enterState(CompanionBehaviorState.OBSERVE, 2.0f)
            return
        }

        val dx = target.x - pelvis.x
        val dist = abs(dx)
        val arrived = dist <= hPx * 0.05f

        if (arrived) {
            pelvis = Vec2(target.x, floorPelvisY)
            velocity = Vec2.Zero
            walkCycleActive = false
            initStandingFeet(hPx, stage.floorYPx)
            val route = activeRoute
            if (route != null) {
                // Look up to gauge widget height before crouching! (Spec Section 1: 2-5s)
                targetYawDeg = if (route.climbSide < 0) 90f else -90f
                gazeTarget = Vec2(route.wallX, route.ledgeTopY)
                if (stateElapsed >= 0.35f) {
                    enterState(CompanionBehaviorState.CROUCH, tuning.crouchDurationSec)
                }
            } else {
                val idleScale = (1.35f - tuning.activityLevel * 1.45f).coerceIn(0.35f, 1.20f)
                enterState(CompanionBehaviorState.OBSERVE, (2.0f + rng.nextFloat() * 2.2f) * idleScale)
            }
            return
        }

        // Advance physical walking cycle with LOCKED stance foot (zero foot slip!)
        targetYawDeg = if (dx >= 0f) 90f else -90f
        stepWalkCycle(dt, target.x, stage.floorYPx, tuning, hPx)

        // Watchdog
        if (stateElapsed > 7.5f) {
            enterState(CompanionBehaviorState.OBSERVE, 2.5f)
        }
    }

    private fun tickCrouch(dt: Float, stage: CompanionStage, tuning: CompanionTuning, hPx: Float) {
        val route = activeRoute
        if (route == null) {
            enterState(CompanionBehaviorState.OBSERVE, 2.0f)
            return
        }
        val standY = CompanionRigSpec.pelvisYForStandingSole(stage.floorYPx, hPx)
        val crouchDrop = hPx * 0.075f * sin((stateElapsed / tuning.crouchDurationSec).coerceIn(0f, 1f) * PI.toFloat() * 0.5f)
        pelvis = Vec2(pelvis.x, standY + crouchDrop)
        targetYawDeg = if (route.climbSide < 0) 90f else -90f
        gazeTarget = Vec2(route.wallX, route.ledgeTopY)

        if (stateElapsed >= tuning.crouchDurationSec) {
            // Compute exact physical jump impulse: vy = -sqrt(2 * g * h) (Spec Section 5!)
            val g = tuning.gravityH * hPx
            val grabRiseH = min(route.climbHeightPx * 0.55f, hPx * 0.52f).coerceAtLeast(hPx * 0.24f)
            val vy = -sqrt(2f * g * grabRiseH)
            val wallBodyX = route.wallX + route.climbSide * (hPx * 0.125f)
            val vx = (wallBodyX - pelvis.x) * 3.4f
            velocity = Vec2(vx, vy)
            isGrounded = false
            squashX = 0.86f
            squashY = 1.18f
            enterState(CompanionBehaviorState.JUMP_TO_WALL, 1.2f)
        }
    }

    private fun tickJumpToWall(dt: Float, stage: CompanionStage, tuning: CompanionTuning, hPx: Float) {
        val route = activeRoute
        if (route == null) {
            enterState(CompanionBehaviorState.FALL_RECOVER, 2.0f)
            return
        }
        val g = tuning.gravityH * hPx
        velocity = Vec2(velocity.x, velocity.y + g * dt)
        pelvis = pelvis + velocity * dt

        val wallBodyX = route.wallX + route.climbSide * (hPx * 0.125f)
        val reachedApexOrWall = (velocity.y >= -hPx * 0.45f && stateElapsed > 0.14f) ||
            abs(pelvis.x - wallBodyX) < hPx * 0.06f

        if (reachedApexOrWall) {
            pelvis = Vec2(wallBodyX, pelvis.y.coerceAtLeast(route.ledgeTopY + hPx * 0.24f))
            velocity = Vec2.Zero
            enterClimbSide(route, hPx)
        } else if (stateElapsed > 1.0f) {
            enterClimbSide(route, hPx)
        }
    }

    private fun enterClimbSide(route: ClimbRouteCandidate, hPx: Float) {
        activeRoute = route
        supportWidgetId = route.widgetId
        supportWidgetLastRect = route.widgetRect
        climbWallSide = route.climbSide
        isGrounded = false
        handsInPockets = false
        // Face slightly toward the wall (3/4 back-side view matching Row 3 Col 1-2 of sheet!)
        targetYawDeg = if (route.climbSide < 0) 135f else -135f
        gazeTarget = Vec2(route.wallX, route.ledgeTopY)

        val wallX = route.wallX
        val wallBodyX = wallX + route.climbSide * (hPx * 0.125f)
        val minClimbPelvisY = route.ledgeTopY + hPx * 0.24f
        pelvis = Vec2(wallBodyX, pelvis.y.coerceAtLeast(minClimbPelvisY))
        val shoulderY = pelvis.y - CompanionRigSpec.SHOULDER_ABOVE_PELVIS_H * hPx
        val soleOff = CompanionRigSpec.SOLE_BELOW_ANKLE_H * hPx
        // Lock initial 4-point contacts cleanly inside 2-bone IK reach on the widget's vertical side edge!
        climbLeftHand = Vec2(wallX, (shoulderY - hPx * 0.06f).coerceAtLeast(route.ledgeTopY))
        climbRightHand = Vec2(wallX, (shoulderY - hPx * 0.01f).coerceAtLeast(route.ledgeTopY))
        climbLeftFoot = Vec2(wallX, pelvis.y + hPx * 0.08f + soleOff)
        climbRightFoot = Vec2(wallX, pelvis.y + hPx * 0.12f + soleOff)
        climbPhaseRightHand = true
        planNextClimbStride(route, hPx)
        enterState(CompanionBehaviorState.CLIMB_SIDE, 9.0f)
    }

    private fun planNextClimbStride(route: ClimbRouteCandidate, hPx: Float) {
        val stepH = hPx * 0.145f
        val wallX = route.wallX
        val soleOff = CompanionRigSpec.SOLE_BELOW_ANKLE_H * hPx
        climbStepT = 0f
        climbLHStart = climbLeftHand
        climbRHStart = climbRightHand
        climbLFStart = climbLeftFoot
        climbRFStart = climbRightFoot

        if (climbPhaseRightHand) {
            // Contralateral: Right Hand + Left Foot move UP; Left Hand + Right Foot stay LOCKED!
            climbLHTarget = climbLeftHand
            climbRFTarget = climbRightFoot
            climbRHTarget = Vec2(wallX, max(route.ledgeTopY, climbLeftHand.y - stepH))
            climbLFTarget = Vec2(wallX, max(route.ledgeTopY + hPx * 0.30f + soleOff, climbRightFoot.y - stepH))
        } else {
            // Contralateral: Left Hand + Right Foot move UP; Right Hand + Left Foot stay LOCKED!
            climbRHTarget = climbRightHand
            climbLFTarget = climbLeftFoot
            climbLHTarget = Vec2(wallX, max(route.ledgeTopY, climbRightHand.y - stepH))
            climbRFTarget = Vec2(wallX, max(route.ledgeTopY + hPx * 0.30f + soleOff, climbLeftFoot.y - stepH))
        }
    }

    private fun tickClimbSide(dt: Float, stage: CompanionStage, tuning: CompanionTuning, hPx: Float) {
        val route = activeRoute ?: run { releaseSupportToFall(hPx); return }
        val stepDur = tuning.climbStepDurationSec
        climbStepT = (climbStepT + dt / stepDur).coerceAtMost(1f)
        val ease = smoothStep(climbStepT)
        val wallOut = route.climbSide * hPx * 0.045f * sin(climbStepT * PI.toFloat())

        if (climbPhaseRightHand) {
            // LeftHand & RightFoot stay strictly PINNED!
            climbLeftHand = climbLHStart
            climbRightFoot = climbRFStart
            climbRightHand = Vec2.lerp(climbRHStart, climbRHTarget, ease) + Vec2(wallOut, 0f)
            climbLeftFoot = Vec2.lerp(climbLFStart, climbLFTarget, ease) + Vec2(wallOut, 0f)
        } else {
            // RightHand & LeftFoot stay strictly PINNED!
            climbRightHand = climbRHStart
            climbLeftFoot = climbLFStart
            climbLeftHand = Vec2.lerp(climbLHStart, climbLHTarget, ease) + Vec2(wallOut, 0f)
            climbRightFoot = Vec2.lerp(climbRFStart, climbRFTarget, ease) + Vec2(wallOut, 0f)
        }

        // Keep pelvis inside exact 2-bone IK reach of the pinned hand & pinned foot!
        val pinnedHand = if (climbPhaseRightHand) climbLeftHand else climbRightHand
        val pinnedFoot = if (climbPhaseRightHand) climbRightFoot else climbLeftFoot
        val soleOff = CompanionRigSpec.SOLE_BELOW_ANKLE_H * hPx
        val pinnedAnkleY = pinnedFoot.y - soleOff

        val avgHandY = (climbLeftHand.y + climbRightHand.y) * 0.5f
        val avgAnkleY = (climbLeftFoot.y + climbRightFoot.y) * 0.5f - soleOff
        val desiredPelvisY = ((avgHandY + CompanionRigSpec.SHOULDER_ABOVE_PELVIS_H * hPx) * 0.5f +
            (avgAnkleY - hPx * 0.08f) * 0.5f)

        val wallBodyX = route.wallX + route.climbSide * (hPx * 0.125f)
        val handMinY = pinnedHand.y + CompanionRigSpec.SHOULDER_ABOVE_PELVIS_H * hPx - hPx * 0.15f
        val handMaxY = pinnedHand.y + CompanionRigSpec.SHOULDER_ABOVE_PELVIS_H * hPx + hPx * 0.15f
        val footMinY = pinnedAnkleY - hPx * 0.135f
        val footMaxY = pinnedAnkleY + hPx * 0.10f
        val safeLow = max(handMinY, footMinY)
        val safeHigh = min(handMaxY, footMaxY)
        val clampedY = if (safeLow <= safeHigh) desiredPelvisY.coerceIn(safeLow, safeHigh)
        else (safeLow + safeHigh) * 0.5f

        pelvis = Vec2(wallBodyX, clampedY.coerceAtLeast(route.ledgeTopY + hPx * 0.18f))

        if (climbStepT >= 1f) {
            // Reached the top edge with either hand? Transition cleanly to HANG_EDGE!
            val highestHandY = min(climbLeftHand.y, climbRightHand.y)
            if (highestHandY <= route.ledgeTopY + hPx * 0.04f) {
                enterHangEdge(route, hPx)
            } else {
                climbPhaseRightHand = !climbPhaseRightHand
                planNextClimbStride(route, hPx)
            }
        }
        if (stateElapsed > 12f) {
            enterHangEdge(route, hPx)
        }
    }

    private fun enterHangEdge(route: ClimbRouteCandidate, hPx: Float) {
        activeRoute = route
        supportWidgetId = route.widgetId
        supportWidgetLastRect = route.widgetRect
        climbWallSide = route.climbSide
        targetYawDeg = if (route.climbSide < 0) 160f else -160f // Back-facing hang (Row 3 Col 2!)
        val innerX = route.wallX - route.climbSide * min(route.cornerRadiusPx * 0.25f, hPx * 0.04f)
        hangLeftHand = Vec2(innerX - hPx * 0.105f, route.ledgeTopY)
        hangRightHand = Vec2(innerX + hPx * 0.105f, route.ledgeTopY)
        val hangPelvisX = innerX + route.climbSide * (hPx * 0.055f)
        val hangPelvisY = route.ledgeTopY + CompanionRigSpec.SHOULDER_ABOVE_PELVIS_H * hPx + hPx * 0.13f
        pelvis = Vec2(hangPelvisX, hangPelvisY)
        enterState(CompanionBehaviorState.HANG_EDGE, 0.85f)
    }

    private fun tickHangEdge(dt: Float, stage: CompanionStage, tuning: CompanionTuning, hPx: Float) {
        val route = activeRoute ?: run { releaseSupportToFall(hPx); return }
        // Pelvis drops slightly under gravity & does ONE gentle damped swing (Spec Section 1: 8-10s & Section 5!)
        val t = (stateElapsed / stateDuration).coerceIn(0f, 1f)
        val swing = sin(t * PI.toFloat() * 2f) * exp(-t * 2.2f) * hPx * 0.035f
        val innerX = (hangLeftHand.x + hangRightHand.x) * 0.5f
        val hangPelvisX = innerX + route.climbSide * (hPx * 0.055f) + swing
        val hangPelvisY = route.ledgeTopY + CompanionRigSpec.SHOULDER_ABOVE_PELVIS_H * hPx + hPx * 0.14f
        pelvis = Vec2(hangPelvisX, hangPelvisY)
        gazeTarget = Vec2(route.seatX, route.ledgeTopY)

        if (stateElapsed >= stateDuration) {
            enterMantleUp(route, hPx)
        }
    }

    private fun enterMantleUp(route: ClimbRouteCandidate, hPx: Float) {
        activeRoute = route
        supportWidgetId = route.widgetId
        supportWidgetLastRect = route.widgetRect
        val handsMidX = (hangLeftHand.x + hangRightHand.x) * 0.5f
        val kneeX = handsMidX - route.climbSide * (hPx * 0.035f)
        mantleKneeContact = Vec2(kneeX, route.ledgeTopY)
        enterState(CompanionBehaviorState.MANTLE_UP, 1.10f)
    }

    private fun tickMantleUp(dt: Float, stage: CompanionStage, tuning: CompanionTuning, hPx: Float) {
        val route = activeRoute ?: run { releaseSupportToFall(hPx); return }
        val t = (stateElapsed / stateDuration).coerceIn(0f, 1f)
        // 4 sequential sub-phases (Spec Section 5: 팔꿈치 굽힘 -> 가슴 이동 -> 한쪽 무릎 올리기 -> 골반 넘기기 -> 반대 발!)
        val handsMidX = (hangLeftHand.x + hangRightHand.x) * 0.5f
        val startX = handsMidX + route.climbSide * (hPx * 0.055f)
        val startY = route.ledgeTopY + CompanionRigSpec.SHOULDER_ABOVE_PELVIS_H * hPx + hPx * 0.14f
        val endX = mantleKneeContact.x
        val endY = route.ledgeTopY - hPx * 0.038f

        val px = when {
            t < 0.35f -> startX + (handsMidX - startX) * smoothStep(t / 0.35f)
            t < 0.70f -> handsMidX + (endX - handsMidX) * smoothStep((t - 0.35f) / 0.35f)
            else -> endX
        }
        val py = when {
            t < 0.35f -> startY + ((route.ledgeTopY + hPx * 0.14f) - startY) * smoothStep(t / 0.35f)
            t < 0.70f -> (route.ledgeTopY + hPx * 0.14f) + ((endY - hPx * 0.006f) - (route.ledgeTopY + hPx * 0.14f)) * smoothStep((t - 0.35f) / 0.35f)
            else -> (endY - hPx * 0.006f) + (endY - (endY - hPx * 0.006f)) * smoothStep((t - 0.70f) / 0.30f)
        }
        pelvis = Vec2(px, py)
        targetYawDeg = if (t > 0.65f) (if (route.climbSide < 0) 75f else -75f) else (if (route.climbSide < 0) 145f else -145f)

        if (t >= 1f) {
            enterTurnFront(route, hPx)
        }
    }

    private fun enterTurnFront(route: ClimbRouteCandidate, hPx: Float) {
        activeRoute = route
        supportWidgetId = route.widgetId
        climbWallSide = 0
        targetYawDeg = 0f
        gazeTarget = Vec2(route.seatX, route.ledgeTopY + hPx * 0.8f)
        enterState(CompanionBehaviorState.TURN_FRONT, 0.75f)
    }

    private fun tickTurnFront(dt: Float, hPx: Float) {
        val route = activeRoute ?: run { releaseSupportToFall(hPx); return }
        val targetPelvis = Vec2(route.seatX, CompanionRigSpec.pelvisYForSeatedLedge(route.ledgeTopY, hPx))
        pelvis = Vec2(expSmooth(pelvis.x, targetPelvis.x, 10f, dt), expSmooth(pelvis.y, targetPelvis.y, 10f, dt))
        if (stateElapsed >= stateDuration) {
            enterSitPerch(route, hPx)
        }
    }

    private fun enterSitPerch(route: ClimbRouteCandidate, hPx: Float) {
        activeRoute = route
        supportWidgetId = route.widgetId
        supportWidgetLastRect = route.widgetRect
        lastWidgetId = route.widgetId
        climbWallSide = 0
        targetYawDeg = 0f
        seatPinned = true
        seatContact = Vec2(route.seatX, route.ledgeTopY)
        pelvis = Vec2(route.seatX, CompanionRigSpec.pelvisYForSeatedLedge(route.ledgeTopY, hPx))
        velocity = Vec2.Zero
        isGrounded = true
        handsInPockets = false
        enterState(CompanionBehaviorState.SIT_PERCH, if (demoActive) 1.25f else (2.5f + rng.nextFloat() * 2.5f))
    }

    private fun tickSitPerch(dt: Float, tuning: CompanionTuning, hPx: Float) {
        val route = activeRoute ?: run { releaseSupportToFall(hPx); return }
        // Lock seat contact strictly on widget top edge (0.0dp gap!)
        seatPinned = true
        seatContact = Vec2(route.seatX, route.ledgeTopY)
        pelvis = Vec2(route.seatX, CompanionRigSpec.pelvisYForSeatedLedge(route.ledgeTopY, hPx))
        targetYawDeg = 0f

        if (stateElapsed >= stateDuration) {
            val idleScale = (1.35f - tuning.activityLevel.coerceIn(0.05f, 0.85f) * 1.45f).coerceIn(0.35f, 1.20f)
            enterState(
                CompanionBehaviorState.DOZE_REST,
                if (demoActive) 8.0f else ((5.0f + rng.nextFloat() * 5.0f) * idleScale)
            )
        }
    }

    private fun tickDozeRest(dt: Float, stage: CompanionStage, tuning: CompanionTuning, hPx: Float) {
        val route = activeRoute ?: run { releaseSupportToFall(hPx); return }
        seatPinned = true
        seatContact = Vec2(route.seatX, route.ledgeTopY)
        pelvis = Vec2(route.seatX, CompanionRigSpec.pelvisYForSeatedLedge(route.ledgeTopY, hPx))
        targetYawDeg = 0f

        if (stateElapsed >= stateDuration) {
            if (demoActive) {
                demoActive = false
                // Stay peacefully resting a little longer after demo finishes
                stateDuration = 5.0f
                stateElapsed = 2.0f
            } else if (!tuning.reducedMotion) {
                enterState(CompanionBehaviorState.STAND_UP, 0.75f)
            } else {
                stateElapsed = 2.0f
            }
        }
    }

    private fun tickStandUp(dt: Float, stage: CompanionStage, tuning: CompanionTuning, hPx: Float) {
        val route = activeRoute ?: run { releaseSupportToFall(hPx); return }
        val t = (stateElapsed / stateDuration).coerceIn(0f, 1f)
        val sitY = CompanionRigSpec.pelvisYForSeatedLedge(route.ledgeTopY, hPx)
        val standY = CompanionRigSpec.pelvisYForStandingSole(route.ledgeTopY, hPx)
        seatPinned = t < 0.35f
        pelvis = Vec2(route.seatX, sitY + (standY - sitY) * smoothStep(t))

        if (t >= 1f) {
            seatPinned = false
            beginDescend(stage, hPx)
        }
    }

    private fun beginDescend(stage: CompanionStage, hPx: Float) {
        val route = activeRoute
        if (route == null) {
            releaseSupportToFall(hPx)
            return
        }
        val dropH = (stage.floorYPx - route.ledgeTopY).coerceAtLeast(0f)
        // Spec Section 5: "낮은 곳은 살짝 뛰어내리고 높은 곳은 몸을 돌려 손으로 매달린 뒤 내려간다"
        if (dropH <= hPx * 1.45f) {
            val safeX = CompanionGeometry.findSafeLandingX(
                preferredX = route.approachFloorX,
                fromY = route.ledgeTopY,
                hPx = hPx,
                stage = stage
            )
            val dx = safeX - pelvis.x
            supportWidgetId = null
            ignoreWidgetIdDuringFall = route.widgetId
            isGrounded = false
            velocity = Vec2((dx * 1.6f).coerceIn(-hPx * 2.4f, hPx * 2.4f), -hPx * 1.6f)
            targetYawDeg = if (dx >= 0f) 90f else -90f
            enterState(CompanionBehaviorState.DESCEND_HOP, 2.5f)
        } else {
            // High widget -> turn around, hang on top edge & climb safely down!
            climbWallSide = route.climbSide
            targetYawDeg = if (route.climbSide < 0) 145f else -145f
            enterState(CompanionBehaviorState.DESCEND_CLIMB, 7.0f)
        }
    }

    private fun tickDescendClimb(dt: Float, stage: CompanionStage, hPx: Float, floorPelvisY: Float) {
        val route = activeRoute ?: run { releaseSupportToFall(hPx); return }
        val wallBodyX = route.wallX + route.climbSide * (hPx * 0.20f)
        val descendSpeed = hPx * 0.85f
        pelvis = Vec2(expSmooth(pelvis.x, wallBodyX, 10f, dt), pelvis.y + descendSpeed * dt)
        climbLeftHand = Vec2(route.wallX, max(route.ledgeTopY, pelvis.y - hPx * 0.22f))
        climbRightHand = Vec2(route.wallX, max(route.ledgeTopY, pelvis.y - hPx * 0.14f))
        climbLeftFoot = Vec2(route.wallX, min(stage.floorYPx, pelvis.y + hPx * 0.22f))
        climbRightFoot = Vec2(route.wallX, min(stage.floorYPx, pelvis.y + hPx * 0.26f))

        if (pelvis.y >= floorPelvisY - 2f) {
            pelvis = Vec2(wallBodyX, floorPelvisY)
            supportWidgetId = null
            activeRoute = null
            climbWallSide = 0
            isGrounded = true
            initStandingFeet(hPx, stage.floorYPx)
            triggerLandingSquash(0.55f)
            handsInPockets = true
            enterState(CompanionBehaviorState.OBSERVE, 3.5f + rng.nextFloat() * 3.0f)
        }
    }

    private fun tickAirPhysics(dt: Float, stage: CompanionStage, tuning: CompanionTuning, hPx: Float, allowLedgeLand: Boolean) {
        val g = tuning.gravityH * hPx
        val prevSoleY = CompanionRigSpec.standingFootSoleY(pelvis.y, hPx)
        velocity = Vec2(velocity.x, velocity.y + g * dt)
        pelvis = pelvis + velocity * dt
        val currSoleY = CompanionRigSpec.standingFootSoleY(pelvis.y, hPx)

        // Bounce gently off screen edges
        val minX = stage.safeLeftPx + hPx * 0.22f
        val maxX = (stage.safeRightPx - hPx * 0.22f).coerceAtLeast(minX)
        if (pelvis.x < minX) {
            pelvis = Vec2(minX, pelvis.y)
            velocity = Vec2(abs(velocity.x) * 0.5f, velocity.y)
        } else if (pelvis.x > maxX) {
            pelvis = Vec2(maxX, pelvis.y)
            velocity = Vec2(-abs(velocity.x) * 0.5f, velocity.y)
        }

        // Swept collision check against widget top ledges (Spec Section 5!)
        if (allowLedgeLand && velocity.y > 0f) {
            val hit = CompanionGeometry.findSweptLandingLedge(
                prevSoleY = prevSoleY,
                currSoleY = currSoleY,
                pelvisX = pelvis.x,
                hPx = hPx,
                stage = stage,
                ignoreWidgetId = ignoreWidgetIdDuringFall
            )
            if (hit != null) {
                val r = hit.physicalRect
                val inset = max(hit.cornerRadiusPx * 0.8f, hPx * 0.14f)
                val route = ClimbRouteCandidate(
                    widgetId = hit.id,
                    widgetRect = r,
                    cornerRadiusPx = hit.cornerRadiusPx,
                    climbSide = -1,
                    wallX = r.left,
                    approachFloorX = r.left - hPx * 0.24f,
                    ledgeTopY = r.top,
                    seatX = pelvis.x.coerceIn(r.left + inset, r.right - inset),
                    validSeatMinX = r.left + inset,
                    validSeatMaxX = r.right - inset,
                    climbHeightPx = (stage.floorYPx - r.top).coerceAtLeast(0f),
                    priorityScore = 1f
                )
                activeRoute = route
                supportWidgetId = hit.id
                supportWidgetLastRect = r
                ignoreWidgetIdDuringFall = null
                val impact = (velocity.y / (hPx * 6f)).coerceIn(0.4f, 1.3f)
                velocity = Vec2.Zero
                isGrounded = true
                pelvis = Vec2(route.seatX, CompanionRigSpec.pelvisYForStandingSole(r.top, hPx))
                initStandingFeet(hPx, r.top)
                triggerLandingSquash(impact)
                enterSitPerch(route, hPx)
                return
            }
        }

        // Floor landing
        val floorPelvisY = CompanionRigSpec.pelvisYForStandingSole(stage.floorYPx, hPx)
        if (pelvis.y >= floorPelvisY) {
            pelvis = Vec2(pelvis.x, floorPelvisY)
            val impact = (velocity.y / (hPx * 6f)).coerceIn(0.4f, 1.3f)
            if (state == CompanionBehaviorState.MANUAL_SLIDE && abs(velocity.x) > hPx * 0.55f) {
                velocity = Vec2(velocity.x * (1f - 4.2f * dt).coerceAtLeast(0.6f), 0f)
                if (stateElapsed < 1.6f) return
            }
            velocity = Vec2.Zero
            isGrounded = true
            supportWidgetId = null
            ignoreWidgetIdDuringFall = null
            initStandingFeet(hPx, stage.floorYPx)
            triggerLandingSquash(impact)
            handsInPockets = true
            enterState(CompanionBehaviorState.OBSERVE, 2.6f + rng.nextFloat() * 2.4f)
        }
    }

    private fun tickDodgeAside(dt: Float, stage: CompanionStage, tuning: CompanionTuning, hPx: Float) {
        val target = moveTarget ?: run { enterState(CompanionBehaviorState.OBSERVE, 2.0f); return }
        val dx = target.x - pelvis.x
        if (abs(dx) <= hPx * 0.06f || stateElapsed >= stateDuration) {
            pelvis = Vec2(target.x, CompanionRigSpec.pelvisYForStandingSole(target.y, hPx))
            velocity = Vec2.Zero
            walkCycleActive = false
            initStandingFeet(hPx, target.y)
            enterState(if (supportWidgetId != null) CompanionBehaviorState.SIT_PERCH else CompanionBehaviorState.OBSERVE, 2.5f)
            return
        }
        targetYawDeg = if (dx >= 0f) 90f else -90f
        stepWalkCycle(dt, target.x, target.y, tuning, hPx)
    }

    // ===== LOCKED-FOOT WALKING GAIT (Zero Foot Slip!) =====

    private fun initStandingFeet(hPx: Float, soleY: Float) {
        val half = CompanionRigSpec.HIP_HALF_SPAN_H * hPx * 0.85f
        stanceIsLeft = true
        stanceFootWorld = Vec2(pelvis.x - half, soleY)
        swingStartWorld = Vec2(pelvis.x + half, soleY)
        swingTargetWorld = swingStartWorld
        stepProgress = 1f
        walkCycleActive = false
    }

    private fun startWalkCycle(destX: Float, soleY: Float, hPx: Float, fast: Boolean) {
        isRunning = fast
        walkCycleActive = true
        stanceIsLeft = true
        stanceFootWorld = Vec2(pelvis.x, soleY)
        swingStartWorld = Vec2(pelvis.x, soleY)
        planNextWalkStep(destX, soleY, hPx)
    }

    private fun planNextWalkStep(destX: Float, soleY: Float, hPx: Float) {
        val dx = destX - pelvis.x
        val dir = if (dx >= 0f) 1f else -1f
        val remaining = abs(dx)
        val fullStride = hPx * (if (isRunning) 0.28f else 0.21f)
        // Spec Section 1: "마지막 두 걸음은 짧아진다" — natural stride shortening near target!
        val strideLen = when {
            remaining <= fullStride * 0.9f -> remaining
            remaining <= fullStride * 2.1f -> remaining * 0.52f
            else -> fullStride
        }
        swingStartWorld = swingTargetWorld
        swingTargetWorld = Vec2((pelvis.x + dir * strideLen).let { nx ->
            if (dir > 0f) min(nx, destX) else max(nx, destX)
        }, soleY)
        stepProgress = 0f
        val speedPx = hPx * (if (isRunning) 1.80f else 0.88f)
        stepDuration = (strideLen / max(speedPx, 1f)).coerceIn(0.18f, 0.36f)
    }

    private fun stepWalkCycle(dt: Float, destX: Float, soleY: Float, tuning: CompanionTuning, hPx: Float) {
        if (!walkCycleActive) startWalkCycle(destX, soleY, hPx, fast = false)
        stepProgress = (stepProgress + dt / stepDuration).coerceAtMost(1f)
        // Pelvis moves smoothly over the locked stance foot along a natural inverted-pendulum arc!
        val stepEase = smoothStep(stepProgress)
        val targetPelvisX = stanceFootWorld.x + (swingTargetWorld.x - stanceFootWorld.x) * 0.52f * stepEase
        val soleOff = CompanionRigSpec.SOLE_BELOW_ANKLE_H * hPx
        val maxLegReach = (CompanionRigSpec.THIGH_H + CompanionRigSpec.SHIN_H) * hPx * 0.97f
        val lateralScale = abs(cos(yawDeg * PI.toFloat() / 180f)).coerceAtLeast(0.28f)
        val hipSpan = CompanionRigSpec.HIP_HALF_SPAN_H * hPx * lateralScale
        val stanceHipX = targetPelvisX + (if (stanceIsLeft) -hipSpan else hipSpan)
        val dxStance = abs(stanceHipX - stanceFootWorld.x)
        val maxDy = sqrt((maxLegReach * maxLegReach - dxStance * dxStance).coerceAtLeast((hPx * 0.13f) * (hPx * 0.13f)))
        val standAnkleDy = (CompanionRigSpec.PELVIS_FROM_SOLE_H - CompanionRigSpec.SOLE_BELOW_ANKLE_H) * hPx
        val bob = sin(stepProgress * PI.toFloat()) * hPx * (if (isRunning) 0.014f else 0.008f)
        val targetAnkleDy = min(standAnkleDy + bob, maxDy)
        val targetPelvisY = (soleY - soleOff) - targetAnkleDy
        pelvis = Vec2(targetPelvisX, targetPelvisY)
        velocity = Vec2((pelvis.x - prevPelvis.x) / dt, (pelvis.y - prevPelvis.y) / dt)

        if (stepProgress >= 1f) {
            // Swap stance & swing foot cleanly at exact contact coordinate!
            val landed = swingTargetWorld
            swingTargetWorld = stanceFootWorld
            stanceFootWorld = landed
            stanceIsLeft = !stanceIsLeft
            if (abs(destX - pelvis.x) > hPx * 0.05f) {
                planNextWalkStep(destX, soleY, hPx)
            }
        }
    }

    // ===== 2-BONE IK LIMB SOLVER & SNAPSHOT BUILDER =====

    private fun solveAndPublishSnapshot(stage: CompanionStage, tuning: CompanionTuning, hPx: Float) {
        val shoulderY = pelvis.y - CompanionRigSpec.SHOULDER_ABOVE_PELVIS_H * hPx
        val yawRad = yawDeg * PI.toFloat() / 180f
        val isClimbingState = state == CompanionBehaviorState.CLIMB_SIDE || state == CompanionBehaviorState.DESCEND_CLIMB
        val lateralScale = if (isClimbingState) 0.22f else abs(cos(yawRad)).coerceAtLeast(0.28f)
        val shoulderSpan = CompanionRigSpec.SHOULDER_HALF_SPAN_H * hPx * lateralScale
        val hipSpan = CompanionRigSpec.HIP_HALF_SPAN_H * hPx * lateralScale

        val leftShoulder = Vec2(pelvis.x - shoulderSpan, shoulderY)
        val rightShoulder = Vec2(pelvis.x + shoulderSpan, shoulderY)
        val leftHip = Vec2(pelvis.x - hipSpan, pelvis.y)
        val rightHip = Vec2(pelvis.x + hipSpan, pelvis.y)

        val upperArm = CompanionRigSpec.UPPER_ARM_H * hPx
        val forearm = CompanionRigSpec.FOREARM_H * hPx
        val thigh = CompanionRigSpec.THIGH_H * hPx
        val shin = CompanionRigSpec.SHIN_H * hPx
        val soleOff = CompanionRigSpec.SOLE_BELOW_ANKLE_H * hPx
        val palmOff = CompanionRigSpec.HAND_RADIUS_H * hPx * 0.55f

        val faceDir = if (yawDeg >= 0f) 1f else -1f
        var worstErr = 0f

        fun solveLimb(root: Vec2, target: Vec2, l1: Float, l2: Float, bendSign: Float, pinned: Boolean, pocket: Boolean = false): LimbIKState {
            val (mid, end) = CompanionGeometry.solveTwoBoneIK(root, target, l1, l2, bendSign)
            if (pinned) {
                val err = end.distTo(target)
                if (err > worstErr) worstErr = err
            }
            return LimbIKState(root = root, mid = mid, end = end, pinned = pinned, pinnedContact = target, inPocket = pocket)
        }

        when (state) {
            CompanionBehaviorState.CLIMB_SIDE, CompanionBehaviorState.DESCEND_CLIMB -> {
                val wallBend = if (climbWallSide < 0) -1f else 1f
                // When climbPhaseRightHand == true: RightHand + LeftFoot move, LeftHand + RightFoot are PINNED!
                val lHandPinned = state == CompanionBehaviorState.CLIMB_SIDE && climbPhaseRightHand
                val rHandPinned = state == CompanionBehaviorState.CLIMB_SIDE && !climbPhaseRightHand
                val lFootPinned = state == CompanionBehaviorState.CLIMB_SIDE && !climbPhaseRightHand
                val rFootPinned = state == CompanionBehaviorState.CLIMB_SIDE && climbPhaseRightHand

                leftArm = solveLimb(leftShoulder, climbLeftHand, upperArm, forearm, wallBend, pinned = lHandPinned)
                rightArm = solveLimb(rightShoulder, climbRightHand, upperArm, forearm, -wallBend, pinned = rHandPinned)
                leftLeg = solveLimb(leftHip, Vec2(climbLeftFoot.x, climbLeftFoot.y - soleOff), thigh, shin, -wallBend, pinned = lFootPinned)
                rightLeg = solveLimb(rightHip, Vec2(climbRightFoot.x, climbRightFoot.y - soleOff), thigh, shin, wallBend, pinned = rFootPinned)
            }

            CompanionBehaviorState.HANG_EDGE -> {
                val swing = sin(stateElapsed * 7f) * exp(-stateElapsed * 2f) * hPx * 0.08f
                leftArm = solveLimb(leftShoulder, hangLeftHand, upperArm, forearm, -1f, pinned = true)
                rightArm = solveLimb(rightShoulder, hangRightHand, upperArm, forearm, 1f, pinned = true)
                val dangleY = pelvis.y + (thigh + shin) * 0.92f
                leftLeg = solveLimb(leftHip, Vec2(leftHip.x + swing, dangleY), thigh, shin, -1f, pinned = false)
                rightLeg = solveLimb(rightHip, Vec2(rightHip.x + swing * 1.15f, dangleY - hPx * 0.02f), thigh, shin, 1f, pinned = false)
            }

            CompanionBehaviorState.MANTLE_UP -> {
                val t = (stateElapsed / stateDuration).coerceIn(0f, 1f)
                leftArm = solveLimb(leftShoulder, Vec2(hangLeftHand.x, hangLeftHand.y - palmOff), upperArm, forearm, -1f, pinned = true)
                rightArm = solveLimb(rightShoulder, Vec2(hangRightHand.x, hangRightHand.y - palmOff), upperArm, forearm, 1f, pinned = true)
                val kneeAnkle = Vec2(mantleKneeContact.x, mantleKneeContact.y - soleOff)
                val trailY = pelvis.y + (thigh + shin) * (0.90f - 0.35f * t)
                leftLeg = solveLimb(leftHip, Vec2.lerp(Vec2(leftHip.x, trailY), kneeAnkle, smoothStep((t * 1.4f).coerceIn(0f, 1f))), thigh, shin, -1f, pinned = t > 0.60f)
                rightLeg = solveLimb(rightHip, Vec2.lerp(Vec2(rightHip.x, trailY), kneeAnkle + Vec2(hPx * 0.05f, 0f), smoothStep(((t - 0.45f) * 1.8f).coerceIn(0f, 1f))), thigh, shin, 1f, pinned = t > 0.85f)
            }

            CompanionBehaviorState.SIT_PERCH, CompanionBehaviorState.DOZE_REST -> {
                // Both palms rest gently on widget top edge OUTSIDE hips; elbows bow naturally OUTWARD (+1 left, -1 right)!
                val ledgeY = seatContact.y
                leftArm = solveLimb(leftShoulder, Vec2(pelvis.x - hPx * 0.215f, ledgeY - palmOff), upperArm, forearm, +1f, pinned = true)
                rightArm = solveLimb(rightShoulder, Vec2(pelvis.x + hPx * 0.215f, ledgeY - palmOff), upperArm, forearm, -1f, pinned = true)

                // Spec Section 1 (12-20s): "다리를 번갈아 서서히 흔들다가 멈춘다"
                val swingAmp = if (state == CompanionBehaviorState.DOZE_REST) {
                    exp(-(stateElapsed * 0.42f)) * hPx * 0.065f
                } else {
                    hPx * 0.055f
                }
                val lSwingX = sin(clock * 2.8f) * swingAmp
                val rSwingX = sin(clock * 2.8f + 1.55f) * swingAmp
                val dangleY = ledgeY + (thigh + shin) * 0.84f
                leftLeg = solveLimb(leftHip, Vec2(leftHip.x + lSwingX, dangleY), thigh, shin, +1f, pinned = false)
                rightLeg = solveLimb(rightHip, Vec2(rightHip.x + rSwingX, dangleY), thigh, shin, -1f, pinned = false)

                // Verify pelvis seat contact gap
                val seatErr = abs(CompanionRigSpec.seatedHipContactY(pelvis.y, hPx) - ledgeY)
                if (seatErr > worstErr) worstErr = seatErr
            }

            CompanionBehaviorState.APPROACH, CompanionBehaviorState.DODGE_ASIDE -> {
                // Stance foot LOCKED to world floor; swing foot follows smooth parabolic foot lift arc!
                val liftH = sin(stepProgress * PI.toFloat()) * hPx * (if (isRunning) 0.12f else 0.075f)
                val swingPos = Vec2.lerp(swingStartWorld, swingTargetWorld, smoothStep(stepProgress)) - Vec2(0f, liftH)
                val lFootSole = if (stanceIsLeft) stanceFootWorld else swingPos
                val rFootSole = if (stanceIsLeft) swingPos else stanceFootWorld

                leftLeg = solveLimb(leftHip, Vec2(lFootSole.x, lFootSole.y - soleOff), thigh, shin, faceDir, pinned = stanceIsLeft)
                rightLeg = solveLimb(rightHip, Vec2(rFootSole.x, rFootSole.y - soleOff), thigh, shin, faceDir, pinned = !stanceIsLeft)

                // Natural contralateral arm swing (arms swing opposite to legs!)
                val swingAmt = (stepProgress - 0.5f) * (if (stanceIsLeft) 1f else -1f) * hPx * 0.18f * faceDir
                val armRestY = shoulderY + (upperArm + forearm) * 0.85f
                leftArm = solveLimb(leftShoulder, Vec2(leftShoulder.x + swingAmt, armRestY), upperArm, forearm, faceDir, pinned = false)
                rightArm = solveLimb(rightShoulder, Vec2(rightShoulder.x - swingAmt, armRestY), upperArm, forearm, faceDir, pinned = false)
            }

            CompanionBehaviorState.JUMP_TO_WALL,
            CompanionBehaviorState.DESCEND_HOP,
            CompanionBehaviorState.FALL_RECOVER,
            CompanionBehaviorState.MANUAL_DRAG,
            CompanionBehaviorState.MANUAL_SLIDE -> {
                // Dynamic mid-air tucked legs & reaching balance arms (Row 2 Col 4 of sheet!)
                val reachX = faceDir * hPx * 0.22f
                leftArm = solveLimb(leftShoulder, Vec2(leftShoulder.x + reachX, shoulderY - hPx * 0.06f), upperArm, forearm, +1f, pinned = false)
                rightArm = solveLimb(rightShoulder, Vec2(rightShoulder.x + reachX * 1.15f, shoulderY - hPx * 0.10f), upperArm, forearm, -1f, pinned = false)
                val tuckY = pelvis.y + (thigh + shin) * 0.72f
                leftLeg = solveLimb(leftHip, Vec2(leftHip.x - faceDir * hPx * 0.08f, tuckY), thigh, shin, faceDir, pinned = false)
                rightLeg = solveLimb(rightHip, Vec2(rightHip.x + faceDir * hPx * 0.08f, tuckY + hPx * 0.03f), thigh, shin, faceDir, pinned = false)
            }

            CompanionBehaviorState.MANUAL_HEAD_REACT -> {
                // Raises right hand up to hood/head sheepishly while left arm rests visibly outside hip!
                val soleY = CompanionRigSpec.standingFootSoleY(pelvis.y, hPx)
                leftLeg = solveLimb(leftHip, Vec2(leftHip.x, soleY - soleOff), thigh, shin, +1f, pinned = true)
                rightLeg = solveLimb(rightHip, Vec2(rightHip.x, soleY - soleOff), thigh, shin, -1f, pinned = true)
                leftArm = solveLimb(leftShoulder, Vec2(pelvis.x - hPx * 0.225f, shoulderY + (upperArm + forearm) * 0.84f), upperArm, forearm, +1f, pinned = false)
                val scratchWiggle = sin(clock * 14f) * hPx * 0.025f
                rightArm = solveLimb(rightShoulder, Vec2(pelvis.x + hPx * 0.18f + scratchWiggle, pelvis.y - hPx * 0.50f), upperArm, forearm, -1f, pinned = false)
            }

            else -> {
                // OBSERVE, CROUCH, TURN_FRONT, STAND_UP, MANUAL_BELLY_REACT
                val soleY = if (supportWidgetId != null && activeRoute != null) activeRoute!!.ledgeTopY else stage.floorYPx
                val footSpread = CompanionRigSpec.HIP_HALF_SPAN_H * hPx * 0.95f * lateralScale
                leftLeg = solveLimb(leftHip, Vec2(pelvis.x - footSpread, soleY - soleOff), thigh, shin, faceDir, pinned = true)
                rightLeg = solveLimb(rightHip, Vec2(pelvis.x + footSpread, soleY - soleOff), thigh, shin, faceDir, pinned = true)

                if (handsInPockets && state == CompanionBehaviorState.OBSERVE) {
                    // Elbows bow clearly OUTWARD (+1 left, -1 right) while hands rest neatly at outer hoodie pocket seam!
                    val pocketY = pelvis.y - hPx * 0.01f
                    leftArm = solveLimb(leftShoulder, Vec2(pelvis.x - hPx * 0.145f, pocketY), upperArm, forearm, +1f, pinned = false, pocket = true)
                    rightArm = solveLimb(rightShoulder, Vec2(pelvis.x + hPx * 0.145f, pocketY), upperArm, forearm, -1f, pinned = false, pocket = true)
                } else {
                    val backSwing = if (state == CompanionBehaviorState.CROUCH) -faceDir * hPx * 0.14f else 0f
                    val armY = shoulderY + (upperArm + forearm) * (if (state == CompanionBehaviorState.CROUCH) 0.72f else 0.86f)
                    val outSpread = hPx * 0.045f * lateralScale
                    leftArm = solveLimb(leftShoulder, Vec2(leftShoulder.x - outSpread + backSwing, armY), upperArm, forearm, +1f, pinned = false)
                    rightArm = solveLimb(rightShoulder, Vec2(rightShoulder.x + outSpread + backSwing, armY), upperArm, forearm, -1f, pinned = false)
                }
            }
        }

        maxContactErrorPx = worstErr

        val facingView = when {
            abs(yawDeg) <= 45f -> FacingView.FRONT
            abs(yawDeg) >= 135f -> FacingView.BACK
            yawDeg > 0f -> FacingView.RIGHT
            else -> FacingView.LEFT
        }

        latestSnapshot = CompanionFrameSnapshot(
            state = state,
            stateElapsed = stateElapsed,
            demoActive = demoActive,
            demoElapsed = demoElapsed,
            heightPx = hPx,
            pelvis = pelvis,
            velocity = velocity,
            facingView = facingView,
            yawDeg = yawDeg,
            gazeTarget = passiveFingerWorld ?: gazeTarget,
            headYawDeg = headYawDeg,
            headPitchDeg = headPitchDeg,
            torsoLeanDeg = torsoLeanDeg,
            shoulderYawDeg = shoulderYawDeg,
            squashX = squashX.coerceIn(0.78f, 1.28f),
            squashY = squashY.coerceIn(0.78f, 1.28f),
            eyeOpenness = eyeOpenness.coerceIn(0.05f, 1f),
            eyeGlowBoost = when (voiceState) {
                com.personal.foldbento.voice.VoiceSessionState.CONNECTING -> 0.35f + 0.25f * (sin(clock * 6f) * 0.5f + 0.5f)
                com.personal.foldbento.voice.VoiceSessionState.LISTENING -> 0.42f + voiceAmplitude * 0.40f
                com.personal.foldbento.voice.VoiceSessionState.THINKING -> 0.30f + 0.45f * (sin(clock * 8.5f) * 0.5f + 0.5f)
                com.personal.foldbento.voice.VoiceSessionState.SPEAKING,
                com.personal.foldbento.voice.VoiceSessionState.LOCAL_SPEAKING -> 0.45f + voiceAmplitude * 0.55f
                else -> if (state == CompanionBehaviorState.APPROACH || state == CompanionBehaviorState.CROUCH) 0.25f else 0f
            },
            angryFactor = angryFactor,
            shyFactor = shyFactor,
            fiddleCamera = fiddleCamera,
            antennaLag = antennaLag,
            cordLag = cordLag,
            packLag = packLag,
            leftArm = leftArm,
            rightArm = rightArm,
            leftLeg = leftLeg,
            rightLeg = rightLeg,
            seatPinned = seatPinned,
            seatContact = seatContact,
            supportWidgetId = supportWidgetId,
            targetWidgetId = activeRoute?.widgetId,
            moveTarget = moveTarget,
            maxContactErrorPx = maxContactErrorPx,
            isGrounded = isGrounded,
            climbWallSide = climbWallSide,
            renderInFrontOfWidget = state != CompanionBehaviorState.CLIMB_SIDE && state != CompanionBehaviorState.HANG_EDGE,
            touchAttentionActive = touchAttentionTimer > 0f,
            activeReactionLabel = when {
                touchAttentionTimer > 0f -> activeReactionLabel.ifBlank { "접촉 주목" }
                state == CompanionBehaviorState.MANUAL_HEAD_REACT -> activeReactionLabel.ifBlank { "머리 탭 반응" }
                state == CompanionBehaviorState.MANUAL_BELLY_REACT -> activeReactionLabel.ifBlank { "배 탭 반응" }
                else -> ""
            },
            walkPhaseRad = walkPhaseRad,
            gaitBlend = gaitBlend,
            ladderStage = computeLadderStage(),
            ladderProgress = computeLadderProgress(hPx),
            ladderX = activeRoute?.let { it.wallX + it.climbSide * hPx * 0.08f } ?: pelvis.x,
            ladderBottomY = activeRoute?.let { it.ledgeTopY + it.climbHeightPx } ?: (pelvis.y + CompanionRigSpec.PELVIS_FROM_SOLE_H * hPx),
            ladderTopY = activeRoute?.ledgeTopY ?: (pelvis.y - hPx),
            ladderTired = state == CompanionBehaviorState.CLIMB_SIDE && computeLadderProgress(hPx) in 0.45f..0.85f,
            miniEmoticon = emoticonText,
            miniEmoticonAlpha = computeRobotEmoticonAlpha(),
            clock = clock
        )
    }

    private fun showRobotEmoticon(text: String, durationSec: Float) {
        emoticonText = text
        emoticonDurationSec = durationSec.coerceAtLeast(0.5f)
        emoticonRemainingSec = emoticonDurationSec
    }

    private fun computeRobotEmoticonAlpha(): Float {
        if (emoticonText.isNullOrBlank() || emoticonRemainingSec <= 0f) return 0f
        val elapsed = (emoticonDurationSec - emoticonRemainingSec).coerceAtLeast(0f)
        val fadeIn = (elapsed / 0.18f).coerceIn(0f, 1f)
        val fadeOut = (emoticonRemainingSec / 0.28f).coerceIn(0f, 1f)
        return min(fadeIn, fadeOut)
    }

    private fun computeLadderStage(): RobotLadderStage {
        if (activeRoute == null) return RobotLadderStage.NONE
        return when (state) {
            CompanionBehaviorState.CROUCH -> RobotLadderStage.PULL_OUT
            CompanionBehaviorState.JUMP_TO_WALL,
            CompanionBehaviorState.CLIMB_SIDE,
            CompanionBehaviorState.HANG_EDGE -> RobotLadderStage.CLIMBING
            CompanionBehaviorState.MANTLE_UP -> RobotLadderStage.STOW_BACK
            else -> RobotLadderStage.NONE
        }
    }

    private fun computeLadderProgress(hPx: Float): Float {
        val route = activeRoute ?: return 0f
        return when (state) {
            CompanionBehaviorState.CROUCH -> (stateElapsed / max(stateDuration, 0.35f)).coerceIn(0f, 1f)
            CompanionBehaviorState.JUMP_TO_WALL,
            CompanionBehaviorState.CLIMB_SIDE,
            CompanionBehaviorState.HANG_EDGE -> {
                val routeFloorY = route.ledgeTopY + route.climbHeightPx
                val span = max(route.climbHeightPx, hPx * 0.4f)
                ((routeFloorY - pelvis.y) / span).coerceIn(0f, 1f)
            }
            CompanionBehaviorState.MANTLE_UP -> (stateElapsed / max(stateDuration, 0.4f)).coerceIn(0f, 1f)
            else -> 0f
        }
    }

    private fun computeDesiredHeadYaw(): Float {
        if (voiceState.isActive) {
            return when (voiceState) {
                com.personal.foldbento.voice.VoiceSessionState.THINKING -> sin(clock * 2.4f) * 9f
                else -> 0f
            }
        }
        val target = passiveFingerWorld ?: gazeTarget
        if (target != null && abs(yawDeg) < 120f) {
            val dx = target.x - pelvis.x
            return (dx * 0.08f).coerceIn(-28f, 28f)
        }
        return targetYawDeg * 0.15f
    }

    private fun computeDesiredHeadPitch(): Float {
        if (voiceState == com.personal.foldbento.voice.VoiceSessionState.SPEAKING ||
            voiceState == com.personal.foldbento.voice.VoiceSessionState.LOCAL_SPEAKING
        ) {
            return -3f + sin(clock * 9.5f) * (2.5f + voiceAmplitude * 6.5f)
        }
        if (voiceState == com.personal.foldbento.voice.VoiceSessionState.LISTENING) {
            return -5f - voiceAmplitude * 3f
        }
        if (state == CompanionBehaviorState.DOZE_REST) {
            // Slowly nods down as character dozes off (Spec Section 1: 12-20s)
            val drowsy = ((stateElapsed - 1.2f) / 4.5f).coerceIn(0f, 1f)
            return drowsy * 16f + sin(clock * 1.4f) * 1.8f * drowsy
        }
        val target = passiveFingerWorld ?: gazeTarget
        if (target != null) {
            val dy = target.y - (pelvis.y - 60f)
            return (atan2(dy, max(abs(target.x - pelvis.x), 80f)) * 180f / PI.toFloat()).coerceIn(-24f, 18f)
        }
        return when (state) {
            CompanionBehaviorState.CLIMB_SIDE, CompanionBehaviorState.HANG_EDGE -> -18f
            CompanionBehaviorState.CROUCH -> -14f
            CompanionBehaviorState.FALL_RECOVER, CompanionBehaviorState.DESCEND_HOP -> 14f
            else -> 0f
        }
    }

    private fun computeDesiredTorsoLean(hPx: Float): Float = when (state) {
        CompanionBehaviorState.CROUCH -> (if (targetYawDeg >= 0f) 14f else -14f)
        CompanionBehaviorState.APPROACH, CompanionBehaviorState.DODGE_ASIDE -> (velocity.x / max(hPx * 1.2f, 1f)).coerceIn(-1f, 1f) * 9f
        CompanionBehaviorState.CLIMB_SIDE -> climbWallSide * -10f
        CompanionBehaviorState.MANUAL_SLIDE -> (velocity.x / max(hPx * 4f, 1f)).coerceIn(-1f, 1f) * 22f
        else -> 0f
    }

    private fun enterState(next: CompanionBehaviorState, durationSec: Float) {
        state = next
        stateElapsed = 0f
        stateDuration = durationSec
    }

    private fun triggerLandingSquash(intensity: Float) {
        val k = intensity.coerceIn(0.35f, 1.35f)
        squashX = 1f + 0.18f * k
        squashY = 1f - 0.16f * k
        squashXVel += 0.5f * k
        squashYVel -= 0.5f * k
    }

    private fun smoothStep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun expSmooth(current: Float, target: Float, speed: Float, dt: Float): Float {
        return current + (target - current) * (1f - exp(-speed * dt))
    }

    private fun expSmoothAngle(current: Float, target: Float, speed: Float, dt: Float): Float {
        var diff = (target - current) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return current + diff * (1f - exp(-speed * dt))
    }

    private fun stepSpring(v: Float, dv: Float, target: Float, k: Float, c: Float, dt: Float): Pair<Float, Float> {
        val force = (target - v) * k - dv * c
        val ndv = dv + force * dt
        return (v + ndv * dt) to ndv
    }

    private fun stepVecSpring(p: Vec2, v: Vec2, target: Vec2, k: Float, c: Float, dt: Float): Pair<Vec2, Vec2> {
        val fx = (target.x - p.x) * k - v.x * c
        val fy = (target.y - p.y) * k - v.y * c
        val nv = Vec2(v.x + fx * dt, v.y + fy * dt)
        return Vec2(p.x + nv.x * dt, p.y + nv.y * dt) to nv
    }
}
