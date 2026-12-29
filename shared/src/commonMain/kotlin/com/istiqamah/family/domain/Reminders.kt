package com.istiqamah.family.domain

import kotlinx.datetime.LocalDate
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** What the parent chose. Everything is on by default, with no delay. */
data class ReminderSettings(
    val enabled: Boolean = true,
    val prayers: Set<Prayer> = Prayer.entries.toSet(),
    val delayMinutes: Int = 0,
) {
    companion object {
        val DELAYS = listOf(0, 10, 20)
    }
}

/** One child, as the planner needs them: in their usual order. */
data class ReminderChild(val name: String, val salahOn: Boolean, val targets: Set<Prayer>)

data class Reminder(val at: Instant, val prayer: Prayer, val date: LocalDate, val title: String, val body: String, val names: String)

/**
 * The prayer-time reminders for the parent: "Asr is in. Check in with Yusuf and Maryam."
 * Calm and short, with no stars or pressure. Pure, so both platforms schedule the same list.
 */
object ReminderPlanner {

    /**
     * Reminders after [now] and up to [now] + [horizon], in time order. [timesFor] gives the
     * adhan times for a family-local date; [today] is the family-local date of [now].
     */
    fun plan(
        now: Instant,
        today: LocalDate,
        horizon: kotlin.time.Duration,
        settings: ReminderSettings,
        children: List<ReminderChild>,
        timesFor: (LocalDate) -> Map<Prayer, Instant>,
    ): List<Reminder> {
        if (!settings.enabled) return emptyList()
        val until = now + horizon
        // A day before today too: in far-east zones a "yesterday" Isha can still be ahead of now.
        val days = (horizon.inWholeDays.toInt() + 2)
        return (-1..days).flatMap { offset ->
            val date = today.plusDays(offset)
            timesFor(date).mapNotNull { (prayer, adhan) ->
                if (prayer !in settings.prayers) return@mapNotNull null
                val names = namesFor(prayer, children) ?: return@mapNotNull null
                val at = adhan + settings.delayMinutes.minutes
                if (at <= now || at > until) return@mapNotNull null
                Reminder(at, prayer, date, title(prayer), body(names), names)
            }
        }.sortedBy { it.at }
    }

    fun title(prayer: Prayer): String = "${prayer.displayName} is in"

    fun body(names: String): String = "Check in with $names."

    /** The children who have Salah on and this prayer as a target, in order; null if none. */
    fun namesFor(prayer: Prayer, children: List<ReminderChild>): String? =
        children.filter { it.salahOn && prayer in it.targets }.map { it.name }.takeIf { it.isNotEmpty() }?.let(::joinNames)

    /** "Yusuf", "Yusuf and Maryam", "Ali, Yusuf and Maryam". */
    fun joinNames(names: List<String>): String = when (names.size) {
        0 -> ""
        1 -> names[0]
        else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
    }

    private fun LocalDate.plusDays(n: Int): LocalDate =
        kotlinx.datetime.LocalDate.fromEpochDays(toEpochDays() + n)
}
