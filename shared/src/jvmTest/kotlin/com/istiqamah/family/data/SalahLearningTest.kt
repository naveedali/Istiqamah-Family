package com.istiqamah.family.data

import androidx.room.Room
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.configured
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.ReportWeek
import com.istiqamah.family.domain.SalahGuide
import com.istiqamah.family.domain.SalahStepStage
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.prayer.Cities
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import java.io.File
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

class SalahLearningTest {
    private val clock = object : Clock {
        override fun now(): Instant = Instant.parse("2026-12-30T14:00:00Z")
    }
    private lateinit var db: AppDatabase
    private lateinit var learning: SalahLearningRepository
    private var ali = 0L
    private var sara = 0L
    private val two = StarRules().salahStepLearnt

    @BeforeTest fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder<AppDatabase>().configured()
        learning = SalahLearningRepository(db, SalahLearningContent(), clock, { TimeZone.UTC })
        FamilyRepository(db, clock, { TimeZone.UTC }).completeSetup(
            pin = "1234",
            city = Cities.all.first { it.name == "London" },
            children = listOf(ChildDraft("Ali", Avatar.STAR, birthYear = 2015), ChildDraft("Sara", Avatar.MOON, birthYear = 2018)),
        )
        ali = db.childDao().getAll().first().id
        sara = db.childDao().getAll().last().id
    }

    @AfterTest fun tearDown() = db.close()

    private suspend fun journey(child: Long = ali) = assertNotNull(learning.journey(child).first())
    private suspend fun balance() = db.starLedgerDao().balance(ali)

    @Test fun learningAStepEarnsOnceAndACorrectionTakesItBack() = runTest {
        assertEquals(0, learning.setStage(ali, "wudu-face", SalahStepStage.LEARNING))
        assertEquals(two, learning.setStage(ali, "wudu-face", SalahStepStage.LEARNT))
        assertEquals(0, learning.setStage(ali, "wudu-face", SalahStepStage.LEARNT))
        assertEquals(two, balance())
        learning.setStage(ali, "wudu-face", SalahStepStage.LEARNING)
        assertEquals(0, balance())
        learning.setStage(ali, "wudu-face", null)
        assertTrue(db.salahLearningDao().allProgress().isEmpty())
        assertFailsWith<IllegalArgumentException> { learning.setStage(ali, "no-such-step", SalahStepStage.LEARNT) }
    }

    @Test fun progressIsPerChildAndPerSection() = runTest {
        learning.setStage(ali, "wudu-face", SalahStepStage.LEARNT)
        learning.setStage(ali, "wudu-hands", SalahStepStage.LEARNING)
        val mine = journey()
        assertEquals(1, mine.learnt)
        assertEquals(listOf(1, 0, 0, 0), mine.sections.map(mine::learntIn))
        assertEquals(0, journey(sara).learnt)
        assertEquals(
            mapOf(ali to "Learning to pray: 1 of ${mine.total} steps", sara to "Learning to pray: 0 of ${mine.total} steps"),
            learning.summaries().first(),
        )
    }

    @Test fun alreadyKnownMarksTheSectionWithoutStarsOrChangingEarlierOnes() = runTest {
        learning.setStage(ali, "wudu-face", SalahStepStage.LEARNT)
        learning.setStage(ali, "wudu-hands", SalahStepStage.LEARNING)
        learning.markAlreadyKnown(ali, "wudu")
        val mine = journey()
        assertEquals(mine.sections.first().steps.size, mine.learnt)
        assertEquals(two, balance(), "only the step learnt in the app earned stars")
        assertFailsWith<IllegalArgumentException> { learning.markAlreadyKnown(ali, "nope") }
    }

    @Test fun aStepLearntAtTheDailyCapStillCounts() = runTest {
        db.familyDao().upsert(assertNotNull(db.familyDao().get()).copy(starCap = 1))
        assertEquals(1, learning.setStage(ali, "wudu-face", SalahStepStage.LEARNT))
        assertEquals(0, learning.setStage(ali, "wudu-hands", SalahStepStage.LEARNT))
        assertEquals(2, journey().learnt)
    }

    @Test fun theWeeklyReportCountsOnlyStepsLearntThisWeek() = runTest {
        learning.setStage(ali, "adhan-takbir", SalahStepStage.LEARNT)
        learning.markAlreadyKnown(ali, "wudu")
        val report = ReportRepository(db, clock, { TimeZone.UTC }).week(ReportWeek.of(learning.today()))
        assertEquals(listOf(1, 0), report.children.map { it.salahStepsLearnt })
    }
}

/** Checks the bundled steps, so a replacement file from a teacher can't break the app. */
class SalahGuideContentTest {
    private val guide = SalahGuide.parse(File("src/commonMain/composeResources/files/salah/en.json").readText())

    @Test fun everyStepIsComplete() {
        assertEquals(listOf("wudu", "adhan", "positions", "words"), guide.sections.map { it.id })
        assertEquals(guide.steps.size, guide.steps.map { it.id }.toSet().size, "ids are unique")
        guide.steps.forEach { step ->
            assertTrue(step.title.isNotBlank() && step.how.isNotBlank(), step.id)
            assertTrue(step.emoji != null || step.pose != null, "${step.id} has a picture")
            assertFalse(step.reviewed, "${step.id}: only a teacher marks a step reviewed")
            val words = listOfNotNull(step.arabic, step.transliteration, step.meaning)
            assertTrue(words.isEmpty() || words.size == 3, "${step.id} has its Arabic, transliteration and meaning together")
            step.arabic?.let { arabic ->
                assertTrue(arabic.any { it in '\u0621'..'\u064A' }, "${step.id} has Arabic")
                assertFalse(arabic.any { it in 'A'..'z' }, "${step.id} Arabic has no Latin letters")
                assertNotNull(step.source, "${step.id} names a source")
            }
        }
        assertTrue(guide.sections.last().steps.all { it.arabic != null }, "every recitation has its words")
    }

    @Test fun theAppLoadsTheBundledFile() = runTest {
        assertEquals(guide, SalahLearningContent().guide())
    }
}
