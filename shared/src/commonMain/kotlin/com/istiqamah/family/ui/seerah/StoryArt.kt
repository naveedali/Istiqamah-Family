package com.istiqamah.family.ui.seerah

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
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Every story picture is drawn on a sheet of this size, then scaled to cover its space. */
internal const val ART_WIDTH = 320f
internal const val ART_HEIGHT = 180f

/**
 * The things the story pictures are made of: land, animals, homes and objects. People are never
 * drawn, so no prophet or companion can be taken to be shown. At night every colour turns to
 * moonlight, except what gives light itself (see [glow]).
 */
internal class StoryArt(private val scope: DrawScope, val night: Boolean) {

    private fun tone(c: Color) = if (night) Color(c.red * 0.31f + 0.02f, c.green * 0.39f + 0.05f, c.blue * 0.50f + 0.14f, c.alpha) else c

    /** Draws [block] with its own origin and size; [flip] turns an animal to face left. */
    fun at(x: Float, y: Float, size: Float = 1f, flip: Boolean = false, block: StoryArt.() -> Unit) =
        scope.withTransform({
            translate(x, y)
            scale(if (flip) -size else size, size, pivot = Offset.Zero)
        }) { StoryArt(this, night).block() }

    /** Something close to a lamp, so it keeps its own colours at night. */
    fun inLight(block: StoryArt.() -> Unit) = StoryArt(scope, night = false).block()

    fun shape(color: Color, block: Path.() -> Unit) = scope.drawPath(Path().apply(block).apply { close() }, tone(color))

    fun line(color: Color, width: Float, block: Path.() -> Unit) =
        scope.drawPath(Path().apply(block), tone(color), style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

    fun dot(color: Color, x: Float, y: Float, r: Float) = scope.drawCircle(tone(color), r, Offset(x, y))

    fun oval(color: Color, x: Float, y: Float, w: Float, h: Float) = scope.drawOval(tone(color), Offset(x, y), Size(w, h))

    fun box(color: Color, x: Float, y: Float, w: Float, h: Float, corner: Float = 0f) =
        scope.drawRoundRect(tone(color), Offset(x, y), Size(w, h), CornerRadius(corner))

    /** Lamp or fire light: a soft halo, stronger at night. */
    fun glow(x: Float, y: Float, r: Float) = scope.drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFD27A).copy(alpha = if (night) 0.6f else 0.35f), Color.Transparent), Offset(x, y), r),
        r, Offset(x, y),
    )

    // ---- Land ----

    private fun Path.ground() {
        lineTo(ART_WIDTH + 1, ART_HEIGHT + 1)
        lineTo(-1f, ART_HEIGHT + 1)
    }

    /** Smooth sand hills. The first is the furthest away. */
    fun dunes(horizon: Float = 112f, far: Color = Color(0xFFF0CB8E), middle: Color = Color(0xFFE6B36E), near: Color = Color(0xFFD89B55)) {
        shape(far) {
            moveTo(-1f, horizon + 6)
            cubicTo(50f, horizon - 22, 90f, horizon - 10, 140f, horizon + 4)
            cubicTo(190f, horizon - 20, 250f, horizon - 22, 321f, horizon + 2)
            ground()
        }
        shape(middle) {
            moveTo(-1f, horizon + 26)
            cubicTo(60f, horizon + 30, 100f, horizon, 170f, horizon + 12)
            cubicTo(230f, horizon + 24, 270f, horizon + 8, 321f, horizon + 18)
            ground()
        }
        shape(near) {
            moveTo(-1f, horizon + 44)
            cubicTo(70f, horizon + 28, 130f, horizon + 52, 200f, horizon + 40)
            cubicTo(250f, horizon + 32, 290f, horizon + 40, 321f, horizon + 34)
            ground()
        }
        line(Color(0xFFC98A48), 1.2f) {
            moveTo(30f, horizon + 52); quadraticTo(52f, horizon + 46, 76f, horizon + 52)
            moveTo(220f, horizon + 54); quadraticTo(246f, horizon + 47, 272f, horizon + 52)
        }
    }

    /** One rocky mountain, lit from the left. */
    fun mountain(x: Float, base: Float, w: Float, h: Float, color: Color = Color(0xFFB98A6B), shade: Color = Color(0xFF9A6F58)) {
        shape(color) {
            moveTo(x, base)
            lineTo(x + w * 0.16f, base - h * 0.38f); lineTo(x + w * 0.27f, base - h * 0.46f)
            lineTo(x + w * 0.42f, base - h * 0.9f); lineTo(x + w * 0.5f, base - h)
            lineTo(x + w * 0.62f, base - h * 0.78f); lineTo(x + w * 0.74f, base - h * 0.5f)
            lineTo(x + w * 0.88f, base - h * 0.3f); lineTo(x + w, base)
        }
        shape(shade) {
            moveTo(x + w * 0.5f, base - h)
            lineTo(x + w * 0.62f, base - h * 0.78f); lineTo(x + w * 0.74f, base - h * 0.5f)
            lineTo(x + w * 0.88f, base - h * 0.3f); lineTo(x + w, base); lineTo(x + w * 0.56f, base)
            lineTo(x + w * 0.62f, base - h * 0.34f); lineTo(x + w * 0.5f, base - h * 0.55f)
        }
    }

    fun flat(y: Float, color: Color) = shape(color) {
        moveTo(-1f, y)
        cubicTo(80f, y - 7, 220f, y + 6, 321f, y - 3)
        ground()
    }

    // ---- Plants ----

    /** A date palm standing at the origin, about 74 tall. */
    fun palm(x: Float, y: Float, size: Float = 1f, flip: Boolean = false) = at(x, y, size, flip) {
        shape(Color(0xFF9B6B43)) {
            moveTo(-4f, 0f); quadraticTo(1f, -28f, 3f, -52f); lineTo(8f, -52f); quadraticTo(8f, -26f, 5f, 0f)
        }
        line(Color(0xFF7E5433), 1f) {
            for (i in 1..6) { moveTo(-3f + i * 0.9f, -i * 8f); lineTo(5.5f + i * 0.3f, -i * 8f - 1) }
        }
        val fronds = listOf(-34f to -40f, -30f to -62f, -14f to -76f, 16f to -78f, 38f to -64f, 42f to -42f)
        fronds.forEachIndexed { i, (fx, fy) ->
            shape(if (i % 2 == 0) Color(0xFF4F8F5E) else Color(0xFF3D7A50)) {
                moveTo(5f, -53f)
                quadraticTo((fx + 5) / 2, minOf(fy, -53f) - 12, fx, fy)
                quadraticTo((fx + 5) / 2, minOf(fy, -53f) + 3, 5f, -53f)
            }
        }
        listOf(0f to -47f, 5f to -45f, 10f to -47f, 3f to -43f, 8f to -43f).forEach { (dx, dy) -> dot(Color(0xFFB5622F), dx, dy, 2.3f) }
    }

    /** A flat-topped desert acacia. */
    fun acacia(x: Float, y: Float, size: Float = 1f) = at(x, y, size) {
        line(Color(0xFF7B5638), 5f) { moveTo(0f, 0f); quadraticTo(-3f, -18f, 2f, -32f) }
        line(Color(0xFF7B5638), 3f) {
            moveTo(1f, -24f); quadraticTo(-10f, -34f, -22f, -44f)
            moveTo(1f, -26f); quadraticTo(12f, -36f, 26f, -44f)
        }
        oval(Color(0xFF5E8E4E), -44f, -62f, 88f, 24f)
        oval(Color(0xFF78A95F), -32f, -68f, 62f, 20f)
    }

    fun bush(x: Float, y: Float, size: Float = 1f) = at(x, y, size) {
        line(Color(0xFF7F9A55), 1.8f) {
            listOf(-9f to -7f, -5f to -11f, 0f to -13f, 5f to -11f, 9f to -6f).forEach { (dx, dy) -> moveTo(0f, 0f); quadraticTo(dx * 0.3f, dy * 0.8f, dx, dy) }
        }
    }

    // ---- Animals ----

    private val camelCoat = Color(0xFFC98F52)
    private val camelShade = Color(0xFFA9713B)

    private fun StoryArt.camelNeckAndHead() {
        shape(camelCoat) {
            moveTo(60f, 34f)
            cubicTo(72f, 46f, 80f, 40f, 81f, 22f)
            cubicTo(81f, 12f, 86f, 7f, 92f, 8f)
            cubicTo(98f, 9f, 104f, 12f, 104f, 16f)
            cubicTo(104f, 20f, 98f, 21f, 92f, 20f)
            cubicTo(90f, 36f, 88f, 54f, 66f, 58f)
        }
        shape(camelShade) { moveTo(84f, 10f); lineTo(82f, 3f); quadraticTo(88f, 4f, 89f, 9f) }
        dot(Color(0xFF3A2A1E), 93f, 13f, 1.3f)
        line(camelShade, 1f) { moveTo(98f, 18f); quadraticTo(101f, 18f, 103f, 16.5f) }
    }

    private fun StoryArt.saddle(cloth: Color, loaded: Boolean) {
        shape(cloth) {
            moveTo(28f, 29f); quadraticTo(36f, 11f, 44f, 11f); quadraticTo(52f, 11f, 59f, 30f)
            lineTo(59f, 46f); quadraticTo(44f, 50f, 28f, 46f)
        }
        line(Color(0xFFF6DE9F), 1.6f) { moveTo(28.5f, 41f); quadraticTo(44f, 45f, 58.5f, 41f) }
        for (x in 30..58 step 4) line(Color(0xFFF6DE9F), 1.2f) { moveTo(x.toFloat(), 47f); lineTo(x.toFloat(), 51f) }
        if (loaded) {
            box(Color(0xFFE9D3A6), 31f, 24f, 12f, 17f, 5f)
            box(Color(0xFF8C5A3A), 45f, 25f, 12f, 16f, 5f)
            line(Color(0xFF6B4329), 1.2f) { moveTo(31f, 32f); lineTo(57f, 32f) }
        }
    }

    /** A one-humped camel walking right, 104 wide and 84 tall with its feet at [y]. */
    fun camel(x: Float, y: Float, size: Float = 1f, cloth: Color? = Color(0xFFB8453D), loaded: Boolean = false, flip: Boolean = false) =
        at(x, y - 84 * size, size, flip) {
            oval(Color(0x33000000), 8f, 80f, 76f, 7f)
            // The far legs first, then the body over them.
            line(camelShade, 5f) {
                moveTo(30f, 52f); lineTo(34f, 66f); lineTo(30f, 82f)
                moveTo(64f, 52f); lineTo(60f, 67f); lineTo(64f, 82f)
            }
            line(camelShade, 2.2f) { moveTo(14f, 38f); quadraticTo(8f, 46f, 11f, 56f) }
            camelNeckAndHead()
            shape(camelCoat) {
                moveTo(13f, 42f)
                cubicTo(14f, 30f, 24f, 32f, 30f, 26f)
                cubicTo(36f, 10f, 50f, 8f, 56f, 26f)
                cubicTo(62f, 32f, 72f, 36f, 74f, 46f)
                cubicTo(74f, 58f, 62f, 60f, 46f, 57f)
                cubicTo(32f, 60f, 14f, 60f, 13f, 42f)
            }
            line(camelCoat, 6f) {
                moveTo(21f, 50f); lineTo(21f, 66f); lineTo(16f, 81f)
                moveTo(68f, 50f); lineTo(71f, 66f); lineTo(75f, 81f)
            }
            line(camelShade, 3.4f) { moveTo(14f, 82.5f); lineTo(20f, 82.5f); moveTo(73f, 82.5f); lineTo(79f, 82.5f) }
            if (cloth != null) saddle(cloth, loaded)
        }

    /** The same camel resting with its legs folded, feet at [y]. */
    fun restingCamel(x: Float, y: Float, size: Float = 1f, cloth: Color? = Color(0xFF2F7D74), flip: Boolean = false) =
        at(x, y - 64 * size, size, flip) {
            oval(Color(0x33000000), 4f, 58f, 90f, 9f)
            camelNeckAndHead()
            shape(camelCoat) {
                moveTo(10f, 46f)
                cubicTo(12f, 30f, 24f, 32f, 30f, 26f)
                cubicTo(36f, 10f, 50f, 8f, 56f, 26f)
                cubicTo(64f, 32f, 78f, 40f, 78f, 52f)
                cubicTo(78f, 62f, 60f, 62f, 44f, 62f)
                cubicTo(24f, 63f, 8f, 62f, 10f, 46f)
            }
            line(camelShade, 5.5f) { moveTo(16f, 60f); lineTo(36f, 61f); moveTo(60f, 60f); lineTo(84f, 61f) }
            if (cloth != null) saddle(cloth, loaded = false)
        }

    /** 44 wide and 32 tall, feet at [y]. */
    fun sheep(x: Float, y: Float, size: Float = 1f, flip: Boolean = false, wool: Color = Color(0xFFFFF8EA)) = at(x, y - 32 * size, size, flip) {
        oval(Color(0x26000000), 2f, 29f, 34f, 5f)
        line(Color(0xFF5B4636), 2.6f) { for (lx in listOf(10f, 15f, 25f, 30f)) { moveTo(lx, 22f); lineTo(lx, 31f) } }
        listOf(9f to 15f, 15f to 9f, 23f to 8f, 30f to 12f, 31f to 19f, 22f to 21f, 13f to 21f).forEach { (cx, cy) -> dot(wool, cx, cy, 7f) }
        oval(Color(0xFF6B5343), 32f, 7f, 11f, 13f)
        oval(Color(0xFF5B4636), 29f, 8f, 6f, 3.4f)
        dot(wool, 36f, 7f, 4f)
        dot(Color(0xFFFFFFFF), 39f, 12f, 1.3f)
    }

    /** 112 wide and 84 tall, feet at [y]. */
    fun elephant(x: Float, y: Float, size: Float = 1f, flip: Boolean = false) = at(x, y - 84 * size, size, flip) {
        val skin = Color(0xFF9A9CA8)
        val shade = Color(0xFF7D7F8D)
        oval(Color(0x33000000), 4f, 79f, 88f, 8f)
        box(shade, 24f, 48f, 13f, 33f, 4f)
        box(shade, 58f, 48f, 13f, 33f, 4f)
        line(shade, 2.2f) { moveTo(8f, 34f); quadraticTo(1f, 44f, 4f, 56f) }
        shape(skin) {
            moveTo(7f, 42f)
            cubicTo(6f, 12f, 34f, 8f, 52f, 11f)
            cubicTo(66f, 2f, 92f, 4f, 95f, 24f)
            cubicTo(97f, 38f, 97f, 48f, 99f, 60f)
            cubicTo(100f, 68f, 105f, 68f, 106f, 61f)
            lineTo(111f, 62f)
            cubicTo(111f, 78f, 94f, 78f, 91f, 64f)
            cubicTo(89f, 54f, 88f, 50f, 84f, 47f)
            cubicTo(78f, 56f, 70f, 58f, 50f, 59f)
            cubicTo(28f, 62f, 8f, 60f, 7f, 42f)
        }
        box(skin, 11f, 44f, 15f, 38f, 4f)
        box(skin, 66f, 44f, 15f, 38f, 4f)
        line(Color(0xFFD9D6CF), 1.6f) { moveTo(14f, 80f); lineTo(23f, 80f); moveTo(69f, 80f); lineTo(78f, 80f) }
        shape(shade) { moveTo(62f, 14f); cubicTo(48f, 16f, 50f, 46f, 64f, 47f); cubicTo(76f, 42f, 78f, 20f, 62f, 14f) }
        line(Color(0xFFFFF6E0), 3.4f) { moveTo(88f, 46f); quadraticTo(92f, 55f, 102f, 53f) }
        dot(Color(0xFF2E2A2A), 86f, 25f, 1.7f)
        // A plain blanket.
        shape(Color(0xFFB8453D)) { moveTo(22f, 12f); quadraticTo(36f, 7f, 48f, 11f); lineTo(47f, 36f); quadraticTo(34f, 39f, 21f, 35f) }
        line(Color(0xFFF2C66D), 2f) { moveTo(21.5f, 31f); quadraticTo(34f, 35f, 47f, 32f) }
    }

    /** A saddled horse with no rider, 100 wide and 80 tall. */
    fun horse(x: Float, y: Float, size: Float = 1f, flip: Boolean = false) = at(x, y - 82 * size, size, flip) {
        val coat = Color(0xFF8A5433)
        val dark = Color(0xFF4A2D1E)
        oval(Color(0x33000000), 10f, 78f, 72f, 7f)
        line(Color(0xFF6F4228), 5f) { moveTo(28f, 48f); lineTo(33f, 62f); lineTo(29f, 79f); moveTo(62f, 48f); lineTo(60f, 63f); lineTo(64f, 79f) }
        shape(dark) { moveTo(14f, 30f); cubicTo(2f, 34f, 4f, 54f, 1f, 62f); cubicTo(12f, 58f, 13f, 46f, 18f, 38f) }
        shape(coat) {
            moveTo(13f, 38f)
            cubicTo(14f, 26f, 30f, 28f, 42f, 30f)
            cubicTo(56f, 31f, 62f, 24f, 72f, 6f)
            lineTo(78f, 1f); lineTo(80f, 7f)
            cubicTo(88f, 11f, 96f, 19f, 98f, 24f)
            cubicTo(97f, 29f, 91f, 29f, 82f, 23f)
            cubicTo(80f, 34f, 80f, 44f, 72f, 50f)
            cubicTo(58f, 56f, 40f, 51f, 28f, 54f)
            cubicTo(16f, 54f, 12f, 48f, 13f, 38f)
        }
        line(coat, 6f) { moveTo(20f, 46f); lineTo(18f, 62f); lineTo(14f, 78f); moveTo(69f, 46f); lineTo(75f, 60f); lineTo(74f, 78f) }
        line(dark, 4f) { moveTo(12.5f, 79.5f); lineTo(16f, 79.5f); moveTo(73f, 79.5f); lineTo(77f, 79.5f) }
        shape(dark) { moveTo(76f, 4f); cubicTo(64f, 8f, 60f, 22f, 50f, 30f); cubicTo(62f, 31f, 70f, 20f, 77f, 9f) }
        shape(Color(0xFF2F7D74)) { moveTo(32f, 28f); quadraticTo(42f, 32f, 52f, 29f); lineTo(53f, 44f); quadraticTo(42f, 47f, 32f, 44f) }
        dot(Color(0xFF1E1512), 84f, 14f, 1.4f)
    }

    /** A little bird gliding, its wings up. */
    fun bird(x: Float, y: Float, size: Float = 1f, color: Color = Color(0xFF3B4A57)) = at(x, y, size) {
        shape(color) {
            moveTo(0f, 0f); cubicTo(-4f, -7f, -10f, -9f, -15f, -7f); cubicTo(-9f, -5f, -6f, 0f, -3f, 4f)
            cubicTo(0f, 6f, 5f, 5f, 9f, 2f); lineTo(5f, 0f)
            cubicTo(8f, -6f, 11f, -9f, 15f, -10f); cubicTo(8f, -11f, 3f, -6f, 0f, 0f)
        }
    }

    // ---- Homes and objects ----

    /** A flat-roofed mud house. Its door and windows are lit at night. */
    fun house(x: Float, y: Float, w: Float, h: Float, wall: Color = Color(0xFFE3BF8D)) {
        box(wall, x, y - h, w, h)
        box(Color(0xFFC99C66), x - 1.5f, y - h - 3, w + 3, 5f, 1f)
        box(Color(0x1F5A3418), x + w * 0.8f, y - h + 2, w * 0.2f, h - 2)
        window(x + w * 0.16f, y - h * 0.72f, w * 0.17f, h * 0.22f)
        if (w > 30) window(x + w * 0.62f, y - h * 0.72f, w * 0.17f, h * 0.22f)
        shape(Color(0xFF7A4E30)) {
            val d = w * 0.4f
            moveTo(x + d, y); lineTo(x + d, y - h * 0.34f); quadraticTo(x + d + w * 0.1f, y - h * 0.52f, x + d + w * 0.2f, y - h * 0.34f); lineTo(x + d + w * 0.2f, y)
        }
    }

    fun window(x: Float, y: Float, w: Float, h: Float) {
        if (night) glow(x + w / 2, y + h / 2, w * 1.9f)
        val color = if (night) Color(0xFFFFCF73) else Color(0xFF7A4E30)
        scope.drawPath(Path().apply {
            moveTo(x, y + h); lineTo(x, y + h * 0.35f); quadraticTo(x + w / 2, y - h * 0.25f, x + w, y + h * 0.35f); lineTo(x + w, y + h); close()
        }, color)
    }

    /** The Kaaba, standing on the ground at [y]. */
    fun kaaba(x: Float, y: Float, size: Float = 1f) = at(x, y, size) {
        oval(Color(0x33000000), -36f, -5f, 78f, 11f)
        shape(Color(0xFF26262B)) { moveTo(-30f, -56f); lineTo(8f, -60f); lineTo(8f, 4f); lineTo(-30f, -2f) }
        shape(Color(0xFF3A3A42)) { moveTo(8f, -60f); lineTo(32f, -55f); lineTo(32f, -3f); lineTo(8f, 4f) }
        shape(Color(0xFFE2B85C)) { moveTo(-30f, -44f); lineTo(8f, -47f); lineTo(8f, -40f); lineTo(-30f, -38f) }
        shape(Color(0xFFC79B42)) { moveTo(8f, -47f); lineTo(32f, -43f); lineTo(32f, -37f); lineTo(8f, -40f) }
        shape(Color(0xFFE2B85C)) { moveTo(14f, -25f); lineTo(23f, -24f); lineTo(23f, -9f); lineTo(14f, -8f) }
    }

    /** A long, low tent of woven goat hair. */
    fun tent(x: Float, y: Float, size: Float = 1f, cloth: Color = Color(0xFF8C4A3A), stripe: Color = Color(0xFFF0D9A8)) = at(x, y, size) {
        oval(Color(0x2B000000), -46f, -4f, 92f, 9f)
        line(Color(0xFF8D6E4C), 1f) { moveTo(-40f, -22f); lineTo(-56f, 1f); moveTo(40f, -22f); lineTo(56f, 1f) }
        shape(cloth) {
            moveTo(-44f, 0f); lineTo(-40f, -22f); quadraticTo(-22f, -27f, -14f, -42f); quadraticTo(0f, -35f, 14f, -42f)
            quadraticTo(22f, -27f, 40f, -22f); lineTo(44f, 0f)
        }
        line(stripe, 2f) { moveTo(-40.5f, -18f); quadraticTo(-20f, -24f, -14f, -35f); quadraticTo(0f, -28f, 14f, -35f); quadraticTo(20f, -24f, 40.5f, -18f) }
        if (night) glow(0f, -8f, 26f)
        val inside = if (night) Color(0xFFFFC766) else Color(0xFF4A261F)
        scope(inside) { moveTo(-13f, 0f); quadraticTo(-6f, -12f, 0f, -26f); quadraticTo(6f, -12f, 13f, 0f) }
    }

    /** A plain white traveller's tent. */
    fun whiteTent(x: Float, y: Float, size: Float = 1f) = at(x, y, size) {
        shape(Color(0xFFFFFBF0)) { moveTo(-16f, 0f); quadraticTo(-5f, -12f, 0f, -25f); quadraticTo(5f, -12f, 16f, 0f) }
        shape(Color(0xFFE6DCC6)) { moveTo(0f, -25f); quadraticTo(5f, -12f, 16f, 0f); lineTo(5f, 0f) }
        scope(if (night) Color(0xFFFFC766) else Color(0xFF8D7757)) { moveTo(-4f, 0f); lineTo(0f, -13f); lineTo(4f, 0f) }
    }

    private fun scope(color: Color, block: Path.() -> Unit) = scope.drawPath(Path().apply(block).apply { close() }, color)

    fun fire(x: Float, y: Float, size: Float = 1f) = at(x, y, size) {
        glow(0f, -8f, 48f)
        line(Color(0xFF6B4329), 3.4f) { moveTo(-10f, 1f); lineTo(9f, -3f); moveTo(10f, 1f); lineTo(-9f, -3f) }
        scope(Color(0xFFF08A3C)) { moveTo(-8f, -2f); cubicTo(-11f, -12f, -2f, -14f, 0f, -25f); cubicTo(7f, -15f, 11f, -10f, 7f, -2f) }
        scope(Color(0xFFFFD873)) { moveTo(-4f, -2f); cubicTo(-5f, -8f, 0f, -10f, 1f, -15f); cubicTo(4f, -9f, 5f, -6f, 4f, -2f) }
    }

    /** A hanging or standing oil lantern, 30 tall, its foot at [y]. */
    fun lantern(x: Float, y: Float, size: Float = 1f) = at(x, y, size) {
        glow(0f, -13f, 36f)
        line(Color(0xFFB98A3A), 1.6f) { moveTo(-4f, -28f); quadraticTo(0f, -36f, 4f, -28f) }
        shape(Color(0xFFB98A3A)) { moveTo(-8f, -23f); lineTo(0f, -30f); lineTo(8f, -23f) }
        scope(Color(0xFFFFE3A0)) { moveTo(-7f, -23f); lineTo(7f, -23f); lineTo(9f, -4f); lineTo(-9f, -4f) }
        scope(Color(0xFFF59B3A)) { moveTo(0f, -18f); cubicTo(-6f, -11f, -3f, -6f, 0f, -6f); cubicTo(3f, -6f, 6f, -11f, 0f, -18f) }
        line(Color(0xFFB98A3A), 1.2f) { moveTo(-3f, -23f); lineTo(-4f, -4f); moveTo(3f, -23f); lineTo(4f, -4f) }
        box(Color(0xFF9A6F2B), -10f, -4f, 20f, 4f, 1.5f)
    }

    fun jar(x: Float, y: Float, size: Float = 1f, color: Color = Color(0xFFB8663F)) = at(x, y, size) {
        shape(color) {
            moveTo(-4f, -24f); cubicTo(-4f, -18f, -11f, -17f, -11f, -9f); cubicTo(-11f, -3f, -6f, 0f, -5f, 0f)
            lineTo(5f, 0f); cubicTo(6f, 0f, 11f, -3f, 11f, -9f); cubicTo(11f, -17f, 4f, -18f, 4f, -24f)
        }
        box(Color(0xFF8F4B2C), -5.5f, -26f, 11f, 3f, 1.5f)
        line(Color(0xFFF2D6A2), 1.3f) { moveTo(-10.5f, -11f); quadraticTo(0f, -8f, 10.5f, -11f) }
    }

    /** An open book on a wooden stand. */
    fun openBook(x: Float, y: Float, size: Float = 1f) = at(x, y, size) {
        glow(0f, -34f, 74f)
        shape(Color(0xFF8C5A3A)) { moveTo(-30f, 0f); lineTo(-22f, 0f); lineTo(30f, -30f); lineTo(24f, -33f) }
        shape(Color(0xFF6F4228)) { moveTo(30f, 0f); lineTo(22f, 0f); lineTo(-30f, -30f); lineTo(-24f, -33f) }
        shape(Color(0xFF1F6B5C)) { moveTo(0f, -20f); lineTo(-48f, -32f); lineTo(-48f, -58f); lineTo(0f, -46f); lineTo(48f, -58f); lineTo(48f, -32f) }
        shape(Color(0xFFFFF9E8)) { moveTo(0f, -23f); cubicTo(-12f, -32f, -30f, -36f, -45f, -35f); lineTo(-45f, -60f); cubicTo(-30f, -61f, -12f, -57f, 0f, -48f) }
        shape(Color(0xFFF7EBCB)) { moveTo(0f, -23f); cubicTo(12f, -32f, 30f, -36f, 45f, -35f); lineTo(45f, -60f); cubicTo(30f, -61f, 12f, -57f, 0f, -48f) }
        line(Color(0xFFB99A5C), 1.3f) {
            for (i in 0..3) {
                val ly = -54f + i * 5
                moveTo(-39f, ly); quadraticTo(-22f, ly + 1, -7f, ly + 7)
                moveTo(39f, ly); quadraticTo(22f, ly + 1, 7f, ly + 7)
            }
        }
    }

    /** A wooden trading boat with one sail. */
    fun boat(x: Float, y: Float, size: Float = 1f) = at(x, y, size) {
        line(Color(0xFF6B4329), 3.4f) { moveTo(0f, 0f); lineTo(4f, -84f) }
        shape(Color(0xFFFFF3D8)) { moveTo(6f, -84f); cubicTo(40f, -70f, 56f, -40f, 54f, -14f); lineTo(4f, -14f) }
        shape(Color(0xFFF0DDB3)) { moveTo(2f, -74f); cubicTo(-16f, -54f, -30f, -34f, -34f, -14f); lineTo(1f, -14f) }
        line(Color(0xFFD9BC84), 1.3f) { moveTo(5f, -50f); quadraticTo(30f, -46f, 49f, -42f); moveTo(4f, -30f); quadraticTo(30f, -28f, 54f, -26f) }
        shape(Color(0xFF9A5F38)) { moveTo(-58f, -16f); quadraticTo(0f, 2f, 64f, -20f); quadraticTo(56f, 14f, 30f, 16f); lineTo(-30f, 16f); quadraticTo(-50f, 12f, -58f, -16f) }
        line(Color(0xFF7A4729), 1.6f) { moveTo(-52f, -5f); quadraticTo(0f, 10f, 58f, -7f); moveTo(-42f, 6f); quadraticTo(0f, 15f, 50f, 4f) }
    }

    fun well(x: Float, y: Float, size: Float = 1f) = at(x, y, size) {
        oval(Color(0x33000000), -38f, -6f, 78f, 14f)
        box(Color(0xFF8C5A3A), -31f, -70f, 5f, 52f, 2f)
        box(Color(0xFF8C5A3A), 26f, -70f, 5f, 52f, 2f)
        box(Color(0xFF6F4228), -36f, -72f, 72f, 5f, 2f)
        line(Color(0xFFE7D2A6), 1.6f) { moveTo(0f, -68f); lineTo(0f, -44f) }
        shape(Color(0xFFA8713F)) { moveTo(-8f, -44f); lineTo(8f, -44f); lineTo(6f, -31f); lineTo(-6f, -31f) }
        box(Color(0xFFB9A58A), -34f, -22f, 68f, 24f, 8f)
        oval(Color(0xFFCDBB9F), -34f, -30f, 68f, 17f)
        oval(Color(0xFF3F7F92), -26f, -27f, 52f, 11f)
        line(Color(0xFF98856B), 1.3f) {
            moveTo(-33f, -8f); quadraticTo(0f, -2f, 33f, -8f)
            listOf(-20f, 0f, 20f).forEach { moveTo(it, -12f); lineTo(it, -5f) }
            listOf(-10f, 10f).forEach { moveTo(it, -5f); lineTo(it, 1f) }
        }
    }

    fun rain() {
        val random = Random(11)
        line(Color(0xFFB9DDEB), 1.2f) {
            repeat(70) { val x = random.nextFloat() * 330; val y = 30 + random.nextFloat() * 130; moveTo(x, y); lineTo(x - 3, y + 9) }
        }
    }

    /** Flowers and grass along the ground. */
    fun flowers(y: Float, seed: Int = 3) {
        val random = Random(seed)
        val petals = listOf(Color(0xFFE78C77), Color(0xFFFFE08A), Color(0xFFFFFFFF), Color(0xFFB79AE0))
        repeat(26) { i ->
            val x = 6 + random.nextFloat() * 308
            val top = y + random.nextFloat() * 26
            line(Color(0xFF3D7A50), 1.3f) { moveTo(x, top + 9); lineTo(x, top) }
            repeat(5) { k ->
                val a = k * 2 * PI / 5
                dot(petals[i % petals.size], x + (cos(a) * 2.4).toFloat(), top + (sin(a) * 2.4).toFloat(), 1.7f)
            }
            dot(Color(0xFFE2A83C), x, top, 1.4f)
        }
    }
}
