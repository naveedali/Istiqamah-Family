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

    /** Deterministic so the same log shows the same line on every recomposition. */
    fun lineFor(seed: Int): String = lines[(seed % lines.size + lines.size) % lines.size]
}
