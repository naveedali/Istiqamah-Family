package com.istiqamah.family.ui.salah

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.istiqamah.family.domain.SalahPose
import com.istiqamah.family.ui.theme.IfColors

/**
 * A plain figure for each prayer position, with no face. Standing shows no arms on purpose,
 * because the schools of fiqh differ on where the hands go.
 */
@Composable
fun PoseFigure(pose: SalahPose, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        limb(0.04f, IfColors.Gold, 0.06f to 0.96f, 0.94f to 0.96f)
        when (pose) {
            SalahPose.STAND -> {
                robe()
                head(0.5f, 0.16f)
            }
            SalahPose.TAKBIR -> {
                robe()
                limb(0.08f, IfColors.Emerald, 0.42f to 0.34f, 0.25f to 0.42f, 0.27f to 0.2f)
                limb(0.08f, IfColors.Emerald, 0.58f to 0.34f, 0.75f to 0.42f, 0.73f to 0.2f)
                head(0.5f, 0.16f)
            }
            SalahPose.RUKU -> {
                limb(0.14f, IfColors.Emerald, 0.3f to 0.87f, 0.3f to 0.44f, 0.66f to 0.44f)
                limb(0.07f, IfColors.EmeraldSoft, 0.62f to 0.46f, 0.36f to 0.66f)
                head(0.82f, 0.43f)
            }
            SalahPose.SUJUD -> {
                limb(0.12f, IfColors.Emerald, 0.12f to 0.88f, 0.42f to 0.88f, 0.3f to 0.6f, 0.62f to 0.72f)
                limb(0.07f, IfColors.EmeraldSoft, 0.6f to 0.72f, 0.55f to 0.82f, 0.7f to 0.91f)
                head(0.82f, 0.83f)
            }
            SalahPose.SIT -> {
                limb(0.12f, IfColors.Emerald, 0.26f to 0.88f, 0.66f to 0.88f)
                limb(0.14f, IfColors.Emerald, 0.66f to 0.8f, 0.36f to 0.76f, 0.38f to 0.44f)
                limb(0.07f, IfColors.EmeraldSoft, 0.4f to 0.48f, 0.46f to 0.66f, 0.64f to 0.72f)
                head(0.4f, 0.24f)
            }
        }
    }
}

private fun DrawScope.at(x: Float, y: Float) = Offset(x * size.width, y * size.height)

private fun DrawScope.head(x: Float, y: Float) = drawCircle(IfColors.Gold, radius = size.minDimension * 0.105f, center = at(x, y))

private fun DrawScope.limb(width: Float, colour: androidx.compose.ui.graphics.Color, vararg points: Pair<Float, Float>) {
    val path = Path()
    points.forEachIndexed { i, (x, y) ->
        val p = at(x, y)
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    drawPath(path, colour, style = Stroke(width * size.minDimension, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.robe() {
    val path = Path().apply {
        listOf(at(0.42f, 0.33f), at(0.58f, 0.33f), at(0.65f, 0.88f), at(0.35f, 0.88f)).forEachIndexed { i, p ->
            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        close()
    }
    drawPath(path, IfColors.Emerald)
    drawPath(path, IfColors.Emerald, style = Stroke(size.minDimension * 0.06f, join = StrokeJoin.Round))
}
