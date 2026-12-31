package com.istiqamah.family.i18n

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.intl.Locale
import com.istiqamah.family.data.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The languages the app can be read in. [code] also names the content files, such as `files/duas/ur.json`. */
enum class Language(val code: String, val nativeName: String, val rightToLeft: Boolean) {
    ENGLISH("en", "English", rightToLeft = false),
    URDU("ur", "اردو", rightToLeft = true),
    ;

    /** Urdu is set in Nastaliq, which needs taller lines and no space between letters. */
    val nastaliq: Boolean get() = this == URDU

    companion object {
        fun of(code: String?): Language? = entries.firstOrNull { it.code == code }
    }
}

/**
 * The language in use. Screens that read it (through [t]) redraw when it changes, and it can be read
 * outside the UI too, so reminders are planned in the same language.
 */
object AppLanguage {
    private var state by mutableStateOf(Language.ENGLISH)
    private val _changes = MutableStateFlow(Language.ENGLISH)

    /** For flows that build text or load content. */
    val changes: StateFlow<Language> = _changes.asStateFlow()

    var current: Language
        get() = state
        set(value) {
            state = value
            _changes.value = value
        }
}

/** Remembers the parent's choice on this phone. Until they choose, the app follows the phone's language. */
class LanguageRepository(
    private val store: SettingsStore,
    private val phoneLanguage: () -> String = { Locale.current.language },
) {
    val isChosen: Boolean get() = store.getLong(KEY) != null

    init {
        // Saved by number because the store only keeps numbers: never reorder [Language].
        AppLanguage.current = store.getLong(KEY)?.let { Language.entries.getOrNull(it.toInt()) }
            ?: Language.of(phoneLanguage())
            ?: Language.ENGLISH
    }

    fun choose(language: Language) {
        store.putLong(KEY, language.ordinal.toLong())
        AppLanguage.current = language
    }

    /** A backup brings its language to a new phone, unless the parent already picked one there. */
    fun adopt(code: String) {
        if (!isChosen) Language.of(code)?.takeIf { it != AppLanguage.current }?.let(::choose)
    }

    private companion object {
        const val KEY = "language"
    }
}
