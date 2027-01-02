package com.istiqamah.family.ui.kid

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.istiqamah.family.ui.theme.IfColors
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** Kid mode's drawn background, or the plain cream one when a parent opens the same screen. */
fun Modifier.modeBackground(kidMode: Boolean): Modifier = if (kidMode) kidBackdrop() else background(IfColors.Cream)

private val SKY = listOf(Color(0xFFE3F1F3), Color(0xFFFBF5E6), Color(0xFFFCEFE6), Color(0xFFE9F3E1))

private val INKS = listOf(
    Color(0xFFE08A7C), // coral
    Color(0xFF4FA08B), // teal
    Color(0xFFCB9B3C), // gold
    Color(0xFF9785CF), // lavender
    Color(0xFF5C9CC6), // sky blue
)

/** Neighbours never repeat, and the things a child knows best (flower, prayer mat, book, home) come round most often. */
private val PATTERN: List<Path.() -> Unit> = listOf(
    Path::flower, Path::prayerMat, Path::moonAndStar, Path::openBook, Path::home,
    Path::cloud, Path::mosque, Path::flower, Path::lantern, Path::prayerBeads,
    Path::openBook, Path::home, Path::palm, Path::prayerMat,
)

/**
 * Thin-line drawings on a soft sky, behind every kid mode screen. It stays still while the screen
 * scrolls. The lines are merged into one path per colour, once per size, so drawing them is cheap.
 */
fun Modifier.kidBackdrop(): Modifier = clipToBounds().drawWithCache {
    val columns = maxOf(3, (size.width / 120.dp.toPx()).toInt())
    val cellWidth = size.width / columns
    val cellHeight = 104.dp.toPx()
    val scale = 60.dp.toPx() / DOODLE
    val lines = INKS.map { Path() }
    // Every other column hangs half a cell lower, so the drawings don't line up in rows.
    repeat(ceil(size.height / cellHeight).toInt() + 1) { row ->
        repeat(columns) cell@{ column ->
            val i = row * columns + column
            if (i == 0) return@cell // Screen titles sit here.
            val drop = if (column % 2 == 0) 0.4f else -0.1f
            val centre = Offset((column + 0.5f) * cellWidth, (row + drop) * cellHeight)
            lines[(i + row) % lines.size].addDoodle(PATTERN[i % PATTERN.size], centre, scale, degrees = (i * 7 % 5 - 2) * 5f)
        }
    }
    val sky = Brush.verticalGradient(SKY)
    val stroke = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    onDrawBehind {
        drawRect(sky)
        lines.forEachIndexed { i, path -> drawPath(path, INKS[i], alpha = 0.28f, style = stroke) }
    }
}

/** A little town of homes, palms and a masjid in thin gold lines, for the foot of the kid header. */
@Composable
fun KidSkyline(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val scale = size.height / DOODLE
        val town = listOf<Path.() -> Unit>(Path::home, Path::palm, Path::mosque, Path::palm, Path::home)
        val path = Path()
        town.forEachIndexed { i, doodle ->
            path.addDoodle(doodle, Offset(size.width * (i + 0.5f) / town.size, size.height / 2), scale)
        }
        val ground = size.height * GROUND / DOODLE
        path.moveTo(0f, ground)
        path.lineTo(size.width, ground)
        drawPath(path, IfColors.Gold, alpha = 0.6f, style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Each drawing fills a square of this size. Things that stand on the ground end at [GROUND]. */
private const val DOODLE = 100f
private const val GROUND = 92f

private fun Path.addDoodle(doodle: Path.() -> Unit, centre: Offset, scale: Float, degrees: Float = 0f) {
    val drawing = Path().apply(doodle)
    drawing.transform(
        Matrix().apply {
            translate(centre.x, centre.y)
            rotateZ(degrees)
            scale(scale, scale)
            translate(-DOODLE / 2, -DOODLE / 2)
        },
    )
    addPath(drawing)
}

private fun Path.line(x1: Float, y1: Float, x2: Float, y2: Float) {
    moveTo(x1, y1)
    lineTo(x2, y2)
}

private fun Path.circle(x: Float, y: Float, r: Float) = addOval(Rect(Offset(x, y), r))

private fun Path.box(left: Float, top: Float, right: Float, bottom: Float, corner: Float) =
    addRoundRect(RoundRect(left, top, right, bottom, CornerRadius(corner)))

private fun Path.star(x: Float, y: Float, r: Float) {
    repeat(10) { k ->
        val a = -PI / 2 + k * PI / 5
        val d = if (k % 2 == 0) r else r * 0.45f
        val px = x + (cos(a) * d).toFloat()
        val py = y + (sin(a) * d).toFloat()
        if (k == 0) moveTo(px, py) else lineTo(px, py)
    }
    close()
}

private fun Path.flower() {
    circle(50f, 32f, 8f)
    repeat(6) { k ->
        val a = k * PI / 3
        circle(50f + (cos(a) * 17).toFloat(), 32f + (sin(a) * 17).toFloat(), 9f)
    }
    moveTo(50f, 58f)
    quadraticTo(54f, 76f, 49f, 94f)
    moveTo(51f, 82f)
    quadraticTo(54f, 66f, 74f, 66f)
    quadraticTo(70f, 82f, 51f, 82f)
    moveTo(51f, 88f)
    quadraticTo(46f, 74f, 28f, 74f)
    quadraticTo(32f, 88f, 51f, 88f)
}

/** Ja namaz: a border, the mihrab arch and a fringe at both ends. */
private fun Path.prayerMat() {
    box(22f, 12f, 78f, 88f, 3f)
    box(29f, 19f, 71f, 81f, 2f)
    moveTo(37f, 81f)
    lineTo(37f, 48f)
    quadraticTo(37f, 36f, 50f, 27f)
    quadraticTo(63f, 36f, 63f, 48f)
    lineTo(63f, 81f)
    line(50f, 27f, 50f, 42f)
    circle(50f, 47f, 5f)
    star(50f, 66f, 7f)
    repeat(8) { k ->
        val x = 25f + k * 50f / 7
        line(x, 12f, x, 5f)
        line(x, 88f, x, 95f)
    }
}

private fun Path.openBook() {
    moveTo(50f, 34f)
    cubicTo(40f, 24f, 22f, 24f, 8f, 28f)
    lineTo(8f, 76f)
    cubicTo(22f, 72f, 40f, 72f, 50f, 82f)
    cubicTo(60f, 72f, 78f, 72f, 92f, 76f)
    lineTo(92f, 28f)
    cubicTo(78f, 24f, 60f, 24f, 50f, 34f)
    lineTo(50f, 82f)
    listOf(40f, 50f, 60f).forEach { y ->
        moveTo(17f, y - 2f)
        quadraticTo(30f, y - 4f, 42f, y + 3f)
        moveTo(58f, y + 3f)
        quadraticTo(70f, y - 4f, 83f, y - 2f)
    }
    star(50f, 14f, 8f)
}

private fun Path.home() {
    moveTo(10f, 50f)
    lineTo(50f, 16f)
    lineTo(90f, 50f)
    moveTo(20f, 42f)
    lineTo(20f, GROUND)
    lineTo(80f, GROUND)
    lineTo(80f, 42f)
    moveTo(68f, 31f)
    lineTo(68f, 18f)
    lineTo(77f, 18f)
    lineTo(77f, 39f)
    // Arched door with a knob, and a window.
    moveTo(30f, GROUND)
    lineTo(30f, 68f)
    quadraticTo(30f, 58f, 39f, 58f)
    quadraticTo(48f, 58f, 48f, 68f)
    lineTo(48f, GROUND)
    circle(43f, 77f, 1.5f)
    box(57f, 58f, 73f, 74f, 2f)
    line(65f, 58f, 65f, 74f)
    line(57f, 66f, 73f, 66f)
    // A heart under the roof.
    moveTo(50f, 46f)
    cubicTo(38f, 38f, 44f, 30f, 50f, 36f)
    cubicTo(56f, 30f, 62f, 38f, 50f, 46f)
}

private fun Path.mosque() {
    moveTo(28f, 56f)
    cubicTo(22f, 38f, 42f, 34f, 50f, 20f)
    cubicTo(58f, 34f, 78f, 38f, 72f, 56f)
    line(50f, 20f, 50f, 12f)
    circle(50f, 9f, 3f)
    moveTo(24f, GROUND)
    lineTo(24f, 56f)
    lineTo(76f, 56f)
    lineTo(76f, GROUND)
    moveTo(42f, GROUND)
    lineTo(42f, 76f)
    quadraticTo(42f, 68f, 50f, 63f)
    quadraticTo(58f, 68f, 58f, 76f)
    lineTo(58f, GROUND)
    listOf(12f, 88f).forEach { x ->
        moveTo(x - 5f, GROUND)
        lineTo(x - 5f, 38f)
        lineTo(x, 24f)
        lineTo(x + 5f, 38f)
        lineTo(x + 5f, GROUND)
        line(x - 7f, 48f, x + 7f, 48f)
    }
    line(5f, GROUND, 95f, GROUND)
}

private fun Path.moonAndStar() {
    moveTo(58f, 14f)
    cubicTo(8f, 14f, 8f, 86f, 60f, 86f)
    cubicTo(30f, 72f, 30f, 30f, 58f, 14f)
    star(72f, 44f, 13f)
    star(84f, 74f, 6f)
}

private fun Path.cloud() {
    moveTo(24f, 68f)
    cubicTo(4f, 68f, 6f, 44f, 24f, 46f)
    cubicTo(26f, 26f, 52f, 24f, 58f, 40f)
    cubicTo(72f, 32f, 84f, 42f, 80f, 52f)
    cubicTo(96f, 52f, 94f, 68f, 80f, 68f)
    close()
}

private fun Path.lantern() {
    circle(50f, 11f, 5f)
    line(50f, 16f, 50f, 22f)
    moveTo(34f, 34f)
    quadraticTo(36f, 22f, 50f, 22f)
    quadraticTo(64f, 22f, 66f, 34f)
    close()
    moveTo(34f, 34f)
    lineTo(27f, 78f)
    lineTo(73f, 78f)
    lineTo(66f, 34f)
    box(24f, 78f, 76f, 87f, 3f)
    // The flame.
    moveTo(50f, 44f)
    cubicTo(38f, 58f, 42f, 70f, 50f, 70f)
    cubicTo(58f, 70f, 62f, 58f, 50f, 44f)
}

private fun Path.prayerBeads() {
    repeat(16) { k ->
        val a = PI / 2 + k * PI / 8
        circle(50f + (cos(a) * 30).toFloat(), 38f + (sin(a) * 30).toFloat(), 5f)
    }
    line(50f, 73f, 50f, 80f)
    moveTo(50f, 80f)
    lineTo(43f, 95f)
    lineTo(57f, 95f)
    close()
}

private fun Path.palm() {
    moveTo(45f, GROUND)
    quadraticTo(52f, 66f, 48f, 40f)
    moveTo(55f, GROUND)
    quadraticTo(59f, 66f, 53f, 40f)
    listOf(12f to 58f, 14f to 30f, 34f to 12f, 68f to 12f, 88f to 30f, 90f to 58f).forEach { (x, y) ->
        val middle = (x + 50f) / 2
        moveTo(50f, 38f)
        quadraticTo(middle, minOf(y, 38f) - 12f, x, y)
        quadraticTo(middle, minOf(y, 38f) + 2f, 50f, 38f)
    }
    circle(45f, 45f, 4f)
    circle(56f, 45f, 4f)
}
