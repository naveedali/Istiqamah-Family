package com.istiqamah.family.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Small, scalable illustrations shared by the family overview and activity cards. */
enum class FamilyPicture { PRAYER, QURAN, STORY, QUIZ, DEEDS, DUAS, GARDEN, LANTERN, REPORT, REWARDS }

private val deep = Color(0xFF17483E)
private val gold = Color(0xFFF2C66D)
private val cream = Color(0xFFFFE9B5)
private val leaf = Color(0xFF61A889)
private val coral = Color(0xFFE78C77)
private val lilac = Color(0xFF9A87C9)
private val blue = Color(0xFF6BA8C7)

private fun DrawScope.spark(x: Float, y: Float, r: Float, color: Color) {
    val p = Path()
    repeat(8) { i ->
        val a = -PI / 2 + i * PI / 4
        val d = if (i % 2 == 0) r else r * .32f
        val px = x + cos(a).toFloat() * d
        val py = y + sin(a).toFloat() * d
        if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
    }
    p.close()
    drawPath(p, color)
}

private fun pathOf(block: Path.() -> Unit) = Path().apply(block)

@Composable
fun PictureIcon(picture: FamilyPicture, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        withTransform({ scale(size.width / 64f, size.height / 64f, pivot = Offset.Zero) }) {
            val ink = deep
            val line = Stroke(2.2f, cap = StrokeCap.Round)
            when (picture) {
                FamilyPicture.PRAYER -> {
                    drawPath(pathOf {
                        moveTo(13f, 51f); lineTo(16f, 19f); quadraticTo(32f, 6f, 48f, 19f)
                        lineTo(51f, 51f); close()
                    }, blue)
                    drawPath(pathOf {
                        moveTo(22f, 44f); lineTo(23f, 29f); quadraticTo(24f, 22f, 32f, 17f)
                        quadraticTo(40f, 22f, 41f, 29f); lineTo(42f, 44f); close()
                    }, cream)
                    spark(32f, 32f, 6f, gold)
                    for (x in 17..47 step 5) drawLine(ink, Offset(x.toFloat(), 51f), Offset(x.toFloat(), 56f), 1.8f)
                }
                FamilyPicture.QURAN -> {
                    val book = pathOf {
                        moveTo(32f, 21f); quadraticTo(21f, 13f, 8f, 17f); lineTo(8f, 45f)
                        quadraticTo(21f, 41f, 32f, 49f); quadraticTo(43f, 41f, 56f, 45f)
                        lineTo(56f, 17f); quadraticTo(43f, 13f, 32f, 21f); close()
                    }
                    drawPath(book, leaf)
                    drawLine(ink, Offset(32f, 22f), Offset(32f, 47f), 2f)
                    for (y in listOf(25f, 32f, 39f)) {
                        drawLine(cream, Offset(13f, y), Offset(26f, y + 2), 2f, cap = StrokeCap.Round)
                        drawLine(cream, Offset(38f, y + 2), Offset(51f, y), 2f, cap = StrokeCap.Round)
                    }
                }
                FamilyPicture.STORY -> {
                    drawPath(pathOf {
                        moveTo(37f, 9f); cubicTo(3f, 12f, 5f, 53f, 40f, 54f)
                        cubicTo(22f, 45f, 20f, 23f, 37f, 9f); close()
                    }, lilac)
                    spark(44f, 25f, 11f, gold); spark(50f, 43f, 5f, lilac)
                }
                FamilyPicture.QUIZ -> {
                    // A puzzle piece with two knobs and a notch.
                    drawPath(pathOf {
                        moveTo(12f, 20f); lineTo(24f, 20f); cubicTo(17f, 6f, 41f, 6f, 34f, 20f)
                        lineTo(46f, 20f); lineTo(46f, 32f); cubicTo(60f, 25f, 60f, 49f, 46f, 42f)
                        lineTo(46f, 54f); lineTo(12f, 54f); lineTo(12f, 42f)
                        cubicTo(24f, 48f, 24f, 26f, 12f, 32f); close()
                    }, blue)
                    spark(33f, 37f, 7f, cream)
                }
                FamilyPicture.DEEDS -> {
                    drawPath(pathOf {
                        moveTo(32f, 52f); cubicTo(24f, 45f, 8f, 35f, 10f, 23f)
                        cubicTo(12f, 11f, 26f, 10f, 32f, 21f)
                        cubicTo(38f, 10f, 52f, 11f, 54f, 23f)
                        cubicTo(56f, 35f, 40f, 45f, 32f, 52f); close()
                    }, coral)
                    spark(42f, 25f, 6f, cream)
                }
                FamilyPicture.DUAS -> {
                    drawPath(pathOf {
                        moveTo(13f, 48f); lineTo(9f, 29f); quadraticTo(12f, 24f, 16f, 30f)
                        lineTo(24f, 39f); lineTo(20f, 20f); quadraticTo(24f, 15f, 27f, 23f)
                        lineTo(31f, 44f); lineTo(25f, 52f); close()
                    }, coral)
                    drawPath(pathOf {
                        moveTo(51f, 48f); lineTo(55f, 29f); quadraticTo(52f, 24f, 48f, 30f)
                        lineTo(40f, 39f); lineTo(44f, 20f); quadraticTo(40f, 15f, 37f, 23f)
                        lineTo(33f, 44f); lineTo(39f, 52f); close()
                    }, coral)
                    spark(32f, 13f, 8f, gold)
                }
                FamilyPicture.GARDEN -> {
                    drawLine(deep, Offset(31f, 52f), Offset(33f, 25f), 3f, cap = StrokeCap.Round)
                    drawPath(pathOf {
                        moveTo(32f, 37f); quadraticTo(12f, 37f, 11f, 18f); quadraticTo(32f, 18f, 32f, 37f)
                    }, leaf)
                    drawPath(pathOf {
                        moveTo(33f, 30f); quadraticTo(30f, 12f, 52f, 10f); quadraticTo(54f, 29f, 33f, 30f)
                    }, leaf)
                    drawRoundRect(coral, Offset(19f, 43f), Size(26f, 12f), CornerRadius(4f))
                }
                FamilyPicture.LANTERN -> {
                    drawCircle(gold, 5f, Offset(32f, 9f), style = line)
                    drawPath(pathOf {
                        moveTo(19f, 23f); quadraticTo(20f, 14f, 32f, 14f)
                        quadraticTo(44f, 14f, 45f, 23f); lineTo(49f, 47f)
                        lineTo(15f, 47f); close()
                    }, gold)
                    drawPath(pathOf {
                        moveTo(32f, 27f); cubicTo(20f, 39f, 25f, 44f, 32f, 44f)
                        cubicTo(39f, 44f, 44f, 39f, 32f, 27f); close()
                    }, cream)
                    drawRoundRect(deep, Offset(14f, 47f), Size(36f, 6f), CornerRadius(3f))
                }
                FamilyPicture.REPORT -> {
                    drawRoundRect(blue, Offset(14f, 9f), Size(36f, 46f), CornerRadius(6f))
                    for (y in listOf(22f, 31f, 40f)) drawLine(cream, Offset(22f, y), Offset(42f, y), 2.5f, cap = StrokeCap.Round)
                }
                FamilyPicture.REWARDS -> {
                    spark(32f, 30f, 22f, gold)
                    spark(51f, 12f, 6f, coral)
                    spark(13f, 49f, 5f, coral)
                }
            }
        }
    }
}

/** A small illustrated night landscape for the next-prayer feature. */
@Composable
fun PrayerLandscape(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        withTransform({ scale(size.width / 160f, size.height / 130f, pivot = Offset.Zero) }) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF306C65), Color(0xFF76A895)), 0f, 130f), size = Size(160f, 130f))
            drawCircle(cream, 19f, Offset(117f, 28f))
            drawCircle(Color(0xFF4A8075), 17f, Offset(125f, 21f))
            spark(83f, 16f, 5f, cream); spark(145f, 48f, 4f, gold); spark(56f, 32f, 3f, cream)
            drawPath(pathOf {
                moveTo(0f, 93f); quadraticTo(35f, 65f, 75f, 88f)
                quadraticTo(120f, 65f, 160f, 80f); lineTo(160f, 130f); lineTo(0f, 130f); close()
            }, Color(0xFF428173))
            // Dome, drum, arched windows and two minarets.
            drawRoundRect(cream, Offset(49f, 77f), Size(64f, 33f), CornerRadius(3f))
            drawPath(pathOf {
                moveTo(52f, 77f); cubicTo(45f, 61f, 70f, 55f, 81f, 43f)
                cubicTo(92f, 55f, 117f, 61f, 110f, 77f); close()
            }, gold)
            drawLine(gold, Offset(81f, 43f), Offset(81f, 37f), 2f)
            drawCircle(gold, 2.5f, Offset(81f, 36f))
            for (x in listOf(39f, 118f)) {
                drawRoundRect(cream, Offset(x, 65f), Size(9f, 45f), CornerRadius(2f))
                drawPath(pathOf { moveTo(x - 2f, 65f); lineTo(x + 4.5f, 54f); lineTo(x + 11f, 65f); close() }, gold)
                drawLine(gold, Offset(x - 2f, 71f), Offset(x + 11f, 71f), 2f)
            }
            for (x in listOf(57f, 72f, 89f, 102f)) {
                drawPath(pathOf {
                    moveTo(x, 99f); lineTo(x, 90f); quadraticTo(x + 3f, 84f, x + 6f, 90f)
                    lineTo(x + 6f, 99f); close()
                }, deep)
            }
            drawPath(pathOf {
                moveTo(0f, 109f); quadraticTo(37f, 98f, 79f, 111f)
                quadraticTo(124f, 98f, 160f, 105f); lineTo(160f, 130f); lineTo(0f, 130f); close()
            }, deep)
            for (x in listOf(13f, 24f, 136f, 148f)) {
                drawLine(leaf, Offset(x, 119f), Offset(x - 3f, 113f), 1.6f, cap = StrokeCap.Round)
            }
        }
    }
}

/** A wide storybook landscape for the welcome screen. */
@Composable
fun WelcomeLandscape(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        withTransform({ scale(size.width / 320f, size.height / 190f, pivot = Offset.Zero) }) {
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(0xFF17483E), Color(0xFF4F8B78), Color(0xFFF2C68A)),
                    0f, 160f,
                ),
                size = Size(320f, 190f),
            )
            drawCircle(cream, 22f, Offset(249f, 34f))
            drawCircle(Color(0xFF427D6C), 20f, Offset(258f, 27f))
            for ((x, y, r) in listOf(
                Triple(26f, 29f, 5f), Triple(73f, 18f, 3f), Triple(112f, 36f, 5f),
                Triple(167f, 18f, 4f), Triple(203f, 42f, 3f), Triple(291f, 67f, 4f),
            )) spark(x, y, r, cream)
            drawPath(pathOf {
                moveTo(0f, 125f); quadraticTo(40f, 92f, 91f, 118f)
                quadraticTo(145f, 91f, 195f, 116f); quadraticTo(263f, 86f, 320f, 110f)
                lineTo(320f, 190f); lineTo(0f, 190f); close()
            }, Color(0xFF709B78))
            // A domed building on the hill.
            drawRoundRect(cream, Offset(122f, 100f), Size(72f, 40f), CornerRadius(3f))
            drawPath(pathOf {
                moveTo(126f, 100f); cubicTo(117f, 80f, 148f, 73f, 158f, 61f)
                cubicTo(168f, 73f, 199f, 80f, 190f, 100f); close()
            }, gold)
            drawLine(gold, Offset(158f, 61f), Offset(158f, 55f), 2f)
            drawCircle(cream, 3f, Offset(158f, 53f))
            for (x in listOf(111f, 196f)) {
                drawRoundRect(cream, Offset(x, 83f), Size(10f, 57f), CornerRadius(2f))
                drawPath(pathOf {
                    moveTo(x - 3f, 83f); lineTo(x + 5f, 69f); lineTo(x + 13f, 83f); close()
                }, gold)
                drawLine(gold, Offset(x - 2f, 89f), Offset(x + 12f, 89f), 2f)
            }
            for (x in listOf(130f, 142f, 155f, 170f, 182f)) {
                drawPath(pathOf {
                    moveTo(x, 125f); lineTo(x, 114f); quadraticTo(x + 3f, 108f, x + 6f, 114f)
                    lineTo(x + 6f, 125f); close()
                }, deep)
            }
            drawPath(pathOf {
                moveTo(0f, 149f); quadraticTo(44f, 120f, 100f, 144f)
                quadraticTo(173f, 163f, 221f, 134f); quadraticTo(273f, 118f, 320f, 138f)
                lineTo(320f, 190f); lineTo(0f, 190f); close()
            }, Color(0xFF397B62))
            drawPath(pathOf {
                moveTo(0f, 168f); quadraticTo(66f, 143f, 135f, 166f)
                quadraticTo(226f, 184f, 320f, 151f); lineTo(320f, 190f); lineTo(0f, 190f); close()
            }, deep)
            // Hanging lanterns frame the scene.
            for ((x, y) in listOf(40f to 68f, 78f to 92f, 279f to 88f)) {
                drawLine(gold, Offset(x, 0f), Offset(x, y - 17f), 1.2f)
                drawCircle(gold, 3f, Offset(x, y - 16f), style = Stroke(1.8f))
                drawPath(pathOf {
                    moveTo(x - 8f, y - 10f); quadraticTo(x, y - 17f, x + 8f, y - 10f)
                    lineTo(x + 11f, y + 10f); lineTo(x - 11f, y + 10f); close()
                }, gold)
                drawCircle(cream, 4f, Offset(x, y))
                drawRoundRect(deep, Offset(x - 12f, y + 9f), Size(24f, 4f), CornerRadius(2f))
            }
            for ((x, y) in listOf(18f to 164f, 57f to 173f, 245f to 166f, 299f to 177f)) {
                drawLine(leaf, Offset(x, y + 5f), Offset(x - 4f, y - 3f), 2f, cap = StrokeCap.Round)
                drawLine(leaf, Offset(x, y + 5f), Offset(x + 5f, y - 1f), 2f, cap = StrokeCap.Round)
            }
        }
    }
}
