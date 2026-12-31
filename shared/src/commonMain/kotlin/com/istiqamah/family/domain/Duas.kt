package com.istiqamah.family.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The bundled everyday duas, in the order children see them. Kept as data so a teacher can replace it. */
@Serializable
data class DuaLibrary(val duas: List<Dua>) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): DuaLibrary = json.decodeFromString<DuaLibrary>(text)
    }
}

@Serializable
data class Dua(
    /** Stored with each child's progress, so it must never change. */
    val id: String,
    /** When it is said, such as "Before eating". */
    val title: String,
    val emoji: String,
    val arabic: String,
    /** Latin letters for readers who need them. Left out in Urdu, whose readers can read the Arabic itself. */
    val transliteration: String? = null,
    val meaning: String,
    val source: String,
    /** False until a qualified teacher has checked the text. */
    val reviewed: Boolean = false,
)

enum class DuaStage { LEARNING, MEMORISED }
