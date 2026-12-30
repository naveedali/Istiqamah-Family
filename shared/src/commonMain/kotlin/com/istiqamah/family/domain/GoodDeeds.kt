package com.istiqamah.family.domain

/** A habit to choose from. Parents can also write their own. */
data class DeedDraft(val title: String, val emoji: String)

object GoodDeedRules {
    /** Keeps kid mode short, and the day's stars well under the cap. */
    const val MAX_ACTIVE = 8
    const val MAX_TITLE = 40

    val SUGGESTIONS: List<DeedDraft> = listOf(
        DeedDraft("Morning duas", "🌅"),
        DeedDraft("Evening duas", "🌙"),
        DeedDraft("Say salam first", "👋"),
        DeedDraft("Help at home", "🧹"),
        DeedDraft("Charity from pocket money", "🪙"),
        DeedDraft("Be kind to my brother or sister", "🤗"),
    )

    val EMOJIS: List<String> = listOf("⭐", "🌅", "🌙", "👋", "🧹", "🪙", "🤗", "📿", "🍽️", "🌱")

    fun isValidTitle(title: String): Boolean = title.trim().length in 1..MAX_TITLE
}
