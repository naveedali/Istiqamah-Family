package com.istiqamah.family.ui.seerah

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.istiqamah.family.i18n.msg
import com.istiqamah.family.i18n.t
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

internal enum class Sky(val top: Color, val bottom: Color) {
    DAY(Color(0xFF8CCBE0), Color(0xFFFDF0D2)),
    SUNSET(Color(0xFFE88B6A), Color(0xFFFFE1A3)),
    CLOUDY(Color(0xFF7F9BAA), Color(0xFFD9DED6)),
    NIGHT(Color(0xFF0B1B3A), Color(0xFF41608A)),
}

private val rose = Color(0xFFC98F7A)
private val roseShade = Color(0xFFA86F60)
private val green = Color(0xFF8DB573)
private val greenShade = Color(0xFF6E9A5C)

/** Pictures for the Seerah stories: places, animals and objects only, never a person. */
enum class StoryPicture(private val english: String, internal val sky: Sky, internal val land: StoryArt.() -> Unit) {
    MAKKAH(msg("The Kaaba among the mountains of Makkah"), Sky.DAY, {
        mountain(-30f, 124f, 150f, 78f); mountain(200f, 124f, 150f, 84f); mountain(80f, 124f, 150f, 58f, Color(0xFFCFA585), Color(0xFFB98A6B))
        flat(120f, Color(0xFFEBCB98))
        house(14f, 130f, 34f, 28f); house(52f, 126f, 26f, 22f, Color(0xFFD9AF7B)); house(238f, 127f, 28f, 24f, Color(0xFFD9AF7B)); house(270f, 131f, 36f, 30f)
        kaaba(160f, 148f, 1.05f)
    }),
    SAFA(msg("The hill of Safa beside the Kaaba"), Sky.SUNSET, {
        mountain(120f, 126f, 210f, 62f, Color(0xFFD29A78), rose)
        flat(124f, Color(0xFFEBC28C)); house(262f, 134f, 34f, 28f); house(232f, 130f, 24f, 20f, Color(0xFFD9AF7B))
        kaaba(196f, 150f, 0.8f)
        shape(Color(0xFF9A6F58)) { moveTo(-1f, 78f); lineTo(30f, 62f); lineTo(62f, 66f); lineTo(84f, 92f); lineTo(112f, 112f); lineTo(140f, 181f); lineTo(-1f, 181f) }
        shape(Color(0xFFB98A6B)) { moveTo(-1f, 84f); lineTo(30f, 62f); lineTo(50f, 92f); lineTo(38f, 120f); lineTo(70f, 181f); lineTo(-1f, 181f) }
    }),
    ELEPHANTS(msg("Elephants crossing the desert"), Sky.SUNSET, {
        mountain(190f, 122f, 150f, 50f, rose, roseShade)
        dunes(); elephant(182f, 138f, 0.62f); elephant(44f, 158f, 1.12f)
        bush(24f, 166f); bush(286f, 160f, 1.2f)
    }),
    BIRDS(msg("Flocks of small birds in the sky"), Sky.DAY, {
        mountain(-20f, 150f, 170f, 52f, rose, roseShade); mountain(170f, 150f, 180f, 60f, rose, roseShade); flat(146f, Color(0xFFE6B36E))
        val random = Random(5)
        for (row in 0..3) for (i in 0..7) bird(20f + i * 40 + row * 9 + random.nextFloat() * 14, 26f + row * 23 + random.nextFloat() * 12, 0.55f + random.nextFloat() * 0.45f)
    }),
    DESERT(msg("The hot desert under the sun"), Sky.DAY, { dunes(104f); acacia(238f, 136f, 0.9f); bush(60f, 152f, 1.3f); bush(132f, 138f); bush(290f, 162f, 1.3f) }),
    CARAVAN(msg("A camel caravan in the desert"), Sky.SUNSET, {
        dunes(114f)
        camel(232f, 138f, 0.62f, Color(0xFF6A5AA5), loaded = true); camel(140f, 146f, 0.78f, Color(0xFF2F7D74), loaded = true); camel(24f, 159f, 1.02f, loaded = true)
    }),
    CAMELS(msg("A camel resting near the palms"), Sky.DAY, {
        dunes(112f); palm(262f, 138f, 1f); palm(290f, 144f, 0.8f, flip = true); palm(40f, 134f, 0.85f)
        restingCamel(92f, 160f, 1.25f); bush(246f, 164f, 1.2f)
    }),
    TENT(msg("A family tent in the desert"), Sky.SUNSET, {
        dunes(110f); palm(276f, 136f, 0.9f); tent(150f, 152f, 1.5f); camel(222f, 158f, 0.66f, null); jar(70f, 160f, 0.8f); sheep(24f, 162f, 0.8f)
    }),
    CAMP(msg("Tents and a campfire at night"), Sky.NIGHT, {
        mountain(-30f, 124f, 170f, 62f); mountain(170f, 124f, 190f, 74f); dunes(118f)
        tent(70f, 144f, 0.95f, Color(0xFF8C4A3A)); tent(250f, 146f, 0.95f, Color(0xFF46688A)); tent(160f, 136f, 0.65f, Color(0xFF6B7F4A)); fire(160f, 166f, 1.1f)
    }),
    STARS(msg("A sky full of stars over the desert"), Sky.NIGHT, { mountain(190f, 140f, 160f, 46f); mountain(-40f, 140f, 150f, 36f); dunes(128f); palm(58f, 152f, 0.85f) }),
    SHEEP(msg("Sheep grazing in the hills"), Sky.DAY, {
        mountain(-20f, 118f, 170f, 52f, rose, roseShade); mountain(160f, 118f, 190f, 62f, rose, roseShade)
        flat(112f, green); flat(140f, greenShade); acacia(262f, 128f, 0.8f)
        sheep(150f, 134f, 0.75f); sheep(200f, 142f, 0.85f, flip = true); sheep(40f, 142f, 0.9f); sheep(98f, 164f, 1.35f); sheep(232f, 168f, 1.2f, flip = true, wool = Color(0xFFD9C4A5))
        bush(26f, 166f, 1.2f); bush(190f, 168f)
    }),
    MARKET(msg("A busy market with jars, cloth and dates"), Sky.DAY, {
        flat(122f, Color(0xFFEBCB98)); house(-10f, 130f, 62f, 56f); house(268f, 130f, 66f, 60f); house(128f, 126f, 62f, 44f, Color(0xFFD9AF7B))
        listOf(Triple(36f, Color(0xFFB8453D), 0), Triple(132f, Color(0xFF2F7D74), 1), Triple(228f, Color(0xFFCB8B2C), 2)).forEach { (x, color, goods) ->
            box(Color(0xFF8C5A3A), x - 2, 88f, 3f, 66f); box(Color(0xFF8C5A3A), x + 61, 88f, 3f, 66f)
            for (i in 0..5) shape(if (i % 2 == 0) color else Color(0xFFFFF3D8)) { val l = x - 6 + i * 12.4f; moveTo(l + 2, 82f); lineTo(l + 12, 82f); lineTo(l + 12.4f, 100f); quadraticTo(l + 6, 107f, l, 100f) }
            box(Color(0xFFA8713F), x - 4, 136f, 70f, 22f, 2f); box(Color(0xFF8C5A3A), x - 4, 136f, 70f, 4f, 1f)
            when (goods) {
                0 -> listOf(8f to Color(0xFFB8663F), 31f to Color(0xFFD08A4E), 54f to Color(0xFF8F5A7A)).forEach { (dx, c) -> jar(x + dx, 136f, 0.85f, c) }
                1 -> listOf(Color(0xFFE78C77), Color(0xFF6BA8C7), Color(0xFFF2C66D), Color(0xFF9A87C9)).forEachIndexed { i, c -> box(c, x + 3 + i * 15, 122f, 13f, 14f, 4f) }
                else -> for (i in 0..2) { oval(Color(0xFF7A3F1F), x + 2 + i * 20, 124f, 17f, 13f); oval(Color(0xFFD9B06A), x + i * 20, 130f, 21f, 9f) }
            }
        }
    }),
    HOME(msg("A small house with a lantern at the door"), Sky.NIGHT, {
        mountain(180f, 128f, 170f, 58f); flat(126f, Color(0xFFD9AF7B)); palm(42f, 142f, 1.15f)
        house(104f, 150f, 110f, 78f); house(222f, 144f, 48f, 42f, Color(0xFFD9AF7B)); lantern(140f, 154f, 0.9f); jar(224f, 158f); jar(242f, 160f, 0.75f, Color(0xFFD08A4E))
    }),
    TOWN(msg("The houses of an old town"), Sky.SUNSET, {
        mountain(-30f, 116f, 180f, 66f, rose, roseShade); mountain(150f, 116f, 200f, 74f, rose, roseShade); flat(112f, Color(0xFFEBC28C))
        house(20f, 122f, 40f, 36f, Color(0xFFD9AF7B)); house(76f, 118f, 46f, 44f); house(140f, 118f, 38f, 32f, Color(0xFFD9AF7B)); house(196f, 120f, 50f, 46f); house(262f, 122f, 40f, 34f, Color(0xFFD9AF7B))
        palm(132f, 126f, 0.75f); house(-14f, 158f, 74f, 58f); house(252f, 160f, 80f, 62f); palm(238f, 160f, 0.95f); jar(74f, 162f); jar(92f, 166f, 0.8f, Color(0xFFD08A4E))
    }),
    VALLEY(msg("A narrow valley between tall mountains"), Sky.DAY, {
        mountain(70f, 128f, 180f, 62f, rose, roseShade); flat(124f, Color(0xFFE6B36E))
        shape(Color(0xFFB98A6B)) { moveTo(-1f, 22f); lineTo(34f, 34f); lineTo(58f, 74f); lineTo(88f, 100f); lineTo(112f, 181f); lineTo(-1f, 181f) }
        shape(Color(0xFF9A6F58)) { moveTo(34f, 34f); lineTo(58f, 74f); lineTo(88f, 100f); lineTo(112f, 181f); lineTo(70f, 181f); lineTo(44f, 96f) }
        shape(Color(0xFF9A6F58)) { moveTo(321f, 12f); lineTo(282f, 30f); lineTo(262f, 76f); lineTo(232f, 104f); lineTo(208f, 181f); lineTo(321f, 181f) }
        shape(Color(0xFFB98A6B)) { moveTo(282f, 30f); lineTo(262f, 76f); lineTo(232f, 104f); lineTo(208f, 181f); lineTo(236f, 181f); lineTo(270f, 104f) }
        tent(160f, 146f, 0.66f, Color(0xFF6B7F4A)); bush(134f, 164f); bush(190f, 168f, 1.2f)
    }),
    CAVE(msg("A cave high on a rocky mountain"), Sky.NIGHT, {
        mountain(-60f, 150f, 180f, 62f); mountain(210f, 150f, 180f, 72f); flat(146f, Color(0xFFD9AF7B))
        mountain(38f, 172f, 250f, 142f, Color(0xFFC09372), Color(0xFF94694F))
        glow(150f, 78f, 40f)
        shape(Color(0xFF3A2A26)) { moveTo(132f, 94f); cubicTo(130f, 72f, 142f, 62f, 152f, 62f); cubicTo(164f, 62f, 172f, 76f, 170f, 94f) }
        shape(Color(0xFFA97C60)) { moveTo(120f, 96f); lineTo(134f, 90f); lineTo(150f, 96f); lineTo(168f, 89f); lineTo(182f, 98f); lineTo(170f, 104f); lineTo(130f, 104f) }
        bush(96f, 158f, 1.2f); bush(228f, 162f, 1.2f)
    }),
    BOOK(msg("An open book in the lantern light"), Sky.NIGHT, {
        box(Color(0xFF8C5A3A), -1f, 142f, 322f, 40f); box(Color(0xFFA8713F), -1f, 142f, 322f, 5f)
        glow(160f, 96f, 120f); inLight { openBook(160f, 146f, 1.35f) }; lantern(56f, 148f, 1.3f); lantern(266f, 148f, 1.05f)
    }),
    RAIN(msg("Rain falling on the desert"), Sky.CLOUDY, { mountain(-20f, 126f, 180f, 56f, rose, roseShade); mountain(160f, 126f, 190f, 66f, rose, roseShade); dunes(118f, Color(0xFFD9BC92), Color(0xFFC79F6C), Color(0xFFB1854F)); acacia(70f, 146f, 0.8f); oval(Color(0xFF8FBCCB), 172f, 154f, 92f, 13f); rain() }),
    SHIP(msg("A sailing boat crossing the sea"), Sky.DAY, {
        shape(Color(0xFF3F93A8)) { moveTo(-1f, 112f); lineTo(321f, 112f); lineTo(321f, 181f); lineTo(-1f, 181f) }
        shape(Color(0xFFE6C48E)) { moveTo(230f, 113f); quadraticTo(270f, 98f, 321f, 100f); lineTo(321f, 113f) }
        boat(140f, 130f, 1.1f)
        for (r in 0..3) shape(listOf(Color(0xFF348499), Color(0xFF2B7388), Color(0xFF236275), Color(0xFF1C5365))[r]) {
            val y = 140f + r * 12; moveTo(-1f, y)
            for (i in 0..7) quadraticTo(i * 42f + 20 - r * 6, y - 7, i * 42f + 41 - r * 6, y)
            lineTo(330f, 181f); lineTo(-1f, 181f)
        }
        bird(250f, 50f, 0.8f, Color(0xFFFFFFFF)); bird(278f, 64f, 0.6f, Color(0xFFFFFFFF)); bird(58f, 44f, 0.7f, Color(0xFFFFFFFF))
    }),
    PALACE(msg("A king's stone palace in green hills"), Sky.DAY, {
        mountain(-30f, 122f, 180f, 66f, green, greenShade); mountain(160f, 122f, 200f, 78f, green, greenShade); flat(116f, Color(0xFF9CC07E))
        for (x in listOf(78f, 210f)) { box(Color(0xFFD9C7A6), x, 58f, 34f, 94f); for (i in 0..2) box(Color(0xFFBFA982), x - 2 + i * 14, 50f, 9f, 10f); window(x + 11, 74f, 12f, 18f); window(x + 11, 106f, 12f, 18f) }
        box(Color(0xFFE8D9BB), 112f, 82f, 98f, 70f); for (i in 0..6) box(Color(0xFFCDB98F), 112f + i * 14.6f, 75f, 9f, 9f)
        for (x in listOf(122f, 186f)) window(x, 96f, 13f, 20f)
        shape(Color(0xFF7A4E30)) { moveTo(147f, 152f); lineTo(147f, 120f); quadraticTo(161f, 100f, 175f, 120f); lineTo(175f, 152f) }
        flat(154f, Color(0xFF7FA862)); acacia(36f, 158f, 0.9f); acacia(288f, 160f, 0.85f)
    }),
    TAIF(msg("Green gardens in the mountains of Ta'if"), Sky.DAY, {
        mountain(-40f, 116f, 200f, 84f, Color(0xFFA9A07F), Color(0xFF8A8466)); mountain(130f, 116f, 220f, 92f, Color(0xFFA9A07F), Color(0xFF8A8466)); flat(108f, green)
        house(66f, 118f, 34f, 28f); house(108f, 114f, 28f, 22f, Color(0xFFD9AF7B)); house(206f, 118f, 38f, 30f)
        flat(134f, greenShade); palm(30f, 152f, 0.95f); palm(286f, 154f, 1f); flowers(146f)
    }),
    GRAPES(msg("Grapes growing on a vine"), Sky.DAY, {
        flat(122f, green); flat(148f, greenShade)
        for (x in listOf(34f, 160f, 282f)) box(Color(0xFF8C5A3A), x, 40f, 5f, 120f, 2f)
        box(Color(0xFF8C5A3A), 20f, 40f, 282f, 5f, 2f)
        line(Color(0xFF6B7F3A), 3f) { moveTo(36f, 156f); cubicTo(20f, 110f, 52f, 80f, 40f, 42f); cubicTo(100f, 22f, 200f, 60f, 290f, 38f) }
        val leaf = { x: Float, y: Float, s: Float -> at(x, y, s) { shape(Color(0xFF5E9A50)) { moveTo(0f, 0f); cubicTo(-16f, -2f, -16f, 12f, -9f, 14f); cubicTo(-8f, 22f, 0f, 24f, 0f, 26f); cubicTo(0f, 24f, 8f, 22f, 9f, 14f); cubicTo(16f, 12f, 16f, -2f, 0f, 0f) }; line(Color(0xFF417A3C), 1f) { moveTo(0f, 2f); lineTo(0f, 22f) } } }
        for (i in 0..11) leaf(30f + i * 24, 30f + (i % 3) * 7, 0.95f)
        listOf(Triple(76f, 62f, Color(0xFF7B4B94)), Triple(124f, 70f, Color(0xFF8DB84C)), Triple(206f, 64f, Color(0xFF7B4B94)), Triple(252f, 70f, Color(0xFF8DB84C))).forEach { (x, y, c) ->
            for (row in 0..4) for (i in 0..(4 - row)) { val gx = x + (i - (4 - row) / 2f) * 8.4f; val gy = y + row * 8; dot(c, gx, gy, 5f); dot(Color(0x66FFFFFF), gx - 1.5f, gy - 1.5f, 1.3f) }
        }
        jar(222f, 162f, 1.1f); jar(104f, 164f, 0.9f, Color(0xFFD08A4E))
    }),
    PALMS(msg("The palm gardens of Madinah"), Sky.DAY, {
        mountain(160f, 114f, 190f, 46f, rose, roseShade); flat(110f, green)
        house(118f, 124f, 36f, 30f); house(160f, 122f, 30f, 24f, Color(0xFFD9AF7B)); house(198f, 126f, 38f, 32f)
        palm(96f, 126f, 0.75f); palm(250f, 128f, 0.8f, flip = true); flat(134f, greenShade)
        oval(Color(0xFF7FC0D2), 108f, 148f, 110f, 20f); oval(Color(0xFFA5D6E2), 124f, 151f, 60f, 7f)
        palm(40f, 160f, 1.35f); palm(74f, 164f, 1f, flip = true); palm(276f, 162f, 1.4f, flip = true); bush(228f, 166f, 1.3f); bush(104f, 168f)
    }),
    HORSE(msg("A horse in the soft sand"), Sky.SUNSET, {
        mountain(190f, 120f, 150f, 44f, rose, roseShade); dunes(110f); horse(92f, 160f, 1.3f)
        for (i in 0..3) oval(Color(0xFFBF8344), 12f + i * 20, 163f + (i % 2) * 4, 9f, 4f); bush(268f, 156f, 1.3f)
    }),
    DATES(msg("A bowl of milk and a plate of dates"), Sky.SUNSET, {
        box(Color(0xFFB8453D), -1f, 118f, 322f, 64f); for (i in 0..10) shape(Color(0xFFF2C66D)) { val x = i * 32f; moveTo(x, 130f); lineTo(x + 9, 122f); lineTo(x + 18, 130f); lineTo(x + 9, 138f) }
        line(Color(0xFFF6DE9F), 2f) { moveTo(0f, 143f); lineTo(320f, 143f) }
        shape(Color(0xFF9A5F38)) { moveTo(52f, 104f); lineTo(152f, 104f); cubicTo(150f, 142f, 130f, 154f, 102f, 154f); cubicTo(74f, 154f, 54f, 142f, 52f, 104f) }
        oval(Color(0xFF7A4729), 50f, 93f, 104f, 24f); oval(Color(0xFFFFFDF4), 57f, 97f, 90f, 17f)
        oval(Color(0xFFD9B06A), 174f, 128f, 104f, 28f); oval(Color(0xFFC2954E), 184f, 131f, 84f, 18f)
        listOf(194f to 130f, 214f to 134f, 236f to 133f, 252f to 129f, 204f to 121f, 225f to 123f, 243f to 120f, 216f to 112f, 233f to 111f).forEach { (x, y) -> oval(Color(0xFF6E3419), x - 11, y - 5, 23f, 12f); oval(Color(0xFF9C5730), x - 7, y - 3, 11f, 3.4f) }
    }),
    BUILDING(msg("Mud bricks and palm trunks for building a masjid"), Sky.DAY, {
        flat(122f, Color(0xFFEBCB98)); palm(290f, 138f, 1.1f); palm(24f, 134f, 0.95f)
        for (row in 0..5) for (i in 0..(if (row < 3) 11 else 11 - (row - 2) * 3)) box(if ((row + i) % 3 == 0) Color(0xFFC08E58) else Color(0xFFD3A26B), 52f + i * 16 + (row % 2) * 6, 138f - row * 11, 15f, 10f, 1.5f)
        for (i in 0..3) { box(Color(0xFF9B6B43), 186f, 158f - i * 7, 88f - i * 8, 6f, 3f); dot(Color(0xFFD9B988), 189f, 161f - i * 7, 2.6f) }
        for (row in 0..2) for (i in 0..(3 - row)) box(Color(0xFFC08E58), 74f + i * 18 + row * 9, 156f - row * 10, 17f, 9f, 1.5f)
        oval(Color(0xFF9C6B3F), 150f, 158f, 30f, 11f)
    }),
    MASJID(msg("The simple masjid of Madinah with its palm roof"), Sky.SUNSET, {
        flat(120f, Color(0xFFEBCB98)); palm(28f, 138f, 1.1f); palm(296f, 136f, 1f, flip = true); palm(262f, 128f, 0.75f)
        box(Color(0xFFDDB27C), 54f, 92f, 212f, 60f); box(Color(0xFFC99C66), 52f, 88f, 216f, 6f, 1f)
        box(Color(0xFF5B3A26), 82f, 104f, 156f, 48f)
        if (night) glow(160f, 130f, 70f)
        for (i in 0..6) box(Color(0xFF9B6B43), 84f + i * 24.6f, 100f, 6f, 52f, 2f)
        for (i in 0..26) line(if (i % 2 == 0) Color(0xFF5E9A50) else Color(0xFF417A3C), 4f) { moveTo(76f + i * 6.4f, 97f); lineTo(72f + i * 6.4f, 107f + (i % 3) * 2) }
        lantern(160f, 138f, 0.75f); flat(154f, Color(0xFFDDB57E)); jar(70f, 164f, 0.8f)
    }),
    WELL(msg("A well of cool water"), Sky.DAY, {
        mountain(-20f, 120f, 190f, 48f, rose, roseShade); dunes(112f); palm(262f, 144f, 1.15f); palm(40f, 138f, 0.9f); well(150f, 156f, 1.25f); jar(212f, 162f); sheep(54f, 166f, 0.85f)
    }),
    UHUD(msg("Mount Uhud and the small hill beside it"), Sky.SUNSET, {
        mountain(-50f, 128f, 230f, 76f, Color(0xFFC27A5E), Color(0xFF9E5E49)); mountain(90f, 128f, 270f, 98f, Color(0xFFC27A5E), Color(0xFF9E5E49))
        flat(124f, Color(0xFFE6B36E)); shape(Color(0xFFB5805C)) { moveTo(36f, 160f); quadraticTo(70f, 118f, 104f, 124f); quadraticTo(142f, 130f, 164f, 160f) }
        palm(236f, 150f, 0.9f); palm(262f, 156f, 0.75f); bush(190f, 164f, 1.2f); bush(28f, 166f)
    }),
    TRENCH(msg("The long trench around Madinah"), Sky.DAY, {
        mountain(160f, 106f, 190f, 46f, rose, roseShade); flat(102f, Color(0xFFEBCB98)); house(24f, 112f, 38f, 30f); house(70f, 110f, 30f, 24f, Color(0xFFD9AF7B)); palm(118f, 114f, 0.75f); palm(12f, 116f, 0.8f)
        shape(Color(0xFF8A5A38)) { moveTo(-1f, 138f); cubicTo(90f, 118f, 190f, 128f, 321f, 108f); lineTo(321f, 130f); cubicTo(200f, 152f, 100f, 146f, -1f, 168f) }
        shape(Color(0xFF5B3A26)) { moveTo(-1f, 146f); cubicTo(90f, 126f, 190f, 136f, 321f, 115f); lineTo(321f, 128f); cubicTo(200f, 150f, 100f, 142f, -1f, 164f) }
        listOf(Triple(90f, 162f, 1f), Triple(240f, 152f, 1.1f)).forEach { (x, y, s) -> at(x, y, s) {
            shape(Color(0xFFB07A48)) { moveTo(-30f, 6f); quadraticTo(-6f, -24f, 2f, -18f); quadraticTo(14f, -14f, 32f, 6f) }
            line(Color(0xFF7A4E30), 3f) { moveTo(6f, -6f); lineTo(24f, -40f) }; shape(Color(0xFF8D949B)) { moveTo(0f, -8f); lineTo(10f, -4f); lineTo(4f, 6f); lineTo(-4f, 2f) }
        } }
        shape(Color(0xFFD9B06A)) { moveTo(150f, 160f); lineTo(182f, 160f); lineTo(177f, 175f); lineTo(155f, 175f) }; oval(Color(0xFF8A5A38), 150f, 154f, 32f, 11f)
    }),
    TREE(msg("A wide tree in the desert"), Sky.DAY, {
        mountain(-20f, 120f, 170f, 46f, rose, roseShade); dunes(112f); acacia(164f, 156f, 1.9f); restingCamel(226f, 164f, 0.72f); bush(60f, 158f, 1.3f)
    }),
    ARAFAH(msg("White tents on the plain of Arafah"), Sky.DAY, {
        mountain(60f, 116f, 200f, 72f); mountain(-60f, 116f, 170f, 40f, rose, roseShade); mountain(220f, 116f, 150f, 44f, rose, roseShade); flat(110f, Color(0xFFEBCB98))
        for (row in 0..3) for (i in 0..(8 - row)) whiteTent(14f + i * (37f + row * 6) + (row % 2) * 18, 122f + row * 16, 0.7f + row * 0.2f)
    }),
    GARDEN(msg("Flowers in a garden"), Sky.DAY, {
        mountain(140f, 112f, 210f, 42f, green, greenShade); flat(106f, Color(0xFF9CC07E)); house(208f, 124f, 50f, 40f); palm(276f, 130f, 0.95f); acacia(70f, 138f, 1.1f); flat(130f, green); flowers(134f); flowers(146f, 9)
        bird(150f, 46f, 0.7f); bird(178f, 58f, 0.55f)
    }),
    ;

    val description: String get() = t(english)
}

/** The pictures of one story: a wide one at the top, and others after the paragraph they belong to (counted from 0). */
data class StoryPictures(val cover: StoryPicture, val after: Map<Int, StoryPicture>) {
    companion object {
        private fun of(cover: StoryPicture, vararg after: Pair<Int, StoryPicture>) = StoryPictures(cover, mapOf(*after))

        private val byLesson: Map<Int, StoryPictures> =
            mapOf(
                1 to of(StoryPicture.ELEPHANTS, 0 to StoryPicture.MAKKAH, 4 to StoryPicture.BIRDS),
                2 to of(StoryPicture.MAKKAH, 2 to StoryPicture.HOME, 5 to StoryPicture.STARS),
                3 to of(StoryPicture.TENT, 1 to StoryPicture.CAMELS, 4 to StoryPicture.SHEEP),
                4 to of(StoryPicture.CARAVAN, 0 to StoryPicture.PALMS, 2 to StoryPicture.MAKKAH),
                5 to of(StoryPicture.SHEEP, 2 to StoryPicture.CARAVAN, 5 to StoryPicture.MARKET),
                6 to of(StoryPicture.CARAVAN, 2 to StoryPicture.MARKET, 5 to StoryPicture.HOME),
                7 to of(StoryPicture.MAKKAH, 0 to StoryPicture.RAIN, 3 to StoryPicture.TOWN),
                8 to of(StoryPicture.CAVE, 2 to StoryPicture.STARS, 6 to StoryPicture.BOOK),
                9 to of(StoryPicture.HOME, 3 to StoryPicture.BOOK, 5 to StoryPicture.STARS),
                10 to of(StoryPicture.HOME, 3 to StoryPicture.MARKET, 5 to StoryPicture.TOWN),
                11 to of(StoryPicture.TOWN, 1 to StoryPicture.VALLEY, 3 to StoryPicture.BOOK),
                12 to of(StoryPicture.SAFA, 2 to StoryPicture.MAKKAH, 5 to StoryPicture.TOWN),
                13 to of(StoryPicture.DESERT, 0 to StoryPicture.TOWN, 5 to StoryPicture.MASJID),
                14 to of(StoryPicture.TOWN, 2 to StoryPicture.DESERT, 5 to StoryPicture.BUILDING),
                15 to of(StoryPicture.SHIP, 0 to StoryPicture.MAKKAH, 3 to StoryPicture.PALACE),
                16 to of(StoryPicture.TOWN, 1 to StoryPicture.DESERT, 5 to StoryPicture.MAKKAH),
                17 to of(StoryPicture.VALLEY, 3 to StoryPicture.CARAVAN, 5 to StoryPicture.STARS),
                18 to of(StoryPicture.STARS, 2 to StoryPicture.HOME, 5 to StoryPicture.PALMS),
                19 to of(StoryPicture.TAIF, 1 to StoryPicture.VALLEY, 5 to StoryPicture.STARS),
                20 to of(StoryPicture.GRAPES, 0 to StoryPicture.TAIF, 6 to StoryPicture.GARDEN),
                21 to of(StoryPicture.STARS, 5 to StoryPicture.MAKKAH),
                22 to of(StoryPicture.CAMP, 2 to StoryPicture.PALMS, 4 to StoryPicture.STARS),
                23 to of(StoryPicture.TOWN, 2 to StoryPicture.CAMELS, 5 to StoryPicture.STARS),
                24 to of(StoryPicture.CAVE, 2 to StoryPicture.SHEEP, 6 to StoryPicture.STARS),
                25 to of(StoryPicture.HORSE, 0 to StoryPicture.CARAVAN, 6 to StoryPicture.DESERT),
                26 to of(StoryPicture.PALMS, 3 to StoryPicture.BUILDING, 5 to StoryPicture.CAMELS),
                27 to of(StoryPicture.BUILDING, 1 to StoryPicture.PALMS, 5 to StoryPicture.MASJID),
                28 to of(StoryPicture.PALMS, 3 to StoryPicture.MARKET, 5 to StoryPicture.DATES),
                29 to of(StoryPicture.MASJID, 2 to StoryPicture.STARS, 5 to StoryPicture.TOWN),
                30 to of(StoryPicture.MASJID, 1 to StoryPicture.MAKKAH, 4 to StoryPicture.PALMS),
                31 to of(StoryPicture.MASJID, 1 to StoryPicture.BOOK, 3 to StoryPicture.DATES),
                32 to of(StoryPicture.WELL, 1 to StoryPicture.CARAVAN, 3 to StoryPicture.RAIN, 6 to StoryPicture.BOOK),
                33 to of(StoryPicture.UHUD, 5 to StoryPicture.BOOK),
                34 to of(StoryPicture.TRENCH, 3 to StoryPicture.PALMS, 6 to StoryPicture.CAMP),
                35 to of(StoryPicture.TREE, 2 to StoryPicture.CAMELS, 6 to StoryPicture.CARAVAN),
                36 to of(StoryPicture.MAKKAH, 1 to StoryPicture.CAMP, 6 to StoryPicture.GARDEN),
                37 to of(StoryPicture.CARAVAN, 1 to StoryPicture.MASJID, 3 to StoryPicture.DATES),
                38 to of(StoryPicture.ARAFAH, 1 to StoryPicture.CARAVAN, 5 to StoryPicture.BOOK),
                39 to of(StoryPicture.MASJID, 3 to StoryPicture.HOME, 6 to StoryPicture.BOOK),
                40 to of(StoryPicture.GARDEN, 3 to StoryPicture.WELL, 6 to StoryPicture.HOME),
            )

        /** A lesson added later has a picture too, until its own are chosen. */
        fun forLesson(id: Int): StoryPictures = byLesson[id] ?: of(StoryPicture.DESERT)
    }
}

/**
 * Draws [picture] to fill its space. [night] shows the same place by moonlight. With [moving] the
 * stars twinkle and the clouds drift; only the sky is redrawn, never the land.
 */
@Composable
fun StoryPictureView(picture: StoryPicture, modifier: Modifier = Modifier, night: Boolean = false, moving: Boolean = false) {
    val sky = if (night) Sky.NIGHT else picture.sky
    val time = if (moving) {
        rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart))
    } else {
        null
    }
    Box(modifier.clipToBounds().semantics { contentDescription = picture.description }) {
        Canvas(Modifier.fillMaxSize()) {
            cover {
                drawSky(sky, time?.value ?: 0f, seed = picture.ordinal)
                if (night && picture.sky == Sky.CLOUDY) rainClouds(time?.value ?: 0f, Color(0xFF33466A))
            }
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            cover { picture.land(StoryArt(this, night = sky == Sky.NIGHT)) }
        }
    }
}

private fun DrawScope.cover(draw: DrawScope.() -> Unit) {
    val scale = maxOf(size.width / ART_WIDTH, size.height / ART_HEIGHT)
    val left = (size.width - ART_WIDTH * scale) / 2
    val top = size.height - ART_HEIGHT * scale // Keep the land; lose a little sky.
    withTransform({
        translate(left, top)
        scale(scale, scale, pivot = Offset.Zero)
    }) { draw() }
}

private fun DrawScope.drawSky(sky: Sky, time: Float, seed: Int) {
    drawRect(Brush.verticalGradient(listOf(sky.top, sky.bottom), 0f, 130f), size = Size(ART_WIDTH, ART_HEIGHT))
    val random = Random(seed * 7919 + 1)
    when (sky) {
        Sky.NIGHT -> {
            repeat(60) {
                val at = Offset(random.nextFloat() * ART_WIDTH, random.nextFloat() * 112)
                val twinkle = (1 + sin(2 * PI * (time * (3 + it % 4) + it / 7.0)).toFloat()) / 2
                drawCircle(Color(0xFFFFF4D6), 0.5f + random.nextFloat() * 0.9f, at, alpha = 0.35f + 0.6f * twinkle)
            }
            // A crescent, cut from a full circle so the sky shows through.
            val moon = Offset(252f, 38f)
            drawCircle(Brush.radialGradient(listOf(Color(0x55FFE9B5), Color.Transparent), moon, 42f), 42f, moon)
            drawPath(Path().apply {
                moveTo(moon.x - 2, moon.y - 15)
                cubicTo(moon.x + 20, moon.y - 15, moon.x + 20, moon.y + 15, moon.x - 2, moon.y + 15)
                cubicTo(moon.x + 9, moon.y + 8, moon.x + 9, moon.y - 8, moon.x - 2, moon.y - 15)
                close()
            }, Color(0xFFFFE9B5))
        }
        Sky.CLOUDY -> rainClouds(time, Color(0xFFB9C4C8))
        else -> {
            val sun = if (sky == Sky.SUNSET) Offset(236f, 74f) else Offset(248f, 34f)
            drawCircle(Brush.radialGradient(listOf(Color(0xAAFFF3C4), Color.Transparent), sun, 56f), 56f, sun)
            drawCircle(if (sky == Sky.SUNSET) Color(0xFFFFD071) else Color(0xFFFFE28A), 16f, sun)
            for (i in 0..2) cloud(((52f + seed % 4 * 12 + i * 112 + (if (i == 2) 60 else 0) + time * 400) % 400) - 40, 24f + ((i + seed) * 17) % 34, 0.8f + i * 0.15f, Color(0xCCFFFFFF))
        }
    }
}

private fun DrawScope.rainClouds(time: Float, color: Color) {
    for (i in 0..5) cloud(((i * 66f + time * 400) % 400) - 40, 22f + (i % 3) * 14, 1.5f, color)
}

private fun DrawScope.cloud(x: Float, y: Float, size: Float, color: Color) {
    withTransform({
        translate(x, y)
        scale(size, size, pivot = Offset.Zero)
    }) {
        drawPath(Path().apply {
            moveTo(-24f, 8f)
            cubicTo(-36f, 8f, -34f, -6f, -22f, -5f)
            cubicTo(-20f, -17f, -3f, -18f, 1f, -8f)
            cubicTo(10f, -14f, 20f, -8f, 18f, -2f)
            cubicTo(30f, -3f, 30f, 8f, 20f, 8f)
            close()
        }, color)
    }
}
