package com.personal.foldbento.companion

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.personal.foldbento.model.CompanionCharacter
import com.personal.foldbento.model.CompanionOutfit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Real Photographic 60fps Animated Cat Renderer for all 3 Breeds & 4 Outfits.
 *
 * - **During Movement / Side-Profile Action** (`WALK`, `RUN`, `CROUCH_WIGGLE`, `JUMP_ARC`, `DESCEND_JUMP`,
 *   `FALL_RECOVER`, `LOW_STEP_UP`, `MANTLE_CLIMB`, `STRETCH`, `MANUAL_DRAG`, and side-facing `OBSERVE`):
 *   Drives a real 6-part photographic cutout puppet (`tail`, far/near `leg_hind`, far/near `leg_front`,
 *   `torso`, `head`) sliced directly from the original PNGs, WITH persistent real-fabric outfit overlays
 *   (`outfit_suit_torso`, `outfit_hoodie_torso`, `outfit_outdoor_torso`) so all 4 furry legs swing in
 *   genuine 4-beat gait, the tail wags smoothly, the head turns/blinks, AND outfits NEVER vanish in motion!
 * - **During Seated / Resting Portraits** (front-facing `OBSERVE`, `OUTFIT_SUIT`, `OUTFIT_HOODIE`,
 *   `LOAF_REST`, `CURLED_SLEEP`, `EDGE_DANGLE`, `MANUAL_REACT`):
 *   Renders the pristine original full-pose PNG PLUS live breathing, gentle curious sway, animated
 *   coat-matched eye blinks, and immediate breed-distinct tap reactions!
 */
fun DrawScope.drawSpriteCat(
    snap: CatFrameSnapshot,
    outfit: CompanionOutfit,
    atlas: CatSpriteAtlas,
    layout: CatRenderLayout,
    voiceAmplitude: Float = 0f,
    reducedMotion: Boolean = false
): Boolean {
    val anchorX = layout.anchorX
    val groundY = layout.groundY
    val h = snap.heightPx

    // 1. Short, soft contact-only ground shadow strictly for grounded poses
    val drawShadow = snap.isGrounded &&
        snap.state != CatBehaviorState.JUMP_ARC &&
        snap.state != CatBehaviorState.DESCEND_JUMP &&
        snap.state != CatBehaviorState.FALL_RECOVER &&
        snap.state != CatBehaviorState.MANUAL_DRAG &&
        layout.selection.pose != CatSpritePose.EDGE_DANGLE &&
        layout.selection.pose != CatSpritePose.CLIMB_UP
    if (drawShadow) {
        val shadowW = (layout.spriteRect.width * 0.68f).coerceAtLeast(h * 0.34f)
        val shadowH = (h * 0.085f).coerceAtLeast(4f)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.26f), Color.Transparent),
                center = Offset(anchorX, groundY),
                radius = shadowW * 0.55f
            ),
            topLeft = Offset(anchorX - shadowW * 0.5f, groundY - shadowH * 0.45f),
            size = Size(shadowW, shadowH)
        )
    }

    val usePuppetRig = !reducedMotion && shouldUseArticulatedPhotographicPuppet(snap, outfit)
    val drawn = if (usePuppetRig) {
        drawPhotographicPuppet(snap, outfit, atlas, layout, voiceAmplitude)
    } else {
        drawFullPoseWithLifeMotion(snap, outfit, atlas, layout, voiceAmplitude, reducedMotion)
    }
    if (!drawn) {
        return drawFullPoseWithLifeMotion(snap, outfit, atlas, layout, voiceAmplitude, reducedMotion)
    }

    // Immediate subtle tap reaction cue above the head (visible in all modes)
    drawTapReactionCue(snap, layout, h, reducedMotion)
    return true
}

/**
 * Determines when to animate the 6-part real photographic puppet (legs + tail + head + persistent outfit)
 * vs. the full studio portrait PNG (front-facing sit, loaf, curled sleep, edge dangle).
 */
internal fun shouldUseArticulatedPhotographicPuppet(
    snap: CatFrameSnapshot,
    outfit: CompanionOutfit
): Boolean = when (snap.state) {
    CatBehaviorState.WALK,
    CatBehaviorState.RUN,
    CatBehaviorState.CROUCH_WIGGLE,
    CatBehaviorState.JUMP_ARC,
    CatBehaviorState.DESCEND_JUMP,
    CatBehaviorState.FALL_RECOVER,
    CatBehaviorState.LOW_STEP_UP,
    CatBehaviorState.MANTLE_CLIMB,
    CatBehaviorState.STRETCH,
    CatBehaviorState.MANUAL_DRAG -> true
    CatBehaviorState.OBSERVE -> {
        // Side-facing idle uses the live breathing + wagging-tail + head-looking puppet!
        // Front-facing idle (and seated Suit/Hoodie portraits) use the pristine studio portrait + live blinking!
        (snap.facingView == FacingView.LEFT || snap.facingView == FacingView.RIGHT) &&
            outfit != CompanionOutfit.CLASSIC_SUIT &&
            outfit != CompanionOutfit.CHIC_HOODIE
    }
    else -> false
}

private fun DrawScope.drawPhotographicPuppet(
    snap: CatFrameSnapshot,
    outfit: CompanionOutfit,
    atlas: CatSpriteAtlas,
    layout: CatRenderLayout,
    voiceAmplitude: Float
): Boolean {
    val rig = atlas.getPuppetRig(snap.breed) ?: return false
    val bmpTail = atlas.getPuppetPartBitmap(snap.breed, "tail.png") ?: return false
    val bmpHind = atlas.getPuppetPartBitmap(snap.breed, "leg_hind.png") ?: return false
    val bmpFront = atlas.getPuppetPartBitmap(snap.breed, "leg_front.png") ?: return false
    val bmpTorso = atlas.getPuppetPartBitmap(snap.breed, "torso.png") ?: return false
    val bmpHead = atlas.getPuppetPartBitmap(snap.breed, "head.png") ?: return false

    val bmpSuit = if (outfit == CompanionOutfit.CLASSIC_SUIT) atlas.getPuppetPartBitmap(snap.breed, "outfit_suit_torso.png") else null
    val bmpHoodie = if (outfit == CompanionOutfit.CHIC_HOODIE) atlas.getPuppetPartBitmap(snap.breed, "outfit_hoodie_torso.png") else null
    val bmpOutdoor = if (outfit == CompanionOutfit.WARM_OUTING) atlas.getPuppetPartBitmap(snap.breed, "outfit_outdoor_torso.png") else null

    val h = snap.heightPx
    val sc = (h / rig.refHeight.toFloat()).coerceIn(0.15f, 3.0f)
    val rw = rig.refWidth * sc
    val rh = rig.refHeight * sc

    val anchorX = layout.anchorX
    val groundY = layout.groundY
    val mirrorX = layout.selection.mirrorX

    // Compute live 60fps joint angles (degrees, positive = clockwise in right-facing local space!)
    val t = snap.clock
    val flAngle: Float
    val frAngle: Float
    val blAngle: Float
    val brAngle: Float
    val tailAngle: Float
    val headAngle: Float
    val bodyPitch: Float
    val bodyOffsetY: Float
    val flLift: Float
    val frLift: Float
    val blLift: Float
    val brLift: Float

    when (snap.state) {
        CatBehaviorState.WALK -> {
            // Distance-synchronized 4-beat feline walk (BL -> FL -> BR -> FR) with smooth ease-in/out & zero foot-slide!
            val p = snap.gaitPhaseRad
            val b = snap.gaitBlend.coerceIn(0f, 1f)
            flAngle = sin(p + PI.toFloat() * 0.5f) * 26f * b
            frAngle = sin(p + PI.toFloat() * 1.5f) * 26f * b
            blAngle = sin(p) * 24f * b
            brAngle = sin(p + PI.toFloat()) * 24f * b
            flLift = maxOf(0f, cos(p + PI.toFloat() * 0.5f)) * h * 0.042f * b
            frLift = maxOf(0f, cos(p + PI.toFloat() * 1.5f)) * h * 0.042f * b
            blLift = maxOf(0f, cos(p)) * h * 0.038f * b
            brLift = maxOf(0f, cos(p + PI.toFloat())) * h * 0.038f * b
            tailAngle = sin(p * 0.5f) * 12f * b + sin(t * 2.0f) * 5f + 4f
            headAngle = sin(p) * 2.8f * b + snap.headPitchDeg * 0.25f
            bodyPitch = sin(p) * 1.8f * b
            bodyOffsetY = -(1f - cos(p * 2f)) * 0.5f * h * 0.022f * b
        }
        CatBehaviorState.RUN -> {
            // Distance-synchronized bounding feline gallop: front pair & hind pair surge smoothly!
            val p = snap.gaitPhaseRad
            val b = snap.gaitBlend.coerceIn(0f, 1f)
            flAngle = (sin(p) * 34f - 5f) * b
            frAngle = (sin(p + 0.35f) * 34f - 5f) * b
            blAngle = (-sin(p) * 36f + 5f) * b
            brAngle = (-sin(p + 0.35f) * 36f + 5f) * b
            flLift = maxOf(0f, -cos(p)) * h * 0.072f * b
            frLift = maxOf(0f, -cos(p + 0.35f)) * h * 0.072f * b
            blLift = maxOf(0f, cos(p)) * h * 0.072f * b
            brLift = maxOf(0f, cos(p + 0.35f)) * h * 0.072f * b
            tailAngle = (-18f + sin(p) * 9f) * b
            headAngle = (-sin(p) * 4.5f - 3.5f) * b
            bodyPitch = sin(p) * 7.5f * b
            bodyOffsetY = -(1f - cos(p * 2f)) * 0.5f * h * 0.055f * b
        }
        CatBehaviorState.CROUCH_WIGGLE -> {
            val w = sin(t * 18f)
            flAngle = -18f + w * 4f
            frAngle = -14f - w * 4f
            blAngle = 22f + w * 6f
            brAngle = 18f - w * 6f
            flLift = 0f; frLift = 0f; blLift = 0f; brLift = 0f
            tailAngle = 16f + w * 14f
            headAngle = -12f
            bodyPitch = 7f
            bodyOffsetY = h * 0.09f
        }
        CatBehaviorState.JUMP_ARC, CatBehaviorState.DESCEND_JUMP, CatBehaviorState.FALL_RECOVER, CatBehaviorState.MANUAL_DRAG -> {
            val vxMag = abs(snap.velocity.x).coerceAtLeast(h * 0.8f)
            val pitchFromVel = (atan2(snap.velocity.y, vxMag) * 180f / PI.toFloat()).coerceIn(-22f, 22f)
            flAngle = -36f + sin(t * 9f) * 5f
            frAngle = -26f - sin(t * 9f) * 5f
            blAngle = 34f
            brAngle = 26f
            flLift = 0f; frLift = 0f; blLift = 0f; brLift = 0f
            tailAngle = -18f + sin(t * 7f) * 8f
            headAngle = -pitchFromVel * 0.45f - 5f
            bodyPitch = pitchFromVel
            bodyOffsetY = 0f
        }
        CatBehaviorState.LOW_STEP_UP, CatBehaviorState.MANTLE_CLIMB -> {
            val climb = sin(t * 10f)
            flAngle = -46f + climb * 12f
            frAngle = -34f - climb * 12f
            blAngle = 20f - climb * 10f
            brAngle = 12f + climb * 10f
            flLift = 0f; frLift = 0f; blLift = 0f; brLift = 0f
            tailAngle = 12f + sin(t * 6f) * 10f
            headAngle = -14f
            bodyPitch = -22f
            bodyOffsetY = -h * 0.04f
        }
        CatBehaviorState.STRETCH -> {
            val env = sin((snap.stateElapsed / 2.2f).coerceIn(0f, 1f) * PI.toFloat())
            flAngle = -36f * env
            frAngle = -32f * env
            blAngle = 14f * env
            brAngle = 10f * env
            flLift = 0f; frLift = 0f; blLift = 0f; brLift = 0f
            tailAngle = 22f * env
            headAngle = -10f * env
            bodyPitch = 14f * env
            bodyOffsetY = h * 0.07f * env
        }
        else -> {
            // Side-profile OBSERVE: gentle breathing + lively wagging tail + curious head tilt/look!
            flAngle = 0f; frAngle = 0f; blAngle = 0f; brAngle = 0f
            flLift = 0f; frLift = 0f; blLift = 0f; brLift = 0f
            tailAngle = sin(t * 2.4f) * 11f
            headAngle = (snap.headPitchDeg * 0.35f + sin(t * 1.4f) * 4.5f).coerceIn(-16f, 14f)
            bodyPitch = sin(t * 1.7f) * 1.2f
            bodyOffsetY = snap.breathPhase * h * 0.012f
        }
    }

    val voiceNod = if (voiceAmplitude > 0.02f) sin(t * 9.5f) * (2f + voiceAmplitude * 5f) else 0f
    val tapTilt = if (snap.tapReactionRemainingSec > 0f) sin(snap.tapReactionProgress * PI.toFloat()) * 10f else 0f
    val farLegFilter = ColorFilter.tint(Color(0xFFC8CDD6), BlendMode.Modulate)

    // Torso center in local right-facing coordinates sits at (anchorX, groundY - 0.46 * rh)
    val torsoCenterX = anchorX
    val torsoCenterY = groundY - rh * 0.455f + bodyOffsetY

    fun drawPart(
        bmp: ImageBitmap,
        pivotX: Float,
        pivotY: Float,
        pivotU: Float,
        pivotV: Float,
        deg: Float,
        partScale: Float = 1f,
        colorFilter: ColorFilter? = null
    ) {
        val dw = bmp.width * sc * partScale
        val dh = bmp.height * sc * partScale
        withTransform({
            translate(left = pivotX, top = pivotY)
            rotate(degrees = deg, pivot = Offset.Zero)
        }) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bmp.width, bmp.height),
                dstOffset = IntOffset((-pivotU * dw).roundToInt(), (-pivotV * dh).roundToInt()),
                dstSize = IntSize(dw.roundToInt().coerceAtLeast(1), dh.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.High,
                colorFilter = colorFilter
            )
        }
    }

    withTransform({
        if (mirrorX) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(anchorX, groundY))
        }
        rotate(degrees = bodyPitch, pivot = Offset(torsoCenterX, torsoCenterY))
    }) {
        // 1. Tail behind rump (pivots cleanly at rump root — ZERO gap!)
        drawPart(
            bmp = bmpTail,
            pivotX = torsoCenterX + rig.tail.attachX * rw,
            pivotY = torsoCenterY + rig.tail.attachY * rh,
            pivotU = rig.tail.pivotU,
            pivotV = rig.tail.pivotV,
            deg = tailAngle
        )

        // 2. Far legs (behind torso, subtly depth-shaded so 4 legs read unmistakably!)
        drawPart(
            bmp = bmpHind,
            pivotX = torsoCenterX + (rig.legHind.attachX + 0.03f) * rw,
            pivotY = torsoCenterY + (rig.legHind.attachY - 0.01f) * rh - brLift,
            pivotU = rig.legHind.pivotU,
            pivotV = rig.legHind.pivotV,
            deg = brAngle,
            partScale = 0.94f,
            colorFilter = farLegFilter
        )
        drawPart(
            bmp = bmpFront,
            pivotX = torsoCenterX + (rig.legFront.attachX + 0.03f) * rw,
            pivotY = torsoCenterY + (rig.legFront.attachY - 0.01f) * rh - frLift,
            pivotU = rig.legFront.pivotU,
            pivotV = rig.legFront.pivotV,
            deg = frAngle,
            partScale = 0.94f,
            colorFilter = farLegFilter
        )

        // 3. Real photographic Torso (or Outdoor Backpack+Bandana Torso!)
        if (bmpOutdoor != null) {
            drawPart(
                bmp = bmpOutdoor,
                pivotX = torsoCenterX,
                pivotY = torsoCenterY - rh * 0.035f,
                pivotU = 0.52f,
                pivotV = 0.55f,
                deg = 0f,
                partScale = 0.98f
            )
        } else {
            drawPart(
                bmp = bmpTorso,
                pivotX = torsoCenterX,
                pivotY = torsoCenterY,
                pivotU = rig.torso.pivotU,
                pivotV = rig.torso.pivotV,
                deg = 0f
            )
        }

        // 4. Persistent Suit or Knit Hoodie photographic fabric wrap over moving torso!
        if (bmpSuit != null) {
            drawPart(
                bmp = bmpSuit,
                pivotX = torsoCenterX + rw * 0.015f,
                pivotY = torsoCenterY + rh * 0.008f,
                pivotU = 0.50f,
                pivotV = 0.54f,
                deg = 0f
            )
        } else if (bmpHoodie != null) {
            drawPart(
                bmp = bmpHoodie,
                pivotX = torsoCenterX + rw * 0.012f,
                pivotY = torsoCenterY - rh * 0.006f,
                pivotU = 0.50f,
                pivotV = 0.56f,
                deg = 0f
            )
        }

        // 5. Near legs (in front of torso, full crisp photographic texture!)
        drawPart(
            bmp = bmpHind,
            pivotX = torsoCenterX + rig.legHind.attachX * rw,
            pivotY = torsoCenterY + rig.legHind.attachY * rh - blLift,
            pivotU = rig.legHind.pivotU,
            pivotV = rig.legHind.pivotV,
            deg = blAngle
        )
        drawPart(
            bmp = bmpFront,
            pivotX = torsoCenterX + rig.legFront.attachX * rw,
            pivotY = torsoCenterY + rig.legFront.attachY * rh - flLift,
            pivotU = rig.legFront.pivotU,
            pivotV = rig.legFront.pivotV,
            deg = flAngle
        )

        // 6. Real photographic Head (pivots naturally at the neck with nod, tilt, & blink!)
        val headPxX = torsoCenterX + rig.head.attachX * rw
        val headPxY = torsoCenterY + rig.head.attachY * rh
        drawPart(
            bmp = bmpHead,
            pivotX = headPxX,
            pivotY = headPxY,
            pivotU = rig.head.pivotU,
            pivotV = rig.head.pivotV,
            deg = (headAngle + voiceNod + tapTilt).coerceIn(-18f, 18f)
        )

        // Subtle side-profile blink eyelid on the moving photographic head!
        if (snap.eyeOpenness < 0.65f) {
            val closeAmt = ((0.65f - snap.eyeOpenness) / 0.60f).coerceIn(0f, 1f)
            val lidColor = breedEyelidColor(snap.breed)
            val eyeX = headPxX + bmpHead.width * sc * (0.76f - rig.head.pivotU)
            val eyeY = headPxY + bmpHead.height * sc * (0.47f - rig.head.pivotV)
            val eyeR = h * 0.055f
            drawOval(
                color = lidColor.copy(alpha = 0.88f * closeAmt),
                topLeft = Offset(eyeX - eyeR, eyeY - eyeR * 0.72f),
                size = Size(eyeR * 2.0f, eyeR * 1.45f * closeAmt)
            )
        }
    }
    return true
}

private fun DrawScope.drawFullPoseWithLifeMotion(
    snap: CatFrameSnapshot,
    outfit: CompanionOutfit,
    atlas: CatSpriteAtlas,
    layout: CatRenderLayout,
    voiceAmplitude: Float,
    reducedMotion: Boolean
): Boolean {
    val bmp = atlas.getBitmap(layout.selection.assetPath) ?: return false
    val sr = layout.spriteRect
    val anchorX = layout.anchorX
    val groundY = layout.groundY
    val h = snap.heightPx

    val tapP = snap.tapReactionProgress.coerceIn(0f, 1f)
    val tapActive = snap.tapReactionRemainingSec > 0f && tapP < 1f
    val tapEnv = if (tapActive) sin(tapP * PI.toFloat()).coerceIn(0f, 1f) else 0f

    // Continuous living motion even when seated/resting (breathing + subtle curious sway!)
    val breathScaleY = when {
        reducedMotion -> 1f
        snap.state == CatBehaviorState.CURLED_SLEEP || snap.state == CatBehaviorState.LOAF_REST -> {
            1f + snap.breathPhase * 0.024f
        }
        else -> 1f + snap.breathPhase * 0.016f
    }
    val breathScaleX = if (reducedMotion) 1f else 1f - snap.breathPhase * 0.008f
    val idleSwayDeg = when {
        reducedMotion -> 0f
        snap.state == CatBehaviorState.CURLED_SLEEP -> 0f
        snap.state == CatBehaviorState.LOAF_REST -> sin(snap.clock * 0.9f) * 1.4f
        else -> sin(snap.clock * 1.35f) * 2.4f
    }

    val attentionLiftPx = if (snap.touchAttentionActive && !reducedMotion) -h * 0.028f else 0f
    val tapBouncePx = when {
        !tapActive || reducedMotion -> 0f
        snap.tapReactionKind == "HOLD_LEDGE_TAP" -> -h * 0.02f * tapEnv
        snap.breed == CompanionCharacter.CAT_KOSHORT -> -h * 0.11f * sin(tapP * PI.toFloat() * 1.15f).coerceAtLeast(0f)
        snap.breed == CompanionCharacter.CAT_CHEESE -> -h * 0.075f * tapEnv
        else -> -h * 0.048f * tapEnv
    }
    val tapTiltDeg = when {
        !tapActive -> if (snap.touchAttentionActive) 5f else 0f
        reducedMotion -> if (snap.tapReactionKind == "HEAD_TAP") 5.5f else -4.5f
        snap.breed == CompanionCharacter.CAT_BLACK -> sin(tapP * PI.toFloat()) * 9.0f
        snap.breed == CompanionCharacter.CAT_KOSHORT -> sin(tapP * PI.toFloat() * 2f) * 10.0f
        else -> sin(tapP * PI.toFloat() * 1.5f) * 8.0f
    }
    val voiceNodDeg = if (voiceAmplitude > 0.02f && !reducedMotion) {
        sin(snap.clock * 9f) * (2.0f + voiceAmplitude * 5.0f)
    } else 0f

    val totalTiltDeg = (idleSwayDeg + tapTiltDeg + voiceNodDeg).coerceIn(-13f, 13f)
    val totalOffsetY = attentionLiftPx + tapBouncePx
    val reactScaleBoost = if (tapActive && !reducedMotion) 1f + 0.04f * tapEnv else if (snap.touchAttentionActive) 1.025f else 1f
    val scaleXDir = (if (layout.selection.mirrorX) -1f else 1f) * breathScaleX * reactScaleBoost
    val scaleYDir = breathScaleY * reactScaleBoost

    withTransform({
        translate(left = 0f, top = totalOffsetY)
        rotate(degrees = totalTiltDeg, pivot = Offset(anchorX, groundY))
        scale(scaleX = scaleXDir, scaleY = scaleYDir, pivot = Offset(anchorX, groundY))
    }) {
        val drawW = sr.width
        val drawH = sr.height
        val rawLeft = anchorX - drawW * (if (layout.selection.mirrorX) (1f - (anchorX - sr.left) / drawW.coerceAtLeast(1f)) else (anchorX - sr.left) / drawW.coerceAtLeast(1f))
        drawImage(
            image = bmp,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bmp.width, bmp.height),
            dstOffset = IntOffset(rawLeft.roundToInt(), sr.top.roundToInt()),
            dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.High
        )

        // Real animated eye-blink eyelids on open-eyed front portraits so seated cats blink naturally!
        val pose = layout.selection.pose
        if (snap.eyeOpenness < 0.72f && (
                pose == CatSpritePose.FRONT_IDLE ||
                    pose == CatSpritePose.OUTFIT_SUIT ||
                    pose == CatSpritePose.OUTFIT_HOODIE ||
                    pose == CatSpritePose.EDGE_DANGLE
                )
        ) {
            val closeAmt = ((0.72f - snap.eyeOpenness) / 0.67f).coerceIn(0f, 1f)
            val lidCol = breedEyelidColor(snap.breed)
            val (lEyeU, rEyeU, eyeV, eyeRadU) = when (pose) {
                CatSpritePose.OUTFIT_SUIT -> floatArrayOf(0.46f, 0.64f, 0.23f, 0.068f)
                CatSpritePose.OUTFIT_HOODIE -> floatArrayOf(0.55f, 0.71f, 0.25f, 0.062f)
                CatSpritePose.EDGE_DANGLE -> floatArrayOf(0.28f, 0.42f, 0.31f, 0.055f)
                else -> floatArrayOf(0.45f, 0.63f, 0.25f, 0.070f)
            }
            val rPx = drawW * eyeRadU
            listOf(lEyeU, rEyeU).forEach { eu ->
                val ex = rawLeft + drawW * eu
                val ey = sr.top + drawH * eyeV
                drawOval(
                    color = lidCol.copy(alpha = 0.92f * closeAmt),
                    topLeft = Offset(ex - rPx, ey - rPx * 0.75f),
                    size = Size(rPx * 2f, rPx * 1.55f * closeAmt)
                )
            }
        }
    }
    return true
}

private fun breedEyelidColor(breed: CompanionCharacter): Color = when (breed) {
    CompanionCharacter.CAT_BLACK -> Color(0xFF23252C)
    CompanionCharacter.CAT_CHEESE -> Color(0xFFD9955A)
    else -> Color(0xFF8C8175)
}

private fun DrawScope.drawTapReactionCue(
    snap: CatFrameSnapshot,
    layout: CatRenderLayout,
    h: Float,
    reducedMotion: Boolean
) {
    val tapP = snap.tapReactionProgress.coerceIn(0f, 1f)
    val tapActive = snap.tapReactionRemainingSec > 0f && tapP < 1f
    if (!tapActive && !snap.touchAttentionActive) return

    val tapEnv = if (tapActive) sin(tapP * PI.toFloat()).coerceIn(0f, 1f) else 0.72f
    val headCx = layout.headHitRect.centerX
    val headTop = layout.headHitRect.top
    val cueAlpha = if (tapActive) (tapEnv * 0.92f).coerceIn(0.25f, 0.92f) else 0.72f
    val accent = when (snap.breed) {
        CompanionCharacter.CAT_BLACK -> Color(0xFFFFD166)
        CompanionCharacter.CAT_KOSHORT -> Color(0xFF7DD3FC)
        else -> Color(0xFFFDBA74)
    }
    val lift = if (tapActive && !reducedMotion) (1f - tapP) * h * 0.12f else 0f
    val r = (h * 0.055f).coerceIn(3f, 8f)

    val leftSpark = Offset(headCx - layout.headHitRect.width * 0.36f, headTop - h * 0.04f - lift)
    val rightSpark = Offset(headCx + layout.headHitRect.width * 0.36f, headTop - h * 0.07f - lift)
    drawCircle(color = accent.copy(alpha = cueAlpha), radius = r * 0.75f, center = leftSpark)
    drawCircle(color = Color.White.copy(alpha = cueAlpha * 0.85f), radius = r * 0.35f, center = leftSpark)
    if (tapActive) {
        drawCircle(color = accent.copy(alpha = cueAlpha * 0.85f), radius = r * 0.55f, center = rightSpark)
        drawCircle(
            color = accent.copy(alpha = cueAlpha * 0.45f),
            radius = r * (1.4f + tapP * 0.9f),
            center = Offset(headCx, headTop + layout.headHitRect.height * 0.25f),
            style = Stroke(width = (h * 0.018f).coerceAtLeast(1.5f))
        )
    }
}
