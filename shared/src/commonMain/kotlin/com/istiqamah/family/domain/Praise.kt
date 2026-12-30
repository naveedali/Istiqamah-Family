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

    private val storyLines = listOf(
        "MashaAllah, you listened so well!",
        "What a lovely story to learn together.",
        "The Prophet ﷺ would love how you learn about him.",
        "Beautiful thinking, well done!",
        "You're following the best example.",
    )

    private val deedLines = listOf(
        "MashaAllah, what a kind thing to do!",
        "Small good deeds are big with Allah.",
        "Beautiful! You made someone's day better.",
        "Allah sees every good thing you do.",
    )

    fun deedLineFor(seed: Int): String = deedLines[(seed % deedLines.size + deedLines.size) % deedLines.size]

    fun storyLineFor(seed: Int): String = storyLines[(seed % storyLines.size + storyLines.size) % storyLines.size]

    fun quranLineFor(seed: Int): String = quranLines[(seed % quranLines.size + quranLines.size) % quranLines.size]
}
