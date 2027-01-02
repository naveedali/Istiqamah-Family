package com.istiqamah.family.data

import androidx.room.Room
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.configured
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.FocusKind
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.ReportWeek
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.SeerahStep
import com.istiqamah.family.domain.Track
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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class SeerahRepositoryTest {
    private var now = Instant.parse("2026-12-20T14:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = this@SeerahRepositoryTest.now
    }
    private lateinit var db: AppDatabase
    private lateinit var family: FamilyRepository
    private lateinit var seerah: SeerahRepository
    private lateinit var quran: QuranRepository

    @BeforeTest fun setUp() {
        db = Room.inMemoryDatabaseBuilder<AppDatabase>().configured()
        family = FamilyRepository(db, clock, { TimeZone.UTC })
        seerah = SeerahRepository(db, SeerahContent { SeerahFixtures.JSON }, clock, { TimeZone.UTC })
        quran = QuranRepository(db, clock, { TimeZone.UTC })
    }

    @AfterTest fun tearDown() = db.close()

    private suspend fun ali(): Long {
        family.completeSetup(
            pin = "1234",
            city = Cities.all.first { it.name == "London" },
            children = listOf(ChildDraft("Ali", Avatar.STAR, birthYear = 2015, tracks = setOf(Track.SALAH, Track.QURAN, Track.SEERAH))),
        )
        return db.childDao().getAll().single().id
    }

    private suspend fun balance(id: Long) = db.starLedgerDao().observeBalance(id).first()
    private suspend fun journey(id: Long) = assertNotNull(seerah.journey(id, seerah.today()).first())

    @Test fun lessonsAreSortedAndTheNextIsTheFirstNotHeard() = runTest {
        val ali = ali()
        assertEquals(listOf(1, 2, 3, 4), seerah.library().lessons.map { it.id })
        assertEquals(1, journey(ali).nextLesson?.id)
        seerah.markStep(ali, 2, SeerahStep.HEARD) // any lesson can be opened out of order
        assertEquals(1, journey(ali).nextLesson?.id)
        seerah.markStep(ali, 1, SeerahStep.HEARD)
        assertEquals(3, journey(ali).nextLesson?.id)
    }

    @Test fun eachStepEarnsOnceWithItsOwnStars() = runTest {
        val ali = ali()
        assertEquals(2, seerah.markStep(ali, 1, SeerahStep.HEARD).starsAwarded)
        assertEquals(0, seerah.markStep(ali, 1, SeerahStep.HEARD).starsAwarded, "ticking again earns nothing")
        assertEquals(2, seerah.markStep(ali, 1, SeerahStep.ANSWERED).starsAwarded)
        assertEquals(3, seerah.markStep(ali, 1, SeerahStep.ACTIVITY).starsAwarded)
        assertEquals(7, balance(ali))
        val progress = journey(ali).progressFor(1)
        assertTrue(SeerahStep.entries.all { progress.isDone(it) })
        assertEquals(null, progress.nextStep)
    }

    @Test fun parentUndoRemovesTheStepAndItsStars() = runTest {
        val ali = ali()
        seerah.markStep(ali, 1, SeerahStep.HEARD)
        seerah.markStep(ali, 1, SeerahStep.ACTIVITY)
        seerah.undoStep(ali, 1, SeerahStep.ACTIVITY)
        assertEquals(2, balance(ali))
        assertFalse(journey(ali).progressFor(1).isDone(SeerahStep.ACTIVITY))
        assertTrue(journey(ali).progressFor(1).isDone(SeerahStep.HEARD))
        assertEquals(3, seerah.markStep(ali, 1, SeerahStep.ACTIVITY).starsAwarded, "it can be ticked again")
    }

    @Test fun seerahStarsShareTheDailyCap() = runTest {
        val ali = ali()
        val row = assertNotNull(db.familyDao().get())
        db.familyDao().upsert(row.copy(starCap = 4))
        family.logSalah(ali, Prayer.FAJR, SalahStatus.PRAYED_WITH_FAMILY, LoggedBy.PARENT)
        val result = seerah.markStep(ali, 1, SeerahStep.HEARD)
        assertEquals(1, result.starsAwarded)
        assertEquals(1, result.cappedBy)
    }

    @Test fun unitIsCompleteWhenEveryLessonIsHeard() = runTest {
        val ali = ali()
        seerah.markStep(ali, 1, SeerahStep.HEARD)
        assertEquals(0, journey(ali).completedUnits)
        seerah.markStep(ali, 2, SeerahStep.ANSWERED)
        assertEquals(0, journey(ali).completedUnits, "answering isn't hearing")
        seerah.markStep(ali, 2, SeerahStep.HEARD)
        assertEquals(1, journey(ali).completedUnits)
        assertEquals(1, journey(ali).unitsCompletedThisMonth)
        assertEquals(2, journey(ali).heardIn(1))
        assertEquals(1, seerah.unitsCompletedThisMonth(ali, seerah.today()).first())
        assertEquals(0, seerah.unitsCompletedThisMonth(ali, LocalDate(2027, 1, 5)).first(), "plants count the month they grew")
    }

    @Test fun gardenAddsUnitsToSurahs() = runTest {
        val ali = ali()
        val fatiha = quran.startRange(ali, 1, 1, 7)
        quran.markMemorised(fatiha)
        seerah.markStep(ali, 1, SeerahStep.HEARD)
        seerah.markStep(ali, 2, SeerahStep.HEARD)
        val surahs = assertNotNull(quran.journey(ali, quran.today()).first()).plantsThisMonth
        val units = seerah.unitsCompletedThisMonth(ali, seerah.today()).first()
        assertEquals(2, surahs + units)
    }

    @Test fun kidStoryShowsTonightsLessonThenMovesOn() = runTest {
        val ali = ali()
        assertEquals("Story: Lesson 1", journey(ali).kidStory?.title)
        assertFalse(assertNotNull(journey(ali).kidStory).doneToday)
        seerah.markStep(ali, 1, SeerahStep.HEARD)
        assertTrue(assertNotNull(journey(ali).kidStory).doneToday)
        assertEquals(1, journey(ali).kidLessonId)
        now += 1.days
        assertEquals("Story: Lesson 2", journey(ali).kidStory?.title)
    }

    @Test fun dashboardSummary() = runTest {
        val ali = ali()
        assertEquals("Seerah: Makkah childhood, lesson 1", seerah.summaries().first()[ali])
        (1..4).forEach { seerah.markStep(ali, it, SeerahStep.HEARD) }
        assertEquals("Seerah: all 4 lessons heard", seerah.summaries().first()[ali])
    }

    @Test fun aReleaseOnlyHasTheOpenStories() = runTest {
        val ali = ali()
        (1..4).filter { it != 2 }.forEach { seerah.markStep(ali, it, SeerahStep.HEARD) } // 3 and 4 as if from a backup
        val open = SeerahContent(open = 1..1) { SeerahFixtures.JSON }
        val release = SeerahRepository(db, open, clock, { TimeZone.UTC })
        val journey = assertNotNull(release.journey(ali, release.today()).first())
        assertEquals(listOf(1), journey.library.units.map { it.number })
        assertEquals(1, journey.heardCount)
        assertEquals(null, journey.nextLesson)
        assertEquals(1, journey.kidLessonId)
        assertEquals("Story: Lesson 1", journey.kidStory?.title, "a story that isn't open is never offered")
        assertEquals(1, journey.completedUnits, "unit 2 was finished; unit 1 still has a story to come")
        assertTrue(release.summaries().first().getValue(ali).startsWith("Seerah: all 1 lessons"))
        assertFailsWith<NoSuchElementException> { release.markStep(ali, 2, SeerahStep.HEARD) }
    }

    @Test fun theReportOnlySuggestsAStoryWhenOneIsLeft() = runTest {
        val ali = ali()
        seerah.markStep(ali, 1, SeerahStep.HEARD)
        now += 14.days
        family.logSalah(ali, Prayer.FAJR, SalahStatus.PRAYED, LoggedBy.PARENT)
        quran.startRange(ali, 1, 1, 7)
        suspend fun focus(open: IntRange?) =
            ReportRepository(db, clock, { TimeZone.UTC }, SeerahContent(open) { SeerahFixtures.JSON })
                .week(ReportWeek.of(seerah.today())).children.single().focus.kind
        db.childDao().get(ali)?.let { db.childDao().update(it.copy(tracks = setOf(Track.SEERAH))) }
        assertEquals(FocusKind.SEERAH, focus(null))
        assertEquals(FocusKind.PRAISE, focus(1..1))
    }

    @Test fun unknownLessonIsRejected() = runTest {
        val ali = ali()
        assertFailsWith<NoSuchElementException> { seerah.markStep(ali, 99, SeerahStep.HEARD) }
    }

    @Test fun readingTimeIsAboutOneThirtyWordsAMinute() = runTest {
        val lesson = seerah.library().lesson(1)
        assertEquals(10, lesson.wordCount)
        assertEquals(1, lesson.readMinutes)
    }
}
