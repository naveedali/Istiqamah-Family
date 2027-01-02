package com.istiqamah.family.ui.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.ui.theme.IfColors

/** A soft card colour with a stronger one for its edge and picture. */
data class KidTint(val paper: Color, val ring: Color)

/** Kid mode's brighter colours: each activity keeps its own, and each prayer has the sky of its time. */
object KidPalette {
    val Pray = KidTint(Color(0xFFE8F4FA), Color(0xFFBBDDEE))
    val Quran = KidTint(Color(0xFFEAF6EC), Color(0xFFBFE2C6))
    val Story = KidTint(Color(0xFFF1EDFB), Color(0xFFD3C8F1))
    val Quiz = KidTint(Color(0xFFFFF7DC), Color(0xFFF6DD8E))
    val Duas = KidTint(Color(0xFFFFF0E8), Color(0xFFFBCFB8))
    val Garden = KidTint(Color(0xFFFDEEF2), Color(0xFFF6C6D3))

    fun sky(prayer: Prayer): KidTint = when (prayer) {
        Prayer.FAJR -> KidTint(Color(0xFFFFEFE6), Color(0xFFD9CFF2))
        Prayer.DHUHR -> KidTint(Color(0xFFF1FAFD), Color(0xFFB5DDF1))
        Prayer.ASR -> KidTint(Color(0xFFFFFAE6), Color(0xFFFBE08F))
        Prayer.MAGHRIB -> KidTint(Color(0xFFFFEDDC), Color(0xFFF9BFA3))
        Prayer.ISHA -> KidTint(Color(0xFFEFEDFB), Color(0xFFB9B6E6))
    }

    fun skyEmoji(prayer: Prayer): String = when (prayer) {
        Prayer.FAJR -> "🌅"
        Prayer.DHUHR -> "☀️"
        Prayer.ASR -> "🌤️"
        Prayer.MAGHRIB -> "🌇"
        Prayer.ISHA -> "🌙"
    }
}

/** A white sheet under longer text, so a child never reads across the drawings. */
fun Modifier.kidPaper(): Modifier =
    fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(IfColors.Card).padding(16.dp)
