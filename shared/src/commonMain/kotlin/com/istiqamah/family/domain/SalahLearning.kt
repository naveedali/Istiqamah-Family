package com.istiqamah.family.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The bundled steps for learning to pray: wudu, adhan, positions and words. Kept as data so a teacher can replace it. */
@Serializable
data class SalahGuide(val sections: List<SalahSection>) {
    val steps: List<SalahStep> get() = sections.flatMap { it.steps }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): SalahGuide = json.decodeFromString<SalahGuide>(text)
    }
}

@Serializable
data class SalahSection(val id: String, val title: String, val emoji: String, val intro: String, val steps: List<SalahStep>)

@Serializable
data class SalahStep(
    /** Stored with each child's progress, so it must never change. */
    val id: String,
    val title: String,
    /** Shown when there is no [pose] to draw. */
    val emoji: String? = null,
    val pose: SalahPose? = null,
    /** What to do, in words a child can follow. It avoids details the schools of fiqh differ on. */
    val how: String,
    val arabic: String? = null,
    val transliteration: String? = null,
    val meaning: String? = null,
    /** How often, such as "3 times". */
    val times: String? = null,
    /** For parents: where the schools of fiqh differ. Children are told to ask their parents. */
    val note: String? = null,
    val source: String? = null,
    /** False until a qualified teacher has checked the step. */
    val reviewed: Boolean = false,
)

enum class SalahPose { STAND, TAKBIR, RUKU, SUJUD, SIT }

enum class SalahStepStage { LEARNING, LEARNT }
