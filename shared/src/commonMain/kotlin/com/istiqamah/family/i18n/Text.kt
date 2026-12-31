package com.istiqamah.family.i18n

/**
 * [english] in the app's language, with `{0}`, `{1}` and so on replaced by [args].
 *
 * The English text is the key, so it stays readable where it is used. Translations are in one file per
 * language ([urduText]); `TranslationsTest` fails when one is missing, unused, or loses a placeholder.
 * Always pass a plain string: the test finds texts by reading the source.
 */
fun t(english: String, vararg args: Any?): String = fill(translate(english), args)

/** [one] or [other] by [count], which is `{0}`; [args] follow from `{1}`. */
fun plural(count: Int, one: String, other: String, vararg args: Any?): String =
    fill(translate(if (count == 1) one else other), arrayOf(count, *args))

/** Marks a text that is stored now and translated later with [t], such as an enum's label. */
fun msg(english: String): String = english

/** Keeps "+2 ★" in this order inside right-to-left text. */
fun ltr(text: String): String = if (AppLanguage.current.rightToLeft) "\u2066$text\u2069" else text

/** "Yusuf", "Yusuf and Maryam", "Ali, Yusuf and Maryam". */
fun joinNames(names: List<String>): String =
    if (names.size < 2) names.joinToString() else t("{0} and {1}", names.dropLast(1).joinToString(t(", ")), names.last())

/** A saved place such as "Lahore, Pakistan", with the parts we know in the app's language. */
fun placeName(label: String): String = when (AppLanguage.current) {
    Language.ENGLISH -> label
    Language.URDU -> label.split(", ").joinToString(t(", ")) { urduPlaces[it] ?: it }
}

private fun translate(english: String): String = when (AppLanguage.current) {
    Language.ENGLISH -> english
    Language.URDU -> urduText[english] ?: english
}

private val placeholder = Regex("""\{(\d)\}""")

private fun fill(text: String, args: Array<out Any?>): String =
    if (args.isEmpty()) text else placeholder.replace(text) { args.getOrNull(it.groupValues[1].toInt())?.toString() ?: it.value }
