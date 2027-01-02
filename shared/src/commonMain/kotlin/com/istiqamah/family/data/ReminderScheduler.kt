package com.istiqamah.family.data

import com.batoulapps.adhan2.CalculationMethod
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.data.db.FamilyEntity
import com.istiqamah.family.domain.Reminder
import com.istiqamah.family.domain.ReminderChild
import com.istiqamah.family.domain.ReminderPlanner
import com.istiqamah.family.domain.ReminderSettings
import com.istiqamah.family.domain.TipPlanner
import com.istiqamah.family.domain.Track
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.prayer.PrayerTimesCalculator
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** The phone's side of reminders: local notifications (AlarmManager on Android, UNUserNotificationCenter on iOS). */
interface ReminderPlatform {
    /** How far ahead to schedule: 2 days on Android (more are added as each fires), 7 on iOS (64-pending limit). */
    val horizon: Duration

    /** Replaces every scheduled reminder with [reminders]. */
    suspend fun replaceAll(reminders: List<Reminder>)

    suspend fun isPermitted(): Boolean

    /** Shows the system prompt; [onResult] gets whether notifications are now allowed. */
    fun requestPermission(onResult: (Boolean) -> Unit)

    /** Opens the phone's notification settings for this app. */
    fun openSettings()
}

/** For the JVM target and tests. */
class NoReminderPlatform : ReminderPlatform {
    val scheduled = mutableListOf<Reminder>()
    override val horizon: Duration = 2.days
    override suspend fun replaceAll(reminders: List<Reminder>) {
        scheduled.clear()
        scheduled += reminders
    }
    override suspend fun isPermitted() = true
    override fun requestPermission(onResult: (Boolean) -> Unit) = onResult(true)
    override fun openSettings() = Unit
}

/** Plans prayer reminders and parent tips from the family, the children and the settings, and hands them to the platform. */
class ReminderScheduler(
    private val db: AppDatabase,
    private val settings: ReminderSettingsRepository,
    private val platform: ReminderPlatform,
    private val calculator: PrayerTimesCalculator = PrayerTimesCalculator(),
    private val clock: Clock = Clock.System,
) {
    suspend fun plan(horizon: Duration = platform.horizon): List<Reminder> {
        val family = db.familyDao().get() ?: return emptyList()
        return planAll(family, db.childDao().getAll(), settings.settings.value, horizon)
    }

    private fun planAll(family: FamilyEntity, children: List<ChildEntity>, chosen: ReminderSettings, horizon: Duration): List<Reminder> {
        val tips = TipPlanner.plan(clock.now(), TimeZone.of(family.timeZoneId), chosen, settings.lastOpened.value)
        return (plan(family, children, chosen, horizon) + tips).sortedBy { it.at }
    }

    /** The prayer reminders alone. */
    fun plan(family: FamilyEntity, children: List<ChildEntity>, settings: ReminderSettings, horizon: Duration): List<Reminder> {
        val zone = TimeZone.of(family.timeZoneId)
        val now = clock.now()
        val method = CalculationMethod.valueOf(family.calculationMethod)
        return ReminderPlanner.plan(
            now = now,
            today = now.toLocalDateTime(zone).date,
            horizon = horizon,
            settings = settings,
            children = children.map { ReminderChild(it.name, Track.SALAH in it.tracks, it.targetPrayers) },
            timesFor = { date -> calculator.timesFor(date, family.latitude, family.longitude, method, family.asrTime).times },
        )
    }

    /** Schedules the next reminders now: on app open, after a reboot, a time change, or a reminder firing. */
    suspend fun reschedule() {
        platform.replaceAll(plan())
    }

    /** Call when the app comes to the front. */
    fun opened() = settings.markOpened(today(TimeZone.currentSystemDefault()))

    /** While the app runs, reschedules whenever the city, Asr time, children, targets, settings or language change. */
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    suspend fun keepScheduled() {
        val inputs: Flow<Triple<FamilyEntity?, List<ChildEntity>, ReminderSettings>> =
            combine(db.familyDao().observe(), db.childDao().observeAll(), settings.settings) { f, c, s -> Triple(f, c, s) }
        val changed = inputs.map { (f, c, s) -> Triple(f?.copy(pinHash = ""), c, s) }.distinctUntilChanged()
        // The reminders' words are fixed when they are scheduled, so a new language replaces them.
        combine(changed, AppLanguage.changes, settings.lastOpened) { input, _, _ -> input }.debounce(300).collectLatest { (family, children, s) ->
            platform.replaceAll(if (family == null) emptyList() else planAll(family, children, s, platform.horizon))
        }
    }

    /** The next prayer reminder and the family's time zone, for the settings screen. */
    suspend fun next(): Pair<Reminder, TimeZone>? {
        val family = db.familyDao().get() ?: return null
        val reminder = plan(family, db.childDao().getAll(), settings.settings.value, 7.days).firstOrNull() ?: return null
        return reminder to TimeZone.of(family.timeZoneId)
    }

    fun today(zone: TimeZone) = clock.now().toLocalDateTime(zone).date
}
