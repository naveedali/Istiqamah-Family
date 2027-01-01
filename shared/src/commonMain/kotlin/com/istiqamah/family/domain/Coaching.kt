package com.istiqamah.family.domain

import com.istiqamah.family.i18n.msg
import com.istiqamah.family.i18n.t
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The bundled lessons that help parents motivate rather than force. Kept as data so a teacher can replace them. */
@Serializable
data class CoachingGuide(val lessons: List<CoachingLesson>) {
    companion object {
        /** The lesson offered after a prayer is marked missed. */
        const val MISSED_PRAYER_LESSON = 6

        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): CoachingGuide = json.decodeFromString<CoachingGuide>(text)
    }
}

/** About a minute's reading: one idea, words to swap, and one thing to try today. */
@Serializable
data class CoachingLesson(
    /** From 1 to 62. Stored when the lesson is read, so it must never change. */
    val id: Int,
    val emoji: String,
    val title: String,
    val idea: String,
    val insteadOf: String,
    val trySaying: String,
    val today: String,
    /** What the Quran or a hadith says, in our words, with its [source]. */
    val teaching: String? = null,
    val note: String? = null,
    val source: String? = null,
    /** False until a qualified teacher has checked the lesson. */
    val reviewed: Boolean = false,
)

/** What is remembered about a parent's lessons. */
data class CoachingProgress(
    val read: Set<Int> = emptySet(),
    val lastReadOn: LocalDate? = null,
    /** "Not now" on the dashboard card. */
    val hiddenUntil: LocalDate? = null,
) {
    /** The dashboard offers one unread lesson a day, in order, until all are read. */
    fun offer(lessons: List<CoachingLesson>, today: LocalDate): CoachingLesson? = when {
        lastReadOn == today -> null
        hiddenUntil != null && today < hiddenUntil -> null
        else -> lessons.firstOrNull { it.id !in read }
    }

    companion object {
        const val HIDE_DAYS = 3
    }
}

/** How often a parent gets a tip. The order is saved, so only add at the end. */
enum class TipFrequency(private val english: String, val days: Set<DayOfWeek>) {
    OFF(msg("Off"), emptySet()),
    WEEKLY(msg("Once a week"), setOf(DayOfWeek.FRIDAY)),
    THREE_A_WEEK(msg("3 times a week"), setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)),
    DAILY(msg("Every day"), DayOfWeek.entries.toSet()),
    ;

    val label: String get() = t(english)
}

/** When a tip arrives. The order is saved, so only add at the end. */
enum class TipTime(private val english: String, val hour: Int) {
    MORNING(msg("Morning"), 9),
    AFTERNOON(msg("Afternoon"), 16),
    EVENING(msg("Evening"), 20),
    ;

    val label: String get() = t(english)
}

/**
 * The words of tips and alerts. They never name a child or a missed prayer, because a tip can appear on the
 * phone while a child is holding it.
 */
object ParentTips {
    /** The number of tips must not divide by 7, or a weekly tip would keep repeating the same few. */
    internal val tips = listOf(
        msg("Invite, don't order. “Shall we pray together?” opens more doors than “Go and pray.”"),
        msg("Spend five minutes on something they love today, before you ask for anything."),
        msg("Say what you saw them try, not only what they got right."),
        msg("Let them see you pray. Leave a little room beside you."),
        msg("Small and steady wins. One prayer together is a good day."),
        msg("If something was missed, thank them for being honest and look to the next one."),
        msg("Ask “What made it hard?” before you give advice."),
        msg("Give a ten-minute notice before prayer, so that they can finish their game."),
        msg("Compare them only with who they were last month."),
        msg("Praise first, star second."),
        msg("If you raised your voice, a short “I'm sorry” can mend it."),
        msg("Make dua for each child by name today, and let them hear it."),
    )

    private val missed = listOf(
        msg("Thank you for telling me. Shall we get ready for the next one together?"),
        msg("That happens. What got in the way today?"),
        msg("I'm not angry. How can I help you with the next one?"),
    )

    val title: String get() = t("A tip for you, as their friend")

    fun tipFor(date: LocalDate): String = t(tips[date.toEpochDays().mod(tips.size)])

    fun afterMissed(date: LocalDate): String = t(missed[date.toEpochDays().mod(missed.size)])

    val welcomeBackTitle: String get() = t("A few quiet days are fine")
    val welcomeBack: String get() = t("There's nothing to catch up on. Do one small thing together today, and begin again.")
}

/** Plans the tips for parents. Pure, like [ReminderPlanner]. */
object TipPlanner {
    /** Long enough that even a weekly tip is always planned, since planning the next ones waits for one to fire. */
    val HORIZON: Duration = 14.days

    /** After this many days without opening the app, one tip becomes a kind "begin again". */
    const val QUIET_DAYS = 3

    fun plan(now: Instant, zone: TimeZone, settings: ReminderSettings, lastOpened: LocalDate?): List<Reminder> {
        val today = now.toLocalDateTime(zone).date
        val until = now + HORIZON
        val slots = (0..HORIZON.inWholeDays.toInt()).map { today.plus(DatePeriod(days = it)) }
            .filter { it.dayOfWeek in settings.tips.days }
            .map { it to it.atTime(LocalTime(settings.tipTime.hour, 0)).toInstant(zone) }
            .filter { (_, at) -> at > now && at <= until }
        // Planning runs again after each tip, so the welcome back is tied to a date and not to "the next one".
        val welcomeBack = lastOpened?.let { opened ->
            (QUIET_DAYS until QUIET_DAYS + 7).map { opened.plus(DatePeriod(days = it)) }.firstOrNull { it.dayOfWeek in settings.tips.days }
        }
        return slots.map { (date, at) ->
            if (date == welcomeBack) Reminder(at, null, date, ParentTips.welcomeBackTitle, ParentTips.welcomeBack)
            else Reminder(at, null, date, ParentTips.title, ParentTips.tipFor(date))
        }
    }
}
