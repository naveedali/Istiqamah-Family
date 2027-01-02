package com.istiqamah.family.data

import androidx.room.Room
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.configured
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.SalahStatus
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
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class FamilyRepositoryTest {
    // Sunday 20 December 2026, 20:00 UTC, after Isha in London.
    private var now = Instant.parse("2026-12-20T20:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }
    private val today = LocalDate(2026, 12, 20)
    private lateinit var db: AppDatabase
    private lateinit var repo: FamilyRepository

    @BeforeTest fun setUp() {
        db = Room.inMemoryDatabaseBuilder<AppDatabase>().configured()
        repo = FamilyRepository(db, clock, { TimeZone.UTC })
    }

    @AfterTest fun tearDown() = db.close()

    private suspend fun setUpFamily(): Map<String, Long> {
        repo.completeSetup(
            pin = "1234",
            city = Cities.all.first { it.name == "London" },
            children = listOf(
                ChildDraft("Ali", Avatar.STAR, birthYear = 2015),
                ChildDraft("Yusuf", Avatar.MOON, birthYear = 2018),
                ChildDraft("Maryam", Avatar.FLOWER, birthYear = 2021),
            ),
        )
        return db.childDao().getAll().associate { it.name to it.id }
    }

    @Test fun setupStoresFamilyChildrenAndAgeBands() = runTest {
        val ids = setUpFamily()
        val family = assertNotNull(repo.family.first())
        assertEquals("London, United Kingdom", family.cityName)
        assertTrue(repo.verifyPin("1234"))
        assertFalse(repo.verifyPin("4321"))

        val kids = db.childDao().getAll().associateBy { it.name }
        assertEquals(AgeBand.YOUNG_PRACTISER, kids.getValue("Ali").ageBand)
        assertEquals(AgeBand.SALAH_LEARNER, kids.getValue("Yusuf").ageBand)
        assertEquals(AgeBand.EARLY_LEARNER, kids.getValue("Maryam").ageBand)
        assertEquals(2, kids.getValue("Maryam").targetPrayers.size)
        assertEquals(3, ids.size)
    }

    @Test fun parentLogEarnsStarsAndCorrectionReplacesThem() = runTest {
        val yusuf = setUpFamily().getValue("Yusuf")
        val first = repo.logSalah(yusuf, Prayer.FAJR, SalahStatus.PRAYED, LoggedBy.PARENT)
        assertEquals(2, first.starsAwarded)
        repo.logSalah(yusuf, Prayer.FAJR, SalahStatus.PRAYED_WITH_FAMILY, LoggedBy.PARENT)
        assertEquals(3, db.starLedgerDao().observeBalance(yusuf).first(), "the correction replaces, it doesn't stack")
    }

    @Test fun missedNeverCostsStars() = runTest {
        val yusuf = setUpFamily().getValue("Yusuf")
        repo.logSalah(yusuf, Prayer.FAJR, SalahStatus.PRAYED, LoggedBy.PARENT)
        val missed = repo.logSalah(yusuf, Prayer.DHUHR, SalahStatus.MISSED, LoggedBy.PARENT)
        assertEquals(0, missed.starsAwarded)
        assertEquals(2, db.starLedgerDao().observeBalance(yusuf).first())
    }

    @Test fun dailyCapStopsStarFarming() = runTest {
        val yusuf = setUpFamily().getValue("Yusuf")
        val family = assertNotNull(db.familyDao().get())
        db.familyDao().upsert(family.copy(starCap = 7))
        Prayer.entries.forEach { repo.logSalah(yusuf, it, SalahStatus.PRAYED_WITH_FAMILY, LoggedBy.PARENT) }
        assertEquals(7, db.starLedgerDao().observeBalance(yusuf).first())
    }

    @Test fun selfLoggedPrayerWaitsForApproval() = runTest {
        val ali = setUpFamily().getValue("Ali")
        repo.setSelfLogging(ali, true)
        val result = repo.logSalah(ali, Prayer.DHUHR, SalahStatus.PRAYED_WITH_FAMILY, LoggedBy.CHILD)
        assertTrue(result.waitingForApproval)
        assertEquals(0, db.starLedgerDao().observeBalance(ali).first())

        val pending = repo.pendingApprovals.first()
        assertEquals(listOf("Ali"), pending.map { it.child.name })
        repo.approve(pending.single().log.id)
        assertEquals(3, db.starLedgerDao().observeBalance(ali).first())
        assertTrue(repo.pendingApprovals.first().isEmpty())
    }

    @Test fun declinedRequestEarnsNothing() = runTest {
        val ali = setUpFamily().getValue("Ali")
        repo.setSelfLogging(ali, true)
        repo.logSalah(ali, Prayer.ASR, SalahStatus.PRAYED, LoggedBy.CHILD)
        repo.decline(repo.pendingApprovals.first().single().log.id)
        assertEquals(0, db.starLedgerDao().observeBalance(ali).first())
        assertTrue(repo.dashboard(today).first().first { it.child.id == ali }.logs.isEmpty())
    }

    @Test fun selfLoggingStartsAtTen() = runTest {
        val yusuf = setUpFamily().getValue("Yusuf")
        assertFailsWith<IllegalArgumentException> { repo.setSelfLogging(yusuf, true) }
    }

    @Test fun lanternLightsWhenTargetIsMet() = runTest {
        val maryam = setUpFamily().getValue("Maryam") // targets Dhuhr and Maghrib
        assertFalse(repo.logSalah(maryam, Prayer.DHUHR, SalahStatus.PRAYED, LoggedBy.CHILD).lanternLit)
        assertTrue(repo.logSalah(maryam, Prayer.MAGHRIB, SalahStatus.PRAYED_LATE, LoggedBy.CHILD).lanternLit)

        val today = assertNotNull(repo.childToday(maryam, this@FamilyRepositoryTest.today).first())
        assertEquals(listOf(false, false, false, false, false, false, true), today.lanterns.map { it.lit })
        assertEquals(3, today.earnedToday)
        assertFalse(today.firstStarOfDay)
    }

    @Test fun clearingALogRemovesItsStars() = runTest {
        val yusuf = setUpFamily().getValue("Yusuf")
        repo.logSalah(yusuf, Prayer.ISHA, SalahStatus.PRAYED, LoggedBy.PARENT)
        repo.clearSalah(yusuf, Prayer.ISHA)
        assertEquals(0, db.starLedgerDao().observeBalance(yusuf).first())
    }

    @Test fun dashboardShowsBalancesPerChild() = runTest {
        val ids = setUpFamily()
        repo.logSalah(ids.getValue("Yusuf"), Prayer.FAJR, SalahStatus.PRAYED, LoggedBy.PARENT)
        repo.logSalah(ids.getValue("Maryam"), Prayer.DHUHR, SalahStatus.PRAYED_WITH_FAMILY, LoggedBy.PARENT)
        val byName = repo.dashboard(today).first().associateBy { it.child.name }
        assertEquals(2, byName.getValue("Yusuf").balance)
        assertEquals(3, byName.getValue("Maryam").balance)
        assertEquals(0, byName.getValue("Ali").balance)
        assertEquals(11, byName.getValue("Ali").age)
    }

    @Test fun aPrayerCannotBeMarkedBeforeItStarts() = runTest {
        val ids = setUpFamily()
        val ali = ids.getValue("Ali")
        repo.setSelfLogging(ali, true)
        now = Instant.parse("2026-12-20T13:00:00Z") // After Dhuhr, before Asr.
        assertEquals(setOf(Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA), repo.notStarted.first().keys)

        for (by in LoggedBy.entries) for (status in SalahStatus.entries) {
            assertFailsWith<PrayerNotStartedException> { repo.logSalah(ali, Prayer.ASR, status, by) }
        }
        assertTrue(repo.dashboard(today).first().all { it.logs.isEmpty() })
        assertEquals(0, db.starLedgerDao().observeBalance(ali).first())

        repo.logSalah(ali, Prayer.DHUHR, SalahStatus.PRAYED, LoggedBy.PARENT)
        repo.logSalah(ali, Prayer.ISHA, SalahStatus.PRAYED, LoggedBy.PARENT, today.minus(DatePeriod(days = 1)))
    }

    @Test fun asrOpensAtTheTimeTheFamilyChose() = runTest {
        val ali = setUpFamily().getValue("Ali")
        now = Instant.parse("2026-12-20T14:00:00Z") // Between the two Asr times in London.
        repo.changeAsrTime(AsrTime.HANAFI)
        assertFailsWith<PrayerNotStartedException> { repo.logSalah(ali, Prayer.ASR, SalahStatus.PRAYED, LoggedBy.PARENT) }
        repo.changeAsrTime(AsrTime.EARLIER)
        assertEquals(2, repo.logSalah(ali, Prayer.ASR, SalahStatus.PRAYED, LoggedBy.PARENT).starsAwarded)
    }

    @Test fun noMoreThanSixChildren() = runTest {
        setUpFamily()
        repeat(3) { repo.addChild(ChildDraft("Kid$it", Avatar.TREE, 2018)) }
        assertFailsWith<IllegalArgumentException> { repo.addChild(ChildDraft("Seventh", Avatar.TREE, 2018)) }
    }
}
