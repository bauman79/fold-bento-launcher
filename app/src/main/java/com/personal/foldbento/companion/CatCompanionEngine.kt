package com.personal.foldbento.companion

import com.personal.foldbento.model.CompanionCharacter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure Kotlin Fixed-Timestep (1/60s) Quadruped Cat Physics, Multi-Hop Path Planner,
 * 4-Paw Analytical 2-Bone IK Locker, Multi-Joint Tail Dynamics & 20s Demo Choreographer.
 * Strictly decoupled from Android Views / Compose so every Section 6 invariant is JVM-testable.
 */
class CatCompanionEngine(
    initialBreed: CompanionCharacter = CompanionCharacter.CAT_KOSHORT,
    initialSeed: Long = 20261229L
) {
    companion object {
        const val FIXED_DT: Float = 1f / 60f
        const val MAX_ACCUM_DT: Float = 0.10f
    }

    var seed: Long = initialSeed
        private set
    private var rng = Random(initialSeed)

    private var breed: CompanionCharacter = initialBreed
    private var profile: CatBreedProfile = CatBreedProfile.forCharacter(initialBreed)

    private var accumulator: Float = 0f
    private var clock: Float = 0f
    private var initialized: Boolean = false

    // Core spine kinematics (world overlay local pixels, +Y down)
    private var chest = Vec2(220f, 800f)
    private var pelvis = Vec2(160f, 800f)
    private var velocity = Vec2.Zero
    private var prevChest = Vec2(220f, 800f)

    // Orientation, ears, gaze & facial micro-expressions
    private var yawDeg: Float = 0f // 0=FRONT, +90=RIGHT, -90=LEFT, ±180=BACK
    private var targetYawDeg: Float = 0f
    private var headYawDeg: Float = 0f
    private var headPitchDeg: Float = 0f
    private var headTiltDeg: Float = 0f
    private var leftEarAngleDeg: Float = 0f
    private var rightEarAngleDeg: Float = 0f
    private var gazeTarget: Vec2? = null
    private var eyeOpenness: Float = 1f
    private var pupilDilate: Float = 0.55f
    private var blinkTimer: Float = 2.4f
    private var isBlinking: Boolean = false
    private var spineFlex: Float = 0f
    private var buttWiggle: Float = 0f
    private var pawTuckLeft: Float = 0f
    private var pawTuckRight: Float = 0f

    // Secondary motion: travel backpack landing lag & 5-joint articulated tail
    private var packLag = Vec2.Zero
    private var packLagVel = Vec2.Zero
    private var tailJoints = MutableList(CatRigSpec.TAIL_JOINT_COUNT) { Vec2.Zero }
    private var tailTurnLagDeg: Float = 0f
    private var tailIdleFlickTimer: Float = 1.4f
    private var tailIdleFlickEnergy: Float = 0f

    // Behavior state machine & multi-hop route queue
    private var state: CatBehaviorState = CatBehaviorState.OBSERVE
    private var stateElapsed: Float = 0f
    private var stateDuration: Float = 3.0f
    private var demoActive: Boolean = false
    private var demoElapsed: Float = 0f
    private var routeQueue = ArrayDeque<CatRouteStep>()
    private var activeStep: CatRouteStep? = null
    private var moveTargetX: Float? = null
    private var moveSurfaceY: Float = 800f
    private var isRunning: Boolean = false

    // Support surface tracking (preserved across Fold/Unfold via relativeX!)
    private var supportWidgetId: String? = null
    private var supportWidgetLastRect: WorldRect? = null
    private var supportRelativeX: Float = 0.5f
    private var lastWidgetId: String? = null
    private var lastRestPose: CatBehaviorState? = null
    private var ignoreWidgetIdDuringFall: String? = null
    private var isGrounded: Boolean = true
    private var chestPinned: Boolean = false
    private var chestContact = Vec2.Zero

    // 4-Paw World Grounding State (each paw pinned to exact floor/ledge coordinate until lift-off!)
    private var pawFL = Vec2.Zero
    private var pawFR = Vec2.Zero
    private var pawBL = Vec2.Zero
    private var pawBR = Vec2.Zero
    private var pawFLPinned: Boolean = true
    private var pawFRPinned: Boolean = true
    private var pawBLPinned: Boolean = true
    private var pawBRPinned: Boolean = true

    // 4-Beat Quadruped Gait Sequencer (BL -> FL -> BR -> FR)
    private var gaitActive: Boolean = false
    private var gaitPhaseRad: Float = 0f
    private var gaitBlend: Float = 0f
    private var gaitIndex: Int = 0 // 0=BL, 1=FL, 2=BR, 3=FR
    private var gaitStepT: Float = 0f
    private var gaitStepDur: Float = 0.16f
    private var gaitStartPos = Vec2.Zero
    private var gaitTargetPos = Vec2.Zero

    // Jump & Mantle Kinematics
    private var jumpStartChest = Vec2.Zero
    private var jumpDuration: Float = 0.55f
    private var predictedArc: List<Vec2> = emptyList()
    private var mantleForeL = Vec2.Zero
    private var mantleForeR = Vec2.Zero
    private var mantleStartChest = Vec2.Zero
    private var mantleStartPelvis = Vec2.Zero

    // Passive finger observation (ONLY eyes & ears react — zero clicks consumed!)
    private var passiveFingerWorld: Vec2? = null
    private var passiveFingerTimer: Float = 0f

    // Voice AI companion reaction state (zero effect when IDLE)
    private var voiceState: com.personal.foldbento.voice.VoiceSessionState = com.personal.foldbento.voice.VoiceSessionState.IDLE
    private var voiceAmplitude: Float = 0f
    private var doubleTapHoldTimer: Float = 0f

    // Universal local touch attention & single-tap reaction state (ALWAYS works regardless of Voice AI or interactive setting!)
    private var touchAttentionTimer: Float = 0f
    private var tapReactionTimer: Float = 0f
    private var tapReactionDuration: Float = 2.0f
    private var tapReactionKind: String = ""
    private var activeReactionLabel: String = ""
    private var reactionLockTimer: Float = 0f
    private var sleepCooldownTimer: Float = 0f

    // Situational & occasional ambient mini emoticon speech bubble (e.g. "><", "=ㅅ=", "♪", "zZ")
    private var emoticonText: String? = null
    private var emoticonRemainingSec: Float = 0f
    private var emoticonDurationSec: Float = 2.0f
    private var emoticonAmbientCooldownSec: Float = 9.0f
    private var lastEmoticonState: CatBehaviorState = CatBehaviorState.OBSERVE

    // Solved 4-leg 2-bone IK state & contact error metric
    private var frontLeftLeg = LimbIKState()
    private var frontRightLeg = LimbIKState()
    private var backLeftLeg = LimbIKState()
    private var backRightLeg = LimbIKState()
    private var maxContactErrorPx: Float = 0f

    private var latestSnapshot: CatFrameSnapshot = CatFrameSnapshot(breed = initialBreed)

    fun snapshot(): CatFrameSnapshot = latestSnapshot

    /**
     * Immediate (<100ms) first-contact visual attention on pointer-down:
     * freezes flee/walk drift, perks ears, opens eyes slightly, and locks gaze without dropping climb/ledge grip.
     */
    fun onTouchAttentionStart() {
        touchAttentionTimer = 0.48f
        doubleTapHoldTimer = max(doubleTapHoldTimer, 0.42f)
        eyeOpenness = max(eyeOpenness, 0.85f)
        leftEarAngleDeg = -18f
        rightEarAngleDeg = 18f
        if (isGrounded && state != CatBehaviorState.MANTLE_CLIMB && state != CatBehaviorState.LOW_STEP_UP) {
            velocity = Vec2(velocity.x * 0.2f, 0f)
            targetYawDeg = 0f
        }
        activeReactionLabel = "접촉 주목"
        latestSnapshot = latestSnapshot.copy(
            touchAttentionActive = true,
            activeReactionLabel = activeReactionLabel,
            eyeOpenness = eyeOpenness
        )
    }

    fun onTouchAttentionCancel() {
        touchAttentionTimer = 0f
        doubleTapHoldTimer = 0f
        if (tapReactionTimer <= 0f) {
            activeReactionLabel = ""
        }
        latestSnapshot = latestSnapshot.copy(
            touchAttentionActive = false,
            activeReactionLabel = activeReactionLabel
        )
    }

    /**
     * Universal single-tap reaction for all 3 cat breeds (works with Voice AI OFF/ON & zero mic/network calls!).
     * - Walking/Running: stops within 1 step and turns head/body to user.
     * - Sitting/Observing/Loafing: ears turn, head tilts, breed-distinct reaction (Black=gaze, Koshort=paw lift, Cheese=stretch).
     * - Sleeping: wakes cleanly with 12s anti-resleep protection.
     * - Climbing / Edge-Dangle: preserves ledge grip safely while turning head toward user.
     * - Airborne: keeps safe landing physics while turning gaze immediately toward user.
     */
    fun onSingleTapReaction(isHeadTap: Boolean, stage: CompanionStage, tuning: CatTuning) {
        ensureInitialized(stage, tuning)
        demoActive = false
        touchAttentionTimer = 0f
        val hPx = tuning.effectiveHeightPx(stage)

        // Prevent queued reaction pileups: refresh cleanly on rapid repeated taps
        val reactDur = when (breed) {
            CompanionCharacter.CAT_BLACK -> 2.1f
            CompanionCharacter.CAT_KOSHORT -> 1.85f
            else -> 2.2f
        }
        tapReactionDuration = reactDur
        tapReactionTimer = reactDur
        reactionLockTimer = max(reactDur + 1.2f, 3.2f)
        eyeOpenness = 1f
        leftEarAngleDeg = -20f
        rightEarAngleDeg = 20f

        when (state) {
            CatBehaviorState.MANTLE_CLIMB, CatBehaviorState.LOW_STEP_UP, CatBehaviorState.EDGE_DANGLE -> {
                // Keep safe ledge grip! Turn head immediately without dropping off the widget.
                tapReactionKind = "HOLD_LEDGE_TAP"
                targetYawDeg = 0f
                headYawDeg = 0f
                headTiltDeg = if (isHeadTap) 9f else -7f
                activeReactionLabel = if (isHeadTap) "난간 머리 응시" else "난간 몸통 응시"
            }
            CatBehaviorState.JUMP_ARC, CatBehaviorState.DESCEND_JUMP, CatBehaviorState.FALL_RECOVER, CatBehaviorState.MANUAL_DRAG -> {
                // Preserve airborne landing physics while reacting with gaze & head immediately!
                tapReactionKind = if (isHeadTap) "HEAD_TAP" else "TORSO_TAP"
                headYawDeg = 0f
                headTiltDeg = if (isHeadTap) 8f else -6f
                activeReactionLabel = "공중 시선 반응"
            }
            CatBehaviorState.CURLED_SLEEP -> {
                // Wake up cleanly and prevent autonomous sleep timer from putting cat right back to sleep!
                sleepCooldownTimer = 12f
                tapReactionKind = "WAKE_TAP"
                velocity = Vec2.Zero
                gaitActive = false
                targetYawDeg = 0f
                yawDeg = 0f
                headYawDeg = 0f
                headTiltDeg = 8f
                activeReactionLabel = "기상 · 깨어남"
                enterState(CatBehaviorState.MANUAL_REACT, reactDur)
            }
            CatBehaviorState.WALK, CatBehaviorState.RUN -> {
                // Stop within 1 step and face the user immediately!
                tapReactionKind = if (isHeadTap) "HEAD_TAP" else "TORSO_TAP"
                velocity = Vec2.Zero
                gaitActive = false
                moveTargetX = null
                targetYawDeg = 0f
                yawDeg = 0f
                headYawDeg = 0f
                headTiltDeg = if (isHeadTap) 9f else -7f
                activeReactionLabel = when (breed) {
                    CompanionCharacter.CAT_BLACK -> "멈춤 · 조용한 응시"
                    CompanionCharacter.CAT_KOSHORT -> "멈춤 · 앞발 들기"
                    else -> "멈춤 · 기지개 반응"
                }
                enterState(CatBehaviorState.MANUAL_REACT, reactDur)
            }
            else -> {
                // Seated / Observing / Loafing / Kneading / Already reacting
                tapReactionKind = if (isHeadTap) "HEAD_TAP" else "TORSO_TAP"
                velocity = Vec2.Zero
                gaitActive = false
                targetYawDeg = 0f
                yawDeg = 0f
                headYawDeg = 0f
                headTiltDeg = if (isHeadTap) 9f else -7f
                activeReactionLabel = when (breed) {
                    CompanionCharacter.CAT_BLACK -> if (isHeadTap) "머리 탭 · 응시" else "몸통 탭 · 고개 기울임"
                    CompanionCharacter.CAT_KOSHORT -> if (isHeadTap) "머리 탭 · 앞발 들기" else "몸통 탭 · 장난 반응"
                    else -> if (isHeadTap) "머리 탭 · 기지개" else "몸통 탭 · 기분 좋음"
                }
                enterState(CatBehaviorState.MANUAL_REACT, reactDur)
            }
        }
        solveAndPublishSnapshot(stage, tuning, hPx)
    }

    /**
     * Brief grounded hold + perked ears on first tap so double-tap lands cleanly without freezing jump/fall physics.
     */
    fun onVoiceFirstTapHold() {
        onTouchAttentionStart()
    }

    /**
     * Updates feline ear attention, head tilt, and subtle speaking nod from real-time voice state & audio level.
     */
    fun setVoiceReaction(state: com.personal.foldbento.voice.VoiceSessionState, amplitude: Float) {
        voiceState = state
        voiceAmplitude = amplitude.coerceIn(0f, 1f)
        if (state.isActive && isGrounded && this.state != CatBehaviorState.MANTLE_CLIMB && this.state != CatBehaviorState.LOW_STEP_UP) {
            targetYawDeg = 0f
        }
    }

    fun setBreed(newBreed: CompanionCharacter) {
        if (breed != newBreed) {
            breed = newBreed
            profile = CatBreedProfile.forCharacter(newBreed)
        }
    }

    fun setSeed(newSeed: Long) {
        seed = newSeed
        rng = Random(newSeed)
    }

    fun resetTiming() {
        accumulator = 0f
    }

    fun ensureInitialized(stage: CompanionStage, tuning: CatTuning) {
        val hPx = tuning.effectiveHeightPx(stage)
        if (!initialized) {
            val startFrac = when (breed) {
                CompanionCharacter.CAT_BLACK -> 0.44f
                CompanionCharacter.CAT_KOSHORT -> 0.64f
                CompanionCharacter.CAT_CHEESE -> 0.80f
                else -> 0.50f
            }
            val startDelay = when (breed) {
                CompanionCharacter.CAT_BLACK -> 1.7f
                CompanionCharacter.CAT_KOSHORT -> 2.2f
                CompanionCharacter.CAT_CHEESE -> 2.7f
                else -> 2.2f
            }
            val startX = CompanionGeometry.findSafeLandingX(
                preferredX = stage.safeLeftPx + (stage.safeRightPx - stage.safeLeftPx) * startFrac,
                fromY = stage.floorYPx,
                hPx = hPx,
                stage = stage
            )
            placeStandingOnSurface(startX, stage.floorYPx, facingDeg = 0f, hPx = hPx)
            state = CatBehaviorState.OBSERVE
            stateElapsed = 0f
            stateDuration = startDelay
            initialized = true
            solveAndPublishSnapshot(stage, tuning, hPx)
        }
    }

    /**
     * Starts the exact 20-second choreographed Cat Demo Sequence (Spec Section 1):
     * 0~4s: Walk on dock -> pause, one ear rotates first, gaze locks onto widget top edge
     * 4~6s: Crouch + rump wiggle -> parabolic leap (hind legs extend, tail balances)
     * 6~8s: Forepaws pinned on widget top edge -> chest rises -> hind legs step up one by one
     * 8~13s: Edge dangle looking down (chest on top edge, front paws & tail hanging forward)
     * 13~20s: Loaf rest (front paws tuck sequentially under chest, eyes close, breathing)
     */
    fun startDemo(stage: CompanionStage, tuning: CatTuning, demoSeed: Long = seed): Boolean {
        setSeed(demoSeed)
        val hPx = tuning.effectiveHeightPx(stage)
        val route = planBestCatRoute(
            stage = stage,
            hPx = hPx,
            tuning = tuning,
            fromSurfaceY = stage.floorYPx,
            currentX = stage.widthPx * 0.5f,
            preferDemoHeight = true
        )

        demoActive = true
        demoElapsed = 0f
        routeQueue.clear()
        supportWidgetId = null
        supportWidgetLastRect = null
        chestPinned = false
        predictedArc = emptyList()
        velocity = Vec2.Zero
        isGrounded = true
        pawTuckLeft = 0f
        pawTuckRight = 0f
        eyeOpenness = 1f

        val firstStep = route.firstOrNull()
        if (firstStep != null) {
            activeStep = firstStep
            if (route.size > 1) {
                route.drop(1).forEach { routeQueue.addLast(it) }
            }
            // Start ~1.6H..2.0H away on dock while keeping BOTH chest and hind pelvis strictly inside viewport!
            val walkDist = hPx * 1.9f
            val preferredStartX = firstStep.takeoffFloorX + firstStep.approachSide * walkDist
            val bodyMargin = CatRigSpec.BODY_LENGTH_H * hPx + hPx * 0.24f
            val startX = preferredStartX.coerceIn(stage.safeLeftPx + bodyMargin, (stage.safeRightPx - bodyMargin).coerceAtLeast(stage.safeLeftPx + bodyMargin))
            val faceDir = if (firstStep.takeoffFloorX >= startX) 90f else -90f
            placeStandingOnSurface(startX, stage.floorYPx, facingDeg = faceDir, hPx = hPx)
            gazeTarget = Vec2(firstStep.landingForepawX, firstStep.ledgeTopY)
            moveTargetX = firstStep.takeoffFloorX
            moveSurfaceY = stage.floorYPx
            isRunning = false
            startFourBeatGait(firstStep.takeoffFloorX, stage.floorYPx, hPx, stage)
            enterState(CatBehaviorState.WALK, 3.2f)
        } else {
            activeStep = null
            val startX = CompanionGeometry.findSafeLandingX(stage.widthPx * 0.5f, stage.floorYPx, hPx, stage)
            placeStandingOnSurface(startX, stage.floorYPx, facingDeg = 0f, hPx = hPx)
            gazeTarget = null
            enterState(CatBehaviorState.OBSERVE, 4.0f)
        }

        initialized = true
        solveAndPublishSnapshot(stage, tuning, hPx)
        return firstStep != null
    }

    /**
     * Forces a specific quadruped behavior state from the Debug HUD / QA harness.
     */
    fun forceBehavior(targetState: CatBehaviorState, stage: CompanionStage, tuning: CatTuning) {
        ensureInitialized(stage, tuning)
        demoActive = false
        val hPx = tuning.effectiveHeightPx(stage)
        val route = planBestCatRoute(stage, hPx, tuning, stage.floorYPx, chest.x, preferDemoHeight = false)
        val step = activeStep ?: route.firstOrNull()
        activeStep = step

        when (targetState) {
            CatBehaviorState.OBSERVE -> enterState(CatBehaviorState.OBSERVE, 3.5f)
            CatBehaviorState.WALK -> {
                val destX = step?.takeoffFloorX ?: CompanionGeometry.findSafeLandingX(stage.widthPx * 0.72f, stage.floorYPx, hPx, stage)
                supportWidgetId = null
                chestPinned = false
                placeStandingOnSurface(chest.x, stage.floorYPx, if (destX >= chest.x) 90f else -90f, hPx)
                moveTargetX = destX
                moveSurfaceY = stage.floorYPx
                isRunning = false
                startFourBeatGait(destX, stage.floorYPx, hPx)
                enterState(CatBehaviorState.WALK, 5.0f)
            }
            CatBehaviorState.CROUCH_WIGGLE -> {
                if (step != null) {
                    supportWidgetId = null
                    chestPinned = false
                    placeStandingOnSurface(step.takeoffFloorX, stage.floorYPx, if (step.approachSide < 0) 90f else -90f, hPx)
                    enterCrouchWiggle(step, stage, tuning, hPx)
                }
            }
            CatBehaviorState.MANTLE_CLIMB -> {
                if (step != null) {
                    enterMantleClimb(step, hPx)
                }
            }
            CatBehaviorState.EDGE_DANGLE -> {
                if (step != null) enterEdgeDangle(step, hPx)
            }
            CatBehaviorState.LOAF_REST -> {
                if (step != null) enterLoafRest(step, hPx)
                else {
                    chestPinned = true
                    chestContact = Vec2(chest.x, stage.floorYPx)
                    chest = Vec2(chest.x, stage.floorYPx - CatRigSpec.LOAF_CHEST_ABOVE_LEDGE_H * hPx)
                    enterState(CatBehaviorState.LOAF_REST, 6.0f)
                }
            }
            CatBehaviorState.CURLED_SLEEP -> {
                if (step != null) enterCurledSleep(step, hPx)
                else {
                    chestPinned = true
                    chestContact = Vec2(chest.x, stage.floorYPx)
                    chest = Vec2(chest.x, stage.floorYPx - CatRigSpec.CURLED_CENTER_ABOVE_LEDGE_H * hPx)
                    eyeOpenness = 0.05f
                    enterState(CatBehaviorState.CURLED_SLEEP, 8.0f)
                }
            }
            CatBehaviorState.KNEAD -> {
                if (step != null) enterKnead(step, hPx)
            }
            CatBehaviorState.STRETCH -> {
                if (step != null) enterStretch(step, hPx)
            }
            CatBehaviorState.PAW_POKE -> {
                if (step != null) enterPawPoke(step, hPx)
            }
            CatBehaviorState.DESCEND_JUMP -> {
                if (supportWidgetId != null) enterDescendLook(hPx)
            }
            else -> enterState(targetState, 2.5f)
        }
        solveAndPublishSnapshot(stage, tuning, hPx)
    }

    /**
     * Passive pointer observation (Spec Section 5: NEVER consumes clicks — only eyes & ears react!).
     */
    fun onPassivePointerEvent(worldPos: Vec2, stage: CompanionStage, tuning: CatTuning) {
        val hPx = tuning.effectiveHeightPx(stage)
        if (chest.distTo(worldPos) < hPx * 3.4f) {
            passiveFingerWorld = worldPos
            passiveFingerTimer = 1.8f
        }
    }

    // Optional manual interactions ONLY when user explicitly turns direct touch reaction ON
    fun onManualPet() {
        demoActive = false
        eyeOpenness = 0.20f
        enterState(CatBehaviorState.MANUAL_REACT, 2.2f)
    }

    fun onManualDragStart() {
        demoActive = false
        supportWidgetId = null
        supportWidgetLastRect = null
        chestPinned = false
        isGrounded = false
        pawFLPinned = false; pawFRPinned = false; pawBLPinned = false; pawBRPinned = false
        enterState(CatBehaviorState.MANUAL_DRAG, 30f)
    }

    fun onManualDragMove(worldPos: Vec2, dragVel: Vec2, stage: CompanionStage, tuning: CatTuning) {
        val hPx = tuning.effectiveHeightPx(stage)
        val clampedX = worldPos.x.coerceIn(stage.safeLeftPx + hPx * 0.35f, stage.safeRightPx - hPx * 0.35f)
        val clampedY = worldPos.y.coerceIn(stage.safeTopPx + hPx * 0.55f, CatRigSpec.standingChestY(stage.floorYPx, hPx))
        chest = Vec2(clampedX, clampedY)
        val dir = if (dragVel.x >= 0f) 1f else -1f
        pelvis = Vec2(clampedX - dir * CatRigSpec.BODY_LENGTH_H * hPx * 0.45f, clampedY + hPx * 0.16f)
        velocity = dragVel
        targetYawDeg = if (abs(dragVel.x) > 25f) (if (dragVel.x > 0f) 90f else -90f) else 0f
    }

    fun onManualDragRelease(releaseVel: Vec2, stage: CompanionStage, tuning: CatTuning) {
        val hPx = tuning.effectiveHeightPx(stage)
        velocity = Vec2(releaseVel.x.coerceIn(-hPx * 4f, hPx * 4f), releaseVel.y.coerceIn(-hPx * 2.5f, hPx * 2f))
        enterState(CatBehaviorState.FALL_RECOVER, 3.0f)
    }

    /**
     * Advances simulation by fixed 1/60s physics steps.
     */
    fun step(frameDtSec: Float, stage: CompanionStage, tuning: CatTuning): CatFrameSnapshot {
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

    private fun fixedTick(dt: Float, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        clock += dt
        stateElapsed += dt
        if (demoActive) demoElapsed += dt
        prevChest = chest

        if (passiveFingerTimer > 0f) {
            passiveFingerTimer -= dt
            if (passiveFingerTimer <= 0f) passiveFingerWorld = null
        }
        if (doubleTapHoldTimer > 0f) {
            doubleTapHoldTimer = (doubleTapHoldTimer - dt).coerceAtLeast(0f)
        }
        if (touchAttentionTimer > 0f) {
            touchAttentionTimer = (touchAttentionTimer - dt).coerceAtLeast(0f)
            if (touchAttentionTimer <= 0f && tapReactionTimer <= 0f) {
                activeReactionLabel = ""
            }
        }
        if (tapReactionTimer > 0f) {
            tapReactionTimer = (tapReactionTimer - dt).coerceAtLeast(0f)
            if (tapReactionTimer <= 0f) {
                tapReactionKind = ""
                if (touchAttentionTimer <= 0f) activeReactionLabel = ""
            }
        }
        if (reactionLockTimer > 0f) {
            reactionLockTimer = (reactionLockTimer - dt).coerceAtLeast(0f)
        }
        if (sleepCooldownTimer > 0f) {
            sleepCooldownTimer = (sleepCooldownTimer - dt).coerceAtLeast(0f)
        }

        // Breed-calibrated natural blinking
        blinkTimer -= dt * profile.blinkSpeedScale
        if (blinkTimer <= 0f) {
            isBlinking = !isBlinking
            blinkTimer = if (isBlinking) 0.15f else (2.5f + rng.nextFloat() * 3.8f)
        }

        // Validate widget existence, headroom, and Fold/Unfold layout continuity (Spec Sections 5 & 6!)
        validateDynamicLayout(stage, hPx)

        val minX = stage.safeLeftPx + hPx * 0.30f
        val maxX = (stage.safeRightPx - hPx * 0.30f).coerceAtLeast(minX)
        val floorChestY = CatRigSpec.standingChestY(stage.floorYPx, hPx)

        val holdGroundedForVoiceOrTap = (doubleTapHoldTimer > 0f || touchAttentionTimer > 0f || voiceState.isActive) &&
            isGrounded &&
            state != CatBehaviorState.MANUAL_REACT &&
            (state == CatBehaviorState.OBSERVE ||
                state == CatBehaviorState.WALK ||
                state == CatBehaviorState.RUN ||
                state == CatBehaviorState.LOAF_REST ||
                state == CatBehaviorState.EDGE_DANGLE ||
                state == CatBehaviorState.CURLED_SLEEP)

        if (holdGroundedForVoiceOrTap) {
            velocity = Vec2(expSmooth(velocity.x, 0f, 14f, dt), 0f)
            targetYawDeg = 0f
            if (state == CatBehaviorState.WALK || state == CatBehaviorState.RUN) {
                gaitActive = false
                enterState(CatBehaviorState.OBSERVE, 3.0f)
            } else if (state == CatBehaviorState.CURLED_SLEEP && voiceState.isActive) {
                enterState(CatBehaviorState.LOAF_REST, 4.0f)
            }
        } else {
            when (state) {
                CatBehaviorState.OBSERVE -> tickObserve(dt, stage, tuning, hPx)
                CatBehaviorState.WALK, CatBehaviorState.RUN -> tickWalkOrRun(dt, stage, tuning, hPx)
                CatBehaviorState.CROUCH_WIGGLE -> tickCrouchWiggle(dt, stage, tuning, hPx)
                CatBehaviorState.JUMP_ARC -> tickJumpArc(dt, stage, tuning, hPx)
                CatBehaviorState.LOW_STEP_UP -> tickLowStepUp(dt, hPx)
                CatBehaviorState.MANTLE_CLIMB -> tickMantleClimb(dt, hPx)
                CatBehaviorState.EDGE_DANGLE -> tickEdgeDangle(dt, stage, tuning, hPx)
                CatBehaviorState.LOAF_REST -> tickLoafRest(dt, stage, tuning, hPx)
                CatBehaviorState.CURLED_SLEEP -> tickCurledSleep(dt, stage, tuning, hPx)
                CatBehaviorState.KNEAD -> tickKnead(dt, hPx)
                CatBehaviorState.STRETCH -> tickStretch(dt, stage, tuning, hPx)
                CatBehaviorState.PAW_POKE -> tickPawPoke(dt, stage, tuning, hPx)
                CatBehaviorState.DESCEND_LOOK -> tickDescendLook(dt, stage, tuning, hPx)
                CatBehaviorState.DESCEND_JUMP, CatBehaviorState.FALL_RECOVER -> tickAirPhysics(dt, stage, tuning, hPx)
                CatBehaviorState.MANUAL_DRAG -> Unit
                CatBehaviorState.MANUAL_REACT -> {
                    velocity = Vec2(expSmooth(velocity.x, 0f, 14f, dt), 0f)
                    if (stateElapsed >= stateDuration && tapReactionTimer <= 0f) {
                        val nextState = when {
                            chestPinned && sleepCooldownTimer <= 0f -> CatBehaviorState.LOAF_REST
                            else -> CatBehaviorState.OBSERVE
                        }
                        enterState(nextState, 3.6f)
                    }
                }
            }
        }

        // Keep strictly inside horizontal & floor bounds
        chest = Vec2(chest.x.coerceIn(minX, maxX), min(chest.y, floorChestY))
        pelvis = Vec2(pelvis.x.coerceIn(stage.safeLeftPx + hPx * 0.12f, stage.safeRightPx - hPx * 0.12f), min(pelvis.y, CatRigSpec.standingPelvisY(stage.floorYPx, hPx)))

        // Smooth distance-driven feline gait phase (zero foot-slide, zero phase jitter!)
        val catStepDx = abs(chest.x - prevChest.x)
        val catMoving = state == CatBehaviorState.WALK || state == CatBehaviorState.RUN
        if (catMoving && isGrounded) {
            val stridePx = (hPx * (if (state == CatBehaviorState.RUN) 0.42f else 0.32f)).coerceAtLeast(16f)
            gaitPhaseRad += (catStepDx / stridePx) * PI.toFloat()
            if (gaitPhaseRad > 10_000f) gaitPhaseRad %= (PI.toFloat() * 2f)
        }
        val targetCatBlend = if (catMoving && isGrounded && catStepDx > 0.12f) 1f else 0f
        gaitBlend = expSmooth(gaitBlend, targetCatBlend, if (targetCatBlend > 0.5f) 12f else 10f, dt)

        // ===== SITUATIONAL & AMBIENT MINI EMOTICON BUBBLE =====
        if (emoticonRemainingSec > 0f) {
            emoticonRemainingSec = max(0f, emoticonRemainingSec - dt)
            if (emoticonRemainingSec <= 0f) emoticonText = null
        }
        emoticonAmbientCooldownSec = max(0f, emoticonAmbientCooldownSec - dt)
        if (state != lastEmoticonState) {
            lastEmoticonState = state
            when (state) {
                CatBehaviorState.JUMP_ARC -> showCatEmoticon(if (rng.nextBoolean()) "><" else "^▽^", 1.5f)
                CatBehaviorState.DESCEND_JUMP -> showCatEmoticon(if (rng.nextBoolean()) "!!" else "><", 1.2f)
                CatBehaviorState.MANUAL_REACT -> showCatEmoticon(if (rng.nextBoolean()) "><" else "♥", 1.7f)
                CatBehaviorState.CURLED_SLEEP -> showCatEmoticon("zZ", 2.4f)
                CatBehaviorState.STRETCH -> showCatEmoticon("=ㅅ=", 1.8f)
                else -> Unit
            }
        }
        if (emoticonRemainingSec <= 0f && emoticonAmbientCooldownSec <= 0f && !voiceState.isActive) {
            val ambientPool = when (state) {
                CatBehaviorState.CURLED_SLEEP -> listOf("zZ", "=ㅅ=")
                CatBehaviorState.LOAF_REST, CatBehaviorState.EDGE_DANGLE -> listOf("=ㅅ=", "♪", "•_•", "~_~")
                CatBehaviorState.WALK, CatBehaviorState.RUN -> listOf("♪", "><", "•_•")
                CatBehaviorState.OBSERVE -> listOf("•_•?", "=ㅅ=", "><", "♪")
                else -> emptyList()
            }
            if (ambientPool.isNotEmpty()) {
                showCatEmoticon(ambientPool[rng.nextInt(ambientPool.size)], 2.1f)
                emoticonAmbientCooldownSec = 11f + rng.nextFloat() * 11f
            }
        }

        // ===== SEQUENTIAL FELINE ORIENTATION: EARS -> EYES/HEAD -> BODY (Spec Section 1 & 2!) =====
        val prevYaw = yawDeg
        yawDeg = expSmoothAngle(yawDeg, targetYawDeg, 6.2f, dt)
        val yawDelta = yawDeg - prevYaw
        tailTurnLagDeg = expSmooth(tailTurnLagDeg - yawDelta * 0.85f, 0f, 5.0f, dt)

        val (targetLeftEar, targetRightEar) = computeDesiredEarAngles()
        leftEarAngleDeg = expSmooth(leftEarAngleDeg, targetLeftEar, 14f, dt)
        rightEarAngleDeg = expSmooth(rightEarAngleDeg, targetRightEar, 14f, dt)

        val desiredHeadYaw = computeDesiredHeadYaw()
        headYawDeg = expSmoothAngle(headYawDeg, desiredHeadYaw, 10f, dt)
        headPitchDeg = expSmooth(headPitchDeg, computeDesiredHeadPitch(), 8f, dt)
        val desiredTilt = when {
            tapReactionTimer > 0f -> if (tapReactionKind == "HEAD_TAP") 10f else -8f
            touchAttentionTimer > 0f -> 7f
            voiceState == com.personal.foldbento.voice.VoiceSessionState.THINKING -> 11f + sin(clock * 2.2f) * 3f
            voiceState == com.personal.foldbento.voice.VoiceSessionState.LISTENING -> 5f + voiceAmplitude * 4f
            voiceState == com.personal.foldbento.voice.VoiceSessionState.SPEAKING ||
                voiceState == com.personal.foldbento.voice.VoiceSessionState.LOCAL_SPEAKING -> sin(clock * 8.5f) * (2f + voiceAmplitude * 6f)
            doubleTapHoldTimer > 0f -> 8f
            breed == CompanionCharacter.CAT_BLACK && state == CatBehaviorState.OBSERVE -> sin(clock * 0.9f) * 9f
            state == CatBehaviorState.EDGE_DANGLE -> sin(clock * 0.8f) * 5f
            else -> 0f
        }
        headTiltDeg = expSmooth(headTiltDeg, desiredTilt, 5f, dt)

        // Eye openness & pupil dilation
        val targetEye = when {
            isBlinking -> 0.05f
            tapReactionTimer > 0f || touchAttentionTimer > 0f || voiceState.isActive || doubleTapHoldTimer > 0f -> 1f
            state == CatBehaviorState.CURLED_SLEEP -> 0.05f
            state == CatBehaviorState.LOAF_REST -> (1f - ((stateElapsed - 0.9f) / 3.2f).coerceIn(0f, 0.94f))
            state == CatBehaviorState.MANUAL_REACT -> 0.95f
            else -> 1f
        }
        eyeOpenness = expSmooth(eyeOpenness, targetEye, if (isBlinking) 32f else 5.5f, dt)
        val targetPupil = when (state) {
            CatBehaviorState.CROUCH_WIGGLE, CatBehaviorState.JUMP_ARC, CatBehaviorState.PAW_POKE -> 0.82f
            CatBehaviorState.LOAF_REST, CatBehaviorState.CURLED_SLEEP -> 0.42f
            else -> 0.56f
        }
        pupilDilate = expSmooth(pupilDilate, targetPupil, 7f, dt)

        // Travel backpack secondary lag (sinks slightly after landing — Spec Section 3!)
        val instVel = Vec2((chest.x - prevChest.x) / dt, (chest.y - prevChest.y) / dt)
        val packTarget = Vec2((-instVel.x * 0.015f).coerceIn(-hPx * 0.07f, hPx * 0.07f), (-instVel.y * 0.022f).coerceIn(-hPx * 0.09f, hPx * 0.09f))
        stepVecSpring(packLag, packLagVel, packTarget, 130f, 11f, dt).let { (p, v) -> packLag = p; packLagVel = v }

        // Multi-joint articulated tail simulation (root -> tip lag, jump balance, tip-only rest twitch!)
        stepTailChain(dt, hPx)
    }

    /**
     * Validates supporting widget on every tick:
     * - Deleted or icon-occluding widget -> safe FALL_RECOVER to lower ledge or floor
     * - Fold/Unfold while resting -> keeps valid widget ID & relativeX if still wide & unblocked, else falls safely!
     */
    private fun validateDynamicLayout(stage: CompanionStage, hPx: Float) {
        val watchedId = supportWidgetId ?: activeStep?.widgetId ?: return
        val liveWidget = stage.widgets.firstOrNull { !it.excluded && !it.avoidPerchOcclusion && it.id == watchedId }
        val inWidgetState = state in listOf(
            CatBehaviorState.LOW_STEP_UP,
            CatBehaviorState.MANTLE_CLIMB,
            CatBehaviorState.EDGE_DANGLE,
            CatBehaviorState.LOAF_REST,
            CatBehaviorState.CURLED_SLEEP,
            CatBehaviorState.KNEAD,
            CatBehaviorState.STRETCH,
            CatBehaviorState.PAW_POKE,
            CatBehaviorState.DESCEND_LOOK
        )

        if (liveWidget == null) {
            if (inWidgetState || supportWidgetId == watchedId) {
                releaseSupportToFall(hPx)
            } else {
                activeStep = null
                routeQueue.clear()
                demoActive = false
                enterState(CatBehaviorState.OBSERVE, 2.0f)
            }
            return
        }

        val liveRect = liveWidget.physicalRect
        val cornerInset = max(liveWidget.cornerRadiusPx * 0.85f, hPx * 0.14f)
        val usableMinX = (liveRect.left + cornerInset).coerceAtLeast(stage.safeLeftPx + hPx * 0.25f)
        val usableMaxX = (liveRect.right - cornerInset).coerceAtMost(stage.safeRightPx - hPx * 0.25f)
        val usableWidth = usableMaxX - usableMinX
        val minHeadroom = hPx * 1.10f
        val blockedByOccludableAbove = stage.widgets.any { other ->
            if (other.id == liveWidget.id || !other.avoidPerchOcclusion) return@any false
            val or = other.physicalRect
            val overlap = min(or.right, chest.x + hPx * 0.50f) - max(or.left, chest.x - hPx * 0.50f) > hPx * 0.22f
            overlap && or.bottom <= liveRect.top + 8f && or.bottom > liveRect.top - minHeadroom
        }
        val hasHeadroom = liveRect.top >= stage.safeTopPx + hPx * 0.52f &&
            liveRect.top <= stage.floorYPx + 10f &&
            !blockedByOccludableAbove

        if (inWidgetState && (!hasHeadroom || usableWidth < CatRigSpec.BODY_LENGTH_H * hPx * 0.65f)) {
            releaseSupportToFall(hPx)
            return
        }

        val prevRect = supportWidgetLastRect ?: activeStep?.widgetRect
        if (prevRect != null && (
                abs(liveRect.left - prevRect.left) > 0.5f ||
                abs(liveRect.right - prevRect.right) > 0.5f ||
                abs(liveRect.top - prevRect.top) > 0.5f
            )
        ) {
            val isRestingOnTop = state in listOf(
                CatBehaviorState.EDGE_DANGLE,
                CatBehaviorState.LOAF_REST,
                CatBehaviorState.CURLED_SLEEP,
                CatBehaviorState.KNEAD,
                CatBehaviorState.STRETCH,
                CatBehaviorState.PAW_POKE,
                CatBehaviorState.DESCEND_LOOK
            )
            if (isRestingOnTop) {
                // Fold/Unfold or smooth scroll: preserve relative position on the SAME widget top edge!
                val preservedX = (usableMinX + supportRelativeX.coerceIn(0f, 1f) * usableWidth).coerceIn(usableMinX, usableMaxX)
                val dy = liveRect.top - prevRect.top
                val dx = preservedX - chestContact.x
                chestContact = Vec2(preservedX, liveRect.top)
                chest = chest + Vec2(dx, dy)
                pelvis = pelvis + Vec2(dx, dy)
                pawFL = pawFL + Vec2(dx, dy)
                pawFR = pawFR + Vec2(dx, dy)
                pawBL = pawBL + Vec2(dx, dy)
                pawBR = pawBR + Vec2(dx, dy)
                for (i in tailJoints.indices) tailJoints[i] = tailJoints[i] + Vec2(dx, dy)
            } else if (inWidgetState) {
                val dx = liveRect.left - prevRect.left
                val dy = liveRect.top - prevRect.top
                if (abs(dx) > hPx * 1.6f || abs(dy) > hPx * 1.6f) {
                    releaseSupportToFall(hPx)
                    return
                }
                chest = chest + Vec2(dx, dy)
                pelvis = pelvis + Vec2(dx, dy)
                mantleForeL = mantleForeL + Vec2(dx, dy)
                mantleForeR = mantleForeR + Vec2(dx, dy)
                pawFL = pawFL + Vec2(dx, dy)
                pawFR = pawFR + Vec2(dx, dy)
                pawBL = pawBL + Vec2(dx, dy)
                pawBR = pawBR + Vec2(dx, dy)
            }
            activeStep = activeStep?.copy(
                widgetRect = liveRect,
                ledgeTopY = liveRect.top,
                perchCenterX = (usableMinX + supportRelativeX.coerceIn(0f, 1f) * usableWidth).coerceIn(usableMinX, usableMaxX),
                validMinX = usableMinX,
                validMaxX = usableMaxX
            )
        }
        supportWidgetLastRect = liveRect
    }

    private fun releaseSupportToFall(hPx: Float) {
        supportWidgetId = null
        supportWidgetLastRect = null
        activeStep = null
        routeQueue.clear()
        chestPinned = false
        isGrounded = false
        demoActive = false
        pawFLPinned = false; pawFRPinned = false; pawBLPinned = false; pawBRPinned = false
        velocity = Vec2(0f, hPx * 0.25f)
        enterState(CatBehaviorState.FALL_RECOVER, 3.0f)
    }

    // ===== STATE HANDLERS =====

    private fun tickObserve(dt: Float, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        isGrounded = true
        velocity = Vec2.Zero
        spineFlex = expSmooth(spineFlex, 0f, 8f, dt)
        buttWiggle = 0f

        if (demoActive) {
            val step = activeStep
            if (step != null) {
                gazeTarget = Vec2(step.landingForepawX, step.ledgeTopY)
                targetYawDeg = if (step.approachSide < 0) 90f else -90f
                // 2.2s..4.0s -> pause, ear swivels first, then enter CROUCH_WIGGLE right at demoElapsed >= 4.0s!
                if (demoElapsed >= 4.0f || stateElapsed >= 1.75f) {
                    enterCrouchWiggle(step, stage, tuning, hPx)
                }
            } else {
                demoActive = false
            }
            return
        }

        if (stateElapsed >= stateDuration) {
            chooseNextAutonomousAction(stage, tuning, hPx)
        }
    }

    private fun chooseNextAutonomousAction(stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        if (tuning.reducedMotion) {
            gazeTarget = Vec2(stage.widthPx * (0.25f + rng.nextFloat() * 0.5f), stage.floorYPx - hPx)
            enterState(CatBehaviorState.OBSERVE, 6.0f + rng.nextFloat() * 4.0f)
            return
        }

        val effectiveActivity = tuning.activityLevel.coerceIn(0.10f, 0.85f)
        val moveChance = (effectiveActivity * 1.45f).coerceIn(0.20f, 0.90f)
        val idleScale = (1.35f - effectiveActivity * 1.45f).coerceIn(0.38f, 1.20f)
        if (rng.nextFloat() > moveChance) {
            if (breed == CompanionCharacter.CAT_CHEESE && rng.nextFloat() < 0.35f) {
                enterState(CatBehaviorState.STRETCH, 2.2f)
            } else {
                val route = planBestCatRoute(stage, hPx, tuning, stage.floorYPx, chest.x, preferDemoHeight = false)
                gazeTarget = route.firstOrNull()?.let { Vec2(it.landingForepawX, it.ledgeTopY) }
                    ?: Vec2(stage.widthPx * (0.2f + rng.nextFloat() * 0.6f), stage.floorYPx - hPx)
                enterState(CatBehaviorState.OBSERVE, (2.2f + rng.nextFloat() * 2.8f) * idleScale)
            }
            return
        }

        // Explore a safe widget route (including multi-hop for high widgets!) or stroll/bound along the dock
        val currentSurfaceY = if (supportWidgetId != null && activeStep != null) activeStep!!.ledgeTopY else stage.floorYPx
        val route = planBestCatRoute(stage, hPx, tuning, currentSurfaceY, chest.x, preferDemoHeight = false)
        if (route.isNotEmpty() && rng.nextFloat() < 0.74f) {
            routeQueue.clear()
            val first = route.first()
            route.drop(1).forEach { routeQueue.addLast(it) }
            activeStep = first
            supportWidgetLastRect = first.widgetRect
            gazeTarget = Vec2(first.landingForepawX, first.ledgeTopY)
            moveTargetX = first.takeoffFloorX
            moveSurfaceY = currentSurfaceY
            // Koshort loves short energetic trots/runs!
            isRunning = breed == CompanionCharacter.CAT_KOSHORT && abs(first.takeoffFloorX - chest.x) > hPx * 2.2f
            startFourBeatGait(first.takeoffFloorX, currentSurfaceY, hPx)
            enterState(if (isRunning) CatBehaviorState.RUN else CatBehaviorState.WALK, 6.0f)
        } else {
            // Floor play when no widgets or random stroll
            val destX = CompanionGeometry.findSafeLandingX(
                preferredX = stage.safeLeftPx + (stage.safeRightPx - stage.safeLeftPx) * (0.16f + rng.nextFloat() * 0.68f),
                fromY = stage.floorYPx,
                hPx = hPx,
                stage = stage
            )
            if (abs(destX - chest.x) > hPx * 0.65f) {
                activeStep = null
                moveTargetX = destX
                moveSurfaceY = stage.floorYPx
                isRunning = breed == CompanionCharacter.CAT_KOSHORT && rng.nextFloat() < 0.4f
                startFourBeatGait(destX, stage.floorYPx, hPx)
                enterState(if (isRunning) CatBehaviorState.RUN else CatBehaviorState.WALK, 5.5f)
            } else {
                enterState(CatBehaviorState.OBSERVE, 3.5f)
            }
        }
    }

    private fun tickWalkOrRun(dt: Float, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        val targetX = moveTargetX ?: run { enterState(CatBehaviorState.OBSERVE, 2.5f); return }
        val dx = targetX - chest.x
        val dist = abs(dx)

        if (dist <= hPx * 0.08f) {
            val faceDeg = activeStep?.let { if (it.approachSide < 0) 90f else -90f } ?: (if (dx >= 0f) 90f else -90f)
            placeStandingOnSurface(targetX, moveSurfaceY, faceDeg, hPx)
            gaitActive = false
            val step = activeStep
            if (step != null) {
                gazeTarget = Vec2(step.landingForepawX, step.ledgeTopY)
                if (demoActive) {
                    // Demo 2.2~4.0s: stop & observe (ear turns first before crouch!)
                    enterState(CatBehaviorState.OBSERVE, (4.0f - demoElapsed).coerceIn(1.1f, 1.8f))
                } else if (step.isLowStep) {
                    enterLowStepUp(step, hPx)
                } else {
                    enterCrouchWiggle(step, stage, tuning, hPx)
                }
            } else {
                enterState(CatBehaviorState.OBSERVE, 3.2f + rng.nextFloat() * 2.5f)
            }
            return
        }

        targetYawDeg = if (dx >= 0f) 90f else -90f
        stepFourBeatGait(dt, targetX, moveSurfaceY, tuning, hPx)

        if (stateElapsed > 8.0f) {
            enterState(CatBehaviorState.OBSERVE, 2.5f)
        }
    }

    private fun enterCrouchWiggle(step: CatRouteStep, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        activeStep = step
        gazeTarget = Vec2(step.landingForepawX, step.ledgeTopY)
        targetYawDeg = if (step.approachSide < 0) 90f else -90f
        // Precompute exact jump arc & verify ear apex never clips safeTopPx (Spec Section 4!)
        val (initVel, dur, arc) = computeSafeJumpArc(chest, step, stage, tuning, hPx)
        predictedArc = arc
        jumpDuration = dur
        velocity = initVel
        enterState(CatBehaviorState.CROUCH_WIGGLE, tuning.crouchWiggleSec)
    }

    private fun tickCrouchWiggle(dt: Float, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        val step = activeStep ?: run { enterState(CatBehaviorState.OBSERVE, 2.0f); return }
        val t = (stateElapsed / stateDuration).coerceIn(0f, 1f)
        val soleY = step.takeoffFloorY
        // Compress chest & pelvis down toward floor while keeping all 4 paws planted!
        val crouchDrop = hPx * 0.13f * sin(t * PI.toFloat() * 0.5f)
        val dir = if (step.approachSide < 0) 1f else -1f
        chest = Vec2(step.takeoffFloorX, CatRigSpec.standingChestY(soleY, hPx) + crouchDrop)
        pelvis = Vec2(step.takeoffFloorX - dir * CatRigSpec.BODY_LENGTH_H * hPx * 0.78f, CatRigSpec.standingPelvisY(soleY, hPx) + crouchDrop * 0.85f)
        spineFlex = 0.45f * t
        // Cute authentic feline rump wiggle right before takeoff!
        buttWiggle = sin(t * PI.toFloat() * 4.5f) * hPx * 0.045f * t
        gazeTarget = Vec2(step.landingForepawX, step.ledgeTopY)

        if (stateElapsed >= stateDuration) {
            val (initVel, dur, arc) = computeSafeJumpArc(chest, step, stage, tuning, hPx)
            // Guard: if apex clips top safe area, abort jump safely instead of clipping ears!
            val minArcY = arc.minOfOrNull { it.y } ?: chest.y
            if (minArcY < stage.safeTopPx + hPx * 0.56f) {
                activeStep = null
                predictedArc = emptyList()
                enterState(CatBehaviorState.OBSERVE, 2.5f)
                return
            }
            jumpStartChest = chest
            velocity = initVel
            jumpDuration = dur
            predictedArc = arc
            isGrounded = false
            pawFLPinned = false; pawFRPinned = false; pawBLPinned = false; pawBRPinned = false
            buttWiggle = 0f
            enterState(CatBehaviorState.JUMP_ARC, dur + 0.15f)
        }
    }

    private fun tickJumpArc(dt: Float, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        val step = activeStep ?: run { releaseSupportToFall(hPx); return }
        val g = tuning.gravityH * hPx
        velocity = Vec2(velocity.x, velocity.y + g * dt)
        chest = chest + velocity * dt

        val dir = if (step.approachSide < 0) 1f else -1f
        val progress = (stateElapsed / max(jumpDuration, 0.2f)).coerceIn(0f, 1f)
        // Mid-flight feline stretch: hind legs extend back at launch, then tuck under toward landing!
        spineFlex = -0.35f * sin(progress * PI.toFloat())
        val bodyPitchRad = atan2(velocity.y, max(abs(velocity.x), hPx * 0.6f)).coerceIn(-0.65f, 0.55f)
        pelvis = Vec2(
            chest.x - dir * cos(bodyPitchRad) * CatRigSpec.BODY_LENGTH_H * hPx * 0.88f,
            chest.y - sin(bodyPitchRad) * CatRigSpec.BODY_LENGTH_H * hPx * 0.55f
        )

        val closeToLedge = stateElapsed >= jumpDuration * 0.78f &&
            abs(chest.x - step.landingForepawX) < hPx * 0.45f &&
            chest.y <= step.ledgeTopY + hPx * 0.25f

        if (closeToLedge || stateElapsed >= jumpDuration) {
            velocity = Vec2.Zero
            predictedArc = emptyList()
            enterMantleClimb(step, hPx)
        }
    }

    private fun enterLowStepUp(step: CatRouteStep, hPx: Float) {
        activeStep = step
        supportWidgetId = step.widgetId
        supportWidgetLastRect = step.widgetRect
        val pawRad = CatRigSpec.PAW_RADIUS_H * hPx
        mantleForeL = Vec2(step.landingForepawX - hPx * 0.05f, step.ledgeTopY - pawRad)
        mantleForeR = Vec2(step.landingForepawX + hPx * 0.05f, step.ledgeTopY - pawRad)
        mantleStartChest = chest
        mantleStartPelvis = pelvis
        enterState(CatBehaviorState.LOW_STEP_UP, 1.05f)
    }

    private fun tickLowStepUp(dt: Float, hPx: Float) {
        val step = activeStep ?: run { releaseSupportToFall(hPx); return }
        val t = (stateElapsed / stateDuration).coerceIn(0f, 1f)
        val dir = if (step.approachSide < 0) 1f else -1f
        val pawRad = CatRigSpec.PAW_RADIUS_H * hPx
        val endChest = Vec2(step.perchCenterX, CatRigSpec.standingChestY(step.ledgeTopY, hPx))
        val endPelvis = Vec2(step.perchCenterX - dir * CatRigSpec.BODY_LENGTH_H * hPx * 0.75f, CatRigSpec.standingPelvisY(step.ledgeTopY, hPx))

        // Phase 1 (0..0.45): hind paws stay planted on floor while forepaws rest on widget top (Row 3 Col 1!)
        // Phase 2 (0.45..1.0): chest pulls onto ledge, hind paws step up cleanly!
        if (t < 0.45f) {
            val k = smoothStep(t / 0.45f)
            chest = Vec2.lerp(mantleStartChest, Vec2(step.landingForepawX - dir * hPx * 0.08f, step.ledgeTopY - hPx * 0.14f), k)
            pelvis = Vec2.lerp(mantleStartPelvis, Vec2(step.takeoffFloorX - dir * hPx * 0.25f, CatRigSpec.standingPelvisY(step.takeoffFloorY, hPx)), k)
            pawFL = mantleForeL
            pawFR = mantleForeR
            pawFLPinned = true; pawFRPinned = true
            pawBLPinned = true; pawBRPinned = true
        } else {
            val k = smoothStep((t - 0.45f) / 0.55f)
            chest = Vec2.lerp(Vec2(step.landingForepawX - dir * hPx * 0.08f, step.ledgeTopY - hPx * 0.14f), endChest, k)
            pelvis = Vec2.lerp(Vec2(step.takeoffFloorX - dir * hPx * 0.25f, CatRigSpec.standingPelvisY(step.takeoffFloorY, hPx)), endPelvis, k)
            pawFL = Vec2.lerp(mantleForeL, Vec2(endChest.x - hPx * 0.05f, step.ledgeTopY - pawRad), k)
            pawFR = Vec2.lerp(mantleForeR, Vec2(endChest.x + hPx * 0.05f, step.ledgeTopY - pawRad), k)
            pawBL = Vec2.lerp(pawBL, Vec2(endPelvis.x - hPx * 0.05f, step.ledgeTopY - pawRad), smoothStep(((t - 0.45f) / 0.35f).coerceIn(0f, 1f)))
            pawBR = Vec2.lerp(pawBR, Vec2(endPelvis.x + hPx * 0.05f, step.ledgeTopY - pawRad), smoothStep(((t - 0.65f) / 0.35f).coerceIn(0f, 1f)))
            pawFLPinned = false; pawFRPinned = false
            pawBLPinned = t > 0.82f; pawBRPinned = t > 0.94f
        }

        if (t >= 1f) {
            onReachedStepLedge(step, hPx)
        }
    }

    private fun enterMantleClimb(step: CatRouteStep, hPx: Float) {
        activeStep = step
        supportWidgetId = step.widgetId
        supportWidgetLastRect = step.widgetRect
        val pawRad = CatRigSpec.PAW_RADIUS_H * hPx
        val dir = if (step.approachSide < 0) 1f else -1f
        // Lock BOTH forepaws strictly on top of widget edge!
        mantleForeL = Vec2(step.landingForepawX - hPx * 0.055f, step.ledgeTopY - pawRad)
        mantleForeR = Vec2(step.landingForepawX + hPx * 0.055f, step.ledgeTopY - pawRad)
        // Start chest right below/behind forepaws well inside 2-bone IK reach (0.47H)!
        mantleStartChest = Vec2(step.landingForepawX - dir * hPx * 0.14f, step.ledgeTopY + hPx * 0.10f)
        mantleStartPelvis = Vec2(step.landingForepawX - dir * hPx * 0.46f, step.ledgeTopY + hPx * 0.42f)
        chest = mantleStartChest
        pelvis = mantleStartPelvis
        pawFL = mantleForeL
        pawFR = mantleForeR
        pawFLPinned = true
        pawFRPinned = true
        pawBLPinned = false
        pawBRPinned = false
        targetYawDeg = if (step.approachSide < 0) 135f else -135f // 3/4 back-side view matching Row 3 Col 2!
        enterState(CatBehaviorState.MANTLE_CLIMB, 1.55f)
    }

    private fun tickMantleClimb(dt: Float, hPx: Float) {
        val step = activeStep ?: run { releaseSupportToFall(hPx); return }
        val t = (stateElapsed / stateDuration).coerceIn(0f, 1f)
        val dir = if (step.approachSide < 0) 1f else -1f
        val pawRad = CatRigSpec.PAW_RADIUS_H * hPx

        // Forepaws remain STRICTLY PINNED on widget top edge throughout pull-up!
        pawFL = mantleForeL
        pawFR = mantleForeR
        pawFLPinned = true
        pawFRPinned = true

        // Phase 1 (0..0.55): Chest pulls up over pinned forepaws (stays within 0.34H <= 0.47H leg reach!)
        // Phase 2 (0.55..1.0): Pelvis & hind legs climb up one by one (BL first, then BR!)
        val midChest = Vec2(step.landingForepawX + dir * hPx * 0.04f, step.ledgeTopY - hPx * 0.24f)
        val endChest = Vec2(step.landingForepawX + dir * hPx * 0.08f, step.ledgeTopY - hPx * 0.30f)
        val midPelvis = Vec2(step.landingForepawX - dir * hPx * 0.32f, step.ledgeTopY + hPx * 0.14f)
        val endPelvis = Vec2(step.landingForepawX - dir * hPx * 0.46f, step.ledgeTopY - hPx * 0.26f)

        if (t < 0.55f) {
            val k = smoothStep(t / 0.55f)
            chest = Vec2.lerp(mantleStartChest, midChest, k)
            pelvis = Vec2.lerp(mantleStartPelvis, midPelvis, k)
            val wallX = if (step.approachSide < 0) step.widgetRect.left else step.widgetRect.right
            // Hind paws briefly push widget side edge (Row 3 Col 2!)
            pawBL = Vec2(wallX - dir * pawRad * 0.5f, pelvis.y + hPx * 0.24f)
            pawBR = Vec2(wallX - dir * pawRad * 0.5f, pelvis.y + hPx * 0.30f)
            pawBLPinned = false; pawBRPinned = false
        } else {
            val k = smoothStep((t - 0.55f) / 0.45f)
            chest = Vec2.lerp(midChest, endChest, k)
            pelvis = Vec2.lerp(midPelvis, endPelvis, k)
            val blT = smoothStep(((t - 0.55f) / 0.25f).coerceIn(0f, 1f))
            val brT = smoothStep(((t - 0.75f) / 0.25f).coerceIn(0f, 1f))
            val wallX = if (step.approachSide < 0) step.widgetRect.left else step.widgetRect.right
            pawBL = Vec2.lerp(Vec2(wallX, step.ledgeTopY + hPx * 0.20f), Vec2(endPelvis.x - hPx * 0.04f, step.ledgeTopY - pawRad), blT)
            pawBR = Vec2.lerp(Vec2(wallX, step.ledgeTopY + hPx * 0.26f), Vec2(endPelvis.x + hPx * 0.04f, step.ledgeTopY - pawRad), brT)
            pawBLPinned = blT >= 1f
            pawBRPinned = brT >= 1f
            targetYawDeg = if (t > 0.80f) 0f else (if (step.approachSide < 0) 135f else -135f)
        }

        if (t >= 1f) {
            onReachedStepLedge(step, hPx)
        }
    }

    private fun onReachedStepLedge(step: CatRouteStep, hPx: Float) {
        supportWidgetId = step.widgetId
        supportWidgetLastRect = step.widgetRect
        lastWidgetId = step.widgetId
        val usableW = max(step.validMaxX - step.validMinX, 1f)
        supportRelativeX = ((step.perchCenterX - step.validMinX) / usableW).coerceIn(0f, 1f)
        isGrounded = true

        // Multi-hop queue: if this was an intermediate stepping-stone widget, proceed to next hop!
        if (routeQueue.isNotEmpty()) {
            val next = routeQueue.removeFirst()
            activeStep = next
            placeStandingOnSurface(step.perchCenterX, step.ledgeTopY, if (next.takeoffFloorX >= step.perchCenterX) 90f else -90f, hPx)
            moveTargetX = next.takeoffFloorX.coerceIn(step.validMinX, step.validMaxX)
            moveSurfaceY = step.ledgeTopY
            isRunning = false
            startFourBeatGait(moveTargetX!!, step.ledgeTopY, hPx)
            enterState(CatBehaviorState.WALK, 4.5f)
            return
        }

        // Arrived at destination widget!
        if (demoActive) {
            // Demo 8~13s: Edge Dangle looking down!
            enterEdgeDangle(step, hPx)
        } else {
            choosePerchBehavior(step, hPx)
        }
    }

    private fun choosePerchBehavior(step: CatRouteStep, hPx: Float) {
        val usableW = step.validMaxX - step.validMinX
        val canCurl = usableW >= hPx * 1.15f
        val options = mutableListOf(CatBehaviorState.EDGE_DANGLE, CatBehaviorState.LOAF_REST)
        if (canCurl) options += CatBehaviorState.CURLED_SLEEP
        if (breed == CompanionCharacter.CAT_KOSHORT) options += CatBehaviorState.PAW_POKE
        if (breed == CompanionCharacter.CAT_CHEESE && canCurl) options += CatBehaviorState.KNEAD

        // Never repeat the exact same rest pose consecutively (Spec Section 5!)
        val filtered = options.filter { it != lastRestPose }.ifEmpty { options }
        val picked = when {
            breed == CompanionCharacter.CAT_CHEESE && CatBehaviorState.KNEAD in filtered && rng.nextFloat() < 0.45f -> CatBehaviorState.KNEAD
            breed == CompanionCharacter.CAT_KOSHORT && CatBehaviorState.PAW_POKE in filtered && rng.nextFloat() < 0.45f -> CatBehaviorState.PAW_POKE
            else -> filtered[rng.nextInt(filtered.size)]
        }
        lastRestPose = picked
        when (picked) {
            CatBehaviorState.EDGE_DANGLE -> enterEdgeDangle(step, hPx)
            CatBehaviorState.LOAF_REST -> enterLoafRest(step, hPx)
            CatBehaviorState.CURLED_SLEEP -> enterCurledSleep(step, hPx)
            CatBehaviorState.KNEAD -> enterKnead(step, hPx)
            CatBehaviorState.PAW_POKE -> enterPawPoke(step, hPx)
            else -> enterLoafRest(step, hPx)
        }
    }

    private fun enterEdgeDangle(step: CatRouteStep, hPx: Float) {
        activeStep = step
        supportWidgetId = step.widgetId
        supportWidgetLastRect = step.widgetRect
        chestPinned = true
        chestContact = Vec2(step.perchCenterX, step.ledgeTopY)
        chest = Vec2(step.perchCenterX, step.ledgeTopY - CatRigSpec.DANGLE_CHEST_ABOVE_LEDGE_H * hPx)
        pelvis = Vec2(step.perchCenterX + hPx * 0.24f, step.ledgeTopY - CatRigSpec.DANGLE_CHEST_ABOVE_LEDGE_H * hPx * 1.05f)
        targetYawDeg = 0f
        gazeTarget = Vec2(step.perchCenterX, step.ledgeTopY + hPx * 1.4f) // Looks down over edge!
        pawFLPinned = false; pawFRPinned = false; pawBLPinned = true; pawBRPinned = true
        val dur = if (demoActive) (13.0f - demoElapsed).coerceIn(3.5f, 5.0f) else (4.5f + rng.nextFloat() * 4.5f)
        enterState(CatBehaviorState.EDGE_DANGLE, dur)
    }

    private fun tickEdgeDangle(dt: Float, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        val step = activeStep ?: run { releaseSupportToFall(hPx); return }
        chestPinned = true
        chestContact = Vec2(step.perchCenterX, step.ledgeTopY)
        chest = Vec2(step.perchCenterX, step.ledgeTopY - CatRigSpec.DANGLE_CHEST_ABOVE_LEDGE_H * hPx)
        pelvis = Vec2(step.perchCenterX + hPx * 0.24f, step.ledgeTopY - CatRigSpec.DANGLE_CHEST_ABOVE_LEDGE_H * hPx * 1.05f)
        targetYawDeg = 0f

        if (stateElapsed >= stateDuration) {
            if (demoActive) {
                enterLoafRest(step, hPx)
            } else if (rng.nextFloat() < 0.65f) {
                enterLoafRest(step, hPx)
            } else {
                enterDescendLook(hPx)
            }
        }
    }

    private fun enterLoafRest(step: CatRouteStep, hPx: Float) {
        activeStep = step
        supportWidgetId = step.widgetId
        supportWidgetLastRect = step.widgetRect
        chestPinned = true
        chestContact = Vec2(step.perchCenterX, step.ledgeTopY)
        chest = Vec2(step.perchCenterX, step.ledgeTopY - CatRigSpec.LOAF_CHEST_ABOVE_LEDGE_H * hPx)
        pelvis = Vec2(step.perchCenterX + hPx * 0.22f, step.ledgeTopY - CatRigSpec.LOAF_CHEST_ABOVE_LEDGE_H * hPx * 1.05f)
        targetYawDeg = 0f
        pawTuckLeft = 0f
        pawTuckRight = 0f
        pawFLPinned = true; pawFRPinned = true; pawBLPinned = true; pawBRPinned = true
        val dur = if (demoActive) 7.2f else (7.0f + rng.nextFloat() * 8.0f)
        enterState(CatBehaviorState.LOAF_REST, dur)
    }

    private fun tickLoafRest(dt: Float, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        val step = activeStep ?: run { releaseSupportToFall(hPx); return }
        chestPinned = true
        chestContact = Vec2(step.perchCenterX, step.ledgeTopY)
        val breath = sin(clock * 1.7f) * hPx * 0.010f
        chest = Vec2(step.perchCenterX, step.ledgeTopY - CatRigSpec.LOAF_CHEST_ABOVE_LEDGE_H * hPx - breath)
        pelvis = Vec2(step.perchCenterX + hPx * 0.22f, step.ledgeTopY - CatRigSpec.LOAF_CHEST_ABOVE_LEDGE_H * hPx * 1.05f - breath * 0.6f)
        // Sequential front paw tuck under chest (Spec Section 1: 13~20s "앞발을 차례로 접고 눈을 천천히 감는다")
        pawTuckLeft = (stateElapsed / 0.55f).coerceIn(0f, 1f)
        pawTuckRight = ((stateElapsed - 0.50f) / 0.55f).coerceIn(0f, 1f)
        targetYawDeg = 0f

        if (stateElapsed >= stateDuration) {
            if (demoActive) {
                demoActive = false
                stateDuration = 6.0f
                stateElapsed = 2.0f
            } else if (!tuning.reducedMotion) {
                if (breed == CompanionCharacter.CAT_CHEESE) {
                    enterStretch(step, hPx)
                } else {
                    enterDescendLook(hPx)
                }
            } else {
                stateElapsed = 2.0f
            }
        }
    }

    private fun enterCurledSleep(step: CatRouteStep, hPx: Float) {
        activeStep = step
        supportWidgetId = step.widgetId
        supportWidgetLastRect = step.widgetRect
        chestPinned = true
        chestContact = Vec2(step.perchCenterX, step.ledgeTopY)
        chest = Vec2(step.perchCenterX, step.ledgeTopY - CatRigSpec.CURLED_CENTER_ABOVE_LEDGE_H * hPx)
        pelvis = Vec2(step.perchCenterX - hPx * 0.16f, step.ledgeTopY - CatRigSpec.CURLED_CENTER_ABOVE_LEDGE_H * hPx)
        targetYawDeg = 0f
        enterState(CatBehaviorState.CURLED_SLEEP, 8.0f + rng.nextFloat() * 8.0f)
    }

    private fun tickCurledSleep(dt: Float, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        val step = activeStep ?: run { releaseSupportToFall(hPx); return }
        chestPinned = true
        chestContact = Vec2(step.perchCenterX, step.ledgeTopY)
        val breath = sin(clock * 1.35f) * hPx * 0.011f
        chest = Vec2(step.perchCenterX, step.ledgeTopY - CatRigSpec.CURLED_CENTER_ABOVE_LEDGE_H * hPx - breath)
        pelvis = Vec2(step.perchCenterX - hPx * 0.16f, step.ledgeTopY - CatRigSpec.CURLED_CENTER_ABOVE_LEDGE_H * hPx - breath * 0.7f)

        if (stateElapsed >= stateDuration) {
            if (!tuning.reducedMotion) enterStretch(step, hPx) else stateElapsed = 2.0f
        }
    }

    private fun enterKnead(step: CatRouteStep, hPx: Float) {
        activeStep = step
        supportWidgetId = step.widgetId
        supportWidgetLastRect = step.widgetRect
        chestPinned = false
        placeStandingOnSurface(step.perchCenterX, step.ledgeTopY, facingDeg = 0f, hPx = hPx)
        enterState(CatBehaviorState.KNEAD, 3.2f)
    }

    private fun tickKnead(dt: Float, hPx: Float) {
        val step = activeStep ?: run { releaseSupportToFall(hPx); return }
        val soleY = step.ledgeTopY
        val press = sin(clock * 6.5f)
        chest = Vec2(step.perchCenterX, CatRigSpec.standingChestY(soleY, hPx) + abs(press) * hPx * 0.03f)
        pelvis = Vec2(step.perchCenterX + hPx * 0.18f, CatRigSpec.standingPelvisY(soleY, hPx))
        if (stateElapsed >= stateDuration) {
            // Cheese cat naturally curls up right after kneading!
            enterCurledSleep(step, hPx)
        }
    }

    private fun enterStretch(step: CatRouteStep, hPx: Float) {
        activeStep = step
        supportWidgetId = step.widgetId
        supportWidgetLastRect = step.widgetRect
        chestPinned = false
        placeStandingOnSurface(step.perchCenterX, step.ledgeTopY, facingDeg = 90f, hPx = hPx)
        enterState(CatBehaviorState.STRETCH, 2.4f)
    }

    private fun tickStretch(dt: Float, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        val soleY = activeStep?.ledgeTopY ?: stage.floorYPx
        val t = (stateElapsed / stateDuration).coerceIn(0f, 1f)
        val dip = sin(t * PI.toFloat())
        // Classic feline morning stretch: chest dips low near paws while rump lifts high!
        chest = Vec2(chest.x, CatRigSpec.standingChestY(soleY, hPx) + dip * hPx * 0.22f)
        pelvis = Vec2(chest.x - hPx * 0.62f, CatRigSpec.standingPelvisY(soleY, hPx) - dip * hPx * 0.05f)
        spineFlex = -0.55f * dip

        if (stateElapsed >= stateDuration) {
            if (supportWidgetId != null) enterDescendLook(hPx) else enterState(CatBehaviorState.OBSERVE, 3.0f)
        }
    }

    private fun enterPawPoke(step: CatRouteStep, hPx: Float) {
        activeStep = step
        supportWidgetId = step.widgetId
        supportWidgetLastRect = step.widgetRect
        chestPinned = false
        val edgeX = (step.validMinX + hPx * 0.10f).coerceAtMost(step.validMaxX)
        placeStandingOnSurface(edgeX, step.ledgeTopY, facingDeg = -90f, hPx = hPx)
        gazeTarget = Vec2(step.widgetRect.left, step.ledgeTopY + hPx * 0.25f)
        enterState(CatBehaviorState.PAW_POKE, 2.6f)
    }

    private fun tickPawPoke(dt: Float, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        val step = activeStep ?: run { releaseSupportToFall(hPx); return }
        if (stateElapsed >= stateDuration) {
            enterEdgeDangle(step, hPx)
        }
    }

    private fun enterDescendLook(hPx: Float) {
        chestPinned = false
        gazeTarget = Vec2(chest.x, chest.y + hPx * 2.4f)
        enterState(CatBehaviorState.DESCEND_LOOK, 0.70f)
    }

    private fun tickDescendLook(dt: Float, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        val step = activeStep
        val soleY = step?.ledgeTopY ?: stage.floorYPx
        // Shift weight forward & look down before leaping off (Spec Section 4!)
        val t = (stateElapsed / stateDuration).coerceIn(0f, 1f)
        chest = Vec2(chest.x, CatRigSpec.standingChestY(soleY, hPx) + t * hPx * 0.08f)
        gazeTarget = Vec2(chest.x, stage.floorYPx)
        if (stateElapsed >= stateDuration) {
            val safeX = CompanionGeometry.findSafeLandingX(
                preferredX = step?.takeoffFloorX ?: chest.x,
                fromY = soleY,
                hPx = hPx,
                stage = stage
            )
            val dx = safeX - chest.x
            ignoreWidgetIdDuringFall = supportWidgetId
            supportWidgetId = null
            supportWidgetLastRect = null
            activeStep = null
            isGrounded = false
            pawFLPinned = false; pawFRPinned = false; pawBLPinned = false; pawBRPinned = false
            velocity = Vec2((dx * 1.35f).coerceIn(-hPx * 2.6f, hPx * 2.6f), -hPx * 1.45f)
            targetYawDeg = if (dx >= 0f) 90f else -90f
            enterState(CatBehaviorState.DESCEND_JUMP, 2.8f)
        }
    }

    private fun tickAirPhysics(dt: Float, stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        val g = tuning.gravityH * hPx
        val prevSoleY = CatRigSpec.standingSoleYFromChest(chest.y, hPx)
        velocity = Vec2(velocity.x, velocity.y + g * dt)
        chest = chest + velocity * dt
        val currSoleY = CatRigSpec.standingSoleYFromChest(chest.y, hPx)

        val dir = if (targetYawDeg >= 0f) 1f else -1f
        pelvis = Vec2(chest.x - dir * CatRigSpec.BODY_LENGTH_H * hPx * 0.72f, chest.y - hPx * 0.08f)

        // Swept collision check prevents tunneling past thin widget ledges (Spec Section 4!)
        if (velocity.y > 0f) {
            val hit = CompanionGeometry.findSweptLandingLedge(
                prevSoleY = prevSoleY,
                currSoleY = currSoleY,
                pelvisX = chest.x,
                hPx = hPx,
                stage = stage,
                ignoreWidgetId = ignoreWidgetIdDuringFall
            )
            if (hit != null) {
                val r = hit.physicalRect
                val inset = max(hit.cornerRadiusPx * 0.85f, hPx * 0.14f)
                val usableMin = (r.left + inset).coerceAtLeast(stage.safeLeftPx + hPx * 0.25f)
                val usableMax = (r.right - inset).coerceAtMost(stage.safeRightPx - hPx * 0.25f)
                if (usableMax - usableMin >= CatRigSpec.BODY_LENGTH_H * hPx * 0.75f) {
                    val landX = chest.x.coerceIn(usableMin, usableMax)
                    val landStep = CatRouteStep(
                        widgetId = hit.id,
                        widgetRect = r,
                        cornerRadiusPx = hit.cornerRadiusPx,
                        approachSide = -1,
                        takeoffFloorX = landX,
                        takeoffFloorY = r.top,
                        landingForepawX = landX,
                        ledgeTopY = r.top,
                        perchCenterX = landX,
                        validMinX = usableMin,
                        validMaxX = usableMax,
                        riseHeightPx = 0f,
                        isLowStep = true
                    )
                    ignoreWidgetIdDuringFall = null
                    velocity = Vec2.Zero
                    packLagVel = packLagVel + Vec2(0f, hPx * 0.9f) // Backpack settles slightly after landing!
                    placeStandingOnSurface(landX, r.top, facingDeg = 0f, hPx = hPx)
                    onReachedStepLedge(landStep, hPx)
                    return
                }
            }
        }

        // Floor landing (forepaws absorb first, backpack lags gently!)
        val floorChestY = CatRigSpec.standingChestY(stage.floorYPx, hPx)
        if (chest.y >= floorChestY) {
            velocity = Vec2.Zero
            ignoreWidgetIdDuringFall = null
            supportWidgetId = null
            supportWidgetLastRect = null
            packLagVel = packLagVel + Vec2(0f, hPx * 1.1f)
            placeStandingOnSurface(chest.x, stage.floorYPx, facingDeg = 0f, hPx = hPx)
            enterState(CatBehaviorState.OBSERVE, 2.8f + rng.nextFloat() * 2.5f)
        }
    }

    // ===== 4-BEAT ZERO-SLIP QUADRUPED GAIT =====

    private fun placeStandingOnSurface(centerX: Float, soleY: Float, facingDeg: Float, hPx: Float) {
        val dir = if (facingDeg < -10f) -1f else if (facingDeg > 10f) 1f else 0f
        val bodySpan = CatRigSpec.BODY_LENGTH_H * hPx * (if (dir != 0f) 0.85f else 0.16f)
        chest = Vec2(centerX, CatRigSpec.standingChestY(soleY, hPx))
        pelvis = Vec2(centerX - (if (dir != 0f) dir * bodySpan else -bodySpan), CatRigSpec.standingPelvisY(soleY, hPx))
        prevChest = chest
        yawDeg = facingDeg
        targetYawDeg = facingDeg
        isGrounded = true

        val pawRad = CatRigSpec.PAW_RADIUS_H * hPx
        val latF = if (dir == 0f) CatRigSpec.FRONT_STANCE_HALF_SPAN_H * hPx else hPx * 0.04f
        val latB = if (dir == 0f) CatRigSpec.HIND_STANCE_HALF_SPAN_H * hPx else hPx * 0.04f
        pawFL = Vec2(chest.x - latF, soleY - pawRad)
        pawFR = Vec2(chest.x + latF, soleY - pawRad)
        pawBL = Vec2(pelvis.x - latB, soleY - pawRad)
        pawBR = Vec2(pelvis.x + latB, soleY - pawRad)
        pawFLPinned = true; pawFRPinned = true; pawBLPinned = true; pawBRPinned = true

        // Initialize tail cleanly behind pelvis
        val tailDir = if (dir != 0f) -dir else 1f
        val seg = CatRigSpec.TAIL_SEGMENT_H * hPx
        for (i in 0 until CatRigSpec.TAIL_JOINT_COUNT) {
            tailJoints[i] = Vec2(pelvis.x + tailDir * seg * i * 0.85f, pelvis.y - seg * i * 0.32f)
        }
    }

    private fun startFourBeatGait(destX: Float, soleY: Float, hPx: Float, stage: CompanionStage? = null) {
        val dir = if (destX >= chest.x) 1f else -1f
        val pawRad = CatRigSpec.PAW_RADIUS_H * hPx
        val bodyLen = CatRigSpec.BODY_LENGTH_H * hPx * 0.85f
        chest = Vec2(chest.x, CatRigSpec.standingChestY(soleY, hPx))
        val rawPelvisX = chest.x - dir * bodyLen
        val safePelvisX = if (stage != null) {
            rawPelvisX.coerceIn(stage.safeLeftPx + hPx * 0.16f, (stage.safeRightPx - hPx * 0.16f).coerceAtLeast(stage.safeLeftPx + hPx * 0.16f))
        } else rawPelvisX
        pelvis = Vec2(safePelvisX, CatRigSpec.standingPelvisY(soleY, hPx))
        pawFL = Vec2(chest.x + dir * hPx * 0.04f, soleY - pawRad)
        pawFR = Vec2(chest.x - dir * hPx * 0.04f, soleY - pawRad)
        pawBL = Vec2(pelvis.x + dir * hPx * 0.04f, soleY - pawRad)
        pawBR = Vec2(pelvis.x - dir * hPx * 0.04f, soleY - pawRad)
        pawFLPinned = true; pawFRPinned = true; pawBLPinned = true; pawBRPinned = true
        gaitActive = true
        gaitIndex = 0
        planNextQuadrupedStep(destX, soleY, hPx)
    }

    private fun planNextQuadrupedStep(destX: Float, soleY: Float, hPx: Float) {
        val dir = if (destX >= chest.x) 1f else -1f
        val remaining = abs(destX - chest.x)
        val stride = min(remaining, hPx * (if (isRunning) 0.28f else 0.19f))
        val pawRad = CatRigSpec.PAW_RADIUS_H * hPx
        val bodyLen = CatRigSpec.BODY_LENGTH_H * hPx * 0.85f

        val curPaw = when (gaitIndex) {
            0 -> pawBL
            1 -> pawFL
            2 -> pawBR
            else -> pawFR
        }
        val isFront = gaitIndex == 1 || gaitIndex == 3
        val anchorX = if (isFront) chest.x else pelvis.x
        val idealBaseX = anchorX + dir * stride * 0.72f
        val destLim = if (isFront) destX else (destX - dir * bodyLen)
        val clampedToDest = if (dir > 0f) min(idealBaseX, destLim + hPx * 0.05f) else max(idealBaseX, destLim - hPx * 0.05f)
        val clampedX = clampedToDest.coerceIn(anchorX - hPx * 0.20f, anchorX + hPx * 0.20f)

        gaitStartPos = curPaw
        gaitTargetPos = Vec2(clampedX, soleY - pawRad)
        gaitStepT = 0f
        val speed = hPx * (if (isRunning) 2.25f else 1.05f)
        gaitStepDur = (max(stride, hPx * 0.10f) / max(speed, 1f)).coerceIn(0.11f, 0.22f)
    }

    private fun stepFourBeatGait(dt: Float, destX: Float, soleY: Float, tuning: CatTuning, hPx: Float) {
        if (!gaitActive) startFourBeatGait(destX, soleY, hPx)
        gaitStepT = (gaitStepT + dt / gaitStepDur).coerceAtMost(1f)
        val dir = if (destX >= chest.x) 1f else -1f
        val speed = hPx * (if (isRunning) tuning.runSpeedH else tuning.walkSpeedH)
        val maxStepX = speed * dt
        val nextChestX = chest.x + dir * min(abs(destX - chest.x), maxStepX)
        val bodyLen = CatRigSpec.BODY_LENGTH_H * hPx * 0.85f

        // Advance ONLY the active swing paw along a crisp parabolic arc; other 3 paws remain STRICTLY PINNED!
        val lift = sin(gaitStepT * PI.toFloat()) * hPx * (if (isRunning) 0.15f else 0.09f)
        val swingPos = Vec2.lerp(gaitStartPos, gaitTargetPos, smoothStep(gaitStepT)) - Vec2(0f, lift)
        pawBLPinned = gaitIndex != 0
        pawFLPinned = gaitIndex != 1
        pawBRPinned = gaitIndex != 2
        pawFRPinned = gaitIndex != 3

        when (gaitIndex) {
            0 -> pawBL = swingPos
            1 -> pawFL = swingPos
            2 -> pawBR = swingPos
            else -> pawFR = swingPos
        }

        // Clamp chest & pelvis within exact 2-bone IK reach of all pinned paws (guarantees <= 2dp slip!)
        val maxHoriz = hPx * 0.23f
        val pinnedFrontXs = listOfNotNull(if (pawFLPinned) pawFL.x else null, if (pawFRPinned) pawFR.x else null)
        val safeChestX = if (pinnedFrontXs.isNotEmpty()) {
            val lo = pinnedFrontXs.max() - maxHoriz
            val hi = pinnedFrontXs.min() + maxHoriz
            if (lo <= hi) nextChestX.coerceIn(lo, hi) else (lo + hi) * 0.5f
        } else nextChestX

        val desiredPelvisX = safeChestX - dir * bodyLen
        val pinnedBackXs = listOfNotNull(if (pawBLPinned) pawBL.x else null, if (pawBRPinned) pawBR.x else null)
        val safePelvisX = if (pinnedBackXs.isNotEmpty()) {
            val lo = pinnedBackXs.max() - maxHoriz
            val hi = pinnedBackXs.min() + maxHoriz
            if (lo <= hi) desiredPelvisX.coerceIn(lo, hi) else (lo + hi) * 0.5f
        } else desiredPelvisX

        val bob = sin(gaitStepT * PI.toFloat()) * hPx * (if (isRunning) 0.025f else 0.012f)
        chest = Vec2(safeChestX, CatRigSpec.standingChestY(soleY, hPx) - bob)
        pelvis = Vec2(safePelvisX, CatRigSpec.standingPelvisY(soleY, hPx) - bob * 0.7f)
        spineFlex = if (isRunning) sin(clock * 14f) * 0.38f else sin(gaitStepT * PI.toFloat()) * 0.08f
        velocity = Vec2((chest.x - prevChest.x) / dt, (chest.y - prevChest.y) / dt)

        if (gaitStepT >= 1f) {
            when (gaitIndex) {
                0 -> { pawBL = gaitTargetPos; pawBLPinned = true }
                1 -> { pawFL = gaitTargetPos; pawFLPinned = true }
                2 -> { pawBR = gaitTargetPos; pawBRPinned = true }
                else -> { pawFR = gaitTargetPos; pawFRPinned = true }
            }
            gaitIndex = (gaitIndex + 1) % 4
            if (abs(destX - chest.x) > hPx * 0.08f) {
                planNextQuadrupedStep(destX, soleY, hPx)
            }
        }
    }

    // ===== QUADRUPED PATH & MULTI-HOP PLANNER (Spec Section 4) =====

    fun planBestCatRoute(
        stage: CompanionStage,
        hPx: Float,
        tuning: CatTuning,
        fromSurfaceY: Float,
        currentX: Float,
        preferDemoHeight: Boolean
    ): List<CatRouteStep> {
        val activeWidgets = stage.widgets.filter { !it.excluded && !it.avoidPerchOcclusion }
        if (activeWidgets.isEmpty()) return emptyList()

        val minHeadroom = hPx * 1.12f
        val minFlatWidth = CatRigSpec.BODY_LENGTH_H * hPx * 0.85f
        val validLedges = activeWidgets.mapNotNull { w ->
            val r = w.physicalRect
            if (r.width < minFlatWidth || r.height < hPx * 0.35f) return@mapNotNull null
            if (r.top < stage.safeTopPx + hPx * 1.08f || r.top > stage.floorYPx - hPx * 0.20f) return@mapNotNull null

            val inset = max(w.cornerRadiusPx * 0.85f, hPx * 0.14f)
            val usableMin = (r.left + inset).coerceAtLeast(stage.safeLeftPx + hPx * 0.24f)
            val usableMax = (r.right - inset).coerceAtMost(stage.safeRightPx - hPx * 0.24f)
            if (usableMax - usableMin < minFlatWidth) return@mapNotNull null

            val perchX = pickCatPerchX(usableMin, usableMax, hPx, stage.hingeBand) ?: return@mapNotNull null

            // Strictly reject ledges directly beneath an icon/folder grid (QUICK LAUNCH / APP_FOLDER)
            // so the cat NEVER covers app icons or labels.
            val catHalfSpan = hPx * 0.56f
            val blockedByOccludableAbove = stage.widgets.any { other ->
                if (other.id == w.id || !other.avoidPerchOcclusion) return@any false
                val or = other.physicalRect
                val overlap = min(or.right, perchX + catHalfSpan) - max(or.left, perchX - catHalfSpan) > hPx * 0.20f
                overlap && or.bottom <= r.top + 8f && or.bottom > r.top - minHeadroom
            }
            if (blockedByOccludableAbove) return@mapNotNull null

            val openSkyAbove = stage.widgets.none { other ->
                if (other.id == w.id) return@none false
                val or = other.physicalRect
                val overlap = min(or.right, perchX + catHalfSpan) - max(or.left, perchX - catHalfSpan) > hPx * 0.20f
                overlap && or.bottom <= r.top + 8f && or.bottom > r.top - minHeadroom
            }

            Triple(w, usableMin to usableMax, perchX to openSkyAbove)
        }
        if (validLedges.isEmpty()) return emptyList()

        val maxDirectJump = tuning.maxDirectJumpH * hPx
        val directRoutes = mutableListOf<Pair<Float, List<CatRouteStep>>>()

        for ((w, bounds, perchMeta) in validLedges) {
            val (perchX, openSkyAbove) = perchMeta
            val r = w.physicalRect
            val rise = (fromSurfaceY - r.top).coerceAtLeast(0f)
            val step = buildRouteStep(w, bounds.first, bounds.second, perchX, fromSurfaceY, currentX, stage, tuning, hPx)

            if (rise <= maxDirectJump && step != null) {
                // Verify parabolic jump apex will NOT clip top safe area!
                val (_, _, arc) = computeSafeJumpArc(
                    Vec2(step.takeoffFloorX, CatRigSpec.standingChestY(fromSurfaceY, hPx)),
                    step, stage, tuning, hPx
                )
                val apexOk = (arc.minOfOrNull { it.y } ?: r.top) >= stage.safeTopPx + hPx * 0.38f
                if (step.isLowStep || apexOk) {
                    var score = 1.0f + (if (openSkyAbove) 0.45f else 0f)
                    if (w.id == lastWidgetId) score -= 0.55f
                    if (profile.prefersHighLedge) score += (rise / max(stage.heightPx, 1f)) * 0.8f
                    if (profile.prefersWideLedge) score += ((bounds.second - bounds.first) / max(stage.widthPx, 1f)) * 0.8f
                    if (preferDemoHeight && rise in (hPx * 0.85f)..(hPx * 2.4f)) score += 0.7f
                    directRoutes.add(score to listOf(step))
                }
            } else if (rise > maxDirectJump) {
                // Multi-hop stepping-stone search for high widgets (Spec Section 4!)
                val midCandidates = validLedges.filter { (mw, _, _) ->
                    val midTop = mw.physicalRect.top
                    mw.id != w.id && midTop < fromSurfaceY - hPx * 0.30f && midTop > r.top + hPx * 0.30f &&
                        (fromSurfaceY - midTop) <= maxDirectJump && (midTop - r.top) <= maxDirectJump
                }
                for ((mw, mBounds, mMeta) in midCandidates) {
                    val mPerch = mMeta.first
                    val step1 = buildRouteStep(mw, mBounds.first, mBounds.second, mPerch, fromSurfaceY, currentX, stage, tuning, hPx) ?: continue
                    val step2 = buildRouteStep(w, bounds.first, bounds.second, perchX, mw.physicalRect.top, mPerch, stage, tuning, hPx) ?: continue
                    val score = 1.05f + (if (openSkyAbove) 0.45f else 0f) + (if (profile.prefersHighLedge) 0.65f else 0f)
                    directRoutes.add(score to listOf(step1, step2))
                }
            }
        }

        // Fallback when lower-screen widgets are protected (e.g. QUICK LAUNCH sits above the Dock):
        // Allow an athletic spring leap directly to the lowest unobstructed valid widget (up to 6.8H)!
        if (directRoutes.isEmpty()) {
            val athleticMaxJump = hPx * 6.8f
            for ((w, bounds, perchMeta) in validLedges) {
                val (perchX, openSkyAbove) = perchMeta
                val r = w.physicalRect
                val rise = (fromSurfaceY - r.top).coerceAtLeast(0f)
                if (rise > athleticMaxJump) continue
                val step = buildRouteStep(w, bounds.first, bounds.second, perchX, fromSurfaceY, currentX, stage, tuning, hPx) ?: continue
                val (_, _, arc) = computeSafeJumpArc(
                    Vec2(step.takeoffFloorX, CatRigSpec.standingChestY(fromSurfaceY, hPx)),
                    step, stage, tuning, hPx
                )
                val apexOk = (arc.minOfOrNull { it.y } ?: r.top) >= stage.safeTopPx + hPx * 0.32f
                if (apexOk) {
                    var score = 1.0f + (if (openSkyAbove) 0.45f else 0f) - (rise / max(stage.heightPx, 1f)) * 0.4f
                    if (w.id == lastWidgetId) score -= 0.45f
                    directRoutes.add(score to listOf(step))
                }
            }
        }

        return directRoutes.maxByOrNull { it.first }?.second.orEmpty()
    }

    private fun buildRouteStep(
        widget: WidgetSurface,
        usableMin: Float,
        usableMax: Float,
        perchX: Float,
        fromY: Float,
        currentX: Float,
        stage: CompanionStage,
        tuning: CatTuning,
        hPx: Float
    ): CatRouteStep? {
        val r = widget.physicalRect
        val rise = (fromY - r.top).coerceAtLeast(0f)
        val isLow = rise <= tuning.lowStepMaxH * hPx

        // Allow side-approach whenever outer screen margin >= 0.14H (~10dp on Bento grids),
        // and gracefully fall back to a front upward shelf-leap for edge-to-edge full-width cards!
        val leftClear = (r.left - stage.safeLeftPx) >= hPx * 0.14f
        val rightClear = (stage.safeRightPx - r.right) >= hPx * 0.14f
        val side = when {
            leftClear && rightClear -> if (abs(currentX - r.left) <= abs(currentX - r.right)) -1 else +1
            leftClear -> -1
            rightClear -> +1
            else -> if (currentX <= r.centerX) -1 else +1
        }

        val landingX = if (side < 0) (usableMin + hPx * 0.08f).coerceAtMost(usableMax)
        else (usableMax - hPx * 0.08f).coerceAtLeast(usableMin)

        val takeoffOffset = if (isLow) hPx * 0.30f else hPx * 0.44f
        val takeoffX = if (leftClear || rightClear) {
            if (side < 0) (r.left - takeoffOffset).coerceIn(stage.safeLeftPx + hPx * 0.28f, stage.safeRightPx - hPx * 0.28f)
            else (r.right + takeoffOffset).coerceIn(stage.safeLeftPx + hPx * 0.28f, stage.safeRightPx - hPx * 0.28f)
        } else {
            // Front upward cat leap straight from below the corner edge
            landingX.coerceIn(stage.safeLeftPx + hPx * 0.30f, stage.safeRightPx - hPx * 0.30f)
        }

        return CatRouteStep(
            widgetId = widget.id,
            widgetRect = r,
            cornerRadiusPx = widget.cornerRadiusPx,
            approachSide = side,
            takeoffFloorX = takeoffX,
            takeoffFloorY = fromY,
            landingForepawX = landingX,
            ledgeTopY = r.top,
            perchCenterX = perchX,
            validMinX = usableMin,
            validMaxX = usableMax,
            riseHeightPx = rise,
            isLowStep = isLow
        )
    }

    private fun pickCatPerchX(minX: Float, maxX: Float, hPx: Float, hinge: WorldRect?): Float? {
        val mid = (minX + maxX) * 0.5f
        val candidates = listOf(minX + (maxX - minX) * 0.26f, maxX - (maxX - minX) * 0.26f, mid)
        for (x in candidates) {
            if (hinge == null || x !in (hinge.left - hPx * 0.32f)..(hinge.right + hPx * 0.32f)) {
                return x.coerceIn(minX, maxX)
            }
        }
        return null
    }

    private fun computeSafeJumpArc(
        startChest: Vec2,
        step: CatRouteStep,
        stage: CompanionStage,
        tuning: CatTuning,
        hPx: Float
    ): Triple<Vec2, Float, List<Vec2>> {
        val g = tuning.gravityH * hPx
        val targetChest = Vec2(step.landingForepawX - (if (step.approachSide < 0) 1f else -1f) * hPx * 0.14f, step.ledgeTopY + hPx * 0.08f)
        val apexY = min(startChest.y, targetChest.y) - hPx * 0.34f
        val riseH = (startChest.y - apexY).coerceAtLeast(hPx * 0.20f)
        val fallH = (targetChest.y - apexY).coerceAtLeast(hPx * 0.08f)
        val vy0 = -sqrt(2f * g * riseH)
        val tUp = abs(vy0) / g
        val tDown = sqrt(2f * fallH / g)
        val totalT = (tUp + tDown).coerceIn(0.28f, 0.85f)
        val vx0 = (targetChest.x - startChest.x) / totalT

        val arc = (0..12).map { i ->
            val st = totalT * (i / 12f)
            Vec2(startChest.x + vx0 * st, startChest.y + vy0 * st + 0.5f * g * st * st)
        }
        return Triple(Vec2(vx0, vy0), totalT, arc)
    }

    // ===== 5-JOINT CURVED TAIL PHYSICS (Spec Section 4) =====

    private fun stepTailChain(dt: Float, hPx: Float) {
        val seg = CatRigSpec.TAIL_SEGMENT_H * hPx
        val facingDir = if (yawDeg < -10f) -1f else if (yawDeg > 10f) 1f else 0f
        val baseDirX = if (facingDir != 0f) -facingDir else 1f
        val root = Vec2(pelvis.x + baseDirX * hPx * 0.06f, pelvis.y - hPx * 0.03f)
        tailJoints[0] = root

        tailIdleFlickTimer -= dt
        if (tailIdleFlickTimer <= 0f) {
            tailIdleFlickEnergy = 1f
            tailIdleFlickTimer = 2.0f + rng.nextFloat() * 3.0f
        }
        tailIdleFlickEnergy = expSmooth(tailIdleFlickEnergy, 0f, 1.8f, dt)

        for (i in 1 until CatRigSpec.TAIL_JOINT_COUNT) {
            val frac = i / (CatRigSpec.TAIL_JOINT_COUNT - 1f)
            val prev = tailJoints[i - 1]
            val targetOffset = when (state) {
                CatBehaviorState.EDGE_DANGLE -> {
                    // Hangs gracefully DOWN over the front of the widget; only TIP twitches slowly!
                    val tipFlick = if (i >= 3) sin(clock * 2.4f) * hPx * 0.055f * frac else 0f
                    Vec2(hPx * 0.05f * (1f - frac * 0.4f) + tipFlick, seg * 0.94f)
                }
                CatBehaviorState.CURLED_SLEEP -> {
                    // Wraps tightly in a cozy circle around the sleeping cat's front!
                    val ang = (0.3f + frac * 2.1f)
                    Vec2(cos(ang) * seg * 0.88f, sin(ang) * seg * 0.50f)
                }
                CatBehaviorState.JUMP_ARC, CatBehaviorState.DESCEND_JUMP -> {
                    // Extends straight back to counter-balance mid-flight!
                    Vec2(baseDirX * seg * 0.96f, seg * 0.14f)
                }
                CatBehaviorState.LOAF_REST -> {
                    val tipFlick = sin(clock * 2.6f) * hPx * 0.04f * tailIdleFlickEnergy * frac
                    Vec2(baseDirX * seg * 0.72f + tipFlick, seg * (0.25f - frac * 0.12f))
                }
                else -> {
                    // Cheerful S-curve tail with turn lag & subtle tip wave!
                    val wave = sin(clock * 3.0f - i * 0.75f) * hPx * 0.035f * frac + (tailTurnLagDeg * 0.002f * hPx * frac)
                    val lift = -seg * (0.35f + 0.45f * frac)
                    Vec2(baseDirX * seg * 0.65f + wave, lift)
                }
            }
            val desired = prev + targetOffset
            val followSpeed = (16f - frac * 7f).coerceAtLeast(6f)
            val smoothed = Vec2(
                expSmooth(tailJoints[i].x, desired.x, followSpeed, dt),
                expSmooth(tailJoints[i].y, desired.y, followSpeed, dt)
            )
            // Enforce constant segment length so tail never stretches!
            val delta = smoothed - prev
            val len = delta.len().coerceAtLeast(1e-4f)
            tailJoints[i] = prev + Vec2(delta.x / len * seg, delta.y / len * seg)
        }
    }

    // ===== 4-LEG 2-BONE IK SOLVER & SNAPSHOT BUILDER =====

    private fun solveAndPublishSnapshot(stage: CompanionStage, tuning: CatTuning, hPx: Float) {
        val upper = CatRigSpec.UPPER_LEG_H * hPx
        val lower = CatRigSpec.LOWER_LEG_H * hPx
        val pawRad = CatRigSpec.PAW_RADIUS_H * hPx
        val yawRad = yawDeg * PI.toFloat() / 180f
        val latScale = abs(cos(yawRad)).coerceAtLeast(0.22f)
        val fSpan = CatRigSpec.FRONT_STANCE_HALF_SPAN_H * hPx * latScale
        val bSpan = CatRigSpec.HIND_STANCE_HALF_SPAN_H * hPx * latScale

        val shL = Vec2(chest.x - fSpan, chest.y)
        val shR = Vec2(chest.x + fSpan, chest.y)
        val hipL = Vec2(pelvis.x - bSpan, pelvis.y)
        val hipR = Vec2(pelvis.x + bSpan, pelvis.y)

        val faceDir = if (yawDeg >= 0f) 1f else -1f
        var worstErr = 0f

        fun solveLeg(root: Vec2, target: Vec2, bendSign: Float, pinned: Boolean): LimbIKState {
            val (mid, end) = CompanionGeometry.solveTwoBoneIK(root, target, upper, lower, bendSign)
            if (pinned) {
                val err = end.distTo(target)
                if (err > worstErr) worstErr = err
            }
            return LimbIKState(root = root, mid = mid, end = end, pinned = pinned, pinnedContact = target)
        }

        when (state) {
            CatBehaviorState.WALK, CatBehaviorState.RUN, CatBehaviorState.MANTLE_CLIMB, CatBehaviorState.LOW_STEP_UP -> {
                // Feline elbows bend slightly back (-faceDir), knees bend slightly forward (+faceDir)!
                frontLeftLeg = solveLeg(shL, pawFL, -faceDir, pinned = pawFLPinned)
                frontRightLeg = solveLeg(shR, pawFR, -faceDir, pinned = pawFRPinned)
                backLeftLeg = solveLeg(hipL, pawBL, faceDir, pinned = pawBLPinned)
                backRightLeg = solveLeg(hipR, pawBR, faceDir, pinned = pawBRPinned)
            }

            CatBehaviorState.EDGE_DANGLE -> {
                val ledgeY = chestContact.y
                val swayL = sin(clock * 1.9f) * hPx * 0.025f
                val swayR = sin(clock * 1.9f + 1.2f) * hPx * 0.025f
                // Front paws hang softly over the front edge of the widget (Row 3 Col 3!)
                frontLeftLeg = solveLeg(shL, Vec2(shL.x - hPx * 0.02f + swayL, ledgeY + hPx * 0.25f), +1f, pinned = false)
                frontRightLeg = solveLeg(shR, Vec2(shR.x + hPx * 0.02f + swayR, ledgeY + hPx * 0.27f), -1f, pinned = false)
                backLeftLeg = solveLeg(hipL, Vec2(hipL.x, ledgeY - pawRad), +1f, pinned = true)
                backRightLeg = solveLeg(hipR, Vec2(hipR.x, ledgeY - pawRad), -1f, pinned = true)
                val gap = abs((chest.y + CatRigSpec.DANGLE_CHEST_ABOVE_LEDGE_H * hPx) - ledgeY)
                if (gap > worstErr) worstErr = gap
            }

            CatBehaviorState.LOAF_REST -> {
                val ledgeY = chestContact.y
                // Front paws fold sequentially inward under chest (Row 3 Col 4!)
                val flX = shL.x + hPx * 0.08f * pawTuckLeft
                val frX = shR.x - hPx * 0.08f * pawTuckRight
                frontLeftLeg = solveLeg(shL, Vec2(flX, ledgeY - pawRad), +1f, pinned = true)
                frontRightLeg = solveLeg(shR, Vec2(frX, ledgeY - pawRad), -1f, pinned = true)
                backLeftLeg = solveLeg(hipL, Vec2(hipL.x, ledgeY - pawRad), +1f, pinned = true)
                backRightLeg = solveLeg(hipR, Vec2(hipR.x, ledgeY - pawRad), -1f, pinned = true)
            }

            CatBehaviorState.CURLED_SLEEP -> {
                val ledgeY = chestContact.y
                frontLeftLeg = solveLeg(shL, Vec2(chest.x - hPx * 0.05f, ledgeY - pawRad), +1f, pinned = true)
                frontRightLeg = solveLeg(shR, Vec2(chest.x + hPx * 0.05f, ledgeY - pawRad), -1f, pinned = true)
                backLeftLeg = solveLeg(hipL, Vec2(pelvis.x, ledgeY - pawRad), +1f, pinned = true)
                backRightLeg = solveLeg(hipR, Vec2(pelvis.x + hPx * 0.06f, ledgeY - pawRad), -1f, pinned = true)
            }

            CatBehaviorState.KNEAD -> {
                val soleY = activeStep?.ledgeTopY ?: stage.floorYPx
                val liftL = max(0f, sin(clock * 6.5f)) * hPx * 0.09f
                val liftR = max(0f, sin(clock * 6.5f + PI.toFloat())) * hPx * 0.09f
                frontLeftLeg = solveLeg(shL, Vec2(shL.x, soleY - pawRad - liftL), +1f, pinned = liftL < 1f)
                frontRightLeg = solveLeg(shR, Vec2(shR.x, soleY - pawRad - liftR), -1f, pinned = liftR < 1f)
                backLeftLeg = solveLeg(hipL, Vec2(hipL.x, soleY - pawRad), +1f, pinned = true)
                backRightLeg = solveLeg(hipR, Vec2(hipR.x, soleY - pawRad), -1f, pinned = true)
            }

            CatBehaviorState.PAW_POKE -> {
                val soleY = activeStep?.ledgeTopY ?: stage.floorYPx
                val pokeWave = sin(clock * 7.5f) * 0.5f + 0.5f
                val reach = Vec2(shL.x - hPx * (0.14f + 0.12f * pokeWave), soleY + hPx * (0.04f - 0.12f * pokeWave))
                frontLeftLeg = solveLeg(shL, reach, -1f, pinned = false)
                frontRightLeg = solveLeg(shR, Vec2(shR.x, soleY - pawRad), -1f, pinned = true)
                backLeftLeg = solveLeg(hipL, Vec2(hipL.x, soleY - pawRad), 1f, pinned = true)
                backRightLeg = solveLeg(hipR, Vec2(hipR.x, soleY - pawRad), 1f, pinned = true)
            }

            CatBehaviorState.JUMP_ARC, CatBehaviorState.DESCEND_JUMP, CatBehaviorState.FALL_RECOVER, CatBehaviorState.MANUAL_DRAG -> {
                // Mid-flight feline silhouette: forepaws reaching forward/down, hind legs extended back (Row 2 Col 4!)
                frontLeftLeg = solveLeg(shL, Vec2(shL.x + faceDir * hPx * 0.24f, shL.y + hPx * 0.14f), -faceDir, pinned = false)
                frontRightLeg = solveLeg(shR, Vec2(shR.x + faceDir * hPx * 0.28f, shR.y + hPx * 0.18f), -faceDir, pinned = false)
                backLeftLeg = solveLeg(hipL, Vec2(hipL.x - faceDir * hPx * 0.24f, hipL.y + hPx * 0.22f), faceDir, pinned = false)
                backRightLeg = solveLeg(hipR, Vec2(hipR.x - faceDir * hPx * 0.20f, hipR.y + hPx * 0.26f), faceDir, pinned = false)
            }

            else -> {
                // OBSERVE, CROUCH_WIGGLE, STRETCH, DESCEND_LOOK, MANUAL_REACT
                val soleY = if (supportWidgetId != null && activeStep != null) activeStep!!.ledgeTopY else stage.floorYPx
                val stretchExtend = if (state == CatBehaviorState.STRETCH) hPx * 0.18f * sin((stateElapsed / stateDuration).coerceIn(0f, 1f) * PI.toFloat()) else 0f
                frontLeftLeg = solveLeg(shL, Vec2(shL.x + stretchExtend, soleY - pawRad), -faceDir, pinned = true)
                frontRightLeg = solveLeg(shR, Vec2(shR.x + stretchExtend, soleY - pawRad), -faceDir, pinned = true)
                backLeftLeg = solveLeg(hipL, Vec2(hipL.x, soleY - pawRad), faceDir, pinned = true)
                backRightLeg = solveLeg(hipR, Vec2(hipR.x, soleY - pawRad), faceDir, pinned = true)
            }
        }

        maxContactErrorPx = worstErr

        val facingView = when {
            abs(yawDeg) <= 45f -> FacingView.FRONT
            abs(yawDeg) >= 135f -> FacingView.BACK
            yawDeg > 0f -> FacingView.RIGHT
            else -> FacingView.LEFT
        }
        val waist = Vec2(
            (chest.x + pelvis.x) * 0.5f,
            (chest.y + pelvis.y) * 0.5f - spineFlex * hPx * 0.10f
        )
        val headOffsetX = when (facingView) {
            FacingView.RIGHT -> hPx * 0.16f
            FacingView.LEFT -> -hPx * 0.16f
            else -> 0f
        }
        val headPos = Vec2(
            chest.x + headOffsetX,
            chest.y - CatRigSpec.HEAD_ABOVE_CHEST_H * hPx + (if (state == CatBehaviorState.LOAF_REST || state == CatBehaviorState.CURLED_SLEEP) hPx * 0.08f else 0f)
        )
        val com = Vec2((chest.x * 0.55f + pelvis.x * 0.45f), (chest.y * 0.55f + pelvis.y * 0.45f))

        latestSnapshot = CatFrameSnapshot(
            breed = breed,
            state = state,
            stateElapsed = stateElapsed,
            demoActive = demoActive,
            demoElapsed = demoElapsed,
            heightPx = hPx,
            chest = chest,
            waist = waist,
            pelvis = pelvis,
            headPos = headPos,
            centerOfMass = com,
            velocity = velocity,
            facingView = facingView,
            yawDeg = yawDeg,
            gazeTarget = passiveFingerWorld ?: gazeTarget,
            headYawDeg = headYawDeg,
            headPitchDeg = headPitchDeg,
            headTiltDeg = headTiltDeg,
            leftEarAngleDeg = leftEarAngleDeg,
            rightEarAngleDeg = rightEarAngleDeg,
            eyeOpenness = eyeOpenness.coerceIn(0.05f, 1f),
            pupilDilate = pupilDilate.coerceIn(0.35f, 0.90f),
            spineFlex = spineFlex,
            breathPhase = sin(clock * 1.7f),
            buttWiggle = buttWiggle,
            pawTuckLeft = pawTuckLeft,
            pawTuckRight = pawTuckRight,
            packLag = packLag,
            frontLeftLeg = frontLeftLeg,
            frontRightLeg = frontRightLeg,
            backLeftLeg = backLeftLeg,
            backRightLeg = backRightLeg,
            tailPoints = tailJoints.toList(),
            predictedArc = predictedArc,
            chestPinned = chestPinned,
            chestContact = chestContact,
            supportWidgetId = supportWidgetId,
            supportRelativeX = supportRelativeX,
            targetWidgetId = activeStep?.widgetId,
            maxContactErrorPx = maxContactErrorPx,
            isGrounded = isGrounded,
            touchAttentionActive = touchAttentionTimer > 0f,
            tapReactionKind = tapReactionKind,
            tapReactionRemainingSec = tapReactionTimer,
            tapReactionProgress = if (tapReactionTimer > 0f && tapReactionDuration > 0f) {
                (1f - (tapReactionTimer / tapReactionDuration)).coerceIn(0f, 1f)
            } else 0f,
            activeReactionLabel = activeReactionLabel,
            gaitPhaseRad = gaitPhaseRad,
            gaitBlend = gaitBlend,
            trampolineScale = computeTrampolineScale(),
            trampolineX = activeStep?.takeoffFloorX ?: chest.x,
            trampolineY = activeStep?.takeoffFloorY ?: (pelvis.y + hPx * 0.35f),
            trampolineFlex = computeTrampolineFlex(),
            miniEmoticon = emoticonText,
            miniEmoticonAlpha = computeCatEmoticonAlpha(),
            clock = clock
        )
    }

    private fun showCatEmoticon(text: String, durationSec: Float) {
        emoticonText = text
        emoticonDurationSec = durationSec.coerceAtLeast(0.5f)
        emoticonRemainingSec = emoticonDurationSec
    }

    private fun computeCatEmoticonAlpha(): Float {
        if (emoticonText.isNullOrBlank() || emoticonRemainingSec <= 0f) return 0f
        val elapsed = (emoticonDurationSec - emoticonRemainingSec).coerceAtLeast(0f)
        val fadeIn = (elapsed / 0.18f).coerceIn(0f, 1f)
        val fadeOut = (emoticonRemainingSec / 0.28f).coerceIn(0f, 1f)
        return min(fadeIn, fadeOut)
    }

    private fun computeTrampolineScale(): Float {
        if (activeStep == null) return 0f
        return when (state) {
            CatBehaviorState.CROUCH_WIGGLE -> (stateElapsed / 0.18f).coerceIn(0f, 1f)
            CatBehaviorState.JUMP_ARC -> {
                when {
                    stateElapsed < 0.38f -> 1f
                    stateElapsed < 0.68f -> (1f - (stateElapsed - 0.38f) / 0.30f).coerceIn(0f, 1f)
                    else -> 0f
                }
            }
            else -> 0f
        }
    }

    private fun computeTrampolineFlex(): Float {
        if (activeStep == null) return 0f
        return when (state) {
            CatBehaviorState.CROUCH_WIGGLE -> {
                val t = (stateElapsed / max(stateDuration, 0.35f)).coerceIn(0f, 1f)
                sin(t * PI.toFloat() * 0.5f) * 0.85f
            }
            CatBehaviorState.JUMP_ARC -> {
                if (stateElapsed < 0.65f) {
                    -cos(stateElapsed * 24f) * exp(-stateElapsed * 5.2f) * 0.95f
                } else 0f
            }
            else -> 0f
        }
    }

    private fun computeDesiredEarAngles(): Pair<Float, Float> {
        if (tapReactionTimer > 0f || touchAttentionTimer > 0f || voiceState.isActive || doubleTapHoldTimer > 0f) {
            val twitch = sin(clock * 6f) * (2f + voiceAmplitude * 6f)
            return (-12f - twitch) to (12f + twitch) // Alert, perked attentive ears!
        }
        val target = passiveFingerWorld ?: gazeTarget
        if (state == CatBehaviorState.CROUCH_WIGGLE) return -18f to 18f // Focused forward/flat pounce ears!
        if (state == CatBehaviorState.LOAF_REST || state == CatBehaviorState.CURLED_SLEEP) return -8f to 8f
        if (target != null) {
            val dx = target.x - chest.x
            // Spec Section 1: ONE ear turns first toward sound/widget before body rotates!
            return if (dx >= 0f) -4f to 22f else -22f to 4f
        }
        return 0f to 0f
    }

    private fun computeDesiredHeadYaw(): Float {
        if (voiceState.isActive) return 0f
        val target = passiveFingerWorld ?: gazeTarget ?: return 0f
        return ((target.x - chest.x) * 0.08f).coerceIn(-30f, 30f)
    }

    private fun computeDesiredHeadPitch(): Float {
        if (voiceState == com.personal.foldbento.voice.VoiceSessionState.SPEAKING ||
            voiceState == com.personal.foldbento.voice.VoiceSessionState.LOCAL_SPEAKING
        ) {
            return -4f + sin(clock * 10f) * (2f + voiceAmplitude * 6f)
        }
        if (voiceState == com.personal.foldbento.voice.VoiceSessionState.LISTENING) {
            return -6f - voiceAmplitude * 3f
        }
        if (state == CatBehaviorState.EDGE_DANGLE || state == CatBehaviorState.DESCEND_LOOK) return 22f
        if (state == CatBehaviorState.LOAF_REST || state == CatBehaviorState.CURLED_SLEEP) return 14f
        val target = passiveFingerWorld ?: gazeTarget ?: return 0f
        val dy = target.y - (chest.y - 40f)
        return (atan2(dy, max(abs(target.x - chest.x), 80f)) * 180f / PI.toFloat()).coerceIn(-26f, 22f)
    }

    private fun enterState(next: CatBehaviorState, durationSec: Float) {
        state = next
        stateElapsed = 0f
        stateDuration = durationSec
    }

    private fun smoothStep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun expSmooth(current: Float, target: Float, speed: Float, dt: Float): Float =
        current + (target - current) * (1f - exp(-speed * dt))

    private fun expSmoothAngle(current: Float, target: Float, speed: Float, dt: Float): Float {
        var diff = (target - current) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return current + diff * (1f - exp(-speed * dt))
    }

    private fun stepVecSpring(p: Vec2, v: Vec2, target: Vec2, k: Float, c: Float, dt: Float): Pair<Vec2, Vec2> {
        val fx = (target.x - p.x) * k - v.x * c
        val fy = (target.y - p.y) * k - v.y * c
        val nv = Vec2(v.x + fx * dt, v.y + fy * dt)
        return Vec2(p.x + nv.x * dt, p.y + nv.y * dt) to nv
    }
}
