package com.istiqamah.family.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.constrainHeight

/**
 * A grid whose cells are all the same size: equal widths, and every row as tall as the tallest cell.
 * Each direct child of [content] is one cell. A short last row leaves its remaining places empty.
 */
@Composable
fun EqualGrid(columns: Int, modifier: Modifier = Modifier, spacing: Dp = 8.dp, content: @Composable () -> Unit) {
    require(columns > 0)
    Layout(content, modifier) { cells, constraints ->
        val gap = spacing.roundToPx()
        val cellWidth = ((constraints.maxWidth - gap * (columns - 1)) / columns).coerceAtLeast(0)
        val cellHeight = cells.maxOfOrNull { it.maxIntrinsicHeight(cellWidth) } ?: 0
        val placeables = cells.map { it.measure(Constraints.fixed(cellWidth, cellHeight)) }
        val rows = (cells.size + columns - 1) / columns
        val height = rows * cellHeight + (rows - 1).coerceAtLeast(0) * gap
        layout(constraints.maxWidth, constraints.constrainHeight(height)) {
            placeables.forEachIndexed { i, cell ->
                // Relative, so the first cell sits on the right in Urdu.
                cell.placeRelative((i % columns) * (cellWidth + gap), (i / columns) * (cellHeight + gap))
            }
        }
    }
}
