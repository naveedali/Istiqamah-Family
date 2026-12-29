package com.istiqamah.family.data

import androidx.room.Room
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.QuranRangeEntity
import com.istiqamah.family.data.db.QuranSessionEntity
import com.istiqamah.family.data.db.SalahLogEntity
import com.istiqamah.family.data.db.SeerahProgressEntity
import com.istiqamah.family.data.db.StarLedgerEntity
import com.istiqamah.family.data.db.configured
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.FocusKind
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.PrayerDot
import com.istiqamah.family.domain.QuranSessionType
import com.istiqamah.family.domain.RangeStage
import com.istiqamah.family.domain.ReportWeek
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.prayer.Cities
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class ReportRepositoryTest {
    // Monday 4 January 2027, so last week (28 Dec – 3 Jan) is complete.
    private val clock = object : Clock {
        override fun now(): Instant = Instant.parse("2027-01-04T10:00:00Z")
    }
    private val week = ReportWeek(LocalDate(2026, 12, 28))
    private lateinit var db: AppDatabase
    private lateinit var report: ReportRepository
    private var ali = 0L
    private var yusuf = 0L

    @BeforeTest fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder<AppDatabase>().configured()
        FamilyRepository(db, clock, { TimeZone.UTC }).completeSetup(
            pin = "1234",
            city = Cities.all.first { it.name == "London" },
            // Yusuf is listed first and will have more stars: the report must not reorder.
            children = listOf(
                ChildDraft("Yusuf", Avatar.MOON, birthYear = 2018, targetPrayers = Prayer.entries.toSet()),
                ChildDraft("Ali", Avatar.STAR, birthYear = 2015, targetPrayers = Prayer.entries.toSet()),
            ),
        )
        val ids = db.childDao().getAll().associate { it.name to it.id }
        ali = ids.getValue("Ali")
        yusuf = ids.getValue("Yusuf")
        report = ReportRepository(db, clock, { TimeZone.UTC })
    }

    @AfterTest fun tearDown() = db.close()

    private fun day(i: Int) = week.start.plus(DatePeriod(days = i))

    private suspend fun log(child: Long, d: Int, p: Prayer, status: SalahStatus = SalahStatus.PRAYED, approved: Boolean = true) {
        db.salahLogDao().upsert(SalahLogEntity(childId = child, date = day(d), prayer = p, status = status, loggedBy = LoggedBy.PARENT, approved = approved, loggedAtEpochMs = 0))
    }

    @Test fun lanternsAndPrayerCounts() = runTest {
        // Ali: all five on Mon–Fri (5 lanterns), Fajr only on 2 days of the week.
        for (d in 0..4) for (p in Prayer.entries) if (p != Prayer.FAJR || d < 2) log(ali, d, p)
        for (d in 0..4) if (d >= 2) log(ali, d, Prayer.FAJR, SalahStatus.MISSED)
        // Outside the week: ignored.
        db.salahLogDao().upsert(SalahLogEntity(childId = ali, date = LocalDate(2026, 12, 27), prayer = Prayer.FAJR, status = SalahStatus.PRAYED, loggedBy = LoggedBy.PARENT, approved = true, loggedAtEpochMs = 0))
        val r = report.week(week).children.first { it.child.id == ali }
        assertEquals(2, r.litDays, "Fajr counted only Mon and Tue")
        assertEquals(2, r.prayerDays[Prayer.FAJR])
        assertEquals(5, r.prayerDays[Prayer.DHUHR])
        assertEquals(FocusKind.PRAYER, r.focus.kind)
        assertEquals("Fajr was logged 2 of 7 days. Try praying Fajr together this week.", r.focus.text)
        // Missed is private by default.
        assertEquals(PrayerDot.NOT_LOGGED, r.grid.dot(day(3), Prayer.FAJR))
        assertEquals(PrayerDot.MISSED, r.grid.dot(day(3), Prayer.FAJR, showMissed = true))
        assertEquals(0, r.grid.count(PrayerDot.MISSED))
        assertEquals(3, r.grid.missedCount())
    }

    @Test fun pendingLogsDontCount() = runTest {
        log(ali, 0, Prayer.DHUHR, approved = false)
        assertEquals(0, report.week(week).children.first { it.child.id == ali }.prayerDays[Prayer.DHUHR])
    }

    @Test fun quranSeerahAndStars() = runTest {
        val dao = db.quranDao()
        dao.upsertSession(QuranSessionEntity(childId = ali, date = day(0), type = QuranSessionType.READING, amount = 3))
        dao.upsertSession(QuranSessionEntity(childId = ali, date = day(2), type = QuranSessionType.READING, amount = 2))
        dao.upsertSession(QuranSessionEntity(childId = ali, date = day(5), type = QuranSessionType.REVISION, amount = 1))
        dao.insertRange(QuranRangeEntity(childId = ali, surah = 114, ayahFrom = 1, ayahTo = 6, stage = RangeStage.MEMORISED, startedOn = day(0), memorisedOn = day(1), nextReview = LocalDate(2027, 1, 1), pathOrder = 1))
        dao.insertRange(QuranRangeEntity(childId = ali, surah = 113, ayahFrom = 1, ayahTo = 5, stage = RangeStage.MEMORISED, startedOn = day(0), memorisedOn = LocalDate(2026, 12, 1), nextReview = LocalDate(2027, 1, 4), pathOrder = 2))
        db.seerahDao().upsert(SeerahProgressEntity(childId = ali, lessonId = 1, heardOn = day(1), answeredOn = day(1), activityOn = null))
        db.seerahDao().upsert(SeerahProgressEntity(childId = ali, lessonId = 2, heardOn = LocalDate(2026, 12, 20)))
        val ledger = db.starLedgerDao()
        ledger.put(StarLedgerEntity(childId = ali, date = day(0), source = StarSource.QURAN, sourceId = "a", stars = 10))
        ledger.put(StarLedgerEntity(childId = ali, date = day(3), source = StarSource.SPEND, sourceId = "b", stars = -4))
        ledger.put(StarLedgerEntity(childId = ali, date = LocalDate(2026, 12, 20), source = StarSource.QURAN, sourceId = "c", stars = 5))
        ledger.put(StarLedgerEntity(childId = ali, date = LocalDate(2027, 1, 4), source = StarSource.QURAN, sourceId = "d", stars = 7))

        val r = report.week(week).children.first { it.child.id == ali }
        assertEquals(3, r.quran.sessions)
        assertEquals(5, r.quran.readingPages)
        assertEquals(1, r.quran.revisionsDone)
        assertEquals(listOf("An-Nas"), r.quran.memorisedThisWeek, "a whole surah is labelled by name")
        assertEquals(1, r.quran.overdueNow)
        assertEquals(1, r.quran.dueNow)
        assertEquals(1, r.seerah.heard)
        assertEquals(1, r.seerah.answered)
        assertEquals(0, r.seerah.activities)
        assertEquals(10, r.stars.earned)
        assertEquals(4, r.stars.spent)
        assertEquals(11, r.stars.balance, "balance at the end of that week, not including later days")
    }

    @Test fun childrenKeepTheirOrderAndTheFamilyLineDoesNotRank() = runTest {
        for (d in 0..6) for (p in Prayer.entries) log(ali, d, p)
        db.starLedgerDao().put(StarLedgerEntity(childId = ali, date = day(0), source = StarSource.QURAN, sourceId = "x", stars = 30))
        val r = report.week(week)
        assertEquals(listOf("Yusuf", "Ali"), r.children.map { it.child.name })
        assertEquals("2 children · 7 lanterns lit", r.familyLine)
        assertTrue(r.children.first { it.child.id == ali }.fullLanternWeek)
    }
}
