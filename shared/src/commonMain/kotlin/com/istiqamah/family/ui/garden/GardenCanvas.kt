package com.istiqamah.family.ui.garden

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.istiqamah.family.domain.Garden
import com.istiqamah.family.domain.Plant
import com.istiqamah.family.domain.PlantKind
import com.istiqamah.family.domain.PlantSpot
import com.istiqamah.family.i18n.plural
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val SKY_TOP = Color(0xFFDDEFE8)
private val SKY_BOTTOM = Color(0xFFF7F3E8)
private val MEADOW = Color(0xFFE6F0DC)
private val GROUND = Color(0xFFCFE3C6)
private val GROUND_DARK = Color(0xFFB7D3AC)
private val LEAF = Color(0xFF4E8F5F)
private val LEAF_DARK = Color(0xFF2F6B44)
private val TRUNK = Color(0xFF8A6544)
private val PETALS = listOf(Color(0xFFF2A7B8), Color(0xFFF6D27A), Color(0xFFB9A4E8), Color(0xFFF4B183), Color(0xFFFFFFFF))

private val SKY_HEIGHT = 56.dp
private val ROW_HEIGHT = 110.dp

/**
 * The child's Jannah garden: sky, a soft ground strip per row, and the plants. [grow] gives each
 * plant's growth from 0 to 1, so new plants can grow in; [selected] gets a gold ring.
 */
@Composable
fun GardenCanvas(
    plants: List<Plant>,
    grow: (Int) -> Float,
    selected: Int?,
    onTap: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spots = Garden.layout(plants)
    val rows = maxOf(1, (plants.size + Garden.PER_ROW - 1) / Garden.PER_ROW)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(SKY_HEIGHT + ROW_HEIGHT * rows)
            .semantics { contentDescription = plural(plants.size, "Garden with {0} plant", "Garden with {0} plants") }
            .pointerInput(plants) {
                detectTapGestures { tap ->
                    val cell = size.width / Garden.PER_ROW.toFloat()
                    val hit = spots.indices.minByOrNull { i -> (base(spots[i], cell, this) - tap).getDistance() }
                    onTap(hit?.takeIf { (base(spots[it], cell, this) - Offset(0f, cell * 0.35f) - tap).getDistance() < cell * 0.75f })
                }
            },
    ) {
        val cell = size.width / Garden.PER_ROW
        // Sky fading into a meadow, behind every row.
        drawRect(Brush.verticalGradient(listOf(SKY_TOP, SKY_BOTTOM, MEADOW)))
        drawCircle(Color(0xFFFFF4D6), radius = 18.dp.toPx(), center = Offset(size.width - 36.dp.toPx(), 30.dp.toPx()))
        repeat(rows) { r ->
            val y = SKY_HEIGHT.toPx() + ROW_HEIGHT.toPx() * (r + 1) - 26.dp.toPx()
            drawRoundRect(GROUND, topLeft = Offset(0f, y), size = Size(size.width, 26.dp.toPx()), cornerRadius = CornerRadius(13.dp.toPx()))
            drawRoundRect(GROUND_DARK, topLeft = Offset(0f, y + 18.dp.toPx()), size = Size(size.width, 8.dp.toPx()), cornerRadius = CornerRadius(4.dp.toPx()))
        }
        plants.forEachIndexed { i, plant ->
            val g = grow(i)
            if (g <= 0f) return@forEachIndexed
            val at = base(spots[i], cell, this)
            if (i == selected) {
                drawOval(Color(0xFFD4B675), topLeft = at - Offset(cell * 0.32f, 6.dp.toPx()), size = Size(cell * 0.64f, 12.dp.toPx()), style = Stroke(3.dp.toPx()))
            }
            scale(g * spots[i].scale, pivot = at) {
                when (plant.kind) {
                    PlantKind.SURAH -> if (plant.variant % 3 == 0) palm(at, cell * 0.55f) else flower(at, cell * 0.42f, PETALS[plant.variant % PETALS.size])
                    PlantKind.SEERAH_UNIT -> tree(at, cell * 0.8f, plant.variant)
                }
            }
        }
    }
}

/** The point on the ground where a plant stands. */
private fun base(spot: PlantSpot, cell: Float, density: androidx.compose.ui.unit.Density): Offset = with(density) {
    Offset(
        (spot.column + 0.5f + spot.dx) * cell,
        SKY_HEIGHT.toPx() + ROW_HEIGHT.toPx() * (spot.row + 1) - 14.dp.toPx() + spot.dy * 12.dp.toPx(),
    )
}

private fun DrawScope.flower(at: Offset, h: Float, petal: Color) {
    drawLine(LEAF, at, at - Offset(0f, h), strokeWidth = h * 0.07f)
    drawOval(LEAF, topLeft = at + Offset(-h * 0.32f, -h * 0.45f), size = Size(h * 0.3f, h * 0.14f))
    drawOval(LEAF, topLeft = at + Offset(h * 0.02f, -h * 0.6f), size = Size(h * 0.3f, h * 0.14f))
    val c = at - Offset(0f, h)
    repeat(6) { k ->
        val a = k * PI / 3
        drawCircle(petal, radius = h * 0.14f, center = c + Offset((cos(a) * h * 0.16f).toFloat(), (sin(a) * h * 0.16f).toFloat()))
    }
    drawCircle(Color(0xFFE0A030), radius = h * 0.1f, center = c)
}

private fun DrawScope.palm(at: Offset, h: Float) {
    val top = at - Offset(0f, h)
    val trunk = Path().apply {
        moveTo(at.x - h * 0.06f, at.y)
        quadraticTo(at.x + h * 0.1f, at.y - h * 0.5f, top.x, top.y)
        lineTo(top.x + h * 0.06f, top.y)
        quadraticTo(at.x + h * 0.16f, at.y - h * 0.5f, at.x + h * 0.06f, at.y)
        close()
    }
    drawPath(trunk, TRUNK)
    listOf(-150.0, -115.0, -65.0, -30.0, -90.0).forEach { deg ->
        val a = deg * PI / 180
        val end = top + Offset((cos(a) * h * 0.5f).toFloat(), (sin(a) * h * 0.35f).toFloat() + h * 0.12f)
        drawLine(LEAF_DARK, top, end, strokeWidth = h * 0.09f)
    }
    drawCircle(Color(0xFF9A5B2E), radius = h * 0.05f, center = top + Offset(-h * 0.04f, h * 0.06f))
    drawCircle(Color(0xFF9A5B2E), radius = h * 0.05f, center = top + Offset(h * 0.05f, h * 0.07f))
}

/** A larger tree for a Seerah unit: each of the 8 units has its own shape and colour. */
private fun DrawScope.tree(at: Offset, h: Float, unit: Int) {
    val shape = (unit - 1).mod(8)
    // The palm draws its own curved trunk.
    if (shape != 1) drawLine(TRUNK, at, at - Offset(0f, h * 0.45f), strokeWidth = h * 0.09f)
    val c = at - Offset(0f, h * 0.7f)
    when (shape) {
        0 -> drawCircle(LEAF, radius = h * 0.3f, center = c) // round shade tree
        1 -> palm(at, h) // a tall date palm
        2 -> drawOval(LEAF_DARK, topLeft = c - Offset(h * 0.15f, h * 0.35f), size = Size(h * 0.3f, h * 0.75f)) // cypress
        3 -> { // fruit tree
            drawCircle(LEAF, radius = h * 0.3f, center = c)
            listOf(Offset(-0.12f, -0.08f), Offset(0.1f, 0.05f), Offset(0.02f, -0.18f), Offset(-0.05f, 0.12f)).forEach {
                drawCircle(Color(0xFFD9534F), radius = h * 0.04f, center = c + Offset(it.x * h, it.y * h))
            }
        }
        4 -> repeat(3) { k -> // layered pine
            val w = h * (0.55f - k * 0.13f)
            val y = c.y + h * 0.2f - k * h * 0.17f
            drawPath(Path().apply { moveTo(c.x - w / 2, y); lineTo(c.x + w / 2, y); lineTo(c.x, y - h * 0.3f); close() }, LEAF_DARK)
        }
        5 -> { // blossom tree
            drawCircle(Color(0xFFF2B8C6), radius = h * 0.3f, center = c)
            drawCircle(Color(0xFFF7D3DC), radius = h * 0.16f, center = c + Offset(h * 0.1f, -h * 0.08f))
        }
        6 -> { // olive: a cloud of small canopies
            listOf(Offset(-0.15f, 0f), Offset(0.15f, 0f), Offset(0f, -0.15f), Offset(0f, 0.06f)).forEach {
                drawCircle(Color(0xFF7FA36B), radius = h * 0.17f, center = c + Offset(it.x * h, it.y * h))
            }
        }
        else -> { // golden autumn tree with a lantern
            drawCircle(Color(0xFFE2B64E), radius = h * 0.3f, center = c)
            drawRoundRect(Color(0xFFFFF4D6), topLeft = c + Offset(-h * 0.04f, h * 0.02f), size = Size(h * 0.08f, h * 0.11f), cornerRadius = CornerRadius(h * 0.02f))
        }
    }
}
