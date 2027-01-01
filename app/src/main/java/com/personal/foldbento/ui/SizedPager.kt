package com.personal.foldbento.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.unit.Constraints

/**
 * HorizontalPager throws when asked "how tall are you?", which both the unfolded two-column layout
 * and equal-height rows do. [pages] holds the page contents once more; they only answer that
 * question and are never measured, placed, drawn or touchable. [pager] is what the user sees.
 */
@Composable
internal fun SizedPager(
    modifier: Modifier = Modifier,
    pages: @Composable () -> Unit,
    pager: @Composable () -> Unit
) {
    Layout(contents = listOf(pager, pages), modifier = modifier, measurePolicy = SizedPagerPolicy)
}

private object SizedPagerPolicy : MultiContentMeasurePolicy {
    override fun MeasureScope.measure(measurables: List<List<Measurable>>, constraints: Constraints): MeasureResult {
        val pager = measurables[0].single().measure(constraints)
        return layout(pager.width, pager.height) { pager.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<List<IntrinsicMeasurable>>, width: Int) =
        measurables[1].maxOfOrNull { it.minIntrinsicHeight(width) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<List<IntrinsicMeasurable>>, width: Int) =
        measurables[1].maxOfOrNull { it.maxIntrinsicHeight(width) } ?: 0

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<List<IntrinsicMeasurable>>, height: Int) =
        measurables[1].maxOfOrNull { it.minIntrinsicWidth(height) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<List<IntrinsicMeasurable>>, height: Int) =
        measurables[1].maxOfOrNull { it.maxIntrinsicWidth(height) } ?: 0
}
