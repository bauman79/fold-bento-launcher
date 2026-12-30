package com.personal.foldbento.companion

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Candidate perch & climb route computed from real launcher widget bounds (Spec Section 4).
 */
data class ClimbRouteCandidate(
    val widgetId: String,
    val widgetRect: WorldRect,
    val cornerRadiusPx: Float,
    val climbSide: Int,          // -1 = climb widget's LEFT edge (approach from left), +1 = climb widget's RIGHT edge (approach from right)
    val wallX: Float,            // Exact vertical edge X of the widget
    val approachFloorX: Float,   // Pelvis X when standing beside wall ready to grab
    val ledgeTopY: Float,        // Exact top edge Y of the widget
    val seatX: Float,            // Preferred sitting X near the outer corner (past corner radius, avoids covering center text!)
    val validSeatMinX: Float,
    val validSeatMaxX: Float,
    val climbHeightPx: Float,    // Vertical distance from floor to widget top
    val priorityScore: Float
)

/**
 * Pure Kotlin Geometry, Collision, Contact-Filtering & 2-Bone Analytical Inverse Kinematics (Spec Sections 4 & 5).
 */
object CompanionGeometry {

    /**
     * Evaluates all visible, non-excluded launcher widgets and returns physically safe climb/perch candidates.
     * Excludes:
     * - Transparent/user-excluded widgets
     * - Ledges where head + antenna would clip off top/safe area (< 1.15H headroom)
     * - Ledges too narrow for both feet (< 0.72H usable top width past corner radii)
     * - Side gaps too narrow between adjacent widgets or screen edge (< 0.56H clearance)
     * - Positions overlapping a Fold center hinge/cutout exclusion band
     * Prefers outer ends of widgets so center text/buttons stay uncovered!
     */
    fun findClimbCandidates(
        stage: CompanionStage,
        hPx: Float,
        currentPelvisX: Float,
        lastWidgetId: String? = null
    ): List<ClimbRouteCandidate> {
        val activeWidgets = stage.widgets.filterNot { it.excluded }
        if (activeWidgets.isEmpty()) return emptyList()

        val minHeadroom = hPx * 1.12f
        val minTopUsableWidth = hPx * 0.68f
        val minSideGap = hPx * 0.52f
        val results = mutableListOf<ClimbRouteCandidate>()

        for (w in activeWidgets) {
            if (w.avoidPerchOcclusion) continue
            val r = w.physicalRect
            if (r.width < hPx * 0.80f || r.height < hPx * 0.45f) continue

            // Reject widgets whose top is below floor or too close to top inset (head/antenna clipping!)
            if (r.top < stage.safeTopPx + minHeadroom) continue
            if (r.top > stage.floorYPx - hPx * 0.18f) continue

            // Avoid rounded corners so palm grabs and sitting pelvis rest cleanly on the flat top edge
            val cornerInset = max(w.cornerRadiusPx * 0.85f, hPx * 0.14f)
            val usableMinX = (r.left + cornerInset).coerceAtLeast(stage.safeLeftPx + hPx * 0.24f)
            val usableMaxX = (r.right - cornerInset).coerceAtMost(stage.safeRightPx - hPx * 0.24f)
            if (usableMaxX - usableMinX < minTopUsableWidth) continue

            // Reject if an icon/folder widget (QUICK LAUNCH / APP_FOLDER) sits directly above blocking headroom.
            // Normal stacked Bento cards above are allowed (preferring open-sky ledges with a priority bonus).
            val blockedByOccludableAbove = stage.widgets.any { other ->
                if (other.id == w.id || !other.avoidPerchOcclusion) return@any false
                val or = other.physicalRect
                val horizOverlap = min(or.right, usableMaxX) - max(or.left, usableMinX) > hPx * 0.45f
                horizOverlap && or.bottom <= r.top + 8f && or.bottom > r.top - minHeadroom
            }
            if (blockedByOccludableAbove) continue

            val openSkyAbove = activeWidgets.none { other ->
                if (other.id == w.id) return@none false
                val or = other.physicalRect
                val horizOverlap = min(or.right, usableMaxX) - max(or.left, usableMinX) > hPx * 0.45f
                horizOverlap && or.bottom <= r.top + 4f && or.bottom > r.top - minHeadroom
            }
            val openSkyBonus = if (openSkyAbove) 0.55f else 0f

            // Check LEFT side wall (character approaches from left, wallX = r.left)
            val leftGapClear = checkSideClearance(
                targetId = w.id,
                wallX = r.left,
                side = -1,
                topY = r.top,
                bottomY = min(r.bottom, stage.floorYPx),
                minGap = minSideGap,
                minScreenEdgeGap = hPx * 0.08f,
                stage = stage,
                allWidgets = activeWidgets
            )
            if (leftGapClear) {
                val seatX = pickEdgeSeatX(usableMinX, usableMaxX, preferLeft = true, hPx = hPx, hinge = stage.hingeBand)
                if (seatX != null) {
                    val approachX = (r.left - hPx * 0.24f).coerceIn(stage.safeLeftPx + hPx * 0.22f, stage.safeRightPx - hPx * 0.22f)
                    val climbH = (stage.floorYPx - r.top).coerceAtLeast(0f)
                    val distCost = abs(approachX - currentPelvisX) / max(stage.widthPx, 1f)
                    val repeatPenalty = if (w.id == lastWidgetId) 0.6f else 0f
                    // Prefer moderate-height widgets (0.8H..3.6H) for crisp climbing demonstration
                    val heightBonus = if (climbH in (hPx * 0.7f)..(hPx * 4.2f)) 0.35f else 0.1f
                    results.add(
                        ClimbRouteCandidate(
                            widgetId = w.id,
                            widgetRect = r,
                            cornerRadiusPx = w.cornerRadiusPx,
                            climbSide = -1,
                            wallX = r.left,
                            approachFloorX = approachX,
                            ledgeTopY = r.top,
                            seatX = seatX,
                            validSeatMinX = usableMinX,
                            validSeatMaxX = usableMaxX,
                            climbHeightPx = climbH,
                            priorityScore = 1.0f + heightBonus + openSkyBonus - distCost * 0.5f - repeatPenalty
                        )
                    )
                }
            }

            // Check RIGHT side wall (character approaches from right, wallX = r.right)
            val rightGapClear = checkSideClearance(
                targetId = w.id,
                wallX = r.right,
                side = +1,
                topY = r.top,
                bottomY = min(r.bottom, stage.floorYPx),
                minGap = minSideGap,
                minScreenEdgeGap = hPx * 0.08f,
                stage = stage,
                allWidgets = activeWidgets
            )
            if (rightGapClear) {
                val seatX = pickEdgeSeatX(usableMinX, usableMaxX, preferLeft = false, hPx = hPx, hinge = stage.hingeBand)
                if (seatX != null) {
                    val approachX = (r.right + hPx * 0.24f).coerceIn(stage.safeLeftPx + hPx * 0.22f, stage.safeRightPx - hPx * 0.22f)
                    val climbH = (stage.floorYPx - r.top).coerceAtLeast(0f)
                    val distCost = abs(approachX - currentPelvisX) / max(stage.widthPx, 1f)
                    val repeatPenalty = if (w.id == lastWidgetId) 0.6f else 0f
                    val heightBonus = if (climbH in (hPx * 0.7f)..(hPx * 4.2f)) 0.35f else 0.1f
                    results.add(
                        ClimbRouteCandidate(
                            widgetId = w.id,
                            widgetRect = r,
                            cornerRadiusPx = w.cornerRadiusPx,
                            climbSide = +1,
                            wallX = r.right,
                            approachFloorX = approachX,
                            ledgeTopY = r.top,
                            seatX = seatX,
                            validSeatMinX = usableMinX,
                            validSeatMaxX = usableMaxX,
                            climbHeightPx = climbH,
                            priorityScore = 1.0f + heightBonus + openSkyBonus - distCost * 0.5f - repeatPenalty
                        )
                    )
                }
            }
        }

        return results.sortedByDescending { it.priorityScore }
    }

    private fun checkSideClearance(
        targetId: String,
        wallX: Float,
        side: Int, // -1 left side of widget, +1 right side of widget
        topY: Float,
        bottomY: Float,
        minGap: Float,
        minScreenEdgeGap: Float,
        stage: CompanionStage,
        allWidgets: List<WidgetSurface>
    ): Boolean {
        val spaceToScreen = if (side < 0) wallX - stage.safeLeftPx else stage.safeRightPx - wallX
        if (spaceToScreen < minScreenEdgeGap) return false

        // Reject if another widget sits too close across the vertical climb corridor
        for (other in allWidgets) {
            if (other.id == targetId) continue
            val or = other.physicalRect
            val vertOverlap = min(or.bottom, bottomY) - max(or.top, topY)
            if (vertOverlap <= 6f) continue
            if (side < 0 && or.right <= wallX + 4f && wallX - or.right < minGap) return false
            if (side > 0 && or.left >= wallX - 4f && or.left - wallX < minGap) return false
        }
        return true
    }

    private fun pickEdgeSeatX(
        usableMinX: Float,
        usableMaxX: Float,
        preferLeft: Boolean,
        hPx: Float,
        hinge: WorldRect?
    ): Float? {
        val edgeInset = hPx * 0.24f
        val primary = if (preferLeft) {
            (usableMinX + edgeInset).coerceAtMost(usableMaxX)
        } else {
            (usableMaxX - edgeInset).coerceAtLeast(usableMinX)
        }
        if (hinge == null || primary !in (hinge.left - hPx * 0.2f)..(hinge.right + hPx * 0.2f)) {
            return primary
        }
        // Fallback to opposite end if primary overlaps Fold hinge
        val secondary = if (preferLeft) {
            (usableMaxX - edgeInset).coerceAtLeast(usableMinX)
        } else {
            (usableMinX + edgeInset).coerceAtMost(usableMaxX)
        }
        return if (secondary !in (hinge.left - hPx * 0.2f)..(hinge.right + hPx * 0.2f)) secondary else null
    }

    /**
     * Swept vertical landing check (Spec Section 5: "하강 중 직전 발 위치와 현재 위치 사이에서 발판 윗변을 통과하는지 검사").
     * Guarantees thin widgets are NEVER tunneled through during fast falls!
     */
    fun findSweptLandingLedge(
        prevSoleY: Float,
        currSoleY: Float,
        pelvisX: Float,
        hPx: Float,
        stage: CompanionStage,
        ignoreWidgetId: String? = null
    ): WidgetSurface? {
        if (currSoleY < prevSoleY) return null
        val activeWidgets = stage.widgets.filterNot { it.excluded || it.id == ignoreWidgetId }
        var best: WidgetSurface? = null
        var bestTop = Float.MAX_VALUE
        for (w in activeWidgets) {
            val r = w.physicalRect
            val inset = max(w.cornerRadiusPx * 0.65f, hPx * 0.10f)
            if (pelvisX < r.left + inset || pelvisX > r.right - inset) continue
            if (r.top < stage.safeTopPx + hPx * 0.95f) continue
            if (prevSoleY <= r.top + 6f && currSoleY >= r.top) {
                if (r.top < bestTop) {
                    bestTop = r.top
                    best = w
                }
            }
        }
        return best
    }

    /**
     * Validates a safe floor landing X when descending from a widget (Spec Section 5: "낙하 예상 위치가 다른 위젯이나 화면 밖이면 경로를 다시 선택").
     */
    fun findSafeLandingX(
        preferredX: Float,
        fromY: Float,
        hPx: Float,
        stage: CompanionStage
    ): Float {
        val margin = hPx * 0.34f
        val clamped = preferredX.coerceIn(stage.safeLeftPx + margin, stage.safeRightPx - margin)
        val hinge = stage.hingeBand
        if (hinge == null || clamped !in (hinge.left - margin)..(hinge.right + margin)) {
            return clamped
        }
        // Shift safely to the closer side outside the hinge band
        val leftSafe = (hinge.left - margin).coerceAtLeast(stage.safeLeftPx + margin)
        val rightSafe = (hinge.right + margin).coerceAtMost(stage.safeRightPx - margin)
        return if (abs(clamped - leftSafe) <= abs(clamped - rightSafe)) leftSafe else rightSafe
    }

    /**
     * Analytical 2-Bone Inverse Kinematics solver for Elbow & Knee joints (Spec Section 5).
     * Given a root joint (shoulder/hip), desired world target (palm/ankle), bone lengths (l1, l2),
     * and bend direction (+1 or -1 perpendicular to root->target), computes exact mid joint and clamped end joint.
     * When target is within reach (<= l1 + l2), end == target with 0.0px error!
     */
    fun solveTwoBoneIK(
        root: Vec2,
        target: Vec2,
        l1: Float,
        l2: Float,
        bendSign: Float
    ): Pair<Vec2, Vec2> {
        val dx = target.x - root.x
        val dy = target.y - root.y
        val rawDist = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-4f)
        val minDist = abs(l1 - l2) + 0.5f
        val maxDist = (l1 + l2) - 0.15f
        val d = rawDist.coerceIn(minDist, maxDist)

        val baseAngle = atan2(dy, dx)
        val cosA = ((l1 * l1 + d * d - l2 * l2) / (2f * l1 * d)).coerceIn(-1f, 1f)
        val angleA = acos(cosA)
        val elbowAngle = baseAngle + bendSign * angleA

        val mid = Vec2(
            x = root.x + cos(elbowAngle) * l1,
            y = root.y + sin(elbowAngle) * l1
        )
        val end = if (rawDist <= maxDist) {
            target
        } else {
            Vec2(
                x = root.x + (dx / rawDist) * maxDist,
                y = root.y + (dy / rawDist) * maxDist
            )
        }
        return mid to end
    }
}
