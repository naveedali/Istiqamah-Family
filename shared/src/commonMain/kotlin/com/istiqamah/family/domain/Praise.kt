package com.istiqamah.family.domain

/** Praise comes before the star count on every log. */
object Praise {
    private val lines = listOf(
        "MashaAllah, well done!",
        "Allah loves it when you try.",
        "Beautiful! Keep it up.",
        "You made your prayer count today.",
        "SubhanAllah, what a lovely effort.",
        "Your lantern is getting brighter!",
    )

    val intention = "I pray for Allah, and Allah loves it when I try."

    private val quranLines = listOf(
        "MashaAllah, the Quran is in your heart!",
        "Every letter you read brings reward.",
        "Beautiful recitation, keep going!",
        "SubhanAllah, you're learning Allah's words.",
        "Well done! Your effort is loved by Allah.",
    )

    /** Deterministic so the same log shows the same line on every recomposition. */
    fun lineFor(seed: Int): String = lines[(seed % lines.size + lines.size) % lines.size]

    fun quranLineFor(seed: Int): String = quranLines[(seed % quranLines.size + quranLines.size) % quranLines.size]
}
