package com.personal.foldbento.companion

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.personal.foldbento.model.CompanionOutfit
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Asset-backed studio photographic sprite & 60fps articulated 2D puppet atlas for BAUMAN_BOT.
 * Loads transparent PNGs extracted from the original 4x4 robot artwork (`assets/robot/` and
 * `assets/robot/parts/`) once on demand and caches them in memory (zero per-frame allocations).
 */
class RobotSpriteAtlas(private val context: Context) {

    private val cache = android.util.LruCache<String, ImageBitmap>(28)
    private val missingPaths = mutableSetOf<String>()

    private fun loadAsset(path: String): ImageBitmap? {
        cache.get(path)?.let { return it }
        if (path in missingPaths) return null
        val bmp = runCatching {
            context.assets.open(path).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
        if (bmp != null) {
            cache.put(path, bmp)
        } else {
            missingPaths.add(path)
        }
        return bmp
    }

    fun getFullPose(poseId: String): ImageBitmap? = loadAsset("robot/$poseId.png")

    fun getPart(partFilename: String): ImageBitmap? = loadAsset("robot/parts/$partFilename")

    fun outfitKey(outfit: CompanionOutfit): String = when (outfit) {
        CompanionOutfit.NATURAL,
        CompanionOutfit.CHIC_HOODIE -> "hoodie"
        CompanionOutfit.CLASSIC_SUIT -> "suit"
        CompanionOutfit.WARM_OUTING -> "outdoor"
        CompanionOutfit.YELLOW_RAINCOAT -> "raincoat"
        CompanionOutfit.STEALTH_HOODIE -> "stealth"
        CompanionOutfit.TECH_SPORT -> "sport"
    }

    fun headPartName(outfit: CompanionOutfit, sideView: Boolean): String {
        val suffix = if (sideView) "side" else "front"
        return when (outfit) {
            CompanionOutfit.YELLOW_RAINCOAT -> "head_raincoat_$suffix.png"
            CompanionOutfit.STEALTH_HOODIE -> "head_stealth_$suffix.png"
            CompanionOutfit.TECH_SPORT -> "head_sport_$suffix.png"
            else -> "head_$suffix.png"
        }
    }

    fun portraitPoseId(outfit: CompanionOutfit): String? = when (outfit) {
        CompanionOutfit.NATURAL -> "front_idle"
        CompanionOutfit.CHIC_HOODIE -> "outfit_hoodie"
        CompanionOutfit.CLASSIC_SUIT -> "outfit_suit"
        CompanionOutfit.WARM_OUTING -> "outfit_outdoor"
        CompanionOutfit.YELLOW_RAINCOAT -> "outfit_raincoat"
        CompanionOutfit.STEALTH_HOODIE,
        CompanionOutfit.TECH_SPORT -> null // Always use articulated knit-textured puppet!
    }

    companion object {
        @Volatile
        private var shared: RobotSpriteAtlas? = null

        fun getInstance(context: Context): RobotSpriteAtlas =
            shared ?: synchronized(this) {
                shared ?: RobotSpriteAtlas(context.applicationContext).also { shared = it }
            }
    }
}

@Composable
fun rememberRobotSpriteAtlas(): RobotSpriteAtlas {
    val context = LocalContext.current.applicationContext
    return remember(context) { RobotSpriteAtlas.getInstance(context) }
}

/**
 * Decides when the robot renders its 60fps articulated photographic 6-part puppet
 * (moving limbs, climbing, jumping, waving, edge-sitting with dangling legs, or Stealth/Sport knit)
 * vs. the full studio portrait PNG (calm front standing in Natural/Hoodie/Suit/Outdoor/Raincoat).
 */
internal fun shouldUseArticulatedRobotPuppet(
    snap: CompanionFrameSnapshot,
    outfit: CompanionOutfit
): Boolean {
    if (outfit == CompanionOutfit.STEALTH_HOODIE || outfit == CompanionOutfit.TECH_SPORT) return true
    return when (snap.state) {
        CompanionBehaviorState.APPROACH,
        CompanionBehaviorState.CROUCH,
        CompanionBehaviorState.JUMP_TO_WALL,
        CompanionBehaviorState.CLIMB_SIDE,
        CompanionBehaviorState.HANG_EDGE,
        CompanionBehaviorState.MANTLE_UP,
        CompanionBehaviorState.SIT_PERCH,
        CompanionBehaviorState.DOZE_REST,
        CompanionBehaviorState.STAND_UP,
        CompanionBehaviorState.DESCEND_HOP,
        CompanionBehaviorState.DESCEND_CLIMB,
        CompanionBehaviorState.FALL_RECOVER,
        CompanionBehaviorState.DODGE_ASIDE,
        CompanionBehaviorState.MANUAL_DRAG,
        CompanionBehaviorState.MANUAL_SLIDE -> true
        CompanionBehaviorState.OBSERVE,
        CompanionBehaviorState.TURN_FRONT -> snap.facingView == FacingView.LEFT || snap.facingView == FacingView.RIGHT
        CompanionBehaviorState.MANUAL_HEAD_REACT,
        CompanionBehaviorState.MANUAL_BELLY_REACT -> false
    }
}

/**
 * 60fps Photographic Robot Renderer driven directly by CompanionEngine's physics & IK snapshot.
 * Returns true if photographic assets rendered cleanly; false allows fallback to vector renderer.
 */
fun DrawScope.drawPhotographicRobot(
    snap: CompanionFrameSnapshot,
    outfit: CompanionOutfit,
    atlas: RobotSpriteAtlas,
    voiceAmplitude: Float = 0f,
    reducedMotion: Boolean = false
): Boolean {
    val h = snap.heightPx
    val pelvis = snap.pelvis
    val soleY = pelvis.y + CompanionRigSpec.PELVIS_FROM_SOLE_H * h

    // 1. Soft grounded contact shadow
    val groundedShadow = snap.isGrounded &&
        snap.state != CompanionBehaviorState.JUMP_TO_WALL &&
        snap.state != CompanionBehaviorState.CLIMB_SIDE &&
        snap.state != CompanionBehaviorState.HANG_EDGE &&
        snap.state != CompanionBehaviorState.DESCEND_HOP &&
        snap.state != CompanionBehaviorState.DESCEND_CLIMB &&
        snap.state != CompanionBehaviorState.FALL_RECOVER &&
        snap.state != CompanionBehaviorState.MANUAL_DRAG
    if (groundedShadow) {
        val seated = snap.state == CompanionBehaviorState.SIT_PERCH || snap.state == CompanionBehaviorState.DOZE_REST
        val shadowY = if (seated) CompanionRigSpec.seatedHipContactY(pelvis.y, h) else soleY
        val shadowW = h * (if (seated) 0.50f else 0.56f)
        val shadowH = (h * 0.085f).coerceAtLeast(4f)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(pelvis.x, shadowY),
                radius = shadowW * 0.55f
            ),
            topLeft = Offset(pelvis.x - shadowW * 0.5f, shadowY - shadowH * 0.45f),
            size = Size(shadowW, shadowH)
        )
    }

    val usePuppet = !reducedMotion && shouldUseArticulatedRobotPuppet(snap, outfit)
    val drawn = if (usePuppet) {
        drawRobotPuppet60fps(snap, outfit, atlas, voiceAmplitude)
    } else {
        drawRobotPortraitWithLifeMotion(snap, outfit, atlas, voiceAmplitude, reducedMotion)
    }
    if (!drawn) {
        return drawRobotPortraitWithLifeMotion(snap, outfit, atlas, voiceAmplitude, reducedMotion)
    }

    drawRobotTapCue(snap, h, reducedMotion)
    return true
}

private fun DrawScope.drawRobotPortraitWithLifeMotion(
    snap: CompanionFrameSnapshot,
    outfit: CompanionOutfit,
    atlas: RobotSpriteAtlas,
    voiceAmplitude: Float,
    reducedMotion: Boolean
): Boolean {
    val poseId = when {
        snap.facingView == FacingView.BACK -> "back_idle"
        else -> atlas.portraitPoseId(outfit) ?: "front_idle"
    }
    val bmp = atlas.getFullPose(poseId) ?: return false

    val h = snap.heightPx
    val pelvis = snap.pelvis
    val soleY = pelvis.y + CompanionRigSpec.PELVIS_FROM_SOLE_H * h

    // Visual height matches full robot height (head + antenna + torso + sneakers)
    val targetH = h * 1.08f
    val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
    val targetW = targetH * aspect

    val t = snap.clock
    val breathScaleY = if (reducedMotion) 1f else 1f + sin(t * 2.1f) * 0.018f
    val breathScaleX = if (reducedMotion) 1f else 1f - sin(t * 2.1f) * 0.009f
    val idleSwayDeg = if (reducedMotion) 0f else sin(t * 1.05f) * 2.0f

    val reactTiltDeg = when (snap.state) {
        CompanionBehaviorState.MANUAL_HEAD_REACT -> sin(snap.stateElapsed * 14f) * 8.5f
        CompanionBehaviorState.MANUAL_BELLY_REACT -> sin(snap.stateElapsed * 24f) * 6.5f
        else -> 0f
    }
    val reactBounceY = when (snap.state) {
        CompanionBehaviorState.MANUAL_HEAD_REACT -> -abs(sin(snap.stateElapsed * 8f)) * h * 0.055f
        CompanionBehaviorState.MANUAL_BELLY_REACT -> -abs(sin(snap.stateElapsed * 14f)) * h * 0.035f
        else -> 0f
    }
    val voiceBobY = if (voiceAmplitude > 0.04f) -voiceAmplitude.coerceIn(0f, 1f) * h * 0.038f else 0f

    val left = pelvis.x - targetW * 0.5f
    val top = soleY - targetH + reactBounceY + voiceBobY
    val pivot = Offset(pelvis.x, soleY)

    withTransform({
        rotate(degrees = (snap.torsoLeanDeg * 0.45f) + idleSwayDeg + reactTiltDeg, pivot = pivot)
        scale(
            scaleX = snap.squashX * breathScaleX,
            scaleY = snap.squashY * breathScaleY,
            pivot = pivot
        )
    }) {
        drawImage(
            image = bmp,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bmp.width, bmp.height),
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(targetW.roundToInt().coerceAtLeast(1), targetH.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.High
        )

        // Animated visor eyelids & speaking LED glow on front-facing portrait!
        if (poseId != "back_idle") {
            drawRobotVisorEyeOverlay(
                visorCenter = Offset(pelvis.x, top + targetH * 0.315f),
                eyeSpread = targetW * 0.145f,
                eyeRadius = targetW * 0.058f,
                eyeOpenness = snap.eyeOpenness,
                voiceAmplitude = voiceAmplitude,
                isAngry = snap.state == CompanionBehaviorState.MANUAL_BELLY_REACT || snap.angryFactor > 0.3f,
                isHappy = snap.state == CompanionBehaviorState.MANUAL_HEAD_REACT || snap.shyFactor > 0.3f
            )
        }
    }
    return true
}

private fun DrawScope.drawRobotPuppet60fps(
    snap: CompanionFrameSnapshot,
    outfit: CompanionOutfit,
    atlas: RobotSpriteAtlas,
    voiceAmplitude: Float
): Boolean {
    val key = atlas.outfitKey(outfit)
    val isFrontSeated = snap.state == CompanionBehaviorState.SIT_PERCH ||
        snap.state == CompanionBehaviorState.DOZE_REST ||
        snap.facingView == FacingView.FRONT
    val useSideHead = !isFrontSeated && (snap.facingView == FacingView.LEFT || snap.facingView == FacingView.RIGHT)

    val headBmp = atlas.getPart(atlas.headPartName(outfit, sideView = useSideHead)) ?: return false
    val torsoBmp = atlas.getPart("torso_$key.png") ?: return false
    val armBmp = atlas.getPart("arm_$key.png") ?: return false
    val legBmp = atlas.getPart("leg_$key.png") ?: return false

    val h = snap.heightPx
    val pelvis = snap.pelvis
    val facingDir = when (snap.facingView) {
        FacingView.LEFT -> -1f
        FacingView.RIGHT -> 1f
        else -> if (snap.velocity.x < -12f) -1f else 1f
    }
    val mirrorX = useSideHead && facingDir < 0f
    val t = snap.clock

    val isSeated = snap.state == CompanionBehaviorState.SIT_PERCH || snap.state == CompanionBehaviorState.DOZE_REST
    val isClimbing = snap.state == CompanionBehaviorState.CLIMB_SIDE ||
        snap.state == CompanionBehaviorState.HANG_EDGE ||
        snap.state == CompanionBehaviorState.MANTLE_UP ||
        snap.state == CompanionBehaviorState.DESCEND_CLIMB
    val isAirborne = snap.state == CompanionBehaviorState.JUMP_TO_WALL ||
        snap.state == CompanionBehaviorState.DESCEND_HOP ||
        snap.state == CompanionBehaviorState.FALL_RECOVER ||
        snap.state == CompanionBehaviorState.MANUAL_DRAG
    val isMoving = snap.state == CompanionBehaviorState.APPROACH ||
        snap.state == CompanionBehaviorState.DODGE_ASIDE ||
        snap.state == CompanionBehaviorState.MANUAL_SLIDE

    // Smooth, jitter-free 60fps limb angles driven by monotonic distance-integrated walkPhaseRad & gaitBlend!
    val nearLegDeg: Float
    val farLegDeg: Float
    val nearArmDeg: Float
    val farArmDeg: Float
    val bodyBobY: Float
    val bodyLeanDeg: Float

    when {
        isSeated -> {
            val dangleAmp = if (snap.state == CompanionBehaviorState.DOZE_REST) 3.5f else 11f
            val danglePhase = t * (if (snap.state == CompanionBehaviorState.DOZE_REST) 1.3f else 2.8f)
            nearLegDeg = sin(danglePhase) * dangleAmp
            farLegDeg = -sin(danglePhase + 0.5f) * dangleAmp
            nearArmDeg = 14f + sin(t * 1.6f) * 2.5f
            farArmDeg = -14f - sin(t * 1.6f) * 2.5f
            bodyBobY = sin(t * 1.8f) * h * 0.010f
            bodyLeanDeg = if (snap.state == CompanionBehaviorState.DOZE_REST) 6f + sin(t * 1.0f) * 2.5f else sin(t * 1.1f) * 2.0f
        }
        isClimbing -> {
            val climbPhase = t * 7.8f
            nearArmDeg = -132f + sin(climbPhase) * 24f
            farArmDeg = -132f - sin(climbPhase) * 24f
            nearLegDeg = -20f - sin(climbPhase) * 22f
            farLegDeg = -20f + sin(climbPhase) * 22f
            bodyBobY = sin(climbPhase * 2f) * h * 0.014f
            bodyLeanDeg = 9f
        }
        isAirborne -> {
            val vyNorm = (snap.velocity.y / (h * 2.8f)).coerceIn(-1f, 1f)
            nearLegDeg = -24f + vyNorm * 18f
            farLegDeg = 18f + vyNorm * 14f
            nearArmDeg = -100f + vyNorm * 28f
            farArmDeg = -78f + vyNorm * 22f
            bodyBobY = 0f
            bodyLeanDeg = 8f + vyNorm * 10f
        }
        snap.state == CompanionBehaviorState.CROUCH || snap.state == CompanionBehaviorState.STAND_UP -> {
            nearLegDeg = -14f
            farLegDeg = 16f
            nearArmDeg = 28f
            farArmDeg = -22f
            bodyBobY = h * 0.052f
            bodyLeanDeg = 14f
        }
        isMoving -> {
            // Pure monotonic distance-driven sinusoidal walk cycle — ZERO snapping, ZERO phase-drift shaking!
            val p = snap.walkPhaseRad
            val b = snap.gaitBlend.coerceIn(0f, 1f)
            val swing = sin(p) * 26f * b
            nearLegDeg = swing
            farLegDeg = -swing
            nearArmDeg = -swing * 0.92f
            farArmDeg = swing * 0.88f
            // Smooth gentle cosine double-bounce per full stride (planted at stride apex, lifted at passing)
            bodyBobY = -(1f - cos(p * 2f)) * 0.5f * h * 0.024f * b
            bodyLeanDeg = 4.8f * b
        }
        else -> {
            nearLegDeg = sin(t * 1.4f) * 2.0f
            farLegDeg = -sin(t * 1.4f) * 2.0f
            nearArmDeg = 5f + sin(t * 1.8f) * 3.0f
            farArmDeg = -5f - sin(t * 1.8f) * 3.0f
            bodyBobY = sin(t * 2.0f) * h * 0.010f
            bodyLeanDeg = sin(t * 1.0f) * 1.8f
        }
    }

    val voiceBobY = if (voiceAmplitude > 0.04f) -voiceAmplitude.coerceIn(0f, 1f) * h * 0.032f else 0f
    val soleY = pelvis.y + CompanionRigSpec.PELVIS_FROM_SOLE_H * h
    val anchorBaseY = if (isSeated) CompanionRigSpec.seatedHipContactY(pelvis.y, h) + h * 0.22f else soleY
    val rootX = pelvis.x
    val rootY = anchorBaseY + bodyBobY + voiceBobY

    val farTint = ColorFilter.tint(Color(0xFF475569), BlendMode.Modulate)
    val legH = h * 0.275f
    val torsoH = h * 0.325f
    val armH = h * 0.305f
    val headH = h * 0.565f

    val hipY = rootY - h * 0.24f
    val torsoCenterY = rootY - h * 0.385f
    val shoulderY = rootY - h * 0.475f
    val neckY = rootY - h * 0.495f

    val frontHipSpread = if (isFrontSeated) h * 0.105f else h * 0.028f
    val frontShoulderSpread = if (isFrontSeated) h * 0.175f else h * 0.055f
    val outdoorBackShift = if (outfit == CompanionOutfit.WARM_OUTING && !isFrontSeated) -h * 0.065f else 0f

    withTransform({
        if (mirrorX) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(rootX, rootY))
        }
        rotate(degrees = bodyLeanDeg * (if (isFrontSeated) 0.5f else 1f), pivot = Offset(rootX, rootY))
        scale(scaleX = snap.squashX, scaleY = snap.squashY, pivot = Offset(rootX, rootY))
    }) {
        // 1. Far Arm (behind torso)
        drawRobotPart(
            bmp = armBmp,
            targetH = armH,
            pivotNorm = Offset(0.55f, 0.15f),
            worldPivot = Offset(rootX + frontShoulderSpread, shoulderY),
            angleDeg = farArmDeg,
            colorFilter = if (isFrontSeated) null else farTint
        )

        // 2. Far Leg (behind torso, depth-shaded in side view)
        drawRobotPart(
            bmp = legBmp,
            targetH = legH,
            pivotNorm = Offset(0.50f, 0.12f),
            worldPivot = Offset(rootX + frontHipSpread, hipY),
            angleDeg = farLegDeg,
            colorFilter = if (isFrontSeated) null else farTint
        )

        // 3. Persistent Outfit Torso (Hoodie / Suit + Pink Tie / Backpack + Camera / Yellow Raincoat / Stealth / Sport)
        drawRobotPart(
            bmp = torsoBmp,
            targetH = torsoH,
            pivotNorm = Offset(0.50f, 0.50f),
            worldPivot = Offset(rootX + outdoorBackShift, torsoCenterY),
            angleDeg = if (isSeated) 0f else bodyLeanDeg * 0.25f
        )

        // 4. Near Leg (front crisp stride or dangling front leg)
        drawRobotPart(
            bmp = legBmp,
            targetH = legH,
            pivotNorm = Offset(0.50f, 0.12f),
            worldPivot = Offset(rootX - frontHipSpread, hipY),
            angleDeg = nearLegDeg
        )

        // 5. Head (cute 3/4 walking head with BOTH glowing pink LED eyes, or front head when seated!)
        val headNod = snap.headPitchDeg * 0.48f +
            (if (voiceAmplitude > 0.04f) sin(t * 12f) * voiceAmplitude * 5f else 0f) +
            (if (snap.state == CompanionBehaviorState.DOZE_REST) 9f + sin(t * 1.1f) * 3.0f else 0f)
        val headPivot = Offset(rootX + (if (useSideHead) h * 0.018f else 0f), neckY)
        drawRobotPart(
            bmp = headBmp,
            targetH = headH,
            pivotNorm = Offset(0.49f, 0.88f),
            worldPivot = headPivot,
            angleDeg = headNod
        )

        // Live blinking eyelids + voice LED glow on puppet head!
        val visorCenter = Offset(
            headPivot.x + (if (useSideHead) headH * 0.14f else 0f),
            headPivot.y - headH * 0.36f
        )
        drawRobotVisorEyeOverlay(
            visorCenter = visorCenter,
            eyeSpread = headH * (if (useSideHead) 0.14f else 0.17f),
            eyeRadius = headH * 0.068f,
            eyeOpenness = snap.eyeOpenness,
            voiceAmplitude = voiceAmplitude,
            isAngry = snap.state == CompanionBehaviorState.MANUAL_BELLY_REACT || snap.angryFactor > 0.3f,
            isHappy = snap.state == CompanionBehaviorState.MANUAL_HEAD_REACT || snap.shyFactor > 0.3f
        )

        // 6. Near Arm (foreground swing / climbing reach!)
        drawRobotPart(
            bmp = armBmp,
            targetH = armH,
            pivotNorm = Offset(0.55f, 0.15f),
            worldPivot = Offset(rootX - frontShoulderSpread, shoulderY),
            angleDeg = nearArmDeg
        )
    }

    return true
}

private fun DrawScope.drawRobotPart(
    bmp: ImageBitmap,
    targetH: Float,
    pivotNorm: Offset,
    worldPivot: Offset,
    angleDeg: Float,
    colorFilter: ColorFilter? = null
) {
    val scale = targetH / bmp.height.coerceAtLeast(1).toFloat()
    val dstW = (bmp.width * scale).roundToInt().coerceAtLeast(1)
    val dstH = targetH.roundToInt().coerceAtLeast(1)
    val left = worldPivot.x - dstW * pivotNorm.x
    val top = worldPivot.y - dstH * pivotNorm.y
    withTransform({
        rotate(degrees = angleDeg, pivot = worldPivot)
        // Floating-point sub-pixel translate eliminates 1px integer snapping jitter during smooth slow walks!
        translate(left = left, top = top)
    }) {
        drawImage(
            image = bmp,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bmp.width, bmp.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(dstW, dstH),
            colorFilter = colorFilter,
            filterQuality = FilterQuality.High
        )
    }
}

private fun DrawScope.drawRobotVisorEyeOverlay(
    visorCenter: Offset,
    eyeSpread: Float,
    eyeRadius: Float,
    eyeOpenness: Float,
    voiceAmplitude: Float,
    isAngry: Boolean,
    isHappy: Boolean
) {
    // 1. Dark glossy eyelid mask when blinking or dozing
    val blinkAmt = ((0.76f - eyeOpenness) / 0.76f).coerceIn(0f, 1f)
    if (blinkAmt > 0.04f) {
        val coverH = eyeRadius * 2.2f * blinkAmt
        val lidCol = Color(0xFF1A181B).copy(alpha = (0.94f * blinkAmt).coerceIn(0f, 0.96f))
        listOf(-eyeSpread, eyeSpread).forEach { dx ->
            drawOval(
                color = lidCol,
                topLeft = Offset(visorCenter.x + dx - eyeRadius * 1.35f, visorCenter.y - eyeRadius * 1.15f),
                size = Size(eyeRadius * 2.7f, coverH.coerceAtLeast(2f))
            )
        }
    }

    // 2. Soft rosy LED pulse while speaking or happy/angry tap
    val glowBoost = when {
        voiceAmplitude > 0.05f -> (0.28f + voiceAmplitude * 0.45f).coerceIn(0f, 0.75f)
        isHappy -> 0.45f
        isAngry -> 0.55f
        else -> 0f
    }
    if (glowBoost > 0.02f && blinkAmt < 0.7f) {
        val glowColor = if (isAngry) Color(0xFFFF4D6D) else Color(0xFFFFA8C5)
        listOf(-eyeSpread, eyeSpread).forEach { dx ->
            val center = Offset(visorCenter.x + dx, visorCenter.y)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = glowBoost), Color.Transparent),
                    center = center,
                    radius = eyeRadius * 2.4f
                ),
                radius = eyeRadius * 2.4f,
                center = center
            )
        }
    }
}

private fun DrawScope.drawRobotTapCue(
    snap: CompanionFrameSnapshot,
    h: Float,
    reducedMotion: Boolean
) {
    if (snap.state != CompanionBehaviorState.MANUAL_HEAD_REACT &&
        snap.state != CompanionBehaviorState.MANUAL_BELLY_REACT
    ) return
    val progress = (snap.stateElapsed / 1.4f).coerceIn(0f, 1f)
    val alpha = (1f - progress * 0.65f).coerceIn(0f, 1f)
    val lift = if (reducedMotion) 0f else progress * h * 0.16f
    val cueCenter = Offset(snap.pelvis.x + h * 0.24f, snap.pelvis.y - h * 0.88f - lift)
    val accent = if (snap.state == CompanionBehaviorState.MANUAL_HEAD_REACT) {
        Color(0xFFFF8FAB).copy(alpha = alpha)
    } else {
        Color(0xFFF97316).copy(alpha = alpha)
    }
    val r = (h * 0.06f).coerceIn(4f, 10f)
    drawCircle(color = accent, radius = r, center = cueCenter)
    drawCircle(color = Color.White.copy(alpha = alpha * 0.85f), radius = r * 0.42f, center = cueCenter)
}
