package com.personal.foldbento.companion

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.personal.foldbento.model.CompanionCharacter
import com.personal.foldbento.model.CompanionOutfit
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Exact 16 original photographic poses extracted from Cat_Black.png, Cat_Koshort.png, and Cat_CheeseWhite.png.
 * Never generated procedurally — every pose maps 1:1 to a transparent PNG asset in `assets/cats/<breed>/<id>.png`.
 */
enum class CatSpritePose(
    val id: String,
    val gridRow: Int,
    val gridCol: Int,
    val defaultCenterAnchorX: Float,
    val defaultGroundAnchorY: Float,
    // Normalized head & torso hitboxes in non-mirrored sprite local UV space (0..1)
    val headU0: Float, val headV0: Float, val headU1: Float, val headV1: Float,
    val torsoU0: Float, val torsoV0: Float, val torsoU1: Float, val torsoV1: Float
) {
    FRONT_IDLE(
        id = "front_idle", gridRow = 1, gridCol = 1,
        defaultCenterAnchorX = 0.50f, defaultGroundAnchorY = 0.975f,
        headU0 = 0.25f, headV0 = 0.03f, headU1 = 0.84f, headV1 = 0.45f,
        torsoU0 = 0.26f, torsoV0 = 0.42f, torsoU1 = 0.80f, torsoV1 = 0.96f
    ),
    SIDE_LEFT_IDLE(
        id = "side_left_idle", gridRow = 1, gridCol = 2,
        defaultCenterAnchorX = 0.46f, defaultGroundAnchorY = 0.975f,
        headU0 = 0.03f, headV0 = 0.04f, headU1 = 0.39f, headV1 = 0.48f,
        torsoU0 = 0.16f, torsoV0 = 0.38f, torsoU1 = 0.82f, torsoV1 = 0.96f
    ),
    BACK_IDLE(
        id = "back_idle", gridRow = 1, gridCol = 3,
        defaultCenterAnchorX = 0.47f, defaultGroundAnchorY = 0.975f,
        headU0 = 0.18f, headV0 = 0.03f, headU1 = 0.72f, headV1 = 0.42f,
        torsoU0 = 0.18f, torsoV0 = 0.38f, torsoU1 = 0.74f, torsoV1 = 0.96f
    ),
    SIDE_RIGHT_IDLE(
        id = "side_right_idle", gridRow = 1, gridCol = 4,
        defaultCenterAnchorX = 0.54f, defaultGroundAnchorY = 0.975f,
        headU0 = 0.61f, headV0 = 0.04f, headU1 = 0.97f, headV1 = 0.48f,
        torsoU0 = 0.18f, torsoV0 = 0.38f, torsoU1 = 0.84f, torsoV1 = 0.96f
    ),
    WALK_RIGHT(
        id = "walk_right", gridRow = 2, gridCol = 1,
        defaultCenterAnchorX = 0.49f, defaultGroundAnchorY = 0.975f,
        headU0 = 0.58f, headV0 = 0.12f, headU1 = 0.96f, headV1 = 0.54f,
        torsoU0 = 0.16f, torsoV0 = 0.38f, torsoU1 = 0.86f, torsoV1 = 0.96f
    ),
    RUN_RIGHT(
        id = "run_right", gridRow = 2, gridCol = 2,
        defaultCenterAnchorX = 0.54f, defaultGroundAnchorY = 0.950f,
        headU0 = 0.64f, headV0 = 0.06f, headU1 = 0.97f, headV1 = 0.52f,
        torsoU0 = 0.22f, torsoV0 = 0.32f, torsoU1 = 0.88f, torsoV1 = 0.88f
    ),
    CROUCH_RIGHT(
        id = "crouch_right", gridRow = 2, gridCol = 3,
        defaultCenterAnchorX = 0.55f, defaultGroundAnchorY = 0.970f,
        headU0 = 0.58f, headV0 = 0.05f, headU1 = 0.97f, headV1 = 0.56f,
        torsoU0 = 0.22f, torsoV0 = 0.32f, torsoU1 = 0.86f, torsoV1 = 0.96f
    ),
    JUMP_RIGHT(
        id = "jump_right", gridRow = 2, gridCol = 4,
        defaultCenterAnchorX = 0.54f, defaultGroundAnchorY = 0.940f,
        headU0 = 0.54f, headV0 = 0.04f, headU1 = 0.92f, headV1 = 0.44f,
        torsoU0 = 0.24f, torsoV0 = 0.30f, torsoU1 = 0.82f, torsoV1 = 0.84f
    ),
    STEP_UP_RIGHT(
        id = "step_up_right", gridRow = 3, gridCol = 1,
        defaultCenterAnchorX = 0.52f, defaultGroundAnchorY = 0.975f,
        headU0 = 0.48f, headV0 = 0.03f, headU1 = 0.86f, headV1 = 0.36f,
        torsoU0 = 0.28f, torsoV0 = 0.32f, torsoU1 = 0.78f, torsoV1 = 0.94f
    ),
    CLIMB_UP(
        id = "climb_up", gridRow = 3, gridCol = 2,
        defaultCenterAnchorX = 0.52f, defaultGroundAnchorY = 0.620f,
        headU0 = 0.44f, headV0 = 0.04f, headU1 = 0.84f, headV1 = 0.38f,
        torsoU0 = 0.24f, torsoV0 = 0.28f, torsoU1 = 0.80f, torsoV1 = 0.86f
    ),
    EDGE_DANGLE(
        id = "edge_dangle", gridRow = 3, gridCol = 3,
        defaultCenterAnchorX = 0.46f, defaultGroundAnchorY = 0.560f,
        headU0 = 0.10f, headV0 = 0.05f, headU1 = 0.58f, headV1 = 0.52f,
        torsoU0 = 0.16f, torsoV0 = 0.32f, torsoU1 = 0.82f, torsoV1 = 0.78f
    ),
    LOAF_REST(
        id = "loaf_rest", gridRow = 3, gridCol = 4,
        defaultCenterAnchorX = 0.52f, defaultGroundAnchorY = 0.965f,
        headU0 = 0.36f, headV0 = 0.04f, headU1 = 0.92f, headV1 = 0.66f,
        torsoU0 = 0.08f, torsoV0 = 0.30f, torsoU1 = 0.90f, torsoV1 = 0.96f
    ),
    CURLED_SLEEP(
        id = "curled_sleep", gridRow = 4, gridCol = 1,
        defaultCenterAnchorX = 0.50f, defaultGroundAnchorY = 0.965f,
        headU0 = 0.48f, headV0 = 0.20f, headU1 = 0.96f, headV1 = 0.88f,
        torsoU0 = 0.06f, torsoV0 = 0.12f, torsoU1 = 0.88f, torsoV1 = 0.95f
    ),
    OUTFIT_SUIT(
        id = "outfit_suit", gridRow = 4, gridCol = 2,
        defaultCenterAnchorX = 0.56f, defaultGroundAnchorY = 0.975f,
        headU0 = 0.26f, headV0 = 0.02f, headU1 = 0.84f, headV1 = 0.46f,
        torsoU0 = 0.24f, torsoV0 = 0.42f, torsoU1 = 0.88f, torsoV1 = 0.97f
    ),
    OUTFIT_HOODIE(
        id = "outfit_hoodie", gridRow = 4, gridCol = 3,
        defaultCenterAnchorX = 0.56f, defaultGroundAnchorY = 0.975f,
        headU0 = 0.34f, headV0 = 0.02f, headU1 = 0.86f, headV1 = 0.48f,
        torsoU0 = 0.24f, torsoV0 = 0.40f, torsoU1 = 0.86f, torsoV1 = 0.97f
    ),
    OUTFIT_OUTDOOR(
        id = "outfit_outdoor", gridRow = 4, gridCol = 4,
        defaultCenterAnchorX = 0.55f, defaultGroundAnchorY = 0.975f,
        headU0 = 0.52f, headV0 = 0.03f, headU1 = 0.96f, headV1 = 0.45f,
        torsoU0 = 0.20f, torsoV0 = 0.34f, torsoU1 = 0.86f, torsoV1 = 0.97f
    );

    companion object {
        fun fromId(id: String): CatSpritePose? = entries.firstOrNull { it.id == id }
    }
}

data class CatSpriteMeta(
    val pose: CatSpritePose,
    val assetPath: String,
    val width: Int,
    val height: Int,
    val srcX: Int = 0,
    val srcY: Int = 0,
    val srcW: Int = width,
    val srcH: Int = height,
    val centerAnchorX: Float = pose.defaultCenterAnchorX,
    val groundAnchorY: Float = pose.defaultGroundAnchorY
)

data class CatSpriteSelection(
    val breedKey: String,
    val pose: CatSpritePose,
    val mirrorX: Boolean,
    val assetPath: String
)

/**
 * Exact rendered screen-space geometry shared 1:1 between the PNG sprite renderer,
 * the touch hit-test layer, and the debug inspection overlay!
 */
data class CatRenderLayout(
    val selection: CatSpriteSelection,
    val spriteRect: WorldRect,
    val headHitRect: WorldRect,
    val torsoHitRect: WorldRect,
    val combinedHitRect: WorldRect,
    val anchorX: Float,
    val groundY: Float,
    val srcWidthPx: Int,
    val srcHeightPx: Int,
    val uniformScale: Float,
    val usedFallbackGraphic: Boolean = false
)

/**
 * Pure Kotlin sprite selector & layout solver (100% JVM unit-testable!).
 * Preserves exact original kitten proportions using ONE uniform scale factor derived from
 * the standing sprite height (sole to ear tips) — NEVER squashes or stretches vertically!
 */
object CatSpriteLayoutSolver {

    fun breedKey(breed: CompanionCharacter): String = when (breed) {
        CompanionCharacter.CAT_BLACK -> "black"
        CompanionCharacter.CAT_CHEESE -> "cheese"
        else -> "koshort"
    }

    /** Default manifest-derived dimensions used when running headless JVM tests without AssetManager. */
    private val defaultStandHeightPx = 262

    private val defaultDimensions: Map<CatSpritePose, Pair<Int, Int>> = mapOf(
        CatSpritePose.FRONT_IDLE to (185 to 271),
        CatSpritePose.SIDE_LEFT_IDLE to (311 to 260),
        CatSpritePose.BACK_IDLE to (171 to 272),
        CatSpritePose.SIDE_RIGHT_IDLE to (311 to 260),
        CatSpritePose.WALK_RIGHT to (285 to 239),
        CatSpritePose.RUN_RIGHT to (344 to 190),
        CatSpritePose.CROUCH_RIGHT to (321 to 185),
        CatSpritePose.JUMP_RIGHT to (308 to 237),
        CatSpritePose.STEP_UP_RIGHT to (229 to 276),
        CatSpritePose.CLIMB_UP to (237 to 265),
        CatSpritePose.EDGE_DANGLE to (260 to 228),
        CatSpritePose.LOAF_REST to (215 to 150),
        CatSpritePose.CURLED_SLEEP to (313 to 198),
        CatSpritePose.OUTFIT_SUIT to (221 to 302),
        CatSpritePose.OUTFIT_HOODIE to (258 to 304),
        CatSpritePose.OUTFIT_OUTDOOR to (287 to 307)
    )

    fun defaultMeta(breed: CompanionCharacter, pose: CatSpritePose): CatSpriteMeta {
        val key = breedKey(breed)
        val (w, h) = defaultDimensions[pose] ?: (260 to 260)
        return CatSpriteMeta(
            pose = pose,
            assetPath = "cats/$key/${pose.id}.png",
            width = w,
            height = h
        )
    }

    /**
     * Selects the exact original PNG pose + horizontal mirror flag from the live physics snapshot & outfit.
     */
    fun selectPose(snap: CatFrameSnapshot, outfit: CompanionOutfit): CatSpriteSelection {
        val key = breedKey(snap.breed)
        val facingLeft = snap.facingView == FacingView.LEFT ||
            (snap.facingView != FacingView.RIGHT && snap.velocity.x < -8f)
        val facingRight = snap.facingView == FacingView.RIGHT ||
            (snap.facingView != FacingView.LEFT && snap.velocity.x > 8f)

        val (pose, mirror) = when (snap.state) {
            CatBehaviorState.WALK -> {
                if (outfit == CompanionOutfit.WARM_OUTING) {
                    CatSpritePose.OUTFIT_OUTDOOR to facingLeft
                } else {
                    CatSpritePose.WALK_RIGHT to facingLeft
                }
            }
            CatBehaviorState.RUN -> CatSpritePose.RUN_RIGHT to facingLeft
            CatBehaviorState.CROUCH_WIGGLE, CatBehaviorState.STRETCH -> CatSpritePose.CROUCH_RIGHT to facingLeft
            CatBehaviorState.JUMP_ARC, CatBehaviorState.DESCEND_JUMP, CatBehaviorState.FALL_RECOVER, CatBehaviorState.MANUAL_DRAG -> {
                CatSpritePose.JUMP_RIGHT to facingLeft
            }
            CatBehaviorState.LOW_STEP_UP -> CatSpritePose.STEP_UP_RIGHT to facingLeft
            CatBehaviorState.MANTLE_CLIMB -> CatSpritePose.CLIMB_UP to facingLeft
            CatBehaviorState.EDGE_DANGLE, CatBehaviorState.PAW_POKE, CatBehaviorState.DESCEND_LOOK -> {
                CatSpritePose.EDGE_DANGLE to facingLeft
            }
            CatBehaviorState.LOAF_REST, CatBehaviorState.KNEAD -> {
                when (outfit) {
                    CompanionOutfit.CLASSIC_SUIT -> CatSpritePose.OUTFIT_SUIT to false
                    CompanionOutfit.CHIC_HOODIE -> CatSpritePose.OUTFIT_HOODIE to false
                    else -> CatSpritePose.LOAF_REST to facingLeft
                }
            }
            CatBehaviorState.CURLED_SLEEP -> CatSpritePose.CURLED_SLEEP to false
            CatBehaviorState.MANUAL_REACT -> {
                when {
                    snap.tapReactionKind == "HOLD_LEDGE_TAP" -> CatSpritePose.EDGE_DANGLE to facingLeft
                    outfit == CompanionOutfit.CLASSIC_SUIT -> CatSpritePose.OUTFIT_SUIT to false
                    outfit == CompanionOutfit.CHIC_HOODIE -> CatSpritePose.OUTFIT_HOODIE to false
                    outfit == CompanionOutfit.WARM_OUTING -> CatSpritePose.OUTFIT_OUTDOOR to facingLeft
                    snap.breed == CompanionCharacter.CAT_KOSHORT && snap.tapReactionProgress < 0.65f -> {
                        CatSpritePose.STEP_UP_RIGHT to facingLeft
                    }
                    snap.breed == CompanionCharacter.CAT_CHEESE && snap.tapReactionProgress < 0.60f -> {
                        CatSpritePose.CROUCH_RIGHT to facingLeft
                    }
                    else -> CatSpritePose.FRONT_IDLE to false
                }
            }
            CatBehaviorState.OBSERVE -> {
                when (outfit) {
                    CompanionOutfit.CLASSIC_SUIT -> CatSpritePose.OUTFIT_SUIT to false
                    CompanionOutfit.CHIC_HOODIE -> CatSpritePose.OUTFIT_HOODIE to false
                    CompanionOutfit.WARM_OUTING -> CatSpritePose.OUTFIT_OUTDOOR to facingLeft
                    else -> when (snap.facingView) {
                        FacingView.LEFT -> CatSpritePose.SIDE_LEFT_IDLE to false
                        FacingView.RIGHT -> CatSpritePose.SIDE_RIGHT_IDLE to false
                        FacingView.BACK -> CatSpritePose.BACK_IDLE to false
                        FacingView.FRONT -> CatSpritePose.FRONT_IDLE to false
                    }
                }
            }
        }

        return CatSpriteSelection(
            breedKey = key,
            pose = pose,
            mirrorX = mirror,
            assetPath = "cats/$key/${pose.id}.png"
        )
    }

    /**
     * Computes exact screen-space sprite rect + tight head/torso hitboxes for the current frame.
     * Both renderer and touch hit-tester call THIS exact function so hitboxes match the last drawn frame 1:1!
     */
    fun computeLayout(
        snap: CatFrameSnapshot,
        outfit: CompanionOutfit,
        metaProvider: (CompanionCharacter, CatSpritePose) -> CatSpriteMeta = ::defaultMeta,
        standRefHeightPxProvider: (CompanionCharacter) -> Int = { defaultStandHeightPx },
        minTapTargetPx: Float = 0f,
        usedFallback: Boolean = false
    ): CatRenderLayout {
        val selection = selectPose(snap, outfit)
        val meta = metaProvider(snap.breed, selection.pose)
        val refStandH = standRefHeightPxProvider(snap.breed).coerceAtLeast(120)

        // Uniform scale derived strictly from standing height (sole to ear tips): preserves exact kitten proportions!
        val uniformScale = (snap.heightPx / refStandH.toFloat()).coerceIn(0.15f, 3.0f)
        val drawW = meta.width * uniformScale
        val drawH = meta.height * uniformScale

        val anchorX = when (selection.pose) {
            CatSpritePose.FRONT_IDLE,
            CatSpritePose.BACK_IDLE,
            CatSpritePose.OUTFIT_SUIT,
            CatSpritePose.OUTFIT_HOODIE -> snap.chest.x
            else -> snap.centerOfMass.x
        }
        val groundY = when {
            snap.chestPinned && (
                snap.state == CatBehaviorState.EDGE_DANGLE ||
                    snap.state == CatBehaviorState.LOAF_REST ||
                    snap.state == CatBehaviorState.CURLED_SLEEP ||
                    snap.state == CatBehaviorState.KNEAD ||
                    snap.state == CatBehaviorState.PAW_POKE ||
                    snap.state == CatBehaviorState.DESCEND_LOOK
                ) -> snap.chestContact.y
            snap.chestPinned && snap.state == CatBehaviorState.MANUAL_REACT -> snap.chestContact.y
            else -> CatRigSpec.standingSoleYFromChest(snap.chest.y, snap.heightPx)
        }

        val effectiveAnchorU = if (selection.mirrorX) (1f - meta.centerAnchorX) else meta.centerAnchorX
        val left = anchorX - drawW * effectiveAnchorU
        val top = groundY - drawH * meta.groundAnchorY
        val spriteRect = WorldRect(left, top, left + drawW, top + drawH)

        fun mapBox(u0: Float, v0: Float, u1: Float, v1: Float): WorldRect {
            val mu0 = if (selection.mirrorX) (1f - u1) else u0
            val mu1 = if (selection.mirrorX) (1f - u0) else u1
            return WorldRect(
                left = left + drawW * mu0,
                top = top + drawH * v0,
                right = left + drawW * mu1,
                bottom = top + drawH * v1
            )
        }

        val pose = selection.pose
        val headRect = mapBox(pose.headU0, pose.headV0, pose.headU1, pose.headV1)
        val torsoRect = mapBox(pose.torsoU0, pose.torsoV0, pose.torsoU1, pose.torsoV1)

        var cLeft = min(headRect.left, torsoRect.left)
        var cTop = min(headRect.top, torsoRect.top)
        var cRight = max(headRect.right, torsoRect.right)
        var cBottom = max(headRect.bottom, torsoRect.bottom)

        // Small characters get a gentle minimum tap target expansion centered on head+torso
        if (minTapTargetPx > 0f) {
            val w = cRight - cLeft
            val h = cBottom - cTop
            if (w < minTapTargetPx) {
                val pad = (minTapTargetPx - w) * 0.5f
                cLeft -= pad; cRight += pad
            }
            if (h < minTapTargetPx) {
                val pad = (minTapTargetPx - h) * 0.5f
                cTop -= pad; cBottom += pad
            }
        }

        return CatRenderLayout(
            selection = selection,
            spriteRect = spriteRect,
            headHitRect = headRect,
            torsoHitRect = torsoRect,
            combinedHitRect = WorldRect(cLeft, cTop, cRight, cBottom),
            anchorX = anchorX,
            groundY = groundY,
            srcWidthPx = meta.width,
            srcHeightPx = meta.height,
            uniformScale = uniformScale,
            usedFallbackGraphic = usedFallback
        )
    }

    /**
     * Exact head/torso hit test in overlay world coordinates against the last rendered sprite layout.
     * Excludes tail tips, shadows, and transparent padding!
     */
    fun hitTest(layout: CatRenderLayout, worldX: Float, worldY: Float, padPx: Float = 0f): CatHitZone {
        val headHit = worldX in (layout.headHitRect.left - padPx)..(layout.headHitRect.right + padPx) &&
            worldY in (layout.headHitRect.top - padPx)..(layout.headHitRect.bottom + padPx)
        if (headHit) return CatHitZone.HEAD

        val torsoHit = worldX in (layout.torsoHitRect.left - padPx)..(layout.torsoHitRect.right + padPx) &&
            worldY in (layout.torsoHitRect.top - padPx)..(layout.torsoHitRect.bottom + padPx)
        if (torsoHit) return CatHitZone.TORSO

        return CatHitZone.MISS
    }
}

enum class CatHitZone { HEAD, TORSO, MISS }

data class CatPuppetPartSpec(
    val width: Int,
    val height: Int,
    val pivotU: Float,
    val pivotV: Float,
    val attachX: Float = 0f,
    val attachY: Float = 0f
)

data class CatPuppetRig(
    val breedKey: String,
    val refWidth: Int,
    val refHeight: Int,
    val tail: CatPuppetPartSpec,
    val legHind: CatPuppetPartSpec,
    val legFront: CatPuppetPartSpec,
    val torso: CatPuppetPartSpec,
    val head: CatPuppetPartSpec
)

/**
 * Android asset loader & memory cache for the 48 real transparent cat PNG sprites
 * PLUS 24 photographic 2D puppet parts + persistent outfit overlays (`assets/cats/<breed>/parts/`).
 * Decodes each asset ONCE on demand (zero per-frame allocations).
 */
class CatSpriteAtlas(private val context: Context) {
    private val metaByBreed: MutableMap<String, Map<CatSpritePose, CatSpriteMeta>> = mutableMapOf()
    private val standRefHeightByBreed: MutableMap<String, Int> = mutableMapOf()
    private val bitmapCache = android.util.LruCache<String, ImageBitmap>(36)
    private val missingPaths = mutableSetOf<String>()
    private val puppetRigCache: MutableMap<String, CatPuppetRig?> = mutableMapOf()

    init {
        loadManifest()
    }

    private fun loadManifest() {
        runCatching {
            val raw = context.assets.open("cats/manifest.json").bufferedReader().use { it.readText() }
            val root = JSONObject(raw)
            val breedsObj = root.optJSONObject("breeds") ?: return
            val keys = breedsObj.keys()
            while (keys.hasNext()) {
                val breedKey = keys.next()
                val breedObj = breedsObj.optJSONObject(breedKey) ?: continue
                val posesObj = breedObj.optJSONObject("poses") ?: continue
                val poseMap = mutableMapOf<CatSpritePose, CatSpriteMeta>()
                for (pose in CatSpritePose.entries) {
                    val pObj = posesObj.optJSONObject(pose.id) ?: continue
                    poseMap[pose] = CatSpriteMeta(
                        pose = pose,
                        assetPath = pObj.optString("assetPath", "cats/$breedKey/${pose.id}.png"),
                        width = pObj.optInt("width", 260),
                        height = pObj.optInt("height", 260),
                        srcX = pObj.optInt("srcX", 0),
                        srcY = pObj.optInt("srcY", 0),
                        srcW = pObj.optInt("srcW", 260),
                        srcH = pObj.optInt("srcH", 260),
                        centerAnchorX = pObj.optDouble("centerAnchorX", pose.defaultCenterAnchorX.toDouble()).toFloat(),
                        groundAnchorY = pObj.optDouble("groundAnchorY", pose.defaultGroundAnchorY.toDouble()).toFloat()
                    )
                }
                metaByBreed[breedKey] = poseMap
                val standH = poseMap[CatSpritePose.SIDE_RIGHT_IDLE]?.height
                    ?: poseMap[CatSpritePose.FRONT_IDLE]?.height
                    ?: 262
                standRefHeightByBreed[breedKey] = standH
            }
        }
    }

    fun getPuppetRig(breed: CompanionCharacter): CatPuppetRig? {
        val key = CatSpriteLayoutSolver.breedKey(breed)
        if (puppetRigCache.containsKey(key)) return puppetRigCache[key]
        val rig = runCatching {
            val raw = context.assets.open("cats/$key/parts/rig.json").bufferedReader().use { it.readText() }
            val root = JSONObject(raw)
            fun parsePart(name: String): CatPuppetPartSpec {
                val o = root.getJSONObject(name)
                return CatPuppetPartSpec(
                    width = o.optInt("w", 100),
                    height = o.optInt("h", 100),
                    pivotU = o.optDouble("pivotU", 0.5).toFloat(),
                    pivotV = o.optDouble("pivotV", 0.5).toFloat(),
                    attachX = o.optDouble("attachX", 0.0).toFloat(),
                    attachY = o.optDouble("attachY", 0.0).toFloat()
                )
            }
            CatPuppetRig(
                breedKey = key,
                refWidth = root.optInt("refWidth", 310),
                refHeight = root.optInt("refHeight", 260),
                tail = parsePart("tail"),
                legHind = parsePart("legHind"),
                legFront = parsePart("legFront"),
                torso = parsePart("torso"),
                head = parsePart("head")
            )
        }.getOrNull()
        puppetRigCache[key] = rig
        return rig
    }

    fun getPuppetPartBitmap(breed: CompanionCharacter, filename: String): ImageBitmap? {
        val key = CatSpriteLayoutSolver.breedKey(breed)
        return getBitmap("cats/$key/parts/$filename")
    }

    fun getMeta(breed: CompanionCharacter, pose: CatSpritePose): CatSpriteMeta {
        val key = CatSpriteLayoutSolver.breedKey(breed)
        return metaByBreed[key]?.get(pose) ?: CatSpriteLayoutSolver.defaultMeta(breed, pose)
    }

    fun getStandRefHeightPx(breed: CompanionCharacter): Int {
        val key = CatSpriteLayoutSolver.breedKey(breed)
        return standRefHeightByBreed[key] ?: 262
    }

    fun getBitmap(assetPath: String): ImageBitmap? {
        bitmapCache.get(assetPath)?.let { return it }
        if (assetPath in missingPaths) return null
        val loaded = runCatching {
            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
        if (loaded != null) {
            bitmapCache.put(assetPath, loaded)
        } else {
            missingPaths.add(assetPath)
        }
        return loaded
    }

    fun computeLayout(
        snap: CatFrameSnapshot,
        outfit: CompanionOutfit,
        minTapTargetPx: Float = 0f
    ): CatRenderLayout {
        val selection = CatSpriteLayoutSolver.selectPose(snap, outfit)
        val hasBmp = getBitmap(selection.assetPath) != null
        return CatSpriteLayoutSolver.computeLayout(
            snap = snap,
            outfit = outfit,
            metaProvider = ::getMeta,
            standRefHeightPxProvider = ::getStandRefHeightPx,
            minTapTargetPx = minTapTargetPx,
            usedFallback = !hasBmp
        )
    }

    companion object {
        @Volatile
        private var shared: CatSpriteAtlas? = null

        fun getInstance(context: Context): CatSpriteAtlas =
            shared ?: synchronized(this) {
                shared ?: CatSpriteAtlas(context.applicationContext).also { shared = it }
            }
    }
}

@Composable
fun rememberCatSpriteAtlas(): CatSpriteAtlas {
    val context = LocalContext.current.applicationContext
    return remember(context) { CatSpriteAtlas.getInstance(context) }
}
