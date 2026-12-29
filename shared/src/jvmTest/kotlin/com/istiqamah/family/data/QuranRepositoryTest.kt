package com.istiqamah.family.data

import androidx.room.Room
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.configured
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.QuranMode
import com.istiqamah.family.domain.QuranRules
import com.istiqamah.family.domain.RangeProposal
import com.istiqamah.family.domain.RangeStage
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.prayer.Cities
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class QuranRepositoryTest {
    /** A clock the test can move forward a day at a time. */
    private var now = Instant.parse("2026-12-20T14:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = this@QuranRepositoryTest.now
    }
    private lateinit var db: AppDatabase
    private lateinit var family: FamilyRepository
    private lateinit var quran: QuranRepository

    private val today: LocalDate get() = quran.today()

    @BeforeTest fun setUp() {
        db = Room.inMemoryDatabaseBuilder<AppDatabase>().configured()
        family = FamilyRepository(db, clock, { TimeZone.UTC })
        quran = QuranRepository(db, clock, { TimeZone.UTC })
    }

    @AfterTest fun tearDown() = db.close()

    private fun advance(days: Int) {
        now += days.days
    }

    private suspend fun setUpFamily(): Map<String, Long> {
        family.completeSetup(
            pin = "1234",
            city = Cities.all.first { it.name == "London" },
            children = listOf(
                ChildDraft("Ali", Avatar.STAR, birthYear = 2015, quranMode = QuranMode.HIFZ),
                ChildDraft("Yusuf", Avatar.MOON, birthYear = 2018, quranMode = QuranMode.READING),
                ChildDraft("Maryam", Avatar.FLOWER, birthYear = 2021, quranMode = QuranMode.QAIDA),
            ),
        )
        return db.childDao().getAll().associate { it.name to it.id }
    }

    private suspend fun balance(childId: Long) = db.starLedgerDao().observeBalance(childId).first()
    private suspend fun journey(childId: Long) = assertNotNull(quran.journey(childId, today).first())

    @Test fun setupAndAddChildCreatePlans() = runTest {
        val ids = setUpFamily()
        assertEquals(QuranMode.HIFZ, db.quranDao().plan(ids.getValue("Ali"))?.mode)
        assertEquals(QuranMode.QAIDA, db.quranDao().plan(ids.getValue("Maryam"))?.mode)
        val zaid = family.addChild(ChildDraft("Zaid", Avatar.CAMEL, 2019, quranMode = QuranMode.READING))
        assertEquals(QuranMode.READING, db.quranDao().plan(zaid)?.mode)
    }

    @Test fun changingModeKeepsChildAndPlanInSync() = runTest {
        val ali = setUpFamily().getValue("Ali")
        quran.setMode(ali, QuranMode.READING)
        assertEquals(QuranMode.READING, db.childDao().get(ali)?.quranMode)
        assertEquals(QuranMode.READING, journey(ali).mode)
    }

    @Test fun hifzJourneyFromFirstRangeToRevision() = runTest {
        val ali = setUpFamily().getValue("Ali")
        val proposal = assertNotNull(quran.nextRange(ali))
        assertEquals(1, proposal.surah)
        val fatiha = quran.startRange(ali, proposal.surah, proposal.ayahFrom, proposal.ayahTo)

        assertEquals(2, quran.logHifzPractice(ali).starsAwarded)
        assertEquals(0, quran.logHifzPractice(ali).starsAwarded, "practice earns once a day")
        assertEquals("Quran: Al-Fatiha learning", journey(ali).summary)

        assertEquals(10, quran.markMemorised(fatiha))
        assertEquals(12, balance(ali))
        assertFailsWith<IllegalArgumentException> { quran.markMemorised(fatiha) }
        assertEquals(1, journey(ali).memorisedSurahs)
        assertEquals(1, journey(ali).plantsThisMonth)
        assertTrue(journey(ali).dueRevisions.isEmpty(), "first revision is tomorrow")

        advance(1)
        val due = journey(ali).dueToday.single()
        assertTrue(due.revise)
        assertEquals("1-day review", due.detail)
        assertEquals(2, quran.markRevised(fatiha))
        val range = assertNotNull(db.quranDao().range(fatiha))
        assertEquals(1, range.reviewStep)
        assertEquals(LocalDate(2026, 12, 24), range.nextReview)
    }

    @Test fun lateRevisionStillEarnsAndEarlyOneDoesNot() = runTest {
        val ali = setUpFamily().getValue("Ali")
        val id = quran.startRange(ali, 114, 1, 6)
        quran.markMemorised(id)
        advance(10)
        assertEquals(2, quran.markRevised(id), "ten days late is never penalised")
        assertEquals(LocalDate(2027, 1, 2), db.quranDao().range(id)?.nextReview)
        assertEquals(0, quran.markRevised(id), "not due yet")
    }

    @Test fun startRangeRejectsOverlapsAndBadAyahs() = runTest {
        val ali = setUpFamily().getValue("Ali")
        quran.startRange(ali, 78, 1, 15)
        assertFailsWith<IllegalArgumentException> { quran.startRange(ali, 78, 10, 20) }
        assertFailsWith<IllegalArgumentException> { quran.startRange(ali, 78, 30, 41) }
        assertEquals(RangeStage.LEARNING, db.quranDao().ranges(ali).single().stage)
        quran.movePath(ali, QuranRules.DEFAULT_HIFZ_PATH.indexOf(78), -37) // An-Naba first
        assertEquals(RangeProposal(78, 16, 30, 0), quran.nextRange(ali))
    }

    @Test fun parentCanReorderThePath() = runTest {
        val ali = setUpFamily().getValue("Ali")
        quran.movePath(ali, 2, -2) // Al-Falaq to the front
        assertEquals(listOf(113, 1, 114), journey(ali).plan.hifzPath.take(3))
        assertEquals(113, quran.nextRange(ali)?.surah)
        quran.resetPath(ali)
        assertTrue(journey(ali).isDefaultPath)
    }

    @Test fun readingPagesEarnOnceAndZeroTakesItBack() = runTest {
        val yusuf = setUpFamily().getValue("Yusuf")
        assertEquals(2, quran.saveReadingPages(yusuf, 1).starsAwarded)
        assertEquals(0, quran.saveReadingPages(yusuf, 3).starsAwarded, "a correction shows no new stars")
        assertEquals(2, balance(yusuf), "and replaces the entry rather than stacking")
        assertEquals(3, journey(yusuf).readingPagesToday)
        quran.saveReadingPages(yusuf, 0)
        assertEquals(0, balance(yusuf))
    }

    @Test fun qaidaPracticeAndLessons() = runTest {
        val maryam = setUpFamily().getValue("Maryam")
        assertEquals(2, quran.logQaidaPractice(maryam).starsAwarded)
        quran.completeQaidaLesson(maryam)
        assertEquals(2, journey(maryam).plan.qaidaLesson)
        repeat(20) { quran.completeQaidaLesson(maryam) }
        assertEquals(17, journey(maryam).plan.qaidaLesson)
        assertEquals("Quran: Qaida lesson 17 of 17", journey(maryam).summary)
    }

    @Test fun kidLearningLogsPracticeForTheChildsMode() = runTest {
        val ids = setUpFamily()
        val yusuf = ids.getValue("Yusuf")
        val result = quran.logKidLearning(yusuf)
        assertTrue(result.praise.isNotBlank())
        assertEquals(2, result.starsAwarded)
        assertEquals(2, journey(yusuf).readingPagesToday, "kid mode logs the daily goal")
        assertTrue(assertNotNull(journey(yusuf).kidTask).doneToday)

        val ali = ids.getValue("Ali")
        assertNull(journey(ali).kidTask, "nothing to practise until a parent starts a range")
        quran.startRange(ali, 78, 1, 16)
        assertEquals("Practise An-Naba 1 to 16", journey(ali).kidTask?.title)
        assertEquals(2, quran.logKidLearning(ali).starsAwarded)
    }

    @Test fun teacherNoteIsSavedOnTodaysSessionWithoutStars() = runTest {
        val ali = setUpFamily().getValue("Ali")
        quran.saveTeacherNote(ali, " Watch the madd in ayah 4 ")
        assertEquals("Watch the madd in ayah 4", journey(ali).teacherNote)
        assertEquals(0, balance(ali))
        quran.logHifzPractice(ali)
        assertEquals("Watch the madd in ayah 4", journey(ali).teacherNote, "practice keeps the note")
        assertEquals(2, balance(ali))
    }

    @Test fun quranStarsShareTheDailyCapWithPrayers() = runTest {
        val ali = setUpFamily().getValue("Ali")
        val familyRow = assertNotNull(db.familyDao().get())
        db.familyDao().upsert(familyRow.copy(starCap = 12))
        family.logSalah(ali, Prayer.FAJR, SalahStatus.PRAYED_WITH_FAMILY, LoggedBy.PARENT)
        val id = quran.startRange(ali, 112, 1, 4)
        assertEquals(9, quran.markMemorised(id), "capped at 12 for the day")
        val sources = db.starLedgerDao().observeHistory(ali).first().map { it.source }.toSet()
        assertEquals(setOf(StarSource.SALAH, StarSource.HIFZ_MEMORISED), sources)
    }

    @Test fun dashboardSummaries() = runTest {
        val ids = setUpFamily()
        quran.startRange(ids.getValue("Ali"), 78, 1, 16)
        val lines = quran.summaries(today).first()
        assertEquals("Quran: An-Naba 1-16 learning", lines[ids.getValue("Ali")])
        assertEquals("Quran: 0 of 2 pages today", lines[ids.getValue("Yusuf")])
        assertEquals("Quran: Qaida lesson 1 of 17", lines[ids.getValue("Maryam")])
    }
}
