package com.istiqamah.family.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.resources.Res
import com.istiqamah.family.resources.noto_nastaliq_urdu
import com.istiqamah.family.resources.nunito
import org.jetbrains.compose.resources.Font

/** Istiqamah's emerald and gold, with a brighter cream base for the family app. */
object IfColors {
    val Emerald = Color(0xFF082D25)
    val EmeraldSoft = Color(0xFF14463A)
    val Gold = Color(0xFFD4B675)
    val GoldSoft = Color(0xFFF6EBCB)
    val Cream = Color(0xFFF7F3E8)
    val Card = Color(0xFFFFFFFF)
    val Chip = Color(0xFFEFE9DA)
    val Ink = Color(0xFF1F1E1D)
    val Muted = Color(0xFF6B6A68)
    val Mint = Color(0xFFD7E8DF)
    val Line = Color(0xFFE6E0D0)
}

@Composable
private fun nunito(): FontFamily {
    @Composable
    fun w(weight: FontWeight) = Font(
        Res.font.nunito,
        weight = weight,
        variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
    )
    return FontFamily(w(FontWeight.Normal), w(FontWeight.Medium), w(FontWeight.SemiBold), w(FontWeight.Bold), w(FontWeight.ExtraBold))
}

/** Bundled because Android draws Urdu in Naskh; Urdu readers expect Nastaliq. */
@Composable
private fun nastaliq(): FontFamily {
    @Composable
    fun w(weight: FontWeight) = Font(
        Res.font.noto_nastaliq_urdu,
        weight = weight,
        variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
    )
    return FontFamily(w(FontWeight.Normal), w(FontWeight.Medium), w(FontWeight.SemiBold), w(FontWeight.Bold))
}

/** Nastaliq slopes down each word, so lines need about twice the letter size, and letters must stay joined. */
private fun Typography.forNastaliq(): Typography {
    fun TextStyle.u() = copy(
        lineHeight = 2.1.em,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Proportional, LineHeightStyle.Trim.None),
        letterSpacing = 0.sp,
    )
    return Typography(
        displaySmall = displaySmall.u(),
        headlineMedium = headlineMedium.u(),
        headlineSmall = headlineSmall.u(),
        titleLarge = titleLarge.u(),
        titleMedium = titleMedium.u(),
        titleSmall = titleSmall.u(),
        bodyLarge = bodyLarge.u(),
        bodyMedium = bodyMedium.u(),
        bodySmall = bodySmall.u(),
        labelLarge = labelLarge.u(),
        labelMedium = labelMedium.u(),
        labelSmall = labelSmall.u(),
    )
}

@Composable
fun IstiqamahFamilyTheme(content: @Composable () -> Unit) {
    val language = AppLanguage.current
    val family = if (language.nastaliq) nastaliq() else nunito()
    val base = Typography()
    fun TextStyle.n() = copy(fontFamily = family)
    val typography = Typography(
        displaySmall = base.displaySmall.n().copy(fontWeight = FontWeight.ExtraBold),
        headlineMedium = base.headlineMedium.n().copy(fontWeight = FontWeight.ExtraBold, fontSize = 26.sp),
        headlineSmall = base.headlineSmall.n().copy(fontWeight = FontWeight.ExtraBold, fontSize = 22.sp),
        titleLarge = base.titleLarge.n().copy(fontWeight = FontWeight.ExtraBold),
        titleMedium = base.titleMedium.n().copy(fontWeight = FontWeight.Bold),
        titleSmall = base.titleSmall.n().copy(fontWeight = FontWeight.Bold),
        bodyLarge = base.bodyLarge.n(),
        bodyMedium = base.bodyMedium.n(),
        bodySmall = base.bodySmall.n(),
        labelLarge = base.labelLarge.n().copy(fontWeight = FontWeight.Bold),
        labelMedium = base.labelMedium.n().copy(fontWeight = FontWeight.Bold),
        labelSmall = base.labelSmall.n().copy(fontWeight = FontWeight.SemiBold),
    )
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = IfColors.Emerald,
            onPrimary = Color.White,
            secondary = IfColors.Gold,
            onSecondary = IfColors.Emerald,
            background = IfColors.Cream,
            onBackground = IfColors.Ink,
            surface = IfColors.Card,
            onSurface = IfColors.Ink,
            surfaceVariant = IfColors.Chip,
            onSurfaceVariant = IfColors.Muted,
            outline = IfColors.Line,
        ),
        typography = if (language.nastaliq) typography.forNastaliq() else typography,
    ) {
        // Mirrors every row, sheet and dialog, and sets the reading direction of text.
        CompositionLocalProvider(
            LocalLayoutDirection provides if (language.rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr,
            content = content,
        )
    }
}
