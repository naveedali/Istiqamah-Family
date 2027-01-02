package com.istiqamah.family.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.domain.Pin
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.LanguageRepository
import com.istiqamah.family.i18n.t
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Saves the whole family to a file the parent keeps, and brings it back. Nothing leaves the phone by itself. */
class BackupRepository(
    private val db: AppDatabase,
    private val reminders: ReminderSettingsRepository,
    private val seen: GardenSeenStore,
    private val support: SupportRepository,
    private val store: SettingsStore,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val languages: LanguageRepository = LanguageRepository(store),
    private val coaching: CoachingRepository = CoachingRepository(store),
) {
    private val tables = db.backupDao()

    private val _lastSaved = MutableStateFlow(store.getLong(LAST_SAVED)?.let { LocalDate.fromEpochDays(it) })
    /** When this phone last saved a backup file, or null if it never did. */
    val lastSaved: StateFlow<LocalDate?> = _lastSaved.asStateFlow()

    private fun today(): LocalDate = clock.now().toLocalDateTime(timeZone()).date

    fun fileName(): String = "istiqamah-family-${today()}.json"

    /** One transaction, so the file is a single moment even if a child is ticking something. */
    suspend fun export(): String = write {
        val children = tables.children()
        Backup(
            app = Backup.APP,
            version = AppDatabase.VERSION,
            savedOn = today(),
            family = BackupFamily(requireNotNull(db.familyDao().get()) { "Not set up yet" }, AppLanguage.current),
            children = children,
            starValues = db.starValuesDao().get(),
            pastTargets = tables.pastTargets(),
            salahLogs = tables.salahLogs(),
            starLedger = tables.starLedger(),
            quranPlans = tables.quranPlans(),
            quranRanges = tables.quranRanges(),
            quranSessions = tables.quranSessions(),
            seerahProgress = tables.seerahProgress(),
            rewards = tables.rewards(),
            redemptions = tables.redemptions(),
            goodDeeds = tables.goodDeeds(),
            goodDeedLogs = tables.goodDeedLogs(),
            duaProgress = tables.duaProgress(),
            salahSteps = tables.salahSteps(),
            quizProgress = tables.quizProgress(),
            seen = children.map { seen.snapshot(it.id) },
            reminders = BackupReminders(reminders.settings.value),
            support = BackupSupport(support.hasTipped.value, support.neverAsk),
            coaching = BackupCoaching(coaching.progress.value.read),
        )
    }.toJson()

    /** Call once the file is really written. */
    fun markSaved() {
        store.putLong(LAST_SAVED, today().toEpochDays())
        _lastSaved.value = today()
    }

    /**
     * Replaces everything on this phone with [backup]. If any of it doesn't fit, nothing changes.
     * [newPin] is for a phone that isn't set up yet; otherwise the phone keeps its PIN.
     */
    suspend fun restore(backup: Backup, newPin: String? = null) {
        try {
            write {
                val pinHash = newPin?.let { Pin.hash(it) } ?: requireNotNull(db.familyDao().get()) { "A PIN is needed" }.pinHash
                tables.deleteChildren()
                tables.deleteRewards()
                tables.deleteStarValues()
                backup.starValues?.let { db.starValuesDao().upsert(it.copy(id = 1)) }
                // Children, rewards and habits go in before the rows that point at them.
                tables.insertChildren(backup.children)
                tables.insertPastTargets(backup.pastTargets)
                tables.insertSalahLogs(backup.salahLogs)
                tables.insertStarLedger(backup.starLedger)
                tables.insertQuranPlans(backup.quranPlans)
                tables.insertQuranRanges(backup.quranRanges)
                tables.insertQuranSessions(backup.quranSessions)
                tables.insertSeerahProgress(backup.seerahProgress)
                tables.insertRewards(backup.rewards)
                tables.insertRedemptions(backup.redemptions)
                tables.insertGoodDeeds(backup.goodDeeds)
                tables.insertGoodDeedLogs(backup.goodDeedLogs)
                tables.insertDuaProgress(backup.duaProgress)
                tables.insertSalahSteps(backup.salahSteps)
                tables.insertQuizProgress(backup.quizProgress)
                db.familyDao().upsert(backup.family.toEntity(pinHash))
            }
        } catch (e: androidx.sqlite.SQLiteException) {
            throw BackupProblem(t("That backup file is damaged and can't be restored. Nothing was changed."))
        }
        if (newPin != null) languages.adopt(backup.family.language)
        backup.seen.forEach(seen::restore)
        backup.reminders?.let { reminders.update(it.toSettings()) }
        backup.support?.let { support.restore(it.tipped, it.neverAsk) }
        backup.coaching?.let { coaching.restoreRead(it.read) }
    }

    private suspend fun <T> write(block: suspend () -> T): T = db.useWriterConnection { tx -> tx.immediateTransaction { block() } }

    companion object {
        const val LAST_SAVED = "backup_last_saved_day"
    }
}
