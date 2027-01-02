package com.personal.foldbento.companion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * The swordsman's pictures: size, and the point that stands on the ground (for the seat, the point that rests on the edge).
 * Everything faces right. The numbers are pixels of the packed picture; a standing pose is [SAMURAI_TALL] high.
 */
enum class SamuraiPose(val w: Int, val h: Int, val ax: Int, val ay: Int) {
    WALK_1(217, 417, 108, 414),
    WALK_2(148, 420, 85, 417),
    WALK_3(219, 411, 103, 408),
    WALK_4(169, 417, 103, 414),
    RUN_1(236, 314, 124, 311),
    RUN_2(222, 261, 117, 258),
    RUN_3(237, 259, 122, 256),
    RUN_4(197, 301, 100, 298),
    CROUCH(206, 220, 100, 217),
    JUMP(201, 242, 105, 239),
    LAND(225, 178, 124, 175),
    CLIMB_1(178, 422, 82, 419),
    CLIMB_2(185, 418, 92, 415),
    HANG(137, 399, 67, 396),
    PEEK(64, 97, 3, 94),
    KNEEL(227, 222, 123, 219),
    GRIP(224, 394, 107, 391),
    DRAW(241, 340, 119, 337),
    RAISE(220, 405, 109, 402),
    CUT_STOP(232, 313, 106, 310),
    SHEATHE(162, 402, 90, 399),
    FOLD_ARMS(144, 409, 71, 406),
    LOOK_BACK(199, 413, 114, 410),
    HOLD_BRIM(174, 407, 89, 404),
    BLADE_ON_SHOULDER(198, 405, 104, 402),
    SIT_ON_EDGE(237, 329, 104, 230),
    MEDITATE(230, 247, 113, 244),
    DOZE(229, 232, 115, 229);

    val file: String get() = name.lowercase()
}

const val SAMURAI_TALL = 405f
const val STRAW_TALL = 324f

/** A bundle of straw on the ground. [since] counts from its arrival, [fallen] from the moment its top lets go. */
data class Straw(val x: Float, val y: Float, val away: Int, val since: Float = 0f, val cut: Boolean = false, val fallen: Float = -1f)

data class SamuraiFrame(
    val pose: SamuraiPose = SamuraiPose.FOLD_ARMS,
    val before: SamuraiPose? = null,
    /** 0..1: how far [pose] has taken over from [before]. */
    val taken: Float = 1f,
    val x: Float = 0f,
    val y: Float = 0f,
    val tall: Float = 200f,
    /** 1 looks right, -1 left. */
    val facing: Int = 1,
    val stretch: Float = 1f,
    val grounded: Boolean = true,
    /** Only what lies inside is seen; he is behind something. */
    val window: WorldRect? = null,
    val hidden: Boolean = false,
    val straw: Straw? = null,
    /** 0..1 while the blade's path glows. */
    val slash: Float = -1f,
    val word: String = "",
    val wordAlpha: Float = 0f
) {
    /** Where a finger finds him, or null while he hides. */
    fun body(least: Float): WorldRect? {
        if (hidden) return null
        val k = tall / SAMURAI_TALL
        val top = y - pose.ay * k
        val wide = max(tall * .44f, least)
        val seen = WorldRect(x - wide / 2, top + tall * .06f, x + wide / 2, max(y, top + least))
        val w = window ?: return seen
        val r = WorldRect(max(seen.left, w.left), max(seen.top, w.top), min(seen.right, w.right), min(seen.bottom, w.bottom))
        return r.takeIf { it.width > 4f && it.height > 4f }
    }
}

/**
 * What the swordsman does by himself: wanders, climbs the cards, hides behind them, cuts straw and poses.
 * He follows a list of [Act]s; when it runs out, [plan] writes the next one. No Android, so it can be played in a test.
 */
class SamuraiEngine(seed: Long = 7301L) {
    private sealed interface Act {
        data class Hold(val pose: SamuraiPose, val sec: Float, val word: String = "", val turn: Int = 0) : Act
        data class Go(val x: Float, val run: Boolean) : Act
        data class Leap(val x: Float, val y: Float, val ledge: String?, val hop: Float, val air: SamuraiPose = SamuraiPose.JUMP) : Act
        data class Climb(val y: Float, val ledge: String) : Act
        /** Lets himself down behind the card he stands on, and comes back up. */
        data object Sink : Act
        data object Rise : Act
        data class Peek(val wall: Float, val side: Int, val y: Float, val sec: Float) : Act
        data class Gone(val sec: Float) : Act
        data class Drop(val straw: Straw) : Act
        data object Cut : Act
        data object Settle : Act
    }

    private val rng = Random(seed)
    private val todo = ArrayDeque<Act>()
    private var act: Act? = null
    private var t = 0f
    private var fromX = 0f
    private var fromY = 0f
    private var placed = false
    private var x = 0f
    private var y = 0f
    private var tall = 200f
    private var facing = 1
    private var ledge: String? = null
    private var ledgeTop = 0f
    private var pose = SamuraiPose.FOLD_ARMS
    private var before: SamuraiPose? = null
    private var poseAge = 1f
    private var stride = 0f
    private var life = 0f
    private var straw: Straw? = null
    private var slash = -1f
    private var word = ""
    private var wordAge = 9f
    private var behind: WorldRect? = null
    private var hidden = false
    private var inAir = false
    private var held = false
    private var talking: com.personal.foldbento.voice.VoiceSessionState = com.personal.foldbento.voice.VoiceSessionState.IDLE
    private var ledgeStay = 0
    private var last = ""
    private var size = 0f to 0f

    /** Nothing but breathing happens, so fewer frames will do. */
    val calm: Boolean get() = act is Act.Hold && straw == null && slash < 0f && poseAge > .15f && !held && wordAge > WORD_SEC
    val onLedge: Boolean get() = ledge != null

    fun setTalking(state: com.personal.foldbento.voice.VoiceSessionState) {
        val was = talking.isActive
        talking = state
        if (state.isActive && !was) hurry()
    }

    /** Drops what was planned but leaves him somewhere he can be seen. */
    private fun hurry() {
        todo.clear()
        straw = straw?.takeIf { it.cut }?.let { if (it.fallen < 0f) it.copy(fallen = 0f) else it }
        if (behind != null || hidden) {
            if (ledge != null) act = Act.Rise else { hidden = false; behind = null; act = Act.Go(x.coerceIn(tall, max(tall, size.first - tall)), false) }
            begin()
        } else if (act is Act.Hold || act is Act.Climb) act = null
    }

    private fun left(s: CompanionStage) = s.safeLeftPx + tall * .30f
    private fun right(s: CompanionStage) = s.safeRightPx - tall * .30f

    private fun tallOf(s: CompanionStage, tuning: CompanionTuning) = tuning.heightDp.coerceIn(56f, 112f) * 1.25f * s.density

    fun place(s: CompanionStage, tuning: CompanionTuning) {
        tall = tallOf(s, tuning)
        if (!placed || size != s.widthPx to s.heightPx) {
            size = s.widthPx to s.heightPx
            x = (if (!placed) s.widthPx * .3f else x).coerceIn(left(s), max(left(s), right(s)))
            placed = true
            toFloor(s)
        } else if (ledge != null && s.widgets.none { it.id == ledge }) toFloor(s)
    }

    private fun toFloor(s: CompanionStage) {
        todo.clear(); act = null; ledge = null; behind = null; hidden = false; inAir = false; straw = null; slash = -1f
        y = s.floorYPx; show(SamuraiPose.FOLD_ARMS)
    }

    private fun show(p: SamuraiPose) { if (p != pose) { before = pose; pose = p; poseAge = 0f } }
    private fun say(w: String) { if (w.isNotEmpty()) { word = w; wordAge = 0f } }

    fun frame(reduced: Boolean = false): SamuraiFrame {
        val still = act is Act.Hold && !reduced
        val breath = if (!still) 1f else 1f + (if (pose == SamuraiPose.DOZE) .014f else .007f) * sin(life * 2f * PI.toFloat() / (if (pose == SamuraiPose.DOZE) 4.6f else 3.4f))
        // Steps and sword strokes change at once; quiet poses melt into each other.
        val melt = if (still && before != null && poseAge < MELT) poseAge / MELT else 1f
        val a = when { wordAge < .15f -> wordAge / .15f; wordAge < WORD_SEC - .4f -> 1f; wordAge < WORD_SEC -> (WORD_SEC - wordAge) / .4f; else -> 0f }
        return SamuraiFrame(pose, before.takeIf { melt < 1f }, melt, x, y, tall, facing, breath, !inAir && behind == null && !held, behind, hidden, straw, slash, word, a)
    }

    fun step(dtRaw: Float, s: CompanionStage, tuning: CompanionTuning): SamuraiFrame {
        val dt = dtRaw.coerceIn(0f, if (calm) .5f else .1f)
        if (!placed) place(s, tuning)
        tall = tallOf(s, tuning)
        life += dt; poseAge += dt; wordAge += dt
        if (slash >= 0f) { slash += dt / .32f; if (slash >= 1f) slash = -1f }
        straw = straw?.let { b -> b.copy(since = b.since + dt, fallen = if (b.fallen >= 0f) b.fallen + dt else b.fallen) }?.takeIf { it.fallen < STRAW_GONE && it.since < 40f }
        if (held) { show(SamuraiPose.HANG); return frame() }
        follow(s)
        if (act == null) {
            // Interrupted on the way up: nothing holds him there.
            if (todo.isEmpty() && ledge == null && inAir) todo += listOf(Act.Leap(x.coerceIn(left(s), max(left(s), right(s))), s.floorYPx, null, .05f), Act.Hold(SamuraiPose.LAND, .3f))
            if (todo.isEmpty()) plan(s, tuning); act = todo.removeFirstOrNull(); begin() }
        t += dt
        when (val a = act) {
            is Act.Hold -> if (t >= a.sec) done()
            is Act.Go -> {
                val v = tall * (if (a.run) 2.5f else .62f) * (.9f + tuning.activityLevel * .4f)
                val d = a.x - x
                facing = if (d >= 0) 1 else -1
                val m = min(abs(d), v * dt)
                x += m * facing; stride += m / tall
                show(if (a.run) RUN[(stride / .36f).toInt() % 4] else WALK[(stride / .17f).toInt() % 4])
                if (abs(a.x - x) < 1f) done()
            }
            is Act.Leap -> {
                val drop = a.y - fromY
                val sec = .30f + .17f * kotlin.math.sqrt(abs(drop) / tall) + .05f * abs(a.x - fromX) / tall
                val p = (t / sec).coerceAtMost(1f)
                inAir = true; ledge = null
                if (abs(a.x - fromX) > 2f) facing = if (a.x > fromX) 1 else -1
                x = fromX + (a.x - fromX) * p
                y = fromY + drop * (if (drop > 0) p * p else 1 - (1 - p) * (1 - p)) - 4 * a.hop * tall * p * (1 - p)
                show(a.air)
                if (p >= 1f) { inAir = a.ledge == null && a.y < s.floorYPx - 1f; x = a.x; y = a.y; ledge = a.ledge; a.ledge?.let { id -> ledgeTop = s.widgets.firstOrNull { w -> w.id == id }?.physicalRect?.top ?: a.y }; done() }
            }
            is Act.Climb -> {
                val m = min(y - a.y, tall * 1.05f * dt).coerceAtLeast(0f)
                y -= m; stride += m / tall; inAir = true
                show(if ((stride / .30f).toInt() % 2 == 0) SamuraiPose.CLIMB_1 else SamuraiPose.CLIMB_2)
                if (y <= a.y + .5f) done()
            }
            Act.Sink, Act.Rise -> {
                val p = (t / .7f).coerceAtMost(1f); val q = p * p * (3 - 2 * p)
                val depth = tall * 1.05f * (if (a == Act.Sink) q else 1 - q)
                y = ledgeTop + depth
                behind = WorldRect(0f, 0f, s.widthPx, ledgeTop); hidden = false
                show(SamuraiPose.FOLD_ARMS)
                if (p >= 1f) { if (a == Act.Rise) { behind = null; y = ledgeTop } else hidden = true; done() }
            }
            is Act.Peek -> {
                val p = when { t < .35f -> t / .35f; t < a.sec - .2f -> 1f; else -> ((a.sec - t) / .2f).coerceAtLeast(0f) }
                val q = p * p * (3 - 2 * p)
                facing = a.side; show(SamuraiPose.PEEK); hidden = false
                x = a.wall - a.side * tall * .17f * (1 - q); y = a.y
                behind = if (a.side > 0) WorldRect(a.wall, 0f, s.widthPx, s.heightPx) else WorldRect(0f, 0f, a.wall, s.heightPx)
                if (t >= a.sec) { hidden = true; x = fromX; done() }
            }
            is Act.Gone -> { hidden = true; if (t >= a.sec) { done(); if (todo.firstOrNull() is Act.Go) { hidden = false; behind = null; y = s.floorYPx } } }
            is Act.Drop -> { straw = a.straw; done() }
            Act.Cut -> {
                straw = straw?.copy(cut = true)
                if (slash < 0f && t <= dt * 1.5f) slash = 0f
                show(SamuraiPose.CUT_STOP)
                if (t >= 1f) done()
            }
            Act.Settle -> { straw = straw?.let { if (it.fallen < 0f) it.copy(fallen = 0f) else it }; done() }
            null -> {}
        }
        return frame(tuning.reducedMotion)
    }

    private fun begin() {
        t = 0f; fromX = x; fromY = y
        (act as? Act.Hold)?.let { show(it.pose); say(it.word); if (it.turn != 0) facing = it.turn }
    }

    private fun done() { act = null }

    /** Cards move when the page scrolls, and go away when the tab changes. */
    private fun follow(s: CompanionStage) {
        val climbing = act as? Act.Climb
        val id = ledge ?: climbing?.ledge ?: run { if (act !is Act.Leap && behind == null && !hidden && y != s.floorYPx && !inAir) y = s.floorYPx; return }
        val card = s.widgets.firstOrNull { it.id == id }?.physicalRect
        val moved = if (card == null) 0f else card.top - (if (climbing != null) climbing.y - tall * HANDS else ledgeTop)
        val gone = card == null || card.top < s.safeTopPx + tall * .5f || card.top > s.floorYPx - 4f || behind == null && (x < card.left || x > card.right)
        if (!gone && abs(moved) < .5f) return
        if (!gone && climbing == null) { ledgeTop = card!!.top; y += moved; fromY += moved; straw = straw?.let { it.copy(y = it.y + moved) }; return }
        todo.clear(); straw = null; behind = null; hidden = false; ledge = null
        act = Act.Leap(x.coerceIn(left(s), max(left(s), right(s))), s.floorYPx, null, .15f)
        todo += Act.Hold(SamuraiPose.LAND, .3f); begin()
    }

    // ---- what to do next ----

    private fun plan(s: CompanionStage, tuning: CompanionTuning) {
        if (talking.isActive) {
            val speaks = talking == com.personal.foldbento.voice.VoiceSessionState.SPEAKING || talking == com.personal.foldbento.voice.VoiceSessionState.LOCAL_SPEAKING
            val p = when {
                talking == com.personal.foldbento.voice.VoiceSessionState.THINKING || talking == com.personal.foldbento.voice.VoiceSessionState.SEARCHING -> SamuraiPose.HOLD_BRIM
                speaks && pose == SamuraiPose.SHEATHE -> SamuraiPose.FOLD_ARMS
                speaks -> SamuraiPose.SHEATHE
                else -> SamuraiPose.FOLD_ARMS
            }
            todo += Act.Hold(p, if (speaks) 2.2f else .5f); return
        }
        val eager = ((tuning.activityLevel - .15f) / .45f).coerceIn(0f, 1f)
        fun rest(short: Float, long: Float) = (short + rng.nextFloat() * (long - short)) * (1.7f - eager)
        if (tuning.reducedMotion) { todo += pose(rest(12f, 20f)); return }

        if (ledge != null) {
            ledgeStay++
            val card = s.widgets.firstOrNull { it.id == ledge }?.physicalRect ?: return toFloor(s)
            val lo = max(card.left + tall * .3f, left(s)); val hi = min(card.right - tall * .3f, right(s))
            val leave = ledgeStay > 1 + rng.nextInt(3)
            pick(
                "down" to if (leave) 6f else 0f,
                "sit" to if (last == "sit") 0f else 2.2f,
                "pose" to 1.4f,
                "hide" to if (last == "hide") .2f else 1.8f,
                "cut" to if (hi - lo > tall * 1.5f) .8f else 0f,
                "stroll" to if (hi - lo > tall * 1.2f) 1f else 0f
            ).let { what ->
                when (what) {
                    "down" -> down(s)
                    "sit" -> { todo += Act.Hold(SamuraiPose.SIT_ON_EDGE, rest(6f, 12f)); if (rng.nextBoolean()) todo += Act.Hold(SamuraiPose.HOLD_BRIM, 1.4f, "훗") }
                    "pose" -> todo += pose(rest(3f, 6f))
                    "hide" -> hideBehind(card, s)
                    "cut" -> cut(lo, hi, y)
                    "stroll" -> { todo += Act.Go(lo + rng.nextFloat() * (hi - lo), false); todo += pose(rest(2f, 4f)) }
                }
            }
            return
        }
        ledgeStay = 0
        val lo = left(s); val hi = max(lo, right(s))
        val up = CompanionGeometry.findClimbCandidates(s, tall, x).ifEmpty { ledges(s) }
        when (pick(
            "up" to if (up.isEmpty()) 0f else 2.6f,
            "cut" to if (hi - lo > tall * 1.5f) 2f else 0f,
            "pose" to if (last == "pose") .5f else 1.4f,
            "stroll" to 1.5f,
            "dash" to .5f + eager,
            "edge" to if (last == "edge") 0f else .7f,
            "nap" to .6f
        )) {
            "up" -> climb(up[if (up.size > 1 && rng.nextFloat() < .4f) 1 + rng.nextInt(up.size - 1) else 0], s)
            "cut" -> cut(lo, hi, s.floorYPx)
            "pose" -> todo += pose(rest(3f, 7f))
            "stroll" -> { todo += Act.Go(lo + rng.nextFloat() * (hi - lo), false); todo += pose(rest(2f, 5f)) }
            "dash" -> { todo += Act.Go(if (x - lo > hi - x) lo else hi, true); todo += Act.Hold(SamuraiPose.LAND, .35f); todo += Act.Hold(SamuraiPose.KNEEL, rest(1f, 2f)) }
            "edge" -> hideAtEdge(s)
            "nap" -> { todo += Act.Hold(SamuraiPose.MEDITATE, rest(5f, 9f)); if (rng.nextFloat() < .6f) { todo += Act.Hold(SamuraiPose.DOZE, rest(7f, 13f), "zZ"); todo += Act.Hold(SamuraiPose.KNEEL, .7f, "…!") } }
        }
    }

    private fun pick(vararg of: Pair<String, Float>): String {
        var r = rng.nextFloat() * of.sumOf { it.second.toDouble() }.toFloat()
        for ((k, w) in of) { r -= w; if (w > 0 && r <= 0f) { last = k; return k } }
        return of.first { it.second > 0 }.first.also { last = it }
    }

    private fun pose(sec: Float): Act.Hold {
        val p = listOf(SamuraiPose.FOLD_ARMS, SamuraiPose.HOLD_BRIM, SamuraiPose.BLADE_ON_SHOULDER, SamuraiPose.LOOK_BACK, SamuraiPose.MEDITATE).filter { it != pose }
        return Act.Hold(p[rng.nextInt(p.size)], sec, if (rng.nextFloat() < .25f) listOf("훗", "…", "흠").random(rng) else "")
    }

    /** Tops of cards he may stand on when no side of any card is free: he climbs its face instead. */
    private fun ledges(s: CompanionStage): List<ClimbRouteCandidate> = s.widgets.filter { w ->
        val r = w.physicalRect
        !w.excluded && !w.avoidPerchOcclusion && r.width > tall * .9f && r.top > s.safeTopPx + tall * 1.02f && r.top < s.floorYPx - tall * .2f
    }.map { w ->
        val r = w.physicalRect; val side = if (abs(r.left - x) < abs(r.right - x)) -1 else 1
        val lo = max(r.left + tall * .34f, left(s)); val hi = max(lo, min(r.right - tall * .34f, right(s)))
        ClimbRouteCandidate(w.id, r, w.cornerRadiusPx, side, if (side < 0) r.left else r.right, x, r.top, if (side < 0) lo else hi, lo, hi, s.floorYPx - r.top, 1f - abs(s.floorYPx - r.top - tall * 1.6f) / (tall * 6))
    }.sortedByDescending { it.priorityScore }

    private fun climb(c: ClimbRouteCandidate, s: CompanionStage) {
        val at = c.seatX.coerceIn(left(s), max(left(s), right(s)))
        todo += Act.Go(at, abs(at - x) > tall * 2.2f)
        todo += Act.Hold(SamuraiPose.CROUCH, .2f)
        val hands = c.ledgeTopY + tall * HANDS
        if (hands < s.floorYPx - tall * .25f) {
            val grab = s.floorYPx - tall * .5f
            if (grab > hands) { todo += Act.Leap(at, grab, null, .05f); todo += Act.Climb(hands, c.widgetId) } else todo += Act.Leap(at, hands, null, .05f)
            todo += Act.Hold(SamuraiPose.HANG, .35f)
        }
        todo += Act.Leap(at, c.ledgeTopY, c.widgetId, .22f)
        todo += Act.Hold(SamuraiPose.LAND, .22f)
    }

    private fun down(s: CompanionStage) {
        val to = (x + (if (rng.nextBoolean()) 1 else -1) * tall * (.5f + rng.nextFloat())).coerceIn(left(s), max(left(s), right(s)))
        todo += Act.Hold(SamuraiPose.CROUCH, .22f)
        todo += Act.Leap(to, s.floorYPx, null, .3f)
        todo += Act.Hold(SamuraiPose.LAND, .32f); todo += Act.Hold(SamuraiPose.KNEEL, .8f)
    }

    private fun hideBehind(card: WorldRect, s: CompanionStage) {
        todo += Act.Hold(SamuraiPose.LOOK_BACK, .9f); todo += Act.Sink; todo += Act.Gone(.6f + rng.nextFloat())
        // Out of the side, if there is a gap wide enough for a hat.
        val sides = listOf(-1 to card.left, 1 to card.right).filter { (side, wall) ->
            val gap = if (side < 0) wall - s.safeLeftPx else s.safeRightPx - wall
            val mid = card.top + tall * .9f
            gap > tall * .10f && s.widgets.none { o -> val r = o.physicalRect; r !== card && r.top < mid && r.bottom > mid - tall * .3f && (if (side < 0) r.right > wall - tall * .12f && r.right <= wall + 1 else r.left < wall + tall * .12f && r.left >= wall - 1) }
        }
        val deep = min(card.top + tall * (.5f + rng.nextFloat() * .9f), min(card.bottom, s.floorYPx) - tall * .05f)
        if (sides.isNotEmpty() && card.height > tall * .5f) { val (side, wall) = sides[rng.nextInt(sides.size)]; todo += Act.Peek(wall, side, deep, 1.8f); todo += Act.Gone(.5f) }
        todo += Act.Rise; todo += Act.Hold(SamuraiPose.FOLD_ARMS, 1.6f, "훗")
    }

    /** Off the screen, a look round the corner, and back. */
    private fun hideAtEdge(s: CompanionStage) {
        val right = s.safeRightPx >= s.widthPx - 1 && rng.nextBoolean()
        val wall = if (right) s.widthPx else 0f
        todo += Act.Go(if (right) s.widthPx + tall * .5f else -tall * .5f, true); todo += Act.Gone(.8f + rng.nextFloat())
        todo += Act.Peek(wall, if (right) -1 else 1, s.floorYPx - tall * .62f, 2f); todo += Act.Gone(.5f)
        todo += Act.Go(if (right) right(s) - tall * .4f else left(s) + tall * .4f, false); todo += Act.Hold(SamuraiPose.HOLD_BRIM, 1.5f)
    }

    /** The cut is over before the straw knows it: the top lets go only when the sword is back in its sheath. */
    private fun cut(lo: Float, hi: Float, ground: Float) {
        val dir = if (hi - x > x - lo) 1 else -1
        val room = (if (dir > 0) hi - x else x - lo) - tall * .1f
        val far = (tall * (.9f + rng.nextFloat() * 2.2f)).coerceIn(min(tall * .75f, room), max(room, tall * .75f))
        val at = (x + dir * far).coerceIn(lo, hi)
        todo += Act.Drop(Straw(at, ground, dir))
        todo += Act.Hold(SamuraiPose.LOOK_BACK, .75f, "…!", dir)
        val stand = at - dir * tall * REACH
        if ((stand - x) * dir > 2f) todo += Act.Go(stand, far > tall * 1.6f) else x = if ((stand - lo) >= 0 && stand <= hi) stand else x
        todo += Act.Hold(SamuraiPose.GRIP, .7f, turn = dir); todo += Act.Hold(SamuraiPose.DRAW, .13f); todo += Act.Hold(SamuraiPose.RAISE, .26f)
        todo += Act.Cut
        todo += Act.Hold(SamuraiPose.SHEATHE, .8f); todo += Act.Settle; todo += Act.Hold(SamuraiPose.SHEATHE, .9f)
        todo += Act.Hold(listOf(SamuraiPose.FOLD_ARMS, SamuraiPose.HOLD_BRIM, SamuraiPose.LOOK_BACK).random(rng), 2.4f, "훗")
    }

    // ---- touch ----

    fun tap(head: Boolean, s: CompanionStage) {
        if (talking.isActive || inAir || behind != null || hidden || act is Act.Cut || straw != null) return
        todo.clear(); act = null; if (!held) say("")
        val card = ledge?.let { id -> s.widgets.firstOrNull { it.id == id }?.physicalRect }
        val lo = max(left(s), card?.let { it.left + tall * .3f } ?: 0f); val hi = min(right(s), card?.let { it.right - tall * .3f } ?: Float.MAX_VALUE)
        if (!head && hi - lo > tall * 1.5f) cut(lo, hi, y)
        else todo += Act.Hold(if (pose == SamuraiPose.HOLD_BRIM) SamuraiPose.BLADE_ON_SHOULDER else SamuraiPose.HOLD_BRIM, 2.2f, listOf("훗", "무슨 일이지", "…").random(rng))
    }

    /** Carried by the finger, which is where his hands are. */
    fun carry(fingerX: Float, fingerY: Float) {
        held = true; todo.clear(); act = null; ledge = null; behind = null; hidden = false; straw = null; inAir = true
        x = fingerX; y = fingerY + tall * HANDS
    }

    fun letGo(s: CompanionStage) {
        if (!held) return
        held = false
        val card = s.widgets.filter { w -> val r = w.physicalRect; !w.excluded && !w.avoidPerchOcclusion && x > r.left + tall * .1f && x < r.right - tall * .1f && r.top > y - tall * .55f && r.top > s.safeTopPx + tall * 1.02f && r.top < s.floorYPx - tall * .2f }
            .minByOrNull { it.physicalRect.top }
        val to = if (card != null) x else x.coerceIn(left(s), max(left(s), right(s)))
        act = Act.Leap(to, card?.physicalRect?.top ?: s.floorYPx, card?.id, .03f); begin()
        todo += Act.Hold(SamuraiPose.LAND, .35f); todo += Act.Hold(SamuraiPose.HOLD_BRIM, 1.6f, "흠")
    }

    /** Twenty seconds of everything, for the settings' preview. */
    fun demo(s: CompanionStage, tuning: CompanionTuning) {
        place(s, tuning); toFloor(s)
        cut(left(s), max(left(s), right(s)), s.floorYPx)
        ledges(s).firstOrNull()?.let { c ->
            climb(c, s); ledgeStay = -2
            hideBehind(c.widgetRect, s); todo += Act.Hold(SamuraiPose.SIT_ON_EDGE, 4f)
        }
    }

    companion object {
        /** From the soles to the raised hands. */
        const val HANDS = .93f
        /** From him to the straw when he strikes. */
        const val REACH = .52f
        const val STRAW_GONE = 2.6f
        private const val MELT = .14f
        private const val WORD_SEC = 1.8f
        private val WALK = listOf(SamuraiPose.WALK_1, SamuraiPose.WALK_2, SamuraiPose.WALK_3, SamuraiPose.WALK_4)
        private val RUN = listOf(SamuraiPose.RUN_1, SamuraiPose.RUN_2, SamuraiPose.RUN_3, SamuraiPose.RUN_4)
    }
}
