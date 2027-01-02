package com.personal.foldbento.companion

import android.content.Intent
import android.net.Uri
import android.view.ViewConfiguration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.personal.foldbento.model.CompanionCharacter
import com.personal.foldbento.model.CompanionOutfit
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.voice.VoiceGroundingInfo
import com.personal.foldbento.voice.VoiceSessionState
import com.personal.foldbento.voice.VoiceUiSnapshot
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private data class DebugTapTelemetry(
    val worldX: Float,
    val worldY: Float,
    val result: String,
    val characterId: String,
    val timestampMs: Long
)

private data class RobotHitLayout(
    val outerRect: WorldRect,
    val headRect: WorldRect,
    val torsoRect: WorldRect,
    val combinedRect: WorldRect
)

private fun computeRobotHitLayout(snap: CompanionFrameSnapshot, minTapTargetPx: Float): RobotHitLayout {
    val h = snap.heightPx
    val cx = snap.pelvis.x
    val headCy = snap.pelvis.y - CompanionRigSpec.HEAD_CENTER_ABOVE_PELVIS_H * h
    val headW = CompanionRigSpec.HEAD_WIDTH_H * h * 1.12f
    val headH = CompanionRigSpec.HEAD_HEIGHT_H * h * 1.14f
    val headRect = WorldRect(
        left = cx - headW * 0.5f,
        top = headCy - headH * 0.55f,
        right = cx + headW * 0.5f,
        bottom = headCy + headH * 0.48f
    )
    val torsoW = CompanionRigSpec.TORSO_WIDTH_H * h * 1.48f
    val torsoTop = snap.pelvis.y - CompanionRigSpec.TORSO_HEIGHT_H * h * 1.05f
    val torsoBottom = snap.pelvis.y + CompanionRigSpec.PELVIS_FROM_SOLE_H * h * 0.92f
    val torsoRect = WorldRect(
        left = cx - torsoW * 0.5f,
        top = torsoTop,
        right = cx + torsoW * 0.5f,
        bottom = torsoBottom
    )
    var left = minOf(headRect.left, torsoRect.left)
    var top = minOf(headRect.top, torsoRect.top)
    var right = maxOf(headRect.right, torsoRect.right)
    var bottom = maxOf(headRect.bottom, torsoRect.bottom)
    if (right - left < minTapTargetPx) {
        val pad = (minTapTargetPx - (right - left)) * 0.5f
        left -= pad; right += pad
    }
    if (bottom - top < minTapTargetPx) {
        val pad = (minTapTargetPx - (bottom - top)) * 0.5f
        top -= pad; bottom += pad
    }
    val outer = WorldRect(
        left = cx - h * 0.36f,
        top = snap.pelvis.y - h * 0.78f,
        right = cx + h * 0.36f,
        bottom = snap.pelvis.y + CompanionRigSpec.PELVIS_FROM_SOLE_H * h
    )
    return RobotHitLayout(outer, headRect, torsoRect, WorldRect(left, top, right, bottom))
}

internal data class VoiceBubblePlacement(
    val leftPx: Float,
    val topPx: Float
)

private fun rectOverlapArea(a: WorldRect, b: WorldRect): Float {
    val ox = (minOf(a.right, b.right) - maxOf(a.left, b.left)).coerceAtLeast(0f)
    val oy = (minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)).coerceAtLeast(0f)
    return ox * oy
}

/**
 * Computes a dialogue bubble (leftPx, topPx) that NEVER overlaps the speaking character
 * and avoids other active characters while staying strictly inside the visible screen bounds.
 */
internal fun computeNonOverlappingVoiceBubblePlacement(
    speakerRect: WorldRect,
    allCharacterRects: List<WorldRect>,
    bubbleWidthPx: Float,
    bubbleHeightPx: Float,
    safeLeftPx: Float,
    safeRightPx: Float,
    minTopY: Float,
    maxBottomY: Float,
    marginPx: Float,
    clearancePx: Float
): VoiceBubblePlacement {
    val usableLeft = safeLeftPx + marginPx
    val usableRight = (safeRightPx - bubbleWidthPx - marginPx).coerceAtLeast(usableLeft)
    val usableTop = minTopY
    val usableBottom = (maxBottomY - bubbleHeightPx).coerceAtLeast(usableTop)
    val screenMidX = (safeLeftPx + safeRightPx) * 0.5f

    val centeredX = (speakerRect.centerX - bubbleWidthPx * 0.5f).coerceIn(usableLeft, usableRight)
    val farOppositeX = if (speakerRect.centerX >= screenMidX) usableLeft else usableRight
    val leftOfSpeakerX = speakerRect.left - clearancePx - bubbleWidthPx
    val rightOfSpeakerX = speakerRect.right + clearancePx

    val candidates = mutableListOf<Pair<Float, Float>>()

    // 1. Directly above the speaking character with guaranteed clearance
    val aboveY = speakerRect.top - clearancePx - bubbleHeightPx
    if (aboveY >= usableTop) {
        candidates += centeredX to aboveY.coerceAtMost(usableBottom)
        candidates += farOppositeX to aboveY.coerceAtMost(usableBottom)
    }

    // 2. Directly below the speaking character with guaranteed clearance
    val belowY = speakerRect.bottom + clearancePx
    if (belowY <= usableBottom) {
        candidates += centeredX to belowY.coerceAtLeast(usableTop)
        candidates += farOppositeX to belowY.coerceAtLeast(usableTop)
    }

    // 3. Opposite vertical screen edge (top if speaker is lower, bottom if speaker is higher)
    val speakerInLowerHalf = speakerRect.centerY >= (usableTop + maxBottomY) * 0.5f
    if (speakerInLowerHalf) {
        candidates += centeredX to usableTop
        candidates += farOppositeX to usableTop
        candidates += centeredX to usableBottom
        candidates += farOppositeX to usableBottom
    } else {
        candidates += centeredX to usableBottom
        candidates += farOppositeX to usableBottom
        candidates += centeredX to usableTop
        candidates += farOppositeX to usableTop
    }

    // 4. Side-by-side placement (useful on wide unfolded Fold8 screen)
    val sideY = speakerRect.top.coerceIn(usableTop, usableBottom)
    if (leftOfSpeakerX >= usableLeft) {
        candidates += leftOfSpeakerX to sideY
    }
    if (rightOfSpeakerX <= usableRight) {
        candidates += rightOfSpeakerX to sideY
    }

    val paddedSpeaker = WorldRect(
        left = speakerRect.left - clearancePx * 0.5f,
        top = speakerRect.top - clearancePx * 0.5f,
        right = speakerRect.right + clearancePx * 0.5f,
        bottom = speakerRect.bottom + clearancePx * 0.5f
    )

    var bestLeft = centeredX
    var bestTop = usableTop
    var bestScore = Float.POSITIVE_INFINITY

    for ((cx, cy) in candidates) {
        val bx = cx.coerceIn(usableLeft, usableRight)
        val by = cy.coerceIn(usableTop, usableBottom)
        val bubbleRect = WorldRect(bx, by, bx + bubbleWidthPx, by + bubbleHeightPx)

        val directSpeakerOverlap = rectOverlapArea(bubbleRect, speakerRect)
        val paddedSpeakerOverlap = rectOverlapArea(bubbleRect, paddedSpeaker)
        val otherCharsOverlap = allCharacterRects.sumOf { rect ->
            rectOverlapArea(bubbleRect, rect).toDouble()
        }.toFloat()

        // Zero overlap with speaker + all other characters wins immediately in preference order!
        if (directSpeakerOverlap <= 0.1f && paddedSpeakerOverlap <= 0.1f && otherCharsOverlap <= 0.1f) {
            return VoiceBubblePlacement(bx, by)
        }

        val score = directSpeakerOverlap * 1000f + paddedSpeakerOverlap * 100f + otherCharsOverlap * 10f +
            abs(bx - centeredX) * 0.05f
        if (score < bestScore) {
            bestScore = score
            bestLeft = bx
            bestTop = by
        }
    }

    return VoiceBubblePlacement(bestLeft, bestTop)
}

/**
 * Companion Overlay integrated inside the launcher's home root Box.
 * - Powers BAUMAN_BOT via CompanionEngine + drawArticulatedRobot (2-bone bipedal IK)
 * - Powers CAT_BLACK / CAT_KOSHORT / CAT_CHEESE via CatCompanionEngine + real transparent PNG sprites (`CatSpriteAtlas`)
 * - Universal single-tap local reaction on ALL 4 characters regardless of Voice AI ON/OFF (0 mic/network calls!)
 * - Tight head+torso hitbox strictly aligned to the LAST DRAWN FRAME (never intercepts outside taps/swipes/scrolls!)
 */
@Composable
fun LauncherCompanionLayer(
    enabled: Boolean,
    interactive: Boolean,
    character: CompanionCharacter,
    activeCharacters: List<CompanionCharacter> = listOf(character),
    outfit: CompanionOutfit,
    heightDp: Float,
    catHeightDp: Float = 68f,
    customName: String = "",
    activityLevel: Float,
    reducedMotion: Boolean,
    debugOverlay: Boolean,
    excludedBlockIds: Set<String>,
    occludableBlockIds: Set<String> = emptySet(),
    foldMode: FoldMode,
    activeTabId: String,
    isEditing: Boolean,
    isPageScrolling: Boolean,
    cardCornerRadiusDp: Float,
    statusBarTopPx: Float,
    dockTopOffsetDp: Float,
    measuredDockTopYPx: Float? = null,
    widgetBoundsByTab: Map<String, Map<String, Rect>>,
    passivePointerEvent: Pair<Offset, Boolean>?,
    demoTriggerNonce: Int,
    voiceUi: VoiceUiSnapshot = VoiceUiSnapshot(),
    voiceDoubleTapEnabled: Boolean = false,
    onVoiceDoubleTap: () -> Unit = {},
    onVoiceDoubleTapFor: ((CompanionCharacter) -> Unit)? = null,
    onVoiceToggleMute: () -> Unit = {},
    onVoiceStop: () -> Unit = {},
    onApproveCalendarMutation: () -> Unit = {},
    onRejectCalendarMutation: () -> Unit = {},
    onDismissNearbyPlacesPopup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val knitTextures = rememberCompanionTextureCache()
    val catAtlas = rememberCatSpriteAtlas()
    val robotAtlas = rememberRobotSpriteAtlas()

    val roster = remember(activeCharacters, character) {
        activeCharacters.distinct().ifEmpty { listOf(character) }
    }
    val hasRobot = CompanionCharacter.BAUMAN_BOT in roster
    val activeCats = remember(roster) { roster.filter { it.isCat } }
    val hasSamurai = CompanionCharacter.SAMURAI in roster
    val samurai = remember { SamuraiEngine() }
    var samuraiFrame by remember { mutableStateOf(samurai.frame()) }
    val samuraiPictures = rememberSamuraiPictures(wanted = hasSamurai)
    val primaryChar = remember(roster, character) {
        if (character in roster) character else roster.first()
    }

    val robotEngine = remember { CompanionEngine(initialSeed = 20261229L) }
    val catEngines = remember {
        mapOf(
            CompanionCharacter.CAT_BLACK to CatCompanionEngine(initialBreed = CompanionCharacter.CAT_BLACK, initialSeed = 30371229L),
            CompanionCharacter.CAT_KOSHORT to CatCompanionEngine(initialBreed = CompanionCharacter.CAT_KOSHORT, initialSeed = 40491229L),
            CompanionCharacter.CAT_CHEESE to CatCompanionEngine(initialBreed = CompanionCharacter.CAT_CHEESE, initialSeed = 50511229L)
        )
    }

    var robotSnap by remember { mutableStateOf(robotEngine.snapshot()) }
    var catBlackSnap by remember { mutableStateOf(catEngines.getValue(CompanionCharacter.CAT_BLACK).snapshot()) }
    var catKoshortSnap by remember { mutableStateOf(catEngines.getValue(CompanionCharacter.CAT_KOSHORT).snapshot()) }
    var catCheeseSnap by remember { mutableStateOf(catEngines.getValue(CompanionCharacter.CAT_CHEESE).snapshot()) }

    fun getCatSnap(ch: CompanionCharacter): CatFrameSnapshot = when (ch) {
        CompanionCharacter.CAT_BLACK -> catBlackSnap
        CompanionCharacter.CAT_KOSHORT -> catKoshortSnap
        else -> catCheeseSnap
    }

    fun setCatSnap(ch: CompanionCharacter, snap: CatFrameSnapshot) {
        when (ch) {
            CompanionCharacter.CAT_BLACK -> catBlackSnap = snap
            CompanionCharacter.CAT_KOSHORT -> catKoshortSnap = snap
            else -> catCheeseSnap = snap
        }
    }

    var activeVoiceCharacter by remember { mutableStateOf(primaryChar) }
    LaunchedEffect(roster, primaryChar) {
        if (activeVoiceCharacter !in roster) {
            activeVoiceCharacter = primaryChar
        }
    }

    var debugSeed by remember { mutableLongStateOf(20261229L) }
    var pendingRobotForce by remember { mutableStateOf<CompanionBehaviorState?>(null) }
    var pendingCatForce by remember { mutableStateOf<CatBehaviorState?>(null) }
    var internalDemoTick by remember { mutableIntStateOf(0) }
    var debugTapTelemetry by remember { mutableStateOf<DebugTapTelemetry?>(null) }
    var groundingExpanded by remember { mutableStateOf(false) }
    var measuredBubbleSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(roster) {
        debugTapTelemetry = null
    }

    LaunchedEffect(voiceUi.grounding) {
        if (voiceUi.grounding == null) groundingExpanded = false
    }

    val levelFlow = com.personal.foldbento.voice.LocalVoiceLevel.current
    val voiceLevel = levelFlow.collectAsState()
    LaunchedEffect(voiceUi.sessionState, levelFlow, activeVoiceCharacter, roster) {
        val speaker = activeVoiceCharacter
        samurai.setTalking(if (speaker == CompanionCharacter.SAMURAI) voiceUi.sessionState else VoiceSessionState.IDLE)
        levelFlow.collect { level ->
            robotEngine.setVoiceReaction(
                if (speaker == CompanionCharacter.BAUMAN_BOT) voiceUi.sessionState else VoiceSessionState.IDLE,
                if (speaker == CompanionCharacter.BAUMAN_BOT) level else 0f
            )
            catEngines.forEach { (breed, eng) ->
                eng.setVoiceReaction(
                    if (speaker == breed) voiceUi.sessionState else VoiceSessionState.IDLE,
                    if (speaker == breed) level else 0f
                )
            }
        }
    }

    val shouldPause = isEditing || isPageScrolling
    val layerAlpha by animateFloatAsState(
        targetValue = if (shouldPause) 0f else 1f,
        label = "companion-hide"
    )

    val latestRoster by rememberUpdatedState(roster)
    val latestHasRobot by rememberUpdatedState(hasRobot)
    val latestActiveCats by rememberUpdatedState(activeCats)
    val latestOutfit by rememberUpdatedState(outfit)
    val latestActiveTabId by rememberUpdatedState(activeTabId)
    val latestBoundsByTab by rememberUpdatedState(widgetBoundsByTab)
    val latestExcluded by rememberUpdatedState(excludedBlockIds)
    val latestOccludable by rememberUpdatedState(occludableBlockIds)
    val latestFoldMode by rememberUpdatedState(foldMode)
    val latestShouldPause by rememberUpdatedState(shouldPause)
    val latestInteractive by rememberUpdatedState(interactive)
    val latestVoiceDoubleTapEnabled by rememberUpdatedState(voiceDoubleTapEnabled)
    val latestOnVoiceDoubleTap by rememberUpdatedState(onVoiceDoubleTap)
    val latestOnVoiceDoubleTapFor by rememberUpdatedState(onVoiceDoubleTapFor)
    val latestRobotTuning by rememberUpdatedState(
        CompanionTuning(
            heightDp = heightDp,
            activityLevel = activityLevel,
            reducedMotion = reducedMotion
        )
    )
    val latestCatTuning by rememberUpdatedState(
        CatTuning(
            heightDp = catHeightDp,
            activityLevel = activityLevel,
            reducedMotion = reducedMotion
        )
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(100f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(100f)
        val densityPx = density.density
        val cornerPx = with(density) { cardCornerRadiusDp.dp.toPx() }
        val minTapTargetPx = with(density) { 44.dp.toPx() }
        val doubleTapTimeoutMs = remember { ViewConfiguration.getDoubleTapTimeout().toLong().coerceIn(260L, 420L) }
        val touchSlopPx = remember(context) { ViewConfiguration.get(context).scaledTouchSlop.toFloat().coerceAtLeast(14f) }

        val floorYPx = measuredDockTopYPx?.takeIf { it > heightPx * 0.42f && it <= heightPx }
            ?: (heightPx - with(density) { dockTopOffsetDp.dp.toPx() }).coerceAtLeast(heightPx * 0.4f)
        val safeRightPx = if (latestFoldMode == FoldMode.MAIN) {
            (widthPx - with(density) { 74.dp.toPx() }).coerceAtLeast(widthPx * 0.6f)
        } else {
            widthPx
        }

        fun buildStage(): CompanionStage {
            val rawMap = latestBoundsByTab[latestActiveTabId].orEmpty()
            val surfaces = rawMap.entries.mapNotNull { (id, r) ->
                if (r.width <= 1f || r.height <= 1f) null
                else WidgetSurface(
                    id = id,
                    rect = WorldRect(r.left, r.top, r.right, r.bottom),
                    cornerRadiusPx = cornerPx,
                    excluded = id in latestExcluded,
                    avoidPerchOcclusion = id in latestOccludable
                )
            }
            val hinge = if (latestFoldMode == FoldMode.MAIN) {
                val mid = widthPx * 0.5f
                val half = with(density) { 10.dp.toPx() }
                WorldRect(mid - half, 0f, mid + half, heightPx)
            } else null

            return CompanionStage(
                widthPx = widthPx,
                heightPx = heightPx,
                density = densityPx,
                safeTopPx = statusBarTopPx.coerceAtLeast(with(density) { 28.dp.toPx() }),
                floorYPx = floorYPx,
                safeLeftPx = 0f,
                safeRightPx = safeRightPx,
                hingeBand = hinge,
                widgets = surfaces
            )
        }

        // Passive pointer observation (all active companions glance naturally; never blocks taps!)
        LaunchedEffect(passivePointerEvent) {
            val ev = passivePointerEvent ?: return@LaunchedEffect
            if (!latestShouldPause) {
                val st = buildStage()
                if (latestHasRobot) {
                    robotEngine.onPassivePointerEvent(Vec2(ev.first.x, ev.first.y), ev.second, st, latestRobotTuning)
                }
                latestActiveCats.forEach { breed ->
                    catEngines[breed]?.onPassivePointerEvent(Vec2(ev.first.x, ev.first.y), st, latestCatTuning)
                }
            }
        }

        // Trigger 20-second Demo Sequence on all active companions
        LaunchedEffect(demoTriggerNonce, internalDemoTick) {
            if (demoTriggerNonce > 0 || internalDemoTick > 0) {
                val st = buildStage()
                if (latestHasRobot) {
                    robotEngine.startDemo(st, latestRobotTuning, demoSeed = debugSeed)
                    robotSnap = robotEngine.snapshot()
                }
                if (hasSamurai) { samurai.demo(st, latestRobotTuning); samuraiFrame = samurai.frame() }
                latestActiveCats.forEachIndexed { idx, breed ->
                    val eng = catEngines[breed] ?: return@forEachIndexed
                    eng.startDemo(st, latestCatTuning, demoSeed = debugSeed + (idx + 1) * 31L)
                    setCatSnap(breed, eng.snapshot())
                }
            }
        }

        // Debug forced states
        LaunchedEffect(pendingRobotForce) {
            val forced = pendingRobotForce ?: return@LaunchedEffect
            robotEngine.forceBehavior(forced, buildStage(), latestRobotTuning)
            robotSnap = robotEngine.snapshot()
            pendingRobotForce = null
        }
        LaunchedEffect(pendingCatForce) {
            val forced = pendingCatForce ?: return@LaunchedEffect
            val st = buildStage()
            latestActiveCats.forEach { breed ->
                val eng = catEngines[breed] ?: return@forEach
                eng.forceBehavior(forced, st, latestCatTuning)
                setCatSnap(breed, eng.snapshot())
            }
            pendingCatForce = null
        }

        // Safe layout sync on tab / fold / size / roster change
        LaunchedEffect(activeTabId, foldMode, widthPx, heightPx, floorYPx, roster) {
            val st = buildStage()
            if (hasRobot) {
                robotEngine.resetTiming()
                robotEngine.ensureInitialized(st, latestRobotTuning)
                robotSnap = robotEngine.snapshot()
            }
            if (hasSamurai) { samurai.place(st, latestRobotTuning); samuraiFrame = samurai.frame() }
            activeCats.forEach { breed ->
                val eng = catEngines[breed] ?: return@forEach
                eng.resetTiming()
                eng.ensureInitialized(st, latestCatTuning)
                setCatSnap(breed, eng.snapshot())
            }
        }

        // The swordsman keeps his own time: while he only breathes, a few frames a second are enough.
        LaunchedEffect(lifecycleOwner, shouldPause, widthPx, heightPx, floorYPx, hasSamurai) {
            if (shouldPause || !hasSamurai) return@LaunchedEffect
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                var last = 0L
                while (true) {
                    if (samurai.calm) kotlinx.coroutines.delay(if (latestRobotTuning.reducedMotion) 400 else 55)
                    withFrameNanos { now ->
                        val dt = if (last == 0L) 0f else (now - last) / 1_000_000_000f
                        last = now
                        samuraiFrame = samurai.step(dt, buildStage(), latestRobotTuning)
                    }
                }
            }
        }

        // Single shared lifecycle-aware 60fps loop stepping only active companions
        LaunchedEffect(lifecycleOwner, shouldPause, widthPx, heightPx, floorYPx, roster) {
            if (shouldPause || !hasRobot && activeCats.isEmpty()) {
                robotEngine.resetTiming()
                catEngines.values.forEach { it.resetTiming() }
                return@LaunchedEffect
            }
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                robotEngine.resetTiming()
                catEngines.values.forEach { it.resetTiming() }
                var lastNanos = 0L
                while (true) {
                    withFrameNanos { nowNanos ->
                        if (lastNanos == 0L) {
                            lastNanos = nowNanos
                            return@withFrameNanos
                        }
                        val dt = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, CompanionEngine.MAX_ACCUM_DT)
                        lastNanos = nowNanos
                        val st = buildStage()
                        if (latestHasRobot) {
                            robotSnap = robotEngine.step(dt, st, latestRobotTuning)
                        }
                        latestActiveCats.forEach { breed ->
                            val eng = catEngines[breed] ?: return@forEach
                            setCatSnap(breed, eng.step(dt, st, latestCatTuning))
                        }
                    }
                }
            }
        }

        // Compute EXACT rendered layouts for every active companion (shared 1:1 across Canvas, Hitbox, and Voice HUD)
        val robotLayout = if (hasRobot) computeRobotHitLayout(robotSnap, minTapTargetPx = minTapTargetPx) else null
        val catLayouts: Map<CompanionCharacter, CatRenderLayout> = activeCats.associateWith { breed ->
            catAtlas.computeLayout(getCatSnap(breed), outfit, minTapTargetPx = minTapTargetPx)
        }
        val latestRobotLayout by rememberUpdatedState(robotLayout)
        val latestCatLayouts by rememberUpdatedState(catLayouts)

        // ===== CHARACTER & DEBUG LAYER =====
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(layerAlpha)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val speakingMouthAmp = if (
                    voiceUi.sessionState == VoiceSessionState.SPEAKING ||
                    voiceUi.sessionState == VoiceSessionState.LOCAL_SPEAKING
                ) voiceLevel.value else 0f
                val st = buildStage()
                // Draw all active cats first, then robot (each independently animated at 60fps!)
                activeCats.forEach { breed ->
                    val layout = catLayouts[breed] ?: return@forEach
                    val snap = getCatSnap(breed)
                    if (debugOverlay) drawCatDebugOverlay(st, snap, layout, debugTapTelemetry, densityPx)
                    drawSpriteCat(
                        snap = snap,
                        outfit = outfit,
                        atlas = catAtlas,
                        layout = layout,
                        voiceAmplitude = if (activeVoiceCharacter == breed) speakingMouthAmp else 0f,
                        reducedMotion = reducedMotion
                    )
                }
                if (hasSamurai) drawSamurai(samuraiFrame, samuraiPictures, still = reducedMotion)
                if (hasRobot && robotLayout != null) {
                    if (debugOverlay) drawRobotDebugOverlay(st, robotSnap, robotLayout, debugTapTelemetry, densityPx)
                    val photoDrawn = drawPhotographicRobot(
                        snap = robotSnap,
                        outfit = outfit,
                        atlas = robotAtlas,
                        voiceAmplitude = if (activeVoiceCharacter == CompanionCharacter.BAUMAN_BOT) speakingMouthAmp else 0f,
                        reducedMotion = reducedMotion
                    )
                    if (!photoDrawn) {
                        drawArticulatedRobot(
                            snap = robotSnap,
                            outfit = outfit,
                            textures = knitTextures
                        )
                    }
                }
            }

            // ===== INDEPENDENT HEAD+TORSO HITBOXES FOR EVERY ACTIVE CHARACTER =====
            if (!shouldPause) {
                val a11yActionLabel = if (voiceUi.sessionState.isActive) "캐릭터와 대화 종료" else "캐릭터와 대화 시작"

                if (hasSamurai) samuraiFrame.body(minTapTargetPx)?.let { body ->
                    SamuraiTouch(
                        body = body,
                        name = if (roster.size == 1) customName.trim().ifBlank { CompanionCharacter.SAMURAI.label } else CompanionCharacter.SAMURAI.label,
                        talkLabel = a11yActionLabel.takeIf { voiceDoubleTapEnabled },
                        canCarry = interactive,
                        doubleTapMs = doubleTapTimeoutMs,
                        slop = touchSlopPx,
                        onTap = { head -> haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); samurai.tap(head, buildStage()) },
                        onTalk = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            activeVoiceCharacter = CompanionCharacter.SAMURAI
                            latestOnVoiceDoubleTapFor?.invoke(CompanionCharacter.SAMURAI) ?: latestOnVoiceDoubleTap()
                        },
                        onCarry = { at -> samurai.carry(at.x, at.y) },
                        onLetGo = { samurai.letGo(buildStage()) }
                    )
                }
                for (ch in roster) {
                    if (ch == CompanionCharacter.SAMURAI) continue
                    val isCatChar = ch != CompanionCharacter.BAUMAN_BOT
                    val hitRect = if (isCatChar) {
                        catLayouts[ch]?.combinedHitRect
                    } else {
                        robotLayout?.combinedRect
                    } ?: continue
                    key(ch) {

                        val displayName = if (roster.size == 1) {
                            customName.trim().ifBlank { ch.label }
                        } else {
                            ch.label
                        }

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(hitRect.left.roundToInt(), hitRect.top.roundToInt()) }
                                .size(
                                    width = with(density) { hitRect.width.coerceAtLeast(1f).toDp() },
                                    height = with(density) { hitRect.height.coerceAtLeast(1f).toDp() }
                                )
                                .semantics {
                                    contentDescription = if (voiceDoubleTapEnabled) "$displayName 음성 동반자" else displayName
                                    if (voiceDoubleTapEnabled) {
                                        customActions = listOf(
                                            CustomAccessibilityAction(label = a11yActionLabel) {
                                                activeVoiceCharacter = ch
                                                latestOnVoiceDoubleTapFor?.invoke(ch) ?: latestOnVoiceDoubleTap()
                                                true
                                            }
                                        )
                                    }
                                }
                                .pointerInput(ch, interactive, voiceDoubleTapEnabled) {
                                    var lastTapTimeMs = 0L
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                        val downTime = System.currentTimeMillis()
                                        val capturedBoxRect = if (isCatChar) {
                                            latestCatLayouts[ch]?.combinedHitRect
                                        } else {
                                            latestRobotLayout?.combinedRect
                                        } ?: return@awaitEachGesture

                                        val downWorldX = capturedBoxRect.left + down.position.x
                                        val downWorldY = capturedBoxRect.top + down.position.y

                                        val capturedZone: CatHitZone = if (isCatChar) {
                                            val layout = latestCatLayouts[ch] ?: return@awaitEachGesture
                                            val exactZone = CatSpriteLayoutSolver.hitTest(layout, downWorldX, downWorldY, padPx = 6f * densityPx)
                                            if (exactZone == CatHitZone.MISS) {
                                                if (downWorldY <= layout.headHitRect.bottom) CatHitZone.HEAD else CatHitZone.TORSO
                                            } else exactZone
                                        } else {
                                            val rl = latestRobotLayout ?: return@awaitEachGesture
                                            if (downWorldY <= rl.headRect.bottom) CatHitZone.HEAD else CatHitZone.TORSO
                                        }

                                        val catEng = if (isCatChar) catEngines[ch] else null
                                        if (isCatChar && catEng != null) {
                                            catEng.onTouchAttentionStart()
                                            setCatSnap(ch, catEng.snapshot())
                                        } else {
                                            robotEngine.onTouchAttentionStart()
                                            robotSnap = robotEngine.snapshot()
                                        }

                                        var totalDx = 0f
                                        var totalDy = 0f
                                        var dragging = false
                                        var canceledByMultiTouch = false
                                        var lastMoveTime = downTime
                                        var recentVx = 0f
                                        var recentVy = 0f

                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Initial)
                                            if (event.changes.count { it.pressed } > 1) {
                                                canceledByMultiTouch = true
                                                if (isCatChar) catEng?.onTouchAttentionCancel() else robotEngine.onTouchAttentionCancel()
                                                break
                                            }
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            val now = System.currentTimeMillis()

                                            if (!change.pressed) {
                                                val isCleanTap = !dragging && !canceledByMultiTouch &&
                                                    hypot(totalDx, totalDy) < touchSlopPx &&
                                                    (now - downTime) < 320L

                                                if (isCleanTap) {
                                                    change.consume()
                                                    val isHead = capturedZone == CatHitZone.HEAD
                                                    val isDoubleTap = latestVoiceDoubleTapEnabled && (now - lastTapTimeMs) in 1L..doubleTapTimeoutMs
                                                    if (isDoubleTap) {
                                                        lastTapTimeMs = 0L
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        activeVoiceCharacter = ch
                                                        debugTapTelemetry = DebugTapTelemetry(
                                                            worldX = downWorldX,
                                                            worldY = downWorldY,
                                                            result = "DOUBLE_TAP_VOICE",
                                                            characterId = ch.name,
                                                            timestampMs = now
                                                        )
                                                        latestOnVoiceDoubleTapFor?.invoke(ch) ?: latestOnVoiceDoubleTap()
                                                    } else {
                                                        lastTapTimeMs = now
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        debugTapTelemetry = DebugTapTelemetry(
                                                            worldX = downWorldX,
                                                            worldY = downWorldY,
                                                            result = if (isHead) "HIT_HEAD" else "HIT_TORSO",
                                                            characterId = ch.name,
                                                            timestampMs = now
                                                        )
                                                        if (isCatChar && catEng != null) {
                                                            catEng.onSingleTapReaction(isHead, buildStage(), latestCatTuning)
                                                            setCatSnap(ch, catEng.snapshot())
                                                        } else {
                                                            robotEngine.onSingleTapReaction(isHead)
                                                            robotSnap = robotEngine.snapshot()
                                                        }
                                                    }
                                                    break
                                                }

                                                if (!latestInteractive) {
                                                    if (isCatChar) catEng?.onTouchAttentionCancel() else robotEngine.onTouchAttentionCancel()
                                                    break
                                                }

                                                change.consume()
                                                if (isCatChar && catEng != null) {
                                                    if (dragging) {
                                                        catEng.onManualDragRelease(Vec2(recentVx, recentVy), buildStage(), latestCatTuning)
                                                        setCatSnap(ch, catEng.snapshot())
                                                    } else {
                                                        catEng.onTouchAttentionCancel()
                                                    }
                                                } else {
                                                    if (dragging) {
                                                        robotEngine.onManualDragRelease(Vec2(recentVx, recentVy), buildStage(), latestRobotTuning)
                                                        robotSnap = robotEngine.snapshot()
                                                    } else if (abs(totalDx) > with(density) { 20.dp.toPx() } && abs(totalDx) >= abs(totalDy) * 0.7f) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        val pushVx = if (abs(recentVx) > 250f) recentVx else (if (totalDx >= 0f) 1f else -1f) * with(density) { 280.dp.toPx() }
                                                        robotEngine.onManualSwipePush(pushVx, buildStage(), latestRobotTuning)
                                                        robotSnap = robotEngine.snapshot()
                                                    } else {
                                                        robotEngine.onTouchAttentionCancel()
                                                    }
                                                }
                                                break
                                            }

                                            val delta = change.positionChange()
                                            totalDx += delta.x
                                            totalDy += delta.y
                                            val stepDt = ((now - lastMoveTime).coerceAtLeast(8L)) / 1000f
                                            if (delta != Offset.Zero) {
                                                recentVx = delta.x / stepDt
                                                recentVy = delta.y / stepDt
                                                lastMoveTime = now
                                            }

                                            if (latestInteractive) {
                                                if (!dragging && (now - downTime) >= 220L && hypot(totalDx, totalDy) < with(density) { 26.dp.toPx() }) {
                                                    dragging = true
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    if (isCatChar) catEng?.onManualDragStart() else robotEngine.onManualDragStart()
                                                }
                                                if (dragging) {
                                                    change.consume()
                                                    if (isCatChar && catEng != null) {
                                                        val cur = catEng.snapshot().chest
                                                        catEng.onManualDragMove(cur + Vec2(delta.x, delta.y), Vec2(recentVx, recentVy), buildStage(), latestCatTuning)
                                                    } else {
                                                        val cur = robotEngine.snapshot().pelvis
                                                        robotEngine.onManualDragMove(cur + Vec2(delta.x, delta.y), Vec2(recentVx, recentVy), buildStage(), latestRobotTuning)
                                                    }
                                                } else if (abs(totalDx) > with(density) { 14.dp.toPx() }) {
                                                    change.consume()
                                                }
                                            } else if (hypot(totalDx, totalDy) >= touchSlopPx) {
                                                if (isCatChar) catEng?.onTouchAttentionCancel() else robotEngine.onTouchAttentionCancel()
                                            }
                                        }
                                    }
                                }
                        )
                    }
                }
            }

            // ===== NON-OVERLAPPING COMPACT HOME VOICE BUBBLE + EXPANDABLE GROUNDING SOURCE CARD =====
            // ===== MINI EMOTICON SPEECH BUBBLES (><, ㅡㅡ;;, 헉;;, ^▽^, ♪, zZ) =====
            if (voiceUi.sessionState == VoiceSessionState.IDLE && !shouldPause) {
                val minEmoY = statusBarTopPx + with(density) { 8.dp.toPx() }
                val emoPadPx = with(density) { 6.dp.toPx() }
                for (ch in roster) {
                    val (emoText, emoAlpha, anchorRect) = if (ch == CompanionCharacter.BAUMAN_BOT) {
                        Triple(robotSnap.miniEmoticon, robotSnap.miniEmoticonAlpha, robotLayout?.outerRect)
                    } else if (ch == CompanionCharacter.SAMURAI) {
                        Triple(samuraiFrame.word, samuraiFrame.wordAlpha, samuraiFrame.body(1f))
                    } else {
                        val cSnap = getCatSnap(ch)
                        Triple(cSnap.miniEmoticon, cSnap.miniEmoticonAlpha, catLayouts[ch]?.spriteRect)
                    }
                    if (emoText.isNullOrBlank() || emoAlpha <= 0.04f || anchorRect == null) continue
                    key("emo-${ch.name}") {
                        val approxW = with(density) { (emoText.length * 9 + 18).coerceIn(32, 72).dp.toPx() }
                        val approxH = with(density) { 24.dp.toPx() }
                        val bx = (anchorRect.centerX - approxW * 0.5f)
                            .coerceIn(emoPadPx, (safeRightPx - approxW - emoPadPx).coerceAtLeast(emoPadPx))
                        val by = (anchorRect.top - approxH - with(density) { 4.dp.toPx() })
                            .coerceAtLeast(minEmoY)
                        val isTired = emoText.contains(";;") || emoText.contains("#")
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(bx.roundToInt(), by.roundToInt()) }
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xE8131722).copy(alpha = (0.90f * emoAlpha).coerceIn(0f, 1f)))
                                .border(
                                    width = 0.8.dp,
                                    color = (if (isTired) Color(0xFF38BDF8) else Color(0xFFFACC15))
                                        .copy(alpha = (0.75f * emoAlpha).coerceIn(0f, 1f)),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 7.dp, vertical = 2.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = emoText,
                                color = Color.White.copy(alpha = emoAlpha.coerceIn(0f, 1f)),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (voiceUi.sessionState != VoiceSessionState.IDLE && !shouldPause) {
                val speakerRect: WorldRect = if (activeVoiceCharacter == CompanionCharacter.BAUMAN_BOT && robotLayout != null) {
                    robotLayout.outerRect
                } else if (activeVoiceCharacter == CompanionCharacter.SAMURAI && samuraiFrame.body(1f) != null) {
                    samuraiFrame.body(1f)!!
                } else {
                    catLayouts[activeVoiceCharacter]?.spriteRect
                        ?: robotLayout?.outerRect
                        ?: WorldRect(widthPx * 0.4f, floorYPx - 180f, widthPx * 0.6f, floorYPx)
                }

                val allCharRects = buildList {
                    if (robotLayout != null) add(robotLayout.outerRect)
                    catLayouts.values.forEach { add(it.spriteRect) }
                    if (hasSamurai) samuraiFrame.body(1f)?.let { add(it) }
                }

                val defaultBubbleWpx = with(density) { 256.dp.toPx() }
                val defaultBubbleHpx = with(density) { if (groundingExpanded) 196.dp.toPx() else 112.dp.toPx() }
                val actualBubbleW = if (measuredBubbleSize.width > 0) measuredBubbleSize.width.toFloat() else defaultBubbleWpx
                val actualBubbleH = if (measuredBubbleSize.height > 0) measuredBubbleSize.height.toFloat() else defaultBubbleHpx
                val marginPx = with(density) { 12.dp.toPx() }
                val clearancePx = with(density) { 18.dp.toPx() }
                val minBubbleY = statusBarTopPx + with(density) { 10.dp.toPx() }
                val maxBubbleBottomY = (floorYPx - with(density) { 8.dp.toPx() }).coerceAtLeast(minBubbleY + actualBubbleH)

                val targetPlacement = computeNonOverlappingVoiceBubblePlacement(
                    speakerRect = speakerRect,
                    allCharacterRects = allCharRects,
                    bubbleWidthPx = actualBubbleW,
                    bubbleHeightPx = actualBubbleH,
                    safeLeftPx = 0f,
                    safeRightPx = safeRightPx,
                    minTopY = minBubbleY,
                    maxBottomY = maxBubbleBottomY,
                    marginPx = marginPx,
                    clearancePx = clearancePx
                )
                val smoothBubbleX by animateFloatAsState(targetValue = targetPlacement.leftPx, label = "voice-bubble-x")
                val smoothBubbleY by animateFloatAsState(targetValue = targetPlacement.topPx, label = "voice-bubble-y")

                val statusDotColor = when {
                    voiceUi.sessionState == VoiceSessionState.ERROR -> Color(0xFFEF4444)
                    voiceUi.isMuted -> Color(0xFF94A3B8)
                    voiceUi.sessionState == VoiceSessionState.LISTENING -> Color(0xFF22C55E)
                    voiceUi.sessionState == VoiceSessionState.SEARCHING ||
                        voiceUi.sessionState == VoiceSessionState.WEATHER_CHECKING -> Color(0xFF60A5FA)
                    voiceUi.sessionState == VoiceSessionState.SPEAKING ||
                        voiceUi.sessionState == VoiceSessionState.LOCAL_SPEAKING -> Color(0xFF38BDF8)
                    else -> Color(0xFFF59E0B)
                }
                val bubbleText = when {
                    voiceUi.errorText.isNotBlank() -> voiceUi.errorText
                    voiceUi.subtitleText.isNotBlank() -> voiceUi.subtitleText
                    else -> voiceUi.sessionState.labelKr
                }
                val speakerLabel = if (roster.size == 1) {
                    customName.trim().ifBlank { activeVoiceCharacter.label }
                } else {
                    activeVoiceCharacter.label
                }
                val grounding: VoiceGroundingInfo? = voiceUi.grounding

                Column(
                    modifier = Modifier
                        .offset { IntOffset(smoothBubbleX.roundToInt(), smoothBubbleY.roundToInt()) }
                        .onSizeChanged { measuredBubbleSize = it }
                        .widthIn(min = 186.dp, max = 256.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xEB131722))
                        .border(1.dp, statusDotColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .layout { dot, _ ->
                                        val side = (7f + voiceLevel.value * 4f).dp.roundToPx()
                                        val placed = dot.measure(androidx.compose.ui.unit.Constraints.fixed(side, side))
                                        layout(side, side) { placed.place(0, 0) }
                                    }
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                            Text(
                                text = "$speakerLabel · ${if (voiceUi.isMuted) "음소거" else voiceUi.sessionState.labelKr}",
                                color = Color(0xFFE2E8F0),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (voiceUi.sessionState.isActive) {
                                Text(
                                    text = if (voiceUi.isMuted) "마이크 켜기" else "음소거",
                                    color = if (voiceUi.isMuted) Color(0xFFFDE047) else Color(0xFFCBD5E1),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .clickable(onClick = onVoiceToggleMute)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "종료",
                                color = Color(0xFFFCA5A5),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x33EF4444))
                                    .clickable(onClick = onVoiceStop)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = bubbleText,
                        color = Color.White,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    val pendingCal = voiceUi.pendingCalendarMutation
                    if (pendingCal != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1D2434))
                                .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "📅 ${pendingCal.action.labelKr} 승인 요청",
                                color = Color(0xFFFDE68A),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = pendingCal.summaryKr,
                                color = Color.White,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF22C55E))
                                        .clickable(onClick = onApproveCalendarMutation)
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("허용", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable(onClick = onRejectCalendarMutation)
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("취소", color = Color(0xFFE2E8F0), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Compact Expandable Grounding / Source Card (opens browser ONLY when user explicitly taps a source!)
                    if (grounding != null && grounding.hasDisplayableContent) {
                        val badgeLabel = when {
                            grounding.headerLabel.isNotBlank() && grounding.sources.isNotEmpty() -> {
                                "${grounding.headerLabel} · 출처 ${grounding.sources.size}개"
                            }
                            grounding.headerLabel.isNotBlank() -> grounding.headerLabel
                            grounding.sources.isNotEmpty() -> "검색 출처 ${grounding.sources.size}개"
                            else -> "검색 근거 보기"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { groundingExpanded = !groundingExpanded }
                                .padding(horizontal = 7.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = badgeLabel,
                                color = Color(0xFF93C5FD),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (groundingExpanded) "접기 ▲" else "출처 ▼",
                                color = Color(0xFFCBD5E1),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (groundingExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF0B0E17))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (grounding.timestampLabel.isNotBlank()) {
                                    Text(
                                        text = grounding.timestampLabel,
                                        color = Color(0xFF94A3B8),
                                        fontSize = 9.sp
                                    )
                                }
                                if (grounding.searchQueries.isNotEmpty()) {
                                    Text(
                                        text = "검색어: ${grounding.searchQueries.joinToString(", ")}",
                                        color = Color(0xFFCBD5E1),
                                        fontSize = 10.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                grounding.sources.take(4).forEach { src ->
                                    val label = src.title.ifBlank { src.subtitle.ifBlank { src.url } }
                                    Text(
                                        text = "↗ $label",
                                        color = Color(0xFF60A5FA),
                                        fontSize = 10.sp,
                                        textDecoration = TextDecoration.Underline,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clickable {
                                            if (src.url.startsWith("http://") || src.url.startsWith("https://")) {
                                                runCatching {
                                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(src.url)).apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                    context.startActivity(intent)
                                                }
                                            }
                                        }
                                    )
                                }
                                if (grounding.searchQueries.isNotEmpty() &&
                                    (grounding.googleSearchEntryPointHtml.isNotBlank() || grounding.headerLabel.contains("Google", ignoreCase = true))
                                ) {
                                    val firstQ = grounding.searchQueries.first()
                                    Text(
                                        text = "Google 검색에서 확인하기 ↗",
                                        color = Color(0xFFA7F3D0),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable {
                                            runCatching {
                                                val url = "https://www.google.com/search?q=${Uri.encode(firstQ)}"
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ===== NEARBY PLACES POPUP CARD (Home-launcher overlay — stays open until dismissed!) =====
            val nearbyPopup = voiceUi.nearbyPlacesPopup
            if (nearbyPopup != null && nearbyPopup.items.isNotEmpty() && !shouldPause) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 16.dp)
                        .widthIn(min = 260.dp, max = 360.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xF511141B))
                        .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "BAUMAN LOCAL · ${nearbyPopup.regionName}",
                                    color = Color(0xFFF59E0B),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${nearbyPopup.queryTopic} 추천 ${nearbyPopup.items.size}곳",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable(onClick = onDismissNearbyPlacesPopup)
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text("닫기", color = Color(0xFFE2E8F0), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        nearbyPopup.items.take(4).forEachIndexed { idx, place ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(0.7.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${place.name}",
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (place.category.isNotBlank()) {
                                        Text(
                                            text = place.category,
                                            color = Color(0xFFFACC15),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                                val metaLine = listOf(place.distanceHint, place.address)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                if (metaLine.isNotBlank()) {
                                    Text(
                                        text = metaLine,
                                        color = Color(0xFF94A3B8),
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (place.highlight.isNotBlank()) {
                                    Text(
                                        text = place.highlight,
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(Color(0xFF03C75A).copy(alpha = 0.22f))
                                            .border(0.7.dp, Color(0xFF03C75A).copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                                            .clickable {
                                                val q = Uri.encode(place.mapQuery)
                                                val nmapIntent = Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse("nmap://search?query=$q&appname=com.personal.foldbento")
                                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                val launched = runCatching { context.startActivity(nmapIntent); true }.getOrDefault(false)
                                                if (!launched) {
                                                    runCatching {
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://map.naver.com/p/search/$q"))
                                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        )
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("네이버지도", color = Color(0xFF4ADE80), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(Color(0xFF38BDF8).copy(alpha = 0.18f))
                                            .border(0.7.dp, Color(0xFF38BDF8).copy(alpha = 0.50f), RoundedCornerShape(7.dp))
                                            .clickable {
                                                val q = Uri.encode(place.mapQuery)
                                                val geoIntent = Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse("geo:0,0?q=$q")
                                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                val launched = runCatching { context.startActivity(geoIntent); true }.getOrDefault(false)
                                                if (!launched) {
                                                    runCatching {
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$q"))
                                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        )
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("구글지도", color = Color(0xFF7DD3FC), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ===== DEBUG-ONLY VISUAL INSPECTION HUD (Zero debug markings when debugOverlay == false!) =====
            if (debugOverlay && !shouldPause) {
                val primaryIsCat = primaryChar.isCat
                val primaryCatSnap = if (primaryIsCat) getCatSnap(primaryChar) else null
                val primaryCatLayout = if (primaryIsCat) catLayouts[primaryChar] else null
                val statusText = if (primaryIsCat && primaryCatSnap != null) {
                    "활성 ${roster.size}마리 · ${primaryChar.label} ${primaryCatSnap.state.name} (${primaryCatSnap.facingView.name})"
                } else {
                    "활성 ${roster.size}마리 · 바우만 봇 ${robotSnap.state.name} (${robotSnap.facingView.name})"
                }
                val assetLine = if (primaryIsCat && primaryCatLayout != null) {
                    val mode = if (primaryCatLayout.usedFallbackGraphic) "FALLBACK" else "PNG_OK"
                    val tapInfo = debugTapTelemetry?.let { " · tap=${it.characterId}:${it.result}" } ?: ""
                    "${primaryCatLayout.selection.assetPath} ($mode)$tapInfo"
                } else {
                    val errDp = robotSnap.maxContactErrorPx / densityPx
                    val tapInfo = debugTapTelemetry?.let { " · tap=${it.characterId}:${it.result}" } ?: ""
                    "Robot · err=${"%.1f".format(errDp)}dp$tapInfo"
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(
                            top = with(density) { statusBarTopPx.toDp() } + 6.dp,
                            start = 10.dp,
                            end = 10.dp
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xE211141C))
                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusText,
                            color = Color(0xFFE5F2FF),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "seed:${debugSeed % 10000}",
                            color = Color(0xFF7DD3FC),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    debugSeed += 17L
                                    robotEngine.setSeed(debugSeed)
                                    catEngines.values.forEachIndexed { i, eng -> eng.setSeed(debugSeed + (i + 1) * 31L) }
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = assetLine,
                        color = Color(0xFF93C5FD),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        DebugActionChip("▶ 20초 데모", Color(0xFFFF3B1D)) { internalDemoTick++ }
                        if (activeCats.isNotEmpty()) {
                            DebugActionChip("고양이 걷기") { pendingCatForce = CatBehaviorState.WALK }
                            DebugActionChip("올라오기") { pendingCatForce = CatBehaviorState.MANTLE_CLIMB }
                            DebugActionChip("식빵") { pendingCatForce = CatBehaviorState.LOAF_REST }
                            DebugActionChip("내려뛰기") { pendingCatForce = CatBehaviorState.DESCEND_JUMP }
                        }
                        if (hasRobot) {
                            DebugActionChip("로봇 걷기") { pendingRobotForce = CompanionBehaviorState.APPROACH }
                            DebugActionChip("등반") { pendingRobotForce = CompanionBehaviorState.CLIMB_SIDE }
                            DebugActionChip("앉기") { pendingRobotForce = CompanionBehaviorState.SIT_PERCH }
                            DebugActionChip("내려오기") { pendingRobotForce = CompanionBehaviorState.DESCEND_HOP }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DebugActionChip(label: String, bg: Color = Color(0xFF242B3A), onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun DrawScope.drawStageDebugBounds(
    stage: CompanionStage,
    supportWidgetId: String?,
    targetWidgetId: String?
) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
    // Exact measured Dock top line (green)
    drawLine(Color(0xFF22C55E), Offset(stage.safeLeftPx, stage.floorYPx), Offset(stage.safeRightPx, stage.floorYPx), strokeWidth = 2.5f)
    drawLine(Color(0xFFF59E0B), Offset(stage.safeLeftPx, stage.safeTopPx), Offset(stage.safeRightPx, stage.safeTopPx), strokeWidth = 2f, pathEffect = dash)
    stage.hingeBand?.let { h ->
        drawRect(Color(0x33EF4444), Offset(h.left, h.top), Size(h.width, h.height))
    }
    stage.widgets.forEach { w ->
        val r = w.physicalRect
        val col = when {
            w.excluded -> Color(0x669CA3AF)
            w.avoidPerchOcclusion -> Color(0xBBF97316) // Orange = icon/label occlusion protected (e.g., QUICK LAUNCH)
            w.id == supportWidgetId -> Color(0xFF22C55E)
            w.id == targetWidgetId -> Color(0xFF38BDF8)
            else -> Color(0x8838BDF8)
        }
        drawRect(
            color = col,
            topLeft = Offset(r.left, r.top),
            size = Size(r.width, r.height),
            style = Stroke(width = 2f, pathEffect = if (w.avoidPerchOcclusion) dash else null)
        )
    }
}

private fun DrawScope.drawDebugTapMarker(tap: DebugTapTelemetry?, density: Float) {
    if (tap == null) return
    val col = if (tap.result.startsWith("HIT") || tap.result.startsWith("DOUBLE")) Color(0xFF4ADE80) else Color(0xFFEF4444)
    val c = Offset(tap.worldX, tap.worldY)
    val r = 8f * density
    drawCircle(col, radius = r, center = c, style = Stroke(width = 2.5f))
    drawLine(col, Offset(c.x - r * 1.4f, c.y), Offset(c.x + r * 1.4f, c.y), strokeWidth = 2f)
    drawLine(col, Offset(c.x, c.y - r * 1.4f), Offset(c.x, c.y + r * 1.4f), strokeWidth = 2f)
}

private fun DrawScope.drawRobotDebugOverlay(
    stage: CompanionStage,
    snap: CompanionFrameSnapshot,
    layout: RobotHitLayout,
    lastTap: DebugTapTelemetry?,
    density: Float
) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
    drawStageDebugBounds(stage, snap.supportWidgetId, snap.targetWidgetId)
    // Outer, head (magenta), torso (yellow) hitboxes
    drawRect(Color(0x9938BDF8), Offset(layout.outerRect.left, layout.outerRect.top), Size(layout.outerRect.width, layout.outerRect.height), style = Stroke(1.8f, pathEffect = dash))
    drawRect(Color(0xCCF472B6), Offset(layout.headRect.left, layout.headRect.top), Size(layout.headRect.width, layout.headRect.height), style = Stroke(2f))
    drawRect(Color(0xCCFACC15), Offset(layout.torsoRect.left, layout.torsoRect.top), Size(layout.torsoRect.width, layout.torsoRect.height), style = Stroke(2f))
    drawCircle(Color(0xFFF472B6), radius = 4f * density, center = Offset(snap.pelvis.x, snap.pelvis.y))
    drawDebugTapMarker(lastTap, density)
}

/**
 * Cat Debug HUD overlay (debugOverlay == true ONLY):
 * Draws widget/occlusion bounds, exact sprite rect (cyan), head hitbox (magenta),
 * torso hitbox (yellow), ground anchor (green), jump arc, and last tap marker!
 */
private fun DrawScope.drawCatDebugOverlay(
    stage: CompanionStage,
    snap: CatFrameSnapshot,
    layout: CatRenderLayout,
    lastTap: DebugTapTelemetry?,
    density: Float
) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
    drawStageDebugBounds(stage, snap.supportWidgetId, snap.targetWidgetId)

    if (snap.predictedArc.size >= 2) {
        val arcPath = Path().apply {
            moveTo(snap.predictedArc.first().x, snap.predictedArc.first().y)
            snap.predictedArc.drop(1).forEach { p -> lineTo(p.x, p.y) }
        }
        drawPath(arcPath, color = Color(0xFFFACC15), style = Stroke(width = 2.2f, pathEffect = dash))
    }

    // Exact PNG Sprite Bounds (cyan dashed)
    val sr = layout.spriteRect
    drawRect(Color(0xAA38BDF8), Offset(sr.left, sr.top), Size(sr.width, sr.height), style = Stroke(width = 2f, pathEffect = dash))
    // Head Hitbox (magenta) & Torso Hitbox (yellow)
    val hr = layout.headHitRect
    val tr = layout.torsoHitRect
    drawRect(Color(0xDDF472B6), Offset(hr.left, hr.top), Size(hr.width, hr.height), style = Stroke(width = 2.2f))
    drawRect(Color(0xDDFACC15), Offset(tr.left, tr.top), Size(tr.width, tr.height), style = Stroke(width = 2.2f))
    // Ground contact anchor (lime)
    drawCircle(Color(0xFF22C55E), radius = 4.5f * density, center = Offset(layout.anchorX, layout.groundY))
    drawDebugTapMarker(lastTap, density)
}

/** Tap the hat for a pose, the body for a cut, twice for a talk; drag to carry him. */
@Composable
private fun SamuraiTouch(
    body: WorldRect,
    name: String,
    talkLabel: String?,
    canCarry: Boolean,
    doubleTapMs: Long,
    slop: Float,
    onTap: (head: Boolean) -> Unit,
    onTalk: () -> Unit,
    onCarry: (Offset) -> Unit,
    onLetGo: () -> Unit
) {
    val density = LocalDensity.current
    val latestBody by rememberUpdatedState(body)
    val tap by rememberUpdatedState(onTap)
    val talk by rememberUpdatedState(onTalk)
    val carry by rememberUpdatedState(onCarry)
    val letGo by rememberUpdatedState(onLetGo)
    Box(
        Modifier
            .offset { IntOffset(body.left.roundToInt(), body.top.roundToInt()) }
            .size(with(density) { body.width.toDp() }, with(density) { body.height.toDp() })
            .semantics {
                contentDescription = if (talkLabel != null) "$name 음성 동반자" else name
                if (talkLabel != null) customActions = listOf(CustomAccessibilityAction(talkLabel) { talk(); true })
            }
            .pointerInput(canCarry, talkLabel != null) {
                var lastTap = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val start = System.currentTimeMillis()
                    // He moves under the finger, so the finger is followed on the screen, not on him.
                    var at = Offset(latestBody.left + down.position.x, latestBody.top + down.position.y)
                    val head = down.position.y < latestBody.height * .3f
                    var moved = Offset.Zero
                    var carrying = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } > 1) break
                            val c = event.changes.firstOrNull { it.id == down.id } ?: break
                            val by = c.position - c.previousPosition
                            at += by; moved += by
                            if (!c.pressed) {
                                val now = System.currentTimeMillis()
                                if (carrying) c.consume()
                                else if (moved.getDistance() < slop && now - start < 320L) {
                                    c.consume()
                                    if (talkLabel != null && now - lastTap in 1L..doubleTapMs) { lastTap = 0L; talk() } else { lastTap = now; tap(head) }
                                }
                                break
                            }
                            if (canCarry && !carrying && moved.getDistance() > slop && now(start) > 140L) carrying = true
                            if (carrying) { c.consume(); carry(at) }
                        }
                    } finally { if (carrying) letGo() }
                }
            }
    )
}

private fun now(since: Long) = System.currentTimeMillis() - since

/**
 * Live Preview Thumbnail for the settings (renders real photographic robot & cat PNGs via shared LRU atlas).
 */
@Composable
fun CompanionPreviewThumbnail(
    character: CompanionCharacter,
    outfit: CompanionOutfit,
    modifier: Modifier = Modifier
) {
    val catAtlas = rememberCatSpriteAtlas()
    val robotAtlas = rememberRobotSpriteAtlas()

    val samurai = rememberSamuraiPictures(listOf(SamuraiPose.FOLD_ARMS.file), character == CompanionCharacter.SAMURAI)
    Canvas(modifier = modifier) {
        if (character == CompanionCharacter.SAMURAI) {
            drawSamurai(SamuraiFrame(x = size.width / 2, y = size.height * .96f, tall = size.height * .93f), samurai, still = true)
        } else if (character == CompanionCharacter.BAUMAN_BOT) {
            val h = size.minDimension * 0.88f
            val soleY = size.height * 0.92f
            val pelvis = Vec2(size.width * 0.5f, soleY - CompanionRigSpec.PELVIS_FROM_SOLE_H * h)
            val snap = CompanionFrameSnapshot(
                state = CompanionBehaviorState.OBSERVE,
                heightPx = h,
                pelvis = pelvis,
                facingView = FacingView.FRONT,
                eyeOpenness = 1f,
                isGrounded = true
            )
            drawPhotographicRobot(
                snap = snap,
                outfit = outfit,
                atlas = robotAtlas,
                reducedMotion = true
            )
        } else {
            val h = size.minDimension * 0.78f
            val soleY = size.height * 0.90f
            val cx = size.width * 0.50f
            val chest = Vec2(cx, CatRigSpec.standingChestY(soleY, h))
            val snap = CatFrameSnapshot(
                breed = character,
                state = CatBehaviorState.OBSERVE,
                heightPx = h,
                chest = chest,
                waist = chest,
                pelvis = chest,
                headPos = Vec2(cx, chest.y - CatRigSpec.HEAD_ABOVE_CHEST_H * h),
                centerOfMass = chest,
                facingView = FacingView.FRONT,
                isGrounded = true
            )
            val layout = catAtlas.computeLayout(snap, outfit)
            drawSpriteCat(snap = snap, outfit = outfit, atlas = catAtlas, layout = layout, reducedMotion = true)
        }
    }
}
