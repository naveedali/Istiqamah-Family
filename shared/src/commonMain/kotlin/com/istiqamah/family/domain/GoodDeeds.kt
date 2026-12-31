package com.istiqamah.family.domain

import com.istiqamah.family.i18n.msg
import com.istiqamah.family.i18n.t

/** A habit to choose from. Parents can also write their own. */
data class DeedDraft(val title: String, val emoji: String)

object GoodDeedRules {
    /** Keeps kid mode short, and the day's stars well under the cap. */
    const val MAX_ACTIVE = 8
    const val MAX_TITLE = 40

    val SUGGESTIONS: List<DeedDraft> = listOf(
        DeedDraft(msg("Morning duas"), "🌅"),
        DeedDraft(msg("Evening duas"), "🌙"),
        DeedDraft(msg("Say salam first"), "👋"),
        DeedDraft(msg("Help at home"), "🧹"),
        DeedDraft(msg("Charity from pocket money"), "🪙"),
        DeedDraft(msg("Be kind to my brother or sister"), "🤗"),
    )

    val EMOJIS: List<String> = listOf("⭐", "🌅", "🌙", "👋", "🧹", "🪙", "🤗", "📿", "🍽️", "🌱")

    /** Suggestions are saved in English and shown in the app's language; a parent's own habit is shown as typed. */
    fun displayTitle(title: String): String = if (SUGGESTIONS.any { it.title == title }) t(title) else title

    /** Undoes [displayTitle], so a suggestion a parent leaves unchanged can still change language. */
    fun storedTitle(shown: String): String = SUGGESTIONS.firstOrNull { t(it.title) == shown.trim() }?.title ?: shown

    fun isValidTitle(title: String): Boolean = title.trim().length in 1..MAX_TITLE
}
