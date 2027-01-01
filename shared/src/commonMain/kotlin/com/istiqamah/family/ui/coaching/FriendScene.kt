package com.istiqamah.family.ui.coaching

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.istiqamah.family.ui.theme.IfColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What the parent and child are doing together. */
enum class FriendMoment { WALK, PRAY, TALK, GROW, DUA }

/** The time of day, which gives a scene its colours. */
enum class FriendSky(val top: Color, val bottom: Color, val far: Color, val near: Color, val night: Boolean = false) {
    MORNING(Color(0xFFBFE3F2), Color(0xFFFFF3D9), Color(0xFFA9D3B4), Color(0xFF6FB08A)),
    SUNSET(Color(0xFFF59E7D), Color(0xFFFFE3AE), Color(0xFFC98A8F), Color(0xFF7A5A78)),
    SPRING(Color(0xFFF9CFD8), Color(0xFFFFF6E3), Color(0xFFB9DBA3), Color(0xFF7DB56F)),
    NIGHT(Color(0xFF1D2A5B), Color(0xFF7C6BB0), Color(0xFF3B4580), Color(0xFF232B57), night = true),
}

/** The picture at the top of each lesson, by its number. */
fun sceneFor(lessonId: Int): Pair<FriendMoment, FriendSky> = when (lessonId) {
    1 -> FriendMoment.WALK to FriendSky.MORNING
    2 -> FriendMoment.WALK to FriendSky.SUNSET
    3 -> FriendMoment.PRAY to FriendSky.MORNING
    4 -> FriendMoment.GROW to FriendSky.SPRING
    5 -> FriendMoment.GROW to FriendSky.MORNING
    6 -> FriendMoment.TALK to FriendSky.NIGHT
    7 -> FriendMoment.TALK to FriendSky.SPRING
    8 -> FriendMoment.WALK to FriendSky.NIGHT
    9 -> FriendMoment.GROW to FriendSky.SUNSET
    10 -> FriendMoment.PRAY to FriendSky.SUNSET
    11 -> FriendMoment.TALK to FriendSky.SUNSET
    12 -> FriendMoment.DUA to FriendSky.NIGHT
    else -> FriendMoment.WALK to FriendSky.SPRING
}

private val Skin = Color(0xFFE9BD96)
private val Coral = Color(0xFFE5785F)
private val Teal = Color(0xFF2F8F83)
private val Honey = Color(0xFFF2BE4A)
private val Plum = Color(0xFF6B4E8E)
private val White = Color(0xFFFFFDF6)

private class Look(val robe: Color, val scarf: Color?)

private val Father = Look(Teal, scarf = null)
private val Mother = Look(Plum, scarf = Color(0xFFF3C6CF))
private val Son = Look(Honey, scarf = null)
private val Daughter = Look(Coral, scarf = White)

/**
 * A parent and child together, drawn without faces like the prayer figures. Clouds, stars and the plant
 * move slowly. It is decoration, so screen readers skip it. [covered] is how much of its foot is hidden by
 * the page below, so nobody's feet are.
 */
@Composable
fun FriendScene(moment: FriendMoment, sky: FriendSky, modifier: Modifier = Modifier, covered: Dp = 0.dp) {
    val sway = rememberInfiniteTransition().animateFloat(
        0f, 1f, infiniteRepeatable(tween(3_500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )
    Canvas(modifier.clipToBounds()) {
        val s = sway.value // Read here, so only the drawing repeats and not the layout.
        drawRect(sky.near)
        inset(0f, 0f, 0f, covered.toPx()) { together(moment, sky, s) }
    }
}

private fun DrawScope.together(moment: FriendMoment, sky: FriendSky, s: Float) {
    val u = minOf(size.height, size.width * 0.8f) / 100f
    backdrop(sky, u, s)
    val ground = size.height * 0.9f
    val x = size.width / 2
    when (moment) {
        FriendMoment.WALK -> {
            trail(ground)
            stand(Father, x - 11 * u, ground, 52 * u, hand = Offset(x + 3 * u, ground - 19 * u))
            stand(Daughter, x + 14 * u, ground - s * u, 33 * u, hand = Offset(x + 3 * u, ground - 19 * u))
        }
        FriendMoment.PRAY -> {
            mat(x - 16 * u, ground + 3 * u, 25 * u, Coral)
            mat(x + 16 * u, ground + 3 * u, 21 * u, Teal)
            stand(Mother, x - 16 * u, ground, 52 * u)
            stand(Son, x + 16 * u, ground, 33 * u)
        }
        FriendMoment.TALK -> {
            sit(Mother, x - 17 * u, ground, 52 * u, hands = listOf(Offset(x + 3 * u, ground - 15 * u)))
            stand(Son, x + 15 * u, ground, 34 * u, hand = Offset(x + 3 * u, ground - 15 * u))
            speech(x + 1 * u, ground - (54 + 2 * s) * u, 9 * u)
        }
        FriendMoment.GROW -> {
            stand(Father, x - 23 * u, ground, 50 * u)
            plant(x, ground, 20 * u, s)
            sit(Daughter, x + 19 * u, ground, 38 * u, hands = listOf(Offset(x + 5 * u, ground - 7 * u)))
        }
        FriendMoment.DUA -> {
            sit(Father, x - 15 * u, ground, 54 * u, hands = listOf(Offset(x - 21 * u, ground - 22 * u), Offset(x - 9 * u, ground - 22 * u)))
            sit(Daughter, x + 15 * u, ground, 39 * u, hands = listOf(Offset(x + 11 * u, ground - 16 * u), Offset(x + 19 * u, ground - 16 * u)))
        }
    }
}

private fun DrawScope.backdrop(sky: FriendSky, u: Float, s: Float) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(sky.top, sky.bottom)))
    if (sky.night) {
        val stars = listOf(0.07f to 0.3f, 0.16f to 0.14f, 0.27f to 0.36f, 0.38f to 0.1f, 0.55f to 0.2f, 0.66f to 0.08f, 0.92f to 0.4f, 0.95f to 0.12f)
        stars.forEachIndexed { i, (x, y) ->
            drawCircle(White, (if (i % 2 == 0) 0.9f else 0.6f) * u, Offset(x * w, y * h), alpha = if (i % 2 == 0) 0.4f + 0.6f * s else 1f - 0.6f * s)
        }
        // A crescent: the moon with a bite of sky.
        val moon = Path().apply { addOval(Rect(Offset(w * 0.8f, h * 0.24f), 8 * u)) }
        val bite = Path().apply { addOval(Rect(Offset(w * 0.8f + 4 * u, h * 0.24f - 2.5f * u), 7 * u)) }
        drawPath(Path.combine(PathOperation.Difference, moon, bite), Honey)
    } else {
        val sun = Offset(w * 0.8f, h * (if (sky == FriendSky.SUNSET) 0.42f else 0.25f))
        drawCircle(White, (15 + 2 * s) * u, sun, alpha = 0.35f)
        drawCircle(if (sky == FriendSky.SUNSET) Color(0xFFFFD27A) else Honey, 9 * u, sun)
        cloud(w * 0.16f + 4 * u * s, h * 0.2f, u)
        cloud(w * 0.56f - 4 * u * s, h * 0.12f, u * 0.7f)
    }
    // A far hill with a masjid and a home on it, then the near ground.
    hill(sky.far, h * 0.68f, h * 0.56f, h * 0.7f)
    masjid(w * 0.14f, h * 0.67f, 24 * u, sky.far)
    home(w * 0.9f, h * 0.7f, 15 * u, sky.far)
    hill(sky.near, h * 0.82f, h * 0.72f, h * 0.84f)
}

private fun DrawScope.hill(colour: Color, left: Float, middle: Float, right: Float) = drawPath(
    Path().apply {
        moveTo(0f, left)
        quadraticTo(size.width / 2, middle, size.width, right)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    },
    colour,
)

private fun DrawScope.cloud(x: Float, y: Float, u: Float) {
    listOf(Triple(-7f, 1f, 4f), Triple(0f, -2f, 6f), Triple(7f, 1f, 4.5f)).forEach { (dx, dy, r) ->
        drawCircle(White, r * u, Offset(x + dx * u, y + dy * u), alpha = 0.85f)
    }
}

private fun DrawScope.masjid(x: Float, base: Float, h: Float, colour: Color) {
    val dark = lerp(colour, IfColors.Emerald, 0.25f)
    drawRect(dark, Offset(x - h * 0.45f, base - h * 0.45f), Size(h * 0.9f, h * 0.7f))
    drawPath(
        Path().apply {
            moveTo(x - h * 0.3f, base - h * 0.43f)
            cubicTo(x - h * 0.42f, base - h * 0.75f, x - h * 0.08f, base - h * 0.8f, x, base - h)
            cubicTo(x + h * 0.08f, base - h * 0.8f, x + h * 0.42f, base - h * 0.75f, x + h * 0.3f, base - h * 0.43f)
            close()
        },
        dark,
    )
    drawRect(dark, Offset(x + h * 0.55f, base - h * 0.95f), Size(h * 0.13f, h * 1.2f))
    drawCircle(dark, h * 0.1f, Offset(x + h * 0.615f, base - h * 0.97f))
    drawCircle(Honey, h * 0.05f, Offset(x, base - h * 1.04f))
    drawRoundRect(Honey, Offset(x - h * 0.09f, base - h * 0.28f), Size(h * 0.18f, h * 0.5f), CornerRadius(h * 0.09f), alpha = 0.9f)
}

private fun DrawScope.home(x: Float, base: Float, h: Float, colour: Color) {
    val dark = lerp(colour, IfColors.Emerald, 0.25f)
    drawRect(dark, Offset(x - h * 0.5f, base - h * 0.55f), Size(h, h * 0.9f))
    drawPath(
        Path().apply {
            moveTo(x - h * 0.65f, base - h * 0.5f)
            lineTo(x, base - h)
            lineTo(x + h * 0.65f, base - h * 0.5f)
            close()
        },
        dark,
    )
    drawRect(Honey, Offset(x - h * 0.14f, base - h * 0.38f), Size(h * 0.28f, h * 0.28f), alpha = 0.9f)
}

private fun DrawScope.trail(ground: Float) = drawPath(
    Path().apply {
        moveTo(size.width * 0.3f, size.height)
        quadraticTo(size.width * 0.5f, ground - size.height * 0.02f, size.width * 0.47f, size.height * 0.775f)
        lineTo(size.width * 0.51f, size.height * 0.775f)
        quadraticTo(size.width * 0.62f, ground, size.width * 0.74f, size.height)
        close()
    },
    White,
    alpha = 0.35f,
)

private fun DrawScope.mat(x: Float, base: Float, width: Float, colour: Color) {
    fun sheet(inset: Float) = Path().apply {
        moveTo(x - width * 0.42f + inset, base - width * 0.24f + inset * 0.6f)
        lineTo(x + width * 0.42f - inset, base - width * 0.24f + inset * 0.6f)
        lineTo(x + width * 0.55f - inset, base + width * 0.12f - inset * 0.6f)
        lineTo(x - width * 0.55f + inset, base + width * 0.12f - inset * 0.6f)
        close()
    }
    drawPath(sheet(0f), Honey)
    drawPath(sheet(width * 0.07f), colour)
}

private fun DrawScope.speech(x: Float, y: Float, r: Float) {
    drawOval(White, Offset(x - r * 1.35f, y - r), Size(r * 2.7f, r * 2))
    drawPath(
        Path().apply {
            moveTo(x - r * 0.8f, y + r * 0.6f)
            lineTo(x - r * 1.2f, y + r * 1.5f)
            lineTo(x - r * 0.1f, y + r * 0.9f)
            close()
        },
        White,
    )
    heart(x, y + r * 0.05f, r * 0.95f, Coral)
}

private fun DrawScope.heart(x: Float, y: Float, size: Float, colour: Color) = drawPath(
    Path().apply {
        moveTo(x, y + size * 0.55f)
        cubicTo(x - size * 1.1f, y - size * 0.2f, x - size * 0.45f, y - size * 0.85f, x, y - size * 0.25f)
        cubicTo(x + size * 0.45f, y - size * 0.85f, x + size * 1.1f, y - size * 0.2f, x, y + size * 0.55f)
        close()
    },
    colour,
)

private fun DrawScope.plant(x: Float, ground: Float, h: Float, s: Float) {
    val lean = (s - 0.5f) * h * 0.16f
    val green = Color(0xFF2E7D4F)
    drawOval(Color(0xFF7A5230), Offset(x - h * 0.45f, ground - h * 0.1f), Size(h * 0.9f, h * 0.25f))
    drawPath(
        Path().apply {
            moveTo(x, ground)
            quadraticTo(x, ground - h * 0.6f, x + lean, ground - h)
        },
        green,
        style = Stroke(h * 0.08f, cap = StrokeCap.Round),
    )
    listOf(-1f to 0.35f, 1f to 0.5f, -1f to 0.68f).forEach { (side, up) ->
        drawPath(
            Path().apply {
                val y = ground - h * up
                moveTo(x, y)
                quadraticTo(x + side * h * 0.15f, y - h * 0.3f, x + side * h * 0.48f + lean, y - h * 0.2f)
                quadraticTo(x + side * h * 0.3f, y + h * 0.08f, x, y)
            },
            green,
        )
    }
    repeat(5) { k ->
        val a = k * 2 * PI / 5
        drawCircle(Coral, h * 0.12f, Offset(x + lean + (cos(a) * h * 0.13).toFloat(), ground - h + (sin(a) * h * 0.13).toFloat()))
    }
    drawCircle(Honey, h * 0.09f, Offset(x + lean, ground - h))
}

/** [h] is the whole height. [hand] is where the near hand reaches; with none, the arms stay unseen. */
private fun DrawScope.stand(look: Look, x: Float, ground: Float, h: Float, hand: Offset? = null) {
    shadow(x, ground, h * 0.3f)
    body(look, x, ground, shoulders = h * 0.74f, top = h * 0.12f, hem = h * 0.22f)
    hand?.let { arm(look, Offset(x + (if (it.x > x) 1 else -1) * h * 0.1f, ground - h * 0.66f), it, h) }
    head(look, x, ground - h * 0.86f, h * 0.125f)
}

/** Kneeling or sitting. [h] is the height this person would stand at, so the head keeps its size. */
private fun DrawScope.sit(look: Look, x: Float, ground: Float, h: Float, hands: List<Offset>) {
    shadow(x, ground, h * 0.36f)
    drawOval(look.robe, Offset(x - h * 0.3f, ground - h * 0.2f), Size(h * 0.6f, h * 0.22f))
    body(look, x, ground - h * 0.06f, shoulders = h * 0.44f, top = h * 0.12f, hem = h * 0.24f)
    hands.forEach { arm(look, Offset(x + (if (it.x > x) 1 else -1) * h * 0.1f, ground - h * 0.41f), it, h) }
    head(look, x, ground - h * 0.62f, h * 0.125f)
}

private fun DrawScope.shadow(x: Float, ground: Float, r: Float) =
    drawOval(IfColors.Emerald, Offset(x - r, ground - r * 0.16f), Size(r * 2, r * 0.36f), alpha = 0.18f)

private fun DrawScope.body(look: Look, x: Float, base: Float, shoulders: Float, top: Float, hem: Float) = drawPath(
    Path().apply {
        moveTo(x - hem, base)
        quadraticTo(x - top * 1.25f, base - shoulders * 0.5f, x - top, base - shoulders * 0.88f)
        quadraticTo(x - top * 0.8f, base - shoulders, x, base - shoulders)
        quadraticTo(x + top * 0.8f, base - shoulders, x + top, base - shoulders * 0.88f)
        quadraticTo(x + top * 1.25f, base - shoulders * 0.5f, x + hem, base)
        quadraticTo(x, base + hem * 0.18f, x - hem, base)
        close()
    },
    look.robe,
)

private fun DrawScope.arm(look: Look, shoulder: Offset, hand: Offset, h: Float) {
    val sleeve = lerp(look.robe, IfColors.Emerald, 0.18f)
    drawLine(sleeve, shoulder, hand, strokeWidth = h * 0.085f, cap = StrokeCap.Round)
    drawCircle(Skin, h * 0.042f, hand)
}

private fun DrawScope.head(look: Look, x: Float, y: Float, r: Float) {
    val scarf = look.scarf
    if (scarf != null) {
        drawCircle(scarf, r * 1.18f, Offset(x, y))
        drawPath(
            Path().apply {
                moveTo(x - r * 1.1f, y + r * 0.2f)
                quadraticTo(x - r * 1.5f, y + r * 2f, x, y + r * 2.3f)
                quadraticTo(x + r * 1.5f, y + r * 2f, x + r * 1.1f, y + r * 0.2f)
                close()
            },
            scarf,
        )
        drawOval(Skin, Offset(x - r * 0.72f, y - r * 0.68f), Size(r * 1.44f, r * 1.55f))
    } else {
        drawCircle(Skin, r, Offset(x, y))
        // A white prayer cap with dark hair under it.
        drawArc(Color(0xFF3B2A20), 180f, 180f, true, Offset(x - r * 1.04f, y - r * 1.02f), Size(r * 2.08f, r * 1.9f))
        drawArc(White, 180f, 180f, true, Offset(x - r * 0.98f, y - r * 1.3f), Size(r * 1.96f, r * 2f))
    }
}
