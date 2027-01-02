package com.istiqamah.family.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.ltr
import com.istiqamah.family.ui.theme.IfColors

/** The parent's star values, for every "+2 ★" label. */
val LocalStarRules = staticCompositionLocalOf { StarRules() }

/** "+2 ★", or nothing when the parent set it to zero. */
fun starsLabel(stars: Int): String = if (stars > 0) ltr("+$stars ★") else ""

/** White rounded card used across the parent screens. */
@Composable
fun IfCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(24.dp), spotColor = IfColors.Emerald.copy(alpha = 0.14f))
            .clip(RoundedCornerShape(24.dp))
            .background(IfColors.Card)
            .border(1.dp, IfColors.Line, RoundedCornerShape(24.dp))
            .padding(16.dp),
    ) { content() }
}

/**
 * An emoji or a sign such as ★ or ›, standing on its own. Drawn in the phone's own font when the
 * app is in Nastaliq, whose tall lines would push it off centre and cut it off in a small circle.
 */
@Composable
fun Symbol(
    symbol: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    style: TextStyle = LocalTextStyle.current,
) {
    val own = if (AppLanguage.current.nastaliq) {
        style.copy(fontFamily = FontFamily.Default, lineHeight = TextUnit.Unspecified, lineHeightStyle = null)
    } else {
        style
    }
    Text(symbol, modifier, color = color, fontSize = fontSize, style = own)
}

/** Child's initial on their colour; children's photos are never used. */
@Composable
fun ChildAvatar(child: ChildEntity, size: Dp = 44.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(Color(child.colour)),
        contentAlignment = Alignment.Center,
    ) {
        Symbol(child.avatar.emoji, fontSize = (size.value * 0.45f).sp)
    }
}

@Composable
fun StarCount(stars: Int, modifier: Modifier = Modifier) {
    Text("★ $stars", modifier = modifier, color = IfColors.Ink, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
}

/** A lantern drawn in the Five Lanterns style: gold when lit, a dark outline when not. */
@Composable
fun Lantern(lit: Boolean, modifier: Modifier = Modifier.size(width = 22.dp, height = 32.dp)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val body = if (lit) IfColors.Gold else IfColors.EmeraldSoft
        // Hook and cap.
        drawLine(body, Offset(w / 2, 0f), Offset(w / 2, h * 0.1f), strokeWidth = w * 0.08f)
        drawRoundRect(body, topLeft = Offset(w * 0.2f, h * 0.1f), size = Size(w * 0.6f, h * 0.1f), cornerRadius = CornerRadius(w * 0.05f))
        // Glass body.
        val glass = Path().apply {
            moveTo(w * 0.15f, h * 0.22f)
            lineTo(w * 0.85f, h * 0.22f)
            lineTo(w * 0.95f, h * 0.85f)
            lineTo(w * 0.05f, h * 0.85f)
            close()
        }
        if (lit) {
            drawPath(glass, IfColors.Gold)
            drawCircle(Color(0xFFFFF4D6), radius = w * 0.18f, center = Offset(w / 2, h * 0.55f))
        } else {
            drawPath(glass, IfColors.EmeraldSoft)
            drawPath(glass, Color(0xFF2B5E50), style = Stroke(width = w * 0.06f))
        }
        drawRoundRect(body, topLeft = Offset(0f, h * 0.86f), size = Size(w, h * 0.12f), cornerRadius = CornerRadius(w * 0.05f))
    }
}

/** A small pill label, as used for "in 42 min" and hifz stages. */
@Composable
fun Pill(text: String, background: Color, foreground: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(background)
            .padding(horizontal = 10.dp)
            .padding(top = if (AppLanguage.current.nastaliq) 11.dp else 4.dp, bottom = if (AppLanguage.current.nastaliq) 6.dp else 4.dp),
    ) {
        Text(text, color = foreground, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier.padding(top = 8.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium, color = IfColors.Ink)
}

@Composable
fun OutlinedBox(selected: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) IfColors.GoldSoft else IfColors.Card)
            .border(1.5.dp, if (selected) IfColors.Gold else IfColors.Line, RoundedCornerShape(16.dp))
            .padding(12.dp),
    ) { content() }
}
