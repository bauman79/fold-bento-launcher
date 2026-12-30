package com.personal.foldbento.companion

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.personal.foldbento.model.CompanionOutfit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cached procedural surface micro-textures (heather knit weave & wool twill) generated ONCE
 * so 60fps rendering achieves rich tactile fabric detail with ZERO per-frame bitmap allocations.
 */
class CompanionTextureCache {
    val knitPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        for (y in 0 until 16) {
            for (x in 0 until 16) {
                // Fine vertical rib-knit stitch pattern matching the reference photo's heather knit!
                val rib = if (x % 4 == 0) 24 else if (x % 4 == 2) 10 else 0
                val stitch = if ((x + y) % 4 == 0) 14 else 0
                val alpha = (rib + stitch).coerceIn(0, 48)
                val shade = if ((x + y * 3) % 5 == 0) 0xFF else 0x20
                bmp.setPixel(x, y, android.graphics.Color.argb(alpha, shade, shade, shade))
            }
        }
        shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    val woolPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val bmp = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888)
        for (y in 0 until 12) {
            for (x in 0 until 12) {
                val diag = if ((x + y) % 3 == 0) 22 else 6
                bmp.setPixel(x, y, android.graphics.Color.argb(diag, 255, 255, 255))
            }
        }
        shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
}

@Composable
fun rememberCompanionTextureCache(): CompanionTextureCache = remember { CompanionTextureCache() }

/**
 * 2.5D Multi-View Articulated Part Renderer for the Companion Robot (Spec Section 3 & 5):
 * - Renders directly from world-space solved 2-bone IK limbs (zero visual slip vs physics!)
 * - Supports 4 views smoothly (FRONT, LEFT, BACK with NO eyes & mirrored anatomical antenna, RIGHT)
 * - Preserves exact reference proportions: wide glossy obsidian glass face, 2 glowing pink-coral eyes
 *   (NO mouth, NO eyebrows!), metallic ear-caps, single antenna, knit hood, cuffed shorts, blush sneakers
 * - Supports all 4 sheet outfits (Knit Hoodie, Charcoal Suit + Pink Tie, Travel Backpack + Camera, Yellow Raincoat + Boots)
 * - Draws soft contact shadows strictly at pinned foot/palm/pelvis contact points
 */
fun DrawScope.drawArticulatedRobot(
    snap: CompanionFrameSnapshot,
    outfit: CompanionOutfit,
    textures: CompanionTextureCache
) {
    val h = snap.heightPx
    val pelvis = snap.pelvis
    val pal = robotOutfitPalette(outfit)
    val isBack = snap.facingView == FacingView.BACK
    val isLeftProfile = snap.facingView == FacingView.LEFT
    val isRightProfile = snap.facingView == FacingView.RIGHT
    val isProfile = isLeftProfile || isRightProfile

    // 1. Soft Contact-Only Shadows (Spec Section 5 #7: ONLY where soles, palms, or seat touch a surface!)
    drawContactShadows(snap, h)

    // 2. Body transform (squash & stretch anchored near pelvis/feet, torso lean)
    val squashPivot = Offset(pelvis.x, pelvis.y + CompanionRigSpec.PELVIS_FROM_SOLE_H * h)
    withTransform({
        scale(scaleX = snap.squashX, scaleY = snap.squashY, pivot = squashPivot)
        rotate(degrees = snap.torsoLeanDeg, pivot = Offset(pelvis.x, pelvis.y))
    }) {
        val torsoW = CompanionRigSpec.TORSO_WIDTH_H * h * (if (isProfile) 0.78f else 1f)
        val torsoH = CompanionRigSpec.TORSO_HEIGHT_H * h
        val torsoTop = pelvis.y - torsoH * 0.86f
        val torsoLeft = pelvis.x - torsoW * 0.5f

        // Travel Backpack is visible on back in BACK view and behind torso in LEFT/RIGHT profile views (never cluttering FRONT view!)
        val hasBackpack = outfit == CompanionOutfit.WARM_OUTING
        if (hasBackpack && isProfile) {
            drawTravelBackpack(
                pelvis = pelvis,
                torsoTop = torsoTop,
                torsoW = torsoW,
                torsoH = torsoH,
                h = h,
                packLag = snap.packLag,
                sideOffset = if (isLeftProfile) torsoW * 0.44f else -torsoW * 0.44f,
                isBackView = false
            )
        }

        // Depth-ordered limb rendering:
        // - Climbing/Hanging (Back view): hands reach into wall behind torso, legs hang in front!
        // - Sitting (Front view): hands rest beside hips, legs hang prominently forward over widget edge!
        if (isBack) {
            drawRobotArmIK(snap.leftArm, h, pal, isFrontLayer = false)
            drawRobotArmIK(snap.rightArm, h, pal, isFrontLayer = false)
            drawRobotTorsoAndPelvis(pelvis, torsoLeft, torsoTop, torsoW, torsoH, h, outfit, pal, snap, textures, isBack = true, isProfile = false)
            if (hasBackpack) {
                drawTravelBackpack(pelvis, torsoTop, torsoW, torsoH, h, snap.packLag, sideOffset = 0f, isBackView = true)
            }
            drawRobotLegIK(snap.leftLeg, h, outfit, pal, isBack = true, profileDir = 0f)
            drawRobotLegIK(snap.rightLeg, h, outfit, pal, isBack = true, profileDir = 0f)
        } else {
            val profileDir = if (isRightProfile) 1f else if (isLeftProfile) -1f else 0f
            // Far limb behind torso in profile
            if (isLeftProfile) {
                drawRobotArmIK(snap.rightArm, h, pal, isFrontLayer = false)
                drawRobotLegIK(snap.rightLeg, h, outfit, pal, isBack = false, profileDir = profileDir)
            } else if (isRightProfile) {
                drawRobotArmIK(snap.leftArm, h, pal, isFrontLayer = false)
                drawRobotLegIK(snap.leftLeg, h, outfit, pal, isBack = false, profileDir = profileDir)
            } else {
                // Front view: legs first if standing, or after torso if sitting so legs dangle OVER widget top!
                if (!snap.seatPinned) {
                    drawRobotLegIK(snap.leftLeg, h, outfit, pal, isBack = false, profileDir = 0f)
                    drawRobotLegIK(snap.rightLeg, h, outfit, pal, isBack = false, profileDir = 0f)
                }
            }

            // Torso & Outfit Front
            drawRobotTorsoAndPelvis(pelvis, torsoLeft, torsoTop, torsoW, torsoH, h, outfit, pal, snap, textures, isBack = false, isProfile = isProfile)

            // Front view sitting: legs dangle forward over the widget edge!
            if (!isProfile && snap.seatPinned) {
                drawRobotLegIK(snap.leftLeg, h, outfit, pal, isBack = false, profileDir = 0f)
                drawRobotLegIK(snap.rightLeg, h, outfit, pal, isBack = false, profileDir = 0f)
            }

            // Near limb(s) in front of torso
            if (isLeftProfile) {
                drawRobotLegIK(snap.leftLeg, h, outfit, pal, isBack = false, profileDir = profileDir)
                drawRobotArmIK(snap.leftArm, h, pal, isFrontLayer = true)
            } else if (isRightProfile) {
                drawRobotLegIK(snap.rightLeg, h, outfit, pal, isBack = false, profileDir = profileDir)
                drawRobotArmIK(snap.rightArm, h, pal, isFrontLayer = true)
            } else {
                drawRobotArmIK(snap.leftArm, h, pal, isFrontLayer = true)
                drawRobotArmIK(snap.rightArm, h, pal, isFrontLayer = true)
            }
        }

        // 3. Oversized Rounded Head (4 Views + Knit Texture + Metallic Ear-Caps + Single Anatomical Antenna + Glowing Pink Eyes)
        drawRobotHead(pelvis, h, outfit, pal, snap, textures)
    }

    // 4. Minimal Silent Visual Feedback ONLY for explicit interactive reactions (never adds speech bubbles or clutter!)
    if (snap.angryFactor > 0.35f) {
        val headTopY = pelvis.y - h * 0.70f
        val ox = pelvis.x - h * 0.28f
        val oy = headTopY + sin(snap.clock * 18f) * 2.5f
        val r = h * 0.048f
        val c = Color(0xFFFF3B1D)
        drawArc(c, 0f, 90f, false, Offset(ox - r * 2f, oy - r * 2f), Size(r * 2f, r * 2f), style = Stroke(2.4f, cap = StrokeCap.Round))
        drawArc(c, 90f, 90f, false, Offset(ox, oy - r * 2f), Size(r * 2f, r * 2f), style = Stroke(2.4f, cap = StrokeCap.Round))
        drawArc(c, 180f, 90f, false, Offset(ox, oy), Size(r * 2f, r * 2f), style = Stroke(2.4f, cap = StrokeCap.Round))
        drawArc(c, 270f, 90f, false, Offset(ox - r * 2f, oy), Size(r * 2f, r * 2f), style = Stroke(2.4f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawContactShadows(snap: CompanionFrameSnapshot, h: Float) {
    val soleOff = CompanionRigSpec.SOLE_BELOW_ANKLE_H * h
    fun softShadow(x: Float, y: Float, rx: Float, ry: Float, alpha: Float) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = alpha), Color.Transparent),
                center = Offset(x, y),
                radius = rx.coerceAtLeast(1f)
            ),
            topLeft = Offset(x - rx, y - ry),
            size = Size(rx * 2f, ry * 2f)
        )
    }

    if (snap.seatPinned) {
        softShadow(snap.seatContact.x, snap.seatContact.y + 1f, h * 0.22f, h * 0.032f, 0.26f)
    }
    if (snap.leftLeg.pinned) {
        softShadow(snap.leftLeg.end.x, snap.leftLeg.end.y + soleOff, h * 0.11f, h * 0.025f, 0.26f)
    }
    if (snap.rightLeg.pinned) {
        softShadow(snap.rightLeg.end.x, snap.rightLeg.end.y + soleOff, h * 0.11f, h * 0.025f, 0.26f)
    }
    if (snap.leftArm.pinned) {
        softShadow(snap.leftArm.end.x, snap.leftArm.end.y, h * 0.055f, h * 0.030f, 0.22f)
    }
    if (snap.rightArm.pinned) {
        softShadow(snap.rightArm.end.x, snap.rightArm.end.y, h * 0.055f, h * 0.030f, 0.22f)
    }
}

private fun DrawScope.drawRobotArmIK(
    arm: LimbIKState,
    h: Float,
    pal: RobotOutfitPalette,
    isFrontLayer: Boolean
) {
    val thickness = h * 0.102f
    val outlineCol = Color.Black.copy(alpha = 0.22f)
    val sleeveCol = if (isFrontLayer) pal.sleeveLight else pal.sleeveDark
    val cuffCol = pal.cuffColor

    // Subtle dark contour behind arm so sleeves read crisply outside the torso in FRONT view!
    drawLine(
        color = outlineCol,
        start = Offset(arm.root.x, arm.root.y),
        end = Offset(arm.mid.x, arm.mid.y),
        strokeWidth = thickness + 2.6f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = outlineCol,
        start = Offset(arm.mid.x, arm.mid.y),
        end = Offset(arm.end.x, arm.end.y),
        strokeWidth = thickness * 0.90f + 2.6f,
        cap = StrokeCap.Round
    )

    // Upper Arm (shoulder -> elbow)
    drawLine(
        color = sleeveCol,
        start = Offset(arm.root.x, arm.root.y),
        end = Offset(arm.mid.x, arm.mid.y),
        strokeWidth = thickness,
        cap = StrokeCap.Round
    )
    // Filled inner elbow joint cap so bending never reveals gaps! (Spec Section 3 #1)
    drawCircle(
        color = sleeveCol,
        radius = thickness * 0.48f,
        center = Offset(arm.mid.x, arm.mid.y)
    )
    // Forearm (elbow -> wrist/hand)
    drawLine(
        color = sleeveCol,
        start = Offset(arm.mid.x, arm.mid.y),
        end = Offset(arm.end.x, arm.end.y),
        strokeWidth = thickness * 0.90f,
        cap = StrokeCap.Round
    )
    // Subtle highlight sheen along upper arm
    drawLine(
        color = Color.White.copy(alpha = if (isFrontLayer) 0.18f else 0.08f),
        start = Offset(arm.root.x, arm.root.y - 1f),
        end = Offset(arm.mid.x, arm.mid.y - 1f),
        strokeWidth = thickness * 0.24f,
        cap = StrokeCap.Round
    )
    // Neat dark cuff & articulated matte-charcoal robot hand (tucked cleanly when inPocket!)
    if (!arm.inPocket) {
        drawCircle(
            color = cuffCol,
            radius = thickness * 0.42f,
            center = Offset(
                arm.mid.x + (arm.end.x - arm.mid.x) * 0.80f,
                arm.mid.y + (arm.end.y - arm.mid.y) * 0.80f
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF4C505B), Color(0xFF23262E)),
                center = Offset(arm.end.x - 1.5f, arm.end.y - 1.5f),
                radius = CompanionRigSpec.HAND_RADIUS_H * h * 1.4f
            ),
            radius = CompanionRigSpec.HAND_RADIUS_H * h,
            center = Offset(arm.end.x, arm.end.y)
        )
    }
}

private fun DrawScope.drawRobotLegIK(
    leg: LimbIKState,
    h: Float,
    outfit: CompanionOutfit,
    pal: RobotOutfitPalette,
    isBack: Boolean,
    profileDir: Float
) {
    val thighThick = h * 0.114f
    val shinThick = h * 0.102f
    val soleOff = CompanionRigSpec.SOLE_BELOW_ANKLE_H * h

    // Thigh (hip -> knee)
    drawLine(
        color = pal.pantsMain,
        start = Offset(leg.root.x, leg.root.y),
        end = Offset(leg.mid.x, leg.mid.y),
        strokeWidth = thighThick,
        cap = StrokeCap.Round
    )
    // Filled knee joint cap (zero gap on mantle/crouch!)
    drawCircle(
        color = pal.pantsMain,
        radius = thighThick * 0.48f,
        center = Offset(leg.mid.x, leg.mid.y)
    )
    // Shin (knee -> ankle)
    drawLine(
        color = if (outfit == CompanionOutfit.YELLOW_RAINCOAT) pal.shoeMain else pal.pantsMain,
        start = Offset(leg.mid.x, leg.mid.y),
        end = Offset(leg.end.x, leg.end.y),
        strokeWidth = shinThick,
        cap = StrokeCap.Round
    )

    // Subtle rolled denim cuff (faithful to hoodie photo, compact & neat!)
    if (outfit == CompanionOutfit.NATURAL || outfit == CompanionOutfit.CHIC_HOODIE) {
        val cuffCenter = Offset(
            leg.mid.x + (leg.end.x - leg.mid.x) * 0.74f,
            leg.mid.y + (leg.end.y - leg.mid.y) * 0.74f
        )
        drawRoundRect(
            color = Color(0xFFC5C7C9),
            topLeft = Offset(cuffCenter.x - shinThick * 0.54f, cuffCenter.y - shinThick * 0.22f),
            size = Size(shinThick * 1.08f, shinThick * 0.44f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }

    // Footwear (ALWAYS aligns bottom sole to leg.end.y + soleOff across ALL 4 outfits — Spec Section 3 #3!)
    val shoeH = soleOff * 2.10f
    val shoeW = if (profileDir != 0f) h * 0.21f else h * 0.165f
    val toeShift = profileDir * (shoeW * 0.18f)
    val shoeTop = leg.end.y + soleOff - shoeH
    val shoeLeft = leg.end.x - shoeW * 0.5f + toeShift

    if (isBack) {
        drawRoundRect(
            color = pal.shoeMain,
            topLeft = Offset(shoeLeft, shoeTop),
            size = Size(shoeW, shoeH),
            cornerRadius = CornerRadius(shoeH * 0.42f, shoeH * 0.42f)
        )
        drawRoundRect(
            color = pal.shoeTrim,
            topLeft = Offset(shoeLeft + shoeW * 0.18f, shoeTop + shoeH * 0.26f),
            size = Size(shoeW * 0.64f, shoeH * 0.46f),
            cornerRadius = CornerRadius(shoeH * 0.28f, shoeH * 0.28f)
        )
    } else {
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(pal.shoeMain, pal.shoeShadow)),
            topLeft = Offset(shoeLeft, shoeTop),
            size = Size(shoeW, shoeH),
            cornerRadius = CornerRadius(shoeH * 0.46f, shoeH * 0.46f)
        )
        drawRoundRect(
            color = pal.shoeTrim,
            topLeft = Offset(shoeLeft + shoeW * 0.20f, shoeTop + shoeH * 0.30f),
            size = Size(shoeW * 0.52f, shoeH * 0.36f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawLine(
            color = pal.soleColor,
            start = Offset(shoeLeft + shoeW * 0.08f, leg.end.y + soleOff - 1.5f),
            end = Offset(shoeLeft + shoeW * 0.92f, leg.end.y + soleOff - 1.5f),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawRobotTorsoAndPelvis(
    pelvis: Vec2,
    torsoLeft: Float,
    torsoTop: Float,
    torsoW: Float,
    torsoH: Float,
    h: Float,
    outfit: CompanionOutfit,
    pal: RobotOutfitPalette,
    snap: CompanionFrameSnapshot,
    textures: CompanionTextureCache,
    isBack: Boolean,
    isProfile: Boolean
) {
    val corner = CornerRadius(torsoW * 0.34f, torsoW * 0.34f)

    // Main Sculpted Torso Volume Gradient
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(pal.torsoLight, pal.torsoMain, pal.torsoShadow),
            startY = torsoTop,
            endY = torsoTop + torsoH
        ),
        topLeft = Offset(torsoLeft, torsoTop),
        size = Size(torsoW, torsoH),
        cornerRadius = corner
    )

    // Subtle cached tactile fabric micro-texture (knit weave / wool twill)
    val texPaint = when (outfit) {
        CompanionOutfit.NATURAL, CompanionOutfit.CHIC_HOODIE, CompanionOutfit.STEALTH_HOODIE -> textures.knitPaint
        CompanionOutfit.CLASSIC_SUIT -> textures.woolPaint
        else -> null
    }
    if (texPaint != null) {
        drawContext.canvas.nativeCanvas.drawRoundRect(
            torsoLeft, torsoTop, torsoLeft + torsoW, torsoTop + torsoH,
            corner.x, corner.y, texPaint
        )
    }

    // Crisp clean contour rim
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.16f),
        topLeft = Offset(torsoLeft, torsoTop),
        size = Size(torsoW, torsoH),
        cornerRadius = corner,
        style = Stroke(width = 1.4f)
    )

    if (isBack) {
        drawArc(
            color = Color.Black.copy(alpha = 0.14f),
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(torsoLeft + torsoW * 0.16f, torsoTop + torsoH * 0.04f),
            size = Size(torsoW * 0.68f, torsoH * 0.24f),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round)
        )
        return
    }

    // Clean, uncluttered Front / 3-Quarter outfit details (zero messy dangling overlaps!)
    val cx = pelvis.x + if (isProfile) (if (snap.facingView == FacingView.RIGHT) torsoW * 0.14f else -torsoW * 0.14f) else 0f
    val cordDx = (snap.cordLag.x * 0.45f).coerceIn(-h * 0.025f, h * 0.025f)

    when (outfit) {
        CompanionOutfit.NATURAL, CompanionOutfit.CHIC_HOODIE, CompanionOutfit.STEALTH_HOODIE -> {
            // Subtle ribbed bottom hem
            drawLine(
                color = pal.torsoShadow.copy(alpha = 0.65f),
                start = Offset(torsoLeft + torsoW * 0.14f, torsoTop + torsoH - h * 0.022f),
                end = Offset(torsoLeft + torsoW * 0.86f, torsoTop + torsoH - h * 0.022f),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round
            )
            // Soft minimal kangaroo pocket contour + small blush label (clean, no dark block!)
            if (!isProfile) {
                drawRoundRect(
                    color = pal.torsoShadow.copy(alpha = 0.28f),
                    topLeft = Offset(cx - torsoW * 0.28f, torsoTop + torsoH * 0.50f),
                    size = Size(torsoW * 0.56f, torsoH * 0.30f),
                    cornerRadius = CornerRadius(7f, 7f)
                )
                drawRoundRect(
                    color = pal.accent.copy(alpha = 0.90f),
                    topLeft = Offset(cx - torsoW * 0.10f, torsoTop + torsoH * 0.46f),
                    size = Size(torsoW * 0.20f, h * 0.018f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
            // Delicate, short, tidy drawstrings tucked close to the collar
            val cordLen = h * 0.072f
            drawLine(pal.cordColor, Offset(cx - torsoW * 0.10f, torsoTop + h * 0.025f), Offset(cx - torsoW * 0.11f + cordDx, torsoTop + h * 0.025f + cordLen), strokeWidth = 1.6f, cap = StrokeCap.Round)
            drawLine(pal.cordColor, Offset(cx + torsoW * 0.10f, torsoTop + h * 0.025f), Offset(cx + torsoW * 0.11f + cordDx, torsoTop + h * 0.025f + cordLen * 0.92f), strokeWidth = 1.6f, cap = StrokeCap.Round)
        }

        CompanionOutfit.CLASSIC_SUIT -> {
            // Tailored minimalist charcoal blazer + crisp white V-shirt + sleek pink tie
            val shirt = Path().apply {
                moveTo(cx - torsoW * 0.17f, torsoTop + 2f)
                lineTo(cx + torsoW * 0.17f, torsoTop + 2f)
                lineTo(cx, torsoTop + torsoH * 0.48f)
                close()
            }
            drawPath(shirt, color = Color(0xFFF8F9FC))
            val pinkTie = Path().apply {
                moveTo(cx - torsoW * 0.045f, torsoTop + h * 0.02f)
                lineTo(cx + torsoW * 0.045f, torsoTop + h * 0.02f)
                lineTo(cx + torsoW * 0.055f, torsoTop + torsoH * 0.42f)
                lineTo(cx, torsoTop + torsoH * 0.50f)
                lineTo(cx - torsoW * 0.055f, torsoTop + torsoH * 0.42f)
                close()
            }
            drawPath(pinkTie, color = pal.accent)
            // Subtle pocket square & 1 clean blazer button
            drawLine(pal.accent, Offset(cx + torsoW * 0.14f, torsoTop + torsoH * 0.28f), Offset(cx + torsoW * 0.26f, torsoTop + torsoH * 0.28f), strokeWidth = 2.4f, cap = StrokeCap.Round)
            drawCircle(Color(0xFF6B7280), radius = 1.9f, center = Offset(cx, torsoTop + torsoH * 0.66f))
        }

        CompanionOutfit.WARM_OUTING -> {
            // Clean khaki travel jacket with neat vertical collar seam & compact tidy camera
            drawLine(pal.torsoShadow.copy(alpha = 0.7f), Offset(cx, torsoTop + 2f), Offset(cx, torsoTop + torsoH - 3f), strokeWidth = 1.8f)
            // Subtle backpack shoulder straps aligned neatly along outer chest edges
            drawLine(Color(0xFF6E553D), Offset(torsoLeft + torsoW * 0.18f, torsoTop + 3f), Offset(torsoLeft + torsoW * 0.17f, torsoTop + torsoH * 0.64f), strokeWidth = 2.8f, cap = StrokeCap.Round)
            drawLine(Color(0xFF6E553D), Offset(torsoLeft + torsoW * 0.82f, torsoTop + 3f), Offset(torsoLeft + torsoW * 0.83f, torsoTop + torsoH * 0.64f), strokeWidth = 2.8f, cap = StrokeCap.Round)
            // Compact tidy camera resting neatly on chest (subtle lag, no chaotic straps)
            val camFidget = sin(snap.clock * 12f) * snap.fiddleCamera * 2f
            val camCx = cx + (snap.packLag.x * 0.28f).coerceIn(-4f, 4f) + camFidget
            val camCy = torsoTop + torsoH * 0.50f + (snap.packLag.y * 0.22f).coerceIn(-3f, 3f)
            val camW = h * 0.105f
            val camH = h * 0.068f
            drawRoundRect(Color(0xFF22252C), Offset(camCx - camW * 0.5f, camCy - camH * 0.5f), Size(camW, camH), CornerRadius(4f, 4f))
            drawCircle(Color(0xFF5A6170), radius = camH * 0.34f, center = Offset(camCx, camCy))
            drawCircle(Color(0xFF111318), radius = camH * 0.18f, center = Offset(camCx, camCy))
        }

        CompanionOutfit.YELLOW_RAINCOAT -> {
            // Sleek clean yellow slicker with minimal storm placket & glossy specular sheen
            drawLine(pal.torsoShadow.copy(alpha = 0.75f), Offset(cx, torsoTop + 3f), Offset(cx, torsoTop + torsoH - 3f), strokeWidth = 2.0f)
            drawLine(
                color = Color.White.copy(alpha = 0.42f),
                start = Offset(torsoLeft + torsoW * 0.18f, torsoTop + torsoH * 0.16f),
                end = Offset(torsoLeft + torsoW * 0.18f, torsoTop + torsoH * 0.64f),
                strokeWidth = 2.6f,
                cap = StrokeCap.Round
            )
            listOf(0.28f, 0.52f, 0.76f).forEach { frac ->
                drawCircle(Color(0xFF5E430B), radius = 1.9f, center = Offset(cx + 2.5f, torsoTop + torsoH * frac))
            }
        }

        CompanionOutfit.TECH_SPORT -> {
            drawRect(Color.White.copy(alpha = 0.85f), Offset(torsoLeft + 2f, torsoTop + torsoH * 0.36f), Size(torsoW - 4f, h * 0.032f))
            drawLine(Color(0xFF1F242D), Offset(cx, torsoTop + 2f), Offset(cx, torsoTop + torsoH - 2f), strokeWidth = 2.0f)
        }
    }
}

private fun DrawScope.drawTravelBackpack(
    pelvis: Vec2,
    torsoTop: Float,
    torsoW: Float,
    torsoH: Float,
    h: Float,
    packLag: Vec2,
    sideOffset: Float,
    isBackView: Boolean
) {
    val pw = if (isBackView) torsoW * 0.88f else torsoW * 0.58f
    val ph = torsoH * 0.92f
    val px = pelvis.x + sideOffset + packLag.x - pw * 0.5f
    val py = torsoTop + h * 0.02f + packLag.y
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF9C7B58), Color(0xFF775A3C))),
        topLeft = Offset(px, py),
        size = Size(pw, ph),
        cornerRadius = CornerRadius(10f, 10f)
    )
    drawRoundRect(
        color = Color(0xFF5A422B),
        topLeft = Offset(px + pw * 0.14f, py + ph * 0.48f),
        size = Size(pw * 0.72f, ph * 0.36f),
        cornerRadius = CornerRadius(6f, 6f)
    )
}

private fun DrawScope.drawRobotHead(
    pelvis: Vec2,
    h: Float,
    outfit: CompanionOutfit,
    pal: RobotOutfitPalette,
    snap: CompanionFrameSnapshot,
    textures: CompanionTextureCache
) {
    val headW = CompanionRigSpec.HEAD_WIDTH_H * h
    val headH = CompanionRigSpec.HEAD_HEIGHT_H * h
    val headCx = pelvis.x
    val headCy = pelvis.y - CompanionRigSpec.HEAD_CENTER_ABOVE_PELVIS_H * h

    val isBack = snap.facingView == FacingView.BACK
    val isLeft = snap.facingView == FacingView.LEFT
    val isRight = snap.facingView == FacingView.RIGHT

    val headTilt = snap.headPitchDeg * (if (isLeft) -0.45f else if (isRight) 0.45f else 0.12f) +
        (snap.headYawDeg * 0.22f) +
        (if (snap.shyFactor > 0.2f) -8f * snap.shyFactor else 0f)

    rotate(degrees = headTilt, pivot = Offset(headCx, headCy + headH * 0.36f)) {
        // 1. Single Thin Dark Antenna on the SAME anatomical side (viewer RIGHT in FRONT, viewer LEFT in BACK — Spec Section 3!)
        val antSide = when (snap.facingView) {
            FacingView.FRONT -> +1f
            FacingView.BACK -> -1f
            FacingView.RIGHT -> -0.15f
            FacingView.LEFT -> +0.15f
        }
        val antBase = Offset(headCx + antSide * CompanionRigSpec.ANTENNA_BASE_X_H * h, headCy - headH * 0.36f)
        val antTip = Offset(
            antBase.x + antSide * h * 0.03f + snap.antennaLag.x,
            antBase.y - CompanionRigSpec.ANTENNA_LENGTH_H * h + snap.antennaLag.y
        )
        drawLine(Color(0xFF2F333C), antBase, antTip, strokeWidth = 2.0f, cap = StrokeCap.Round)
        drawCircle(Color(0xFF4B505B), radius = 2.4f, center = antTip)

        // 2. Side Ear-Caps (drawn behind hood in FRONT/BACK views; drawn prominently ON TOP in LEFT/RIGHT profile!)
        if (!isLeft && !isRight) {
            listOf(-1f, 1f).forEach { side ->
                val earX = headCx + side * headW * 0.48f
                val earY = headCy + headH * 0.02f
                drawOval(
                    brush = Brush.verticalGradient(listOf(Color(0xFF4E5360), Color(0xFF191C22))),
                    topLeft = Offset(earX - h * 0.055f, earY - h * 0.088f),
                    size = Size(h * 0.110f, h * 0.176f)
                )
                drawOval(
                    color = Color(0xFF9EA5B5).copy(alpha = 0.55f),
                    topLeft = Offset(earX - h * 0.030f, earY - h * 0.052f),
                    size = Size(h * 0.060f, h * 0.104f),
                    style = Stroke(width = 1.6f)
                )
            }
        }

        // 3. Outer Hood Shell (Heather Knit for Hoodie/Suit/Travel; Glossy Yellow for Raincoat!)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(pal.hoodLight, pal.hoodMain, pal.hoodShadow),
                center = Offset(headCx - headW * 0.15f, headCy - headH * 0.22f),
                radius = headW * 0.74f
            ),
            topLeft = Offset(headCx - headW * 0.5f, headCy - headH * 0.5f),
            size = Size(headW, headH)
        )
        if (outfit != CompanionOutfit.YELLOW_RAINCOAT) {
            drawContext.canvas.nativeCanvas.drawOval(
                headCx - headW * 0.5f, headCy - headH * 0.5f,
                headCx + headW * 0.5f, headCy + headH * 0.5f,
                textures.knitPaint
            )
        } else {
            // Glossy raincoat hood specular gleam
            drawArc(
                color = Color.White.copy(alpha = 0.42f),
                startAngle = 205f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(headCx - headW * 0.42f, headCy - headH * 0.42f),
                size = Size(headW * 0.84f, headH * 0.55f),
                style = Stroke(width = 3.2f, cap = StrokeCap.Round)
            )
        }
        drawOval(
            color = Color.Black.copy(alpha = 0.16f),
            topLeft = Offset(headCx - headW * 0.5f, headCy - headH * 0.5f),
            size = Size(headW, headH),
            style = Stroke(width = 1.6f)
        )

        // 4. Faceplate & Glowing Pink Eyes (STRICTLY NO EYES IN BACK VIEW, NO MOUTH, NO EYEBROWS!)
        if (!isBack) {
            val profileShift = when (snap.facingView) {
                FacingView.LEFT -> -headW * 0.30f
                FacingView.RIGHT -> headW * 0.30f
                else -> (snap.headYawDeg / 90f).coerceIn(-0.18f, 0.18f) * headW
            }
            val visorW = if (isLeft || isRight) headW * 0.40f else headW * 0.78f
            val visorH = headH * 0.68f
            val visorLeft = headCx + profileShift - visorW * 0.5f
            val visorTop = headCy - visorH * 0.44f

            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF393E4A), Color(0xFF16181F), Color(0xFF0A0B0E)),
                    center = Offset(headCx + profileShift - visorW * 0.15f, visorTop + visorH * 0.24f),
                    radius = visorW * 0.90f
                ),
                topLeft = Offset(visorLeft, visorTop),
                size = Size(visorW, visorH),
                cornerRadius = CornerRadius(visorW * 0.44f, visorH * 0.46f)
            )
            // Glass rim highlight
            drawArc(
                color = Color.White.copy(alpha = 0.24f),
                startAngle = 210f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(visorLeft + visorW * 0.08f, visorTop + visorH * 0.06f),
                size = Size(visorW * 0.84f, visorH * 0.46f),
                style = Stroke(width = 2.2f, cap = StrokeCap.Round)
            )

            // Gaze offset toward snap.gazeTarget!
            val gazeX = (snap.headYawDeg / 35f).coerceIn(-1f, 1f) * visorW * 0.08f
            val gazeY = (snap.headPitchDeg / 25f).coerceIn(-1f, 1f) * visorH * 0.10f
            val eyeCy = visorTop + visorH * 0.52f + gazeY
            val eyeW = headW * 0.19f
            val eyeH = (headH * 0.135f * snap.eyeOpenness).coerceAtLeast(2.2f)

            val glowCol = if (snap.angryFactor > 0.35f) Color(0xFFFF3B1D) else Color(0xFFFFA59E)
            val coreCol = if (snap.angryFactor > 0.35f) Color(0xFFFFD0C5) else Color(0xFFFFF2F0)

            val eyeOffsets = when (snap.facingView) {
                FacingView.LEFT -> listOf(visorLeft + visorW * 0.34f)
                FacingView.RIGHT -> listOf(visorLeft + visorW * 0.66f)
                else -> listOf(headCx + profileShift - visorW * 0.24f + gazeX, headCx + profileShift + visorW * 0.24f + gazeX)
            }

            eyeOffsets.forEach { ex ->
                // Soft coral-pink LED bloom
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(glowCol.copy(alpha = 0.65f + snap.eyeGlowBoost * 0.2f), Color.Transparent),
                        center = Offset(ex, eyeCy),
                        radius = eyeW * 0.95f
                    ),
                    topLeft = Offset(ex - eyeW * 0.9f, eyeCy - eyeH * 1.4f),
                    size = Size(eyeW * 1.8f, eyeH * 2.8f)
                )
                drawOval(glowCol, Offset(ex - eyeW * 0.5f, eyeCy - eyeH * 0.5f), Size(eyeW, eyeH))
                drawOval(coreCol, Offset(ex - eyeW * 0.34f, eyeCy - eyeH * 0.32f), Size(eyeW * 0.68f, eyeH * 0.64f))
                // Fine horizontal LED scanlines (signature texture from original photo!)
                if (eyeH > 5f) {
                    for (row in -1..1) {
                        val sy = eyeCy + row * (eyeH * 0.26f)
                        drawLine(Color(0xFF16181F).copy(alpha = 0.24f), Offset(ex - eyeW * 0.5f, sy), Offset(ex + eyeW * 0.5f, sy), strokeWidth = 0.9f)
                    }
                }
            }
        }

        // 5. Prominent Centered Side Headphone Ear-Cap in LEFT / RIGHT Profile (Row 1 Col 2 & Col 4!)
        if (isLeft || isRight) {
            val earCx = headCx + (if (isLeft) headW * 0.06f else -headW * 0.06f)
            val earCy = headCy + headH * 0.02f
            val r = h * 0.095f
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFF5A606E), Color(0xFF21242C), Color(0xFF111318)), center = Offset(earCx - 2f, earCy - 2f), radius = r * 1.2f),
                radius = r,
                center = Offset(earCx, earCy)
            )
            drawCircle(Color(0xFF9EA5B5).copy(alpha = 0.65f), radius = r * 0.62f, center = Offset(earCx, earCy), style = Stroke(width = 2.0f))
            drawCircle(Color(0xFF14161C), radius = r * 0.30f, center = Offset(earCx, earCy))
        }
    }
}

private data class RobotOutfitPalette(
    val hoodLight: Color,
    val hoodMain: Color,
    val hoodShadow: Color,
    val torsoLight: Color,
    val torsoMain: Color,
    val torsoShadow: Color,
    val sleeveLight: Color,
    val sleeveDark: Color,
    val cuffColor: Color,
    val pantsMain: Color,
    val shoeMain: Color,
    val shoeShadow: Color,
    val shoeTrim: Color,
    val soleColor: Color,
    val accent: Color,
    val cordColor: Color
)

private fun robotOutfitPalette(outfit: CompanionOutfit): RobotOutfitPalette = when (outfit) {
    CompanionOutfit.NATURAL, CompanionOutfit.CHIC_HOODIE -> RobotOutfitPalette(
        hoodLight = Color(0xFFE2E0DC),
        hoodMain = Color(0xFFC8C6C2),
        hoodShadow = Color(0xFFA2A09B),
        torsoLight = Color(0xFFDFDDD9),
        torsoMain = Color(0xFFC5C3BF),
        torsoShadow = Color(0xFFA09E9A),
        sleeveLight = Color(0xFFD1CFCC),
        sleeveDark = Color(0xFFB1AFAB),
        cuffColor = Color(0xFF9E9C98),
        pantsMain = Color(0xFF393E47),
        shoeMain = Color(0xFFF9F9F9),
        shoeShadow = Color(0xFFE3E4E8),
        shoeTrim = Color(0xFFEAB3A3),
        soleColor = Color(0xFFD5D7DC),
        accent = Color(0xFFE5B1A1),
        cordColor = Color(0xFF9F9D99)
    )
    CompanionOutfit.CLASSIC_SUIT -> RobotOutfitPalette(
        // Row 4 Col 2: Signature grey knit hood + charcoal tailored suit + pink tie + black dress shoes!
        hoodLight = Color(0xFFE2E0DC),
        hoodMain = Color(0xFFC8C6C2),
        hoodShadow = Color(0xFFA2A09B),
        torsoLight = Color(0xFF424652),
        torsoMain = Color(0xFF2D313B),
        torsoShadow = Color(0xFF1C1F26),
        sleeveLight = Color(0xFF373B46),
        sleeveDark = Color(0xFF23262E),
        cuffColor = Color(0xFF1F222A),
        pantsMain = Color(0xFF282B34),
        shoeMain = Color(0xFF2A2A2E),
        shoeShadow = Color(0xFF121316),
        shoeTrim = Color(0xFF3D3F47),
        soleColor = Color(0xFF0E0F12),
        accent = Color(0xFFF09FA8), // Soft pink tie & pocket square!
        cordColor = Color(0xFFF09FA8)
    )
    CompanionOutfit.WARM_OUTING -> RobotOutfitPalette(
        // Row 4 Col 3: Grey knit hood + khaki field jacket + olive cargo pants + brown hiking boots!
        hoodLight = Color(0xFFE2E0DC),
        hoodMain = Color(0xFFC8C6C2),
        hoodShadow = Color(0xFFA2A09B),
        torsoLight = Color(0xFFC9B08A),
        torsoMain = Color(0xFFA88E68),
        torsoShadow = Color(0xFF836C4B),
        sleeveLight = Color(0xFFB59B74),
        sleeveDark = Color(0xFF8F7754),
        cuffColor = Color(0xFF6B583E),
        pantsMain = Color(0xFF5B6148),
        shoeMain = Color(0xFF7B573C),
        shoeShadow = Color(0xFF4F3623),
        shoeTrim = Color(0xFF9B7555),
        soleColor = Color(0xFF2E2219),
        accent = Color(0xFF6E553D),
        cordColor = Color(0xFF6E553D)
    )
    CompanionOutfit.YELLOW_RAINCOAT -> RobotOutfitPalette(
        // Row 4 Col 4: Vibrant yellow glossy waterproof raincoat + dark charcoal rubber rain boots!
        hoodLight = Color(0xFFFFDC4A),
        hoodMain = Color(0xFFF2B918),
        hoodShadow = Color(0xFFC98F06),
        torsoLight = Color(0xFFFFD83D),
        torsoMain = Color(0xFFF0B614),
        torsoShadow = Color(0xFFC78D05),
        sleeveLight = Color(0xFFF7C324),
        sleeveDark = Color(0xFFD49A0A),
        cuffColor = Color(0xFFC28A05),
        pantsMain = Color(0xFF363A42),
        shoeMain = Color(0xFF3B3F47),
        shoeShadow = Color(0xFF21242A),
        shoeTrim = Color(0xFF4F545F),
        soleColor = Color(0xFF181A1F),
        accent = Color(0xFF543C0A),
        cordColor = Color(0xFFC78D05)
    )
    CompanionOutfit.STEALTH_HOODIE -> RobotOutfitPalette(
        hoodLight = Color(0xFF3E4350),
        hoodMain = Color(0xFF23262F),
        hoodShadow = Color(0xFF14161C),
        torsoLight = Color(0xFF343844),
        torsoMain = Color(0xFF20232B),
        torsoShadow = Color(0xFF14161C),
        sleeveLight = Color(0xFF2B2F3A),
        sleeveDark = Color(0xFF181A22),
        cuffColor = Color(0xFF14161C),
        pantsMain = Color(0xFF191C22),
        shoeMain = Color(0xFF1F222A),
        shoeShadow = Color(0xFF111318),
        shoeTrim = Color(0xFFFF3B1D),
        soleColor = Color(0xFF0D0E12),
        accent = Color(0xFFFF3B1D),
        cordColor = Color(0xFFFF3B1D)
    )
    CompanionOutfit.TECH_SPORT -> RobotOutfitPalette(
        hoodLight = Color(0xFFEEF1F4),
        hoodMain = Color(0xFFD4D9DF),
        hoodShadow = Color(0xFFB0B7C2),
        torsoLight = Color(0xFF6E8168),
        torsoMain = Color(0xFF53644E),
        torsoShadow = Color(0xFF3D4B39),
        sleeveLight = Color(0xFF5E7058),
        sleeveDark = Color(0xFF42513E),
        cuffColor = Color(0xFF2F3A2C),
        pantsMain = Color(0xFF252C38),
        shoeMain = Color(0xFFF7F8FA),
        shoeShadow = Color(0xFFDDE1E8),
        shoeTrim = Color(0xFFFF4D2E),
        soleColor = Color(0xFFCFD4DE),
        accent = Color(0xFFFF4D2E),
        cordColor = Color(0xFFFFFFFF)
    )
}
