package com.istiqamah.family.data

import com.istiqamah.family.domain.CoachingGuide
import com.istiqamah.family.domain.CoachingLesson
import com.istiqamah.family.domain.CoachingProgress
import com.istiqamah.family.domain.ParentTips
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.Language
import com.istiqamah.family.resources.Res
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** Loads the bundled parent lessons once per language. */
class CoachingContent(private val load: suspend (Language) -> String = { Res.readBytes("files/coaching/${it.code}.json").decodeToString() }) {
    private val mutex = Mutex()
    private val cached = mutableMapOf<Language, CoachingGuide>()

    suspend fun guide(language: Language = AppLanguage.current): CoachingGuide = mutex.withLock {
        cached.getOrPut(language) { CoachingGuide.parse(load(language)) }
    }

    /** The lessons in the app's language, again each time that changes. */
    val lessons: Flow<List<CoachingLesson>> = AppLanguage.changes.map { guide(it).lessons }
}

/** Which parent lessons were read, kept in the small key-value store (no database change). */
class CoachingRepository(
    private val store: SettingsStore,
    private val content: CoachingContent = CoachingContent(),
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) {
    private val _progress = MutableStateFlow(load())
    val progress: StateFlow<CoachingProgress> = _progress.asStateFlow()

    val lessons: Flow<List<CoachingLesson>> get() = content.lessons

    private val day = MutableStateFlow(today())

    /** The lesson the dashboard offers today, if any. Call [refreshDay] when the dashboard comes to the front. */
    val offer: Flow<CoachingLesson?> = combine(content.lessons, progress, day) { lessons, progress, today -> progress.offer(lessons, today) }

    fun refreshDay() {
        day.value = today()
    }

    fun markRead(lessonId: Int) = save(_progress.value.let { it.copy(read = it.read + lessonId, lastReadOn = today()) })

    /** "Not now": the card comes back in a few days. */
    fun hideOffer() = save(_progress.value.copy(hiddenUntil = today().plus(DatePeriod(days = CoachingProgress.HIDE_DAYS))))

    /** From a backup, which replaces what this phone had. */
    fun restoreRead(read: Set<Int>) = save(_progress.value.copy(read = read.filter { it in IDS }.toSet()))

    /** Kind words to use after a prayer is marked missed: once a day, so it stays a help. */
    fun wordsAfterMissed(): String? {
        val today = today()
        if (store.getLong(MISSED_SHOWN) == today.toEpochDays()) return null
        store.putLong(MISSED_SHOWN, today.toEpochDays())
        return ParentTips.afterMissed(today)
    }

    private fun today(): LocalDate = clock.now().toLocalDateTime(timeZone()).date

    private fun load(): CoachingProgress {
        val mask = store.getLong(READ) ?: 0L
        return CoachingProgress(
            read = IDS.filter { mask and (1L shl it) != 0L }.toSet(),
            lastReadOn = store.getLong(LAST_READ)?.let(LocalDate::fromEpochDays),
            hiddenUntil = store.getLong(HIDDEN_UNTIL)?.let(LocalDate::fromEpochDays),
        )
    }

    private fun save(next: CoachingProgress) {
        store.putLong(READ, next.read.fold(0L) { mask, id -> mask or (1L shl id) })
        next.lastReadOn?.let { store.putLong(LAST_READ, it.toEpochDays()) }
        next.hiddenUntil?.let { store.putLong(HIDDEN_UNTIL, it.toEpochDays()) }
        _progress.value = next
    }

    companion object {
        /** One bit each in a Long. */
        val IDS = 1..62
        const val READ = "coaching_read"
        const val LAST_READ = "coaching_last_read_day"
        const val HIDDEN_UNTIL = "coaching_hidden_until_day"
        const val MISSED_SHOWN = "coaching_missed_shown_day"
    }
}
