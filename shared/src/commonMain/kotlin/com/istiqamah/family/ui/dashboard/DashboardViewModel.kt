package com.istiqamah.family.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.batoulapps.adhan2.CalculationMethod
import com.istiqamah.family.data.ChildSummary
import com.istiqamah.family.data.DuaRepository
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.GoodDeedRepository
import com.istiqamah.family.data.PrayerNotStartedException
import com.istiqamah.family.data.QuranRepository
import com.istiqamah.family.data.RewardsRepository
import com.istiqamah.family.data.SalahLearningRepository
import com.istiqamah.family.data.SeerahRepository
import com.istiqamah.family.data.pendingSummary
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.ReportReminder
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.prayer.NextPrayer
import com.istiqamah.family.prayer.PrayerTimesCalculator
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

data class DashboardState(
    val date: LocalDate? = null,
    val cityName: String = "",
    val nextPrayer: NextPrayer? = null,
    val minutesToNext: Long? = null,
    /** Prayers that can't be marked yet, and when they can. */
    val notStarted: Map<Prayer, LocalTime> = emptyMap(),
    val children: List<ChildSummary> = emptyList(),
    val pendingCount: Int = 0,
    val pendingSummary: String? = null,
    /** One Quran line per child, such as "Quran: An-Naba 1-15 learning". */
    val quranLines: Map<Long, String> = emptyMap(),
    val seerahLines: Map<Long, String> = emptyMap(),
    val deedLines: Map<Long, String> = emptyMap(),
    val duasMemorised: Map<Long, Int> = emptyMap(),
    /** One line per child, such as "Learning to pray: 12 of 43 steps". */
    val salahLearningLines: Map<Long, String> = emptyMap(),
    /** Sunday evening: 0 (this week). Monday: 1 (last week). Otherwise no report card. */
    val reportWeeksBack: Int? = null,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val repository: FamilyRepository,
    private val prayerTimes: PrayerTimesCalculator,
    private val quran: QuranRepository,
    private val seerah: SeerahRepository,
    private val rewards: RewardsRepository,
    private val deeds: GoodDeedRepository,
    private val duas: DuaRepository,
    private val salahLearning: SalahLearningRepository,
) : ViewModel() {

    /** Ticks every 30 seconds so the next-prayer countdown and the date stay current. */
    private val now: Flow<Instant> = flow {
        while (true) {
            emit(Clock.System.now())
            delay(30_000)
        }
    }

    private val today: Flow<LocalDate> = now.map { repository.today() }.distinctUntilChanged()

    private class LearningLines(
        val quran: Map<Long, String>,
        val seerah: Map<Long, String>,
        val deeds: Map<Long, String>,
        val duasMemorised: Map<Long, Int>,
        val salah: Map<Long, String>,
    )

    private val learningLines: Flow<LearningLines> = combine(
        combine(today, AppLanguage.changes) { date, _ -> date }.flatMapLatest { quran.summaries(it) },
        seerah.summaries(),
        today.flatMapLatest { deeds.summaries(it) },
        duas.memorisedCounts(),
        salahLearning.summaries(),
        ::LearningLines,
    )

    val state: StateFlow<DashboardState> = combine(
        repository.family,
        now,
        today.flatMapLatest { date -> repository.dashboard(date).map { date to it } },
        rewards.pending,
        learningLines,
    ) { family, instant, (date, children), pending, lines ->
        val next = family?.let {
            prayerTimes.nextPrayer(
                now = instant,
                timeZone = TimeZone.of(it.timeZoneId),
                latitude = it.latitude,
                longitude = it.longitude,
                method = CalculationMethod.valueOf(it.calculationMethod),
                asrTime = it.asrTime,
            )
        }
        DashboardState(
            date = date,
            cityName = family?.cityName.orEmpty(),
            nextPrayer = next,
            minutesToNext = next?.let { (it.at - instant).inWholeMinutes },
            notStarted = family?.let { repository.notStarted(it, instant) }.orEmpty(),
            children = children,
            pendingCount = pending.size,
            quranLines = lines.quran,
            seerahLines = lines.seerah,
            deedLines = lines.deeds,
            duasMemorised = lines.duasMemorised,
            salahLearningLines = lines.salah,
            pendingSummary = pendingSummary(pending),
            reportWeeksBack = ReportReminder.weeksBack(instant.toLocalDateTime(TimeZone.currentSystemDefault())),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())

    fun log(childId: Long, prayer: Prayer, status: SalahStatus) {
        viewModelScope.launch {
            try {
                repository.logSalah(childId, prayer, status, LoggedBy.PARENT)
            } catch (_: PrayerNotStartedException) {
                // Midnight passed while the sheet was open: it is a new day, with nothing to mark yet.
            }
        }
    }

    fun clear(childId: Long, prayer: Prayer) {
        viewModelScope.launch { repository.clearSalah(childId, prayer) }
    }

    fun setSelfLogging(childId: Long, enabled: Boolean) {
        viewModelScope.launch { repository.setSelfLogging(childId, enabled) }
    }
}
