package com.istiqamah.family.data

import androidx.room.Room
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.configured
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.DeedDraft
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.QuranMode
import com.istiqamah.family.domain.ReminderSettings
import com.istiqamah.family.domain.ReportWeek
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.SeerahStep
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.domain.StarValue
import com.istiqamah.family.domain.Track
import com.istiqamah.family.prayer.Cities
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** What a parent can change after setup. */
class FamilySettingsTest {
    private val today = LocalDate(2026, 12, 20) // a Sunday
    private val clock = object : Clock {
        override fun now(): Instant = Instant.parse("2026-12-20T14:00:00Z")
    }
    private val utc = { TimeZone.UTC }
    private lateinit var db: AppDatabase
    private lateinit var repo: FamilyRepository
    private var ali = 0L
    private var maryam = 0L

    @BeforeTest fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder<AppDatabase>().configured()
        repo = FamilyRepository(db, clock, utc)
        repo.completeSetup(
            pin = "1234",
            city = Cities.all.first { it.name == "London" },
            children = listOf(ChildDraft("Ali", Avatar.STAR, birthYear = 2015), ChildDraft("Maryam", Avatar.FLOWER, birthYear = 2021)),
        )
        db.childDao().getAll().associate { it.name to it.id }.let { ali = it.getValue("Ali"); maryam = it.getValue("Maryam") }
    }

    @AfterTest fun tearDown() = db.close()

    private suspend fun child(id: Long) = assertNotNull(db.childDao().get(id))

    private suspend fun pray(childId: Long, daysAgo: Int, vararg prayers: Prayer) = prayers.forEach {
        repo.logSalah(childId, it, SalahStatus.PRAYED, LoggedBy.PARENT, today.minus(DatePeriod(days = daysAgo)))
    }

    // ---- Children ----------------------------------------------------------------------------

    @Test fun editingAChildKeepsStarsColourAndPlace() = runTest {
        pray(ali, 0, Prayer.FAJR)
        repo.setSelfLogging(ali, true)
        val before = child(ali)
        repo.updateChild(ali, before.toDraft().copy(name = " Aliyy ", avatar = Avatar.CAMEL, tracks = setOf(Track.QURAN), quranMode = QuranMode.QAIDA))
        val after = child(ali)
        assertEquals(before.copy(name = "Aliyy", avatar = Avatar.CAMEL, tracks = setOf(Track.SALAH, Track.QURAN), quranMode = QuranMode.QAIDA), after)
        assertEquals(2, db.starLedgerDao().balance(ali))
        assertEquals(QuranMode.QAIDA, db.quranDao().plan(ali)?.mode, "the Quran plan follows")
        assertEquals(0, db.childDao().pastTargets(ali).size, "the target didn't change")
    }

    @Test fun aNewBirthYearMovesTheAgeBandAndItsRules() = runTest {
        repo.setSelfLogging(ali, true)
        repo.updateChild(ali, child(ali).toDraft().copy(birthYear = 2021))
        val younger = child(ali)
        assertEquals(AgeBand.EARLY_LEARNER, younger.ageBand)
        assertEquals(AgeBand.EARLY_LEARNER.defaultTargetPrayers, younger.targetPrayers, "five prayers don't fit this age")
        assertFalse(younger.selfLogging)
    }

    @Test fun raisingATargetNeverPutsOutLanternsAlreadyLit() = runTest {
        // Mon 14 to Fri 18 December: both of Maryam's practice prayers, five days running.
        for (daysAgo in 2..6) pray(maryam, daysAgo, Prayer.DHUHR, Prayer.MAGHRIB)
        val garden = GardenRepository(db, SeerahContent { SeerahFixtures.JSON }, GardenSeenStore(InMemorySettingsStore()))
        suspend fun lanternWeeks() = garden.garden(maryam).first().badges.first { it.id == "lantern_week" }.times
        suspend fun week() = assertNotNull(repo.childToday(maryam, today).first()).lanterns.map { it.lit }
        val lit = List(5) { true } + listOf(false, false)
        assertEquals(1, lanternWeeks())
        assertEquals(lit, week())

        repo.updateChild(maryam, child(maryam).toDraft().copy(birthYear = 2018))
        assertEquals(Prayer.entries.toSet(), child(maryam).targetPrayers)
        assertEquals(1, lanternWeeks(), "the badge stays")
        assertEquals(lit, week())
        val report = ReportRepository(db, clock, utc).week(ReportWeek.of(today)).children.first { it.child.id == maryam }
        assertEquals(5, report.litDays)
        assertEquals(10 to 6 * 2 + 5, report.targetPrayersCounted(daysSoFar = 7))

        pray(maryam, 0, Prayer.DHUHR, Prayer.MAGHRIB)
        assertFalse(week().last(), "from today it takes all five")
    }

    @Test fun aSecondChangeOnTheSameDayKeepsTheRealOldTarget() = runTest {
        val old = child(maryam).targetPrayers
        repo.setTargetPrayers(maryam, setOf(Prayer.FAJR))
        repo.setTargetPrayers(maryam, setOf(Prayer.ISHA))
        val targets = child(maryam).targets(db.childDao().pastTargets(maryam))
        assertEquals(old, targets.on(today.minus(DatePeriod(days = 1))))
        assertEquals(setOf(Prayer.ISHA), targets.on(today))
    }

    @Test fun removingAChildDeletesOnlyTheirsAndLeavesAFreePlace() = runTest {
        pray(ali, 0, Prayer.FAJR)
        pray(maryam, 0, Prayer.DHUHR)
        val aliColour = child(ali).colour
        repo.removeChild(ali)
        assertEquals(listOf(maryam), db.childDao().getAll().map { it.id })
        assertEquals(listOf(maryam), db.backupDao().salahLogs().map { it.childId })
        assertEquals(listOf(maryam), db.backupDao().starLedger().map { it.childId })
        assertFailsWith<IllegalArgumentException>("the last child stays") { repo.removeChild(maryam) }

        val yusuf = child(repo.addChild(ChildDraft("Yusuf", Avatar.MOON, birthYear = 2018)))
        assertEquals(aliColour, yusuf.colour, "the first colour nobody has")
        assertEquals(listOf("Maryam", "Yusuf"), db.childDao().getAll().map { it.name })
        assertTrue(yusuf.sortOrder > child(maryam).sortOrder)
        assertFailsWith<IllegalArgumentException> { repo.addChild(ChildDraft("  ", Avatar.MOON, birthYear = 2018)) }
    }

    // ---- PIN and city ------------------------------------------------------------------------

    @Test fun theNewPinReplacesTheOldOne() = runTest {
        repo.changePin("9876")
        assertTrue(repo.verifyPin("9876"))
        assertFalse(repo.verifyPin("1234"))
        assertFailsWith<IllegalArgumentException> { repo.changePin("12") }
        assertTrue(repo.verifyPin("9876"))
    }

    @Test fun aNewFamilyStartsWithHanafiAsrAndAParentCanChangeIt() = runTest {
        val before = assertNotNull(repo.family.first())
        assertEquals(AsrTime.HANAFI, before.asrTime)
        repo.changeAsrTime(AsrTime.EARLIER)
        assertEquals(before.copy(asrTime = AsrTime.EARLIER), repo.family.first())
        repo.changeCity(Cities.all.first { it.name == "Cairo" })
        assertEquals(AsrTime.EARLIER, repo.family.first()?.asrTime, "moving keeps the family's choice")
    }

    @Test fun asrRemindersFollowTheChoice() = runTest {
        val family = assertNotNull(repo.family.first())
        val scheduler = ReminderScheduler(db, ReminderSettingsRepository(InMemorySettingsStore()), NoReminderPlatform(), clock = clock)
        val children = db.childDao().getAll()
        fun asr(choice: AsrTime) = scheduler.plan(family.copy(asrTime = choice), children, ReminderSettings(enabled = true), 2.days)
            .first { it.prayer == Prayer.ASR && it.date == LocalDate(2026, 12, 21) }.at
        assertTrue(asr(AsrTime.HANAFI) > asr(AsrTime.EARLIER))
    }

    @Test fun movingCityChangesPrayerTimesOnly() = runTest {
        val before = assertNotNull(repo.family.first())
        val cairo = Cities.all.first { it.name == "Cairo" }
        repo.changeCity(cairo)
        assertEquals(
            before.copy(
                cityName = cairo.label,
                latitude = cairo.latitude,
                longitude = cairo.longitude,
                timeZoneId = cairo.timeZoneId,
                calculationMethod = cairo.method.name,
            ),
            repo.family.first(),
        )
    }

    // ---- Star values -------------------------------------------------------------------------

    @Test fun everyStarValueIsUsedFromThenOnAndOldStarsStay() = runTest {
        pray(ali, 1, Prayer.FAJR)
        // A different value for each, so a mix-up shows.
        val rules = StarValue.entries.foldIndexed(StarRules(dailyCap = 200)) { i, r, value -> value.with(r, 11 + i) }
        repo.changeStarRules(rules)
        assertEquals(rules, repo.starRules.first())
        assertEquals(2, db.starLedgerDao().balance(ali), "yesterday's stars are not changed")

        assertEquals(rules.prayed, repo.logSalah(ali, Prayer.FAJR, SalahStatus.PRAYED, LoggedBy.PARENT).starsAwarded)
        assertEquals(rules.prayedWithFamily, repo.logSalah(ali, Prayer.DHUHR, SalahStatus.PRAYED_WITH_FAMILY, LoggedBy.PARENT).starsAwarded)
        assertEquals(rules.prayedLate, repo.logSalah(ali, Prayer.ASR, SalahStatus.PRAYED_LATE, LoggedBy.PARENT).starsAwarded)
        val quran = QuranRepository(db, clock, utc)
        assertEquals(rules.quranSession, quran.logHifzPractice(ali).starsAwarded)
        assertEquals(rules.hifzMemorised, quran.markMemorised(quran.startRange(ali, 114, 1, 6)))
        val seerah = SeerahRepository(db, SeerahContent { SeerahFixtures.JSON }, clock, utc)
        assertEquals(rules.seerahHeard, seerah.markStep(ali, 1, SeerahStep.HEARD).starsAwarded)
        val deeds = GoodDeedRepository(db, clock, utc)
        deeds.add(ali, DeedDraft("Salam", "👋"))
        assertEquals(rules.goodDeed, deeds.tick(ali, db.goodDeedDao().deeds(ali).single().id).starsAwarded)
    }

    @Test fun aLowerDailyLimitAndZeroAreAllowed() = runTest {
        repo.changeStarRules(StarRules(prayedLate = 0, dailyCap = 5))
        val late = repo.logSalah(ali, Prayer.FAJR, SalahStatus.PRAYED_LATE, LoggedBy.PARENT)
        assertEquals(0, late.starsAwarded)
        assertEquals(0, late.cappedBy, "zero stars isn't the daily limit")
        repo.logSalah(ali, Prayer.DHUHR, SalahStatus.PRAYED_WITH_FAMILY, LoggedBy.PARENT)
        assertEquals(1, repo.logSalah(ali, Prayer.ASR, SalahStatus.PRAYED_WITH_FAMILY, LoggedBy.PARENT).cappedBy)
        assertEquals(5, db.starLedgerDao().balance(ali))
        assertFailsWith<IllegalArgumentException> { repo.changeStarRules(StarRules(prayed = -1)) }
        assertFailsWith<IllegalArgumentException> { repo.changeStarRules(StarRules(dailyCap = 0)) }
        assertNull(StarValue.entries.firstOrNull { it.with(StarRules(), 7).let(it.of) != 7 })
    }

    @Test fun waitingRequestsShowTheNewValue() = runTest {
        repo.setSelfLogging(ali, true)
        repo.logSalah(ali, Prayer.FAJR, SalahStatus.PRAYED, LoggedBy.CHILD)
        repo.changeStarRules(StarRules(prayed = 4))
        val waiting = repo.pendingApprovals.first().single()
        assertEquals(4, waiting.starsIfApproved)
        repo.approve(waiting.log.id)
        assertEquals(4, db.starLedgerDao().balance(ali))
    }
}
