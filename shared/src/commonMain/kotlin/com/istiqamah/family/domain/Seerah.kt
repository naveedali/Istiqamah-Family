package com.istiqamah.family.domain

import com.istiqamah.family.i18n.msg
import com.istiqamah.family.i18n.t
import kotlin.math.ceil
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json

/** The bundled Seerah library: 40 lessons in 8 units. Kept as data so a teacher can replace it. */
@Serializable
data class SeerahLibrary(
    val units: List<SeerahUnit>,
    val lessons: List<SeerahLesson>,
    @Transient private val full: SeerahLibrary? = null,
) {
    /** Every story, also those not open yet. A unit is only finished when all of its stories are heard. */
    val whole: SeerahLibrary get() = full ?: this

    /** Only the stories in [ids], and the units they are in. */
    fun opened(ids: IntRange): SeerahLibrary {
        val open = lessons.filter { it.id in ids }
        return SeerahLibrary(units.filter { unit -> open.any { it.unit == unit.number } }, open, full = whole)
    }

    fun isFullyOpen(unit: Int): Boolean = lessonsIn(unit).size == whole.lessonsIn(unit).size

    fun unit(number: Int): SeerahUnit = whole.units.first { it.number == number }
    fun lesson(id: Int): SeerahLesson = lessons.first { it.id == id }
    fun lessonsIn(unit: Int): List<SeerahLesson> = lessons.filter { it.unit == unit }.sortedBy { it.order }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): SeerahLibrary {
            val library = json.decodeFromString<SeerahLibrary>(text)
            return library.copy(lessons = library.lessons.sortedBy { it.order })
        }
    }
}

@Serializable
data class SeerahUnit(val number: Int, val title: String)

@Serializable
data class SeerahLesson(
    val id: Int,
    val unit: Int,
    val order: Int,
    val title: String,
    /** The parent read-aloud, one string per paragraph. */
    val story: List<String>,
    val questions: List<String>,
    val activity: SeerahActivity,
    val source: String,
    /** False until a qualified teacher has checked the text. */
    val reviewed: Boolean = false,
) {
    val wordCount: Int get() = story.sumOf { p -> p.split(Regex("\\s+")).count { it.isNotBlank() } }

    /** Read aloud at about 130 words a minute. */
    val readMinutes: Int get() = ceil(wordCount / SeerahRules.READ_ALOUD_WORDS_PER_MINUTE).toInt().coerceAtLeast(1)
}

@Serializable
data class SeerahActivity(
    /** Short button label, such as "Draw it". */
    val label: String,
    val text: String,
)

/** The three steps of each lesson, each earning stars once. */
enum class SeerahStep(private val english: String) {
    HEARD(msg("Heard")), ANSWERED(msg("Answered")), ACTIVITY(msg("Activity"));

    val label: String get() = t(english)
}

/** A child's progress on one lesson, as the rules see it. */
data class LessonProgress(
    val lessonId: Int,
    val heardOn: LocalDate? = null,
    val answeredOn: LocalDate? = null,
    val activityOn: LocalDate? = null,
) {
    fun doneOn(step: SeerahStep): LocalDate? = when (step) {
        SeerahStep.HEARD -> heardOn
        SeerahStep.ANSWERED -> answeredOn
        SeerahStep.ACTIVITY -> activityOn
    }

    fun isDone(step: SeerahStep): Boolean = doneOn(step) != null

    /** The step to suggest next: the first not done, or null when all three are. */
    val nextStep: SeerahStep? get() = SeerahStep.entries.firstOrNull { !isDone(it) }
}

/**
 * The stories families can open in a release build. Naveed reviews the rest and opens them in phases:
 * to open more, raise the last number. Debug builds always show every story.
 */
object SeerahRelease {
    val OPEN_STORIES = 1..3
}

object SeerahRules {
    const val READ_ALOUD_WORDS_PER_MINUTE = 130.0

    fun starsFor(step: SeerahStep, rules: StarRules = StarRules()): Int = when (step) {
        SeerahStep.HEARD -> rules.seerahHeard
        SeerahStep.ANSWERED -> rules.seerahAnswered
        SeerahStep.ACTIVITY -> rules.seerahActivity
    }

    fun source(step: SeerahStep): StarSource = when (step) {
        SeerahStep.HEARD -> StarSource.SEERAH_HEARD
        SeerahStep.ANSWERED -> StarSource.SEERAH_ANSWERED
        SeerahStep.ACTIVITY -> StarSource.SEERAH_ACTIVITY
    }

    /** Ledger key: one earning per child per lesson per step. */
    fun sourceId(lessonId: Int, step: SeerahStep): String = "$lessonId:${step.name}"

    /** Lessons are in order: the next one is the first not yet heard. */
    fun nextLesson(library: SeerahLibrary, progress: List<LessonProgress>): SeerahLesson? {
        val heard = progress.filter { it.heardOn != null }.map { it.lessonId }.toSet()
        return library.lessons.firstOrNull { it.id !in heard }
    }

    /** The day a unit was completed (its last lesson heard), or null if a lesson is still unheard. */
    fun unitCompletedOn(library: SeerahLibrary, unit: Int, progress: List<LessonProgress>): LocalDate? {
        val heardOn = progress.associate { it.lessonId to it.heardOn }
        val dates = library.whole.lessonsIn(unit).map { heardOn[it.id] ?: return null }
        return dates.maxOrNull()
    }

    fun completedUnits(library: SeerahLibrary, progress: List<LessonProgress>): Int =
        library.whole.units.count { unitCompletedOn(library, it.number, progress) != null }

    /** Garden plants from Seerah: units completed in the same month as [today]. */
    fun unitsCompletedInMonth(library: SeerahLibrary, progress: List<LessonProgress>, today: LocalDate): Int =
        library.whole.units.count { unit ->
            unitCompletedOn(library, unit.number, progress)?.let { it.year == today.year && it.month == today.month } == true
        }

    fun heardIn(library: SeerahLibrary, unit: Int, progress: List<LessonProgress>): Int {
        val heard = progress.filter { it.heardOn != null }.map { it.lessonId }.toSet()
        return library.lessonsIn(unit).count { it.id in heard }
    }
}
