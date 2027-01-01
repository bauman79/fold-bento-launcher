package com.personal.foldbento.ui

/**
 * Height rules of one row in the unfolded two-column layout. All values share one unit (px or dp).
 * [floor] is the smallest height a scrolling card may be cut to; rows that cannot scroll use [natural].
 */
internal data class BentoRowSpec(
    val natural: Int,
    val floor: Int = natural,
    val grow: Int = 0
)

/**
 * Final row heights for both columns.
 * 1. Nothing is cut while it fits on the screen. Only a column taller than [viewport] gives up
 *    height, and only from cards that scroll inside.
 * 2. The shorter column grows towards the taller one, each row within its own limit.
 * 3. A small remainder ([snap]) is absorbed so both bottom lines meet; a large one is left open,
 *    because one card stretched to half a screen looks broken.
 */
internal fun balanceBentoColumns(
    left: List<BentoRowSpec>,
    right: List<BentoRowSpec>,
    gap: Int,
    viewport: Int,
    snap: Int
): Pair<IntArray, IntArray> {
    val l = IntArray(left.size) { left[it].natural }
    val r = IntArray(right.size) { right[it].natural }
    fun total(h: IntArray) = if (h.isEmpty()) 0 else h.sum() + (h.size - 1) * gap

    fun cut(h: IntArray, specs: List<BentoRowSpec>, amount: Int) =
        share(amount, specs.indices.map { (h[it] - specs[it].floor).coerceAtLeast(0) })
            .forEachIndexed { i, v -> h[i] -= v }

    if (viewport > 0) {
        cut(l, left, total(l) - viewport)
        cut(r, right, total(r) - viewport)
    }
    if (l.isEmpty() || r.isEmpty()) return l to r

    val leftShort = total(l) < total(r)
    val short = if (leftShort) l else r
    val shortSpecs = if (leftShort) left else right
    val tall = if (leftShort) r else l
    val tallSpecs = if (leftShort) right else left

    share(total(tall) - total(short), shortSpecs.map { it.grow }).forEachIndexed { i, v -> short[i] += v }

    var rest = total(tall) - total(short)
    if (rest in 1..snap) {
        // On a full screen, prefer hiding a few scrollable pixels over adding empty space.
        // With room to spare nothing is hidden.
        if (viewport <= 0 || total(tall) >= viewport) cut(tall, tallSpecs, rest)
        rest = total(tall) - total(short)
        val widest = shortSpecs.indices.maxBy { shortSpecs[it].grow }
        // A column of folded tiles cannot grow; leave it short instead of stretching a tile.
        if (rest > 0 && shortSpecs[widest].grow > 0) short[widest] += rest
    }
    return l to r
}

/** Splits [amount] in proportion to [caps] without exceeding any of them. */
private fun share(amount: Int, caps: List<Int>): IntArray {
    val out = IntArray(caps.size)
    val sum = caps.sum()
    if (amount <= 0 || sum <= 0) return out
    val give = minOf(amount, sum)
    for (i in caps.indices) out[i] = (give.toLong() * caps[i] / sum).toInt()
    var left = give - out.sum()
    for (i in caps.indices) {
        val extra = minOf(left, caps[i] - out[i])
        out[i] += extra
        left -= extra
    }
    return out
}
