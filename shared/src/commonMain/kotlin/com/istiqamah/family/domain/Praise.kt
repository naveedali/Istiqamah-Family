package com.istiqamah.family.domain

import com.istiqamah.family.i18n.msg
import com.istiqamah.family.i18n.t

/** Praise comes before the star count on every log. */
object Praise {
    private val lines = listOf(
        msg("MashaAllah, well done!"),
        msg("Allah loves it when you try."),
        msg("Beautiful! Keep it up."),
        msg("You made your prayer count today."),
        msg("SubhanAllah, what a lovely effort."),
        msg("Your lantern is getting brighter!"),
    )

    val intention: String get() = t("I pray for Allah, and Allah loves it when I try.")

    private val quranLines = listOf(
        msg("MashaAllah, the Quran is in your heart!"),
        msg("Every letter you read brings reward."),
        msg("Beautiful recitation, keep going!"),
        msg("SubhanAllah, you're learning Allah's words."),
        msg("Well done! Your effort is loved by Allah."),
    )

    /** Deterministic so the same log shows the same line on every recomposition. */
    fun lineFor(seed: Int): String = pick(lines, seed)

    private val storyLines = listOf(
        msg("MashaAllah, you listened so well!"),
        msg("What a lovely story to learn together."),
        msg("The Prophet ﷺ would love how you learn about him."),
        msg("Beautiful thinking, well done!"),
        msg("You're following the best example."),
    )

    private val deedLines = listOf(
        msg("MashaAllah, what a kind thing to do!"),
        msg("Small good deeds are big with Allah."),
        msg("Beautiful! You made someone's day better."),
        msg("Allah sees every good thing you do."),
    )

    fun deedLineFor(seed: Int): String = pick(deedLines, seed)

    private val quizLines = listOf(
        msg("MashaAllah, you finished the quiz!"),
        msg("You know so much about the prophets!"),
        msg("Beautiful thinking, well done!"),
        msg("Allah loves it when you learn."),
    )

    fun quizLineFor(seed: Int): String = pick(quizLines, seed)

    fun storyLineFor(seed: Int): String = pick(storyLines, seed)

    fun quranLineFor(seed: Int): String = pick(quranLines, seed)

    private fun pick(lines: List<String>, seed: Int): String = t(lines[seed.mod(lines.size)])
}
