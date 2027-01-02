package com.istiqamah.family.data

import androidx.room.Room
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.configured
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.QuizKind
import com.istiqamah.family.domain.ReportWeek
import com.istiqamah.family.domain.StarValue
import com.istiqamah.family.prayer.Cities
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone

/** Checks the bundled quizzes, so a replacement file from a teacher can't break the app. */
class QuizContentTest {
    @Test fun everyQuizIsComplete() = runTest {
        val library = QuizContent().library()
        val units = SeerahContent().library().units
        assertEquals(units.map { it.number }, library.seerah.map { it.unit }, "one quiz for each Seerah unit, in order")
        assertEquals(units.map { it.title }, library.seerah.map { it.title })
        assertEquals(library.quizzes.size, library.quizzes.map { it.id }.toSet().size)
        library.quizzes.forEach { quiz ->
            assertTrue(quiz.emoji.isNotBlank() && quiz.title.isNotBlank() && quiz.intro.isNotEmpty() && quiz.intro.all { it.isNotBlank() }, quiz.id)
            assertEquals(5, quiz.questions.size, quiz.id)
            assertFalse(quiz.reviewed, "${quiz.id}: only a teacher marks a quiz reviewed")
            quiz.questions.forEach { q ->
                val name = "${quiz.id}: ${q.ask}"
                assertTrue(q.ask.isNotBlank() && q.why.isNotBlank() && q.source.isNotBlank(), name)
                assertEquals(q.options.size, q.options.toSet().size, name)
                when (q.kind) {
                    QuizKind.CHOICE -> assertEquals(3, q.options.size, name)
                    QuizKind.ORDER -> assertEquals(4, q.options.size, name)
                    QuizKind.TRUE_FALSE -> assertEquals(0, q.options.size, name)
                }
            }
        }
    }
}

class QuizRepositoryTest {
    private val clock = object : Clock {
        override fun now(): Instant = Instant.parse("2027-01-02T10:00:00Z")
    }
    private lateinit var db: AppDatabase
    private lateinit var family: FamilyRepository
    private lateinit var quizzes: QuizRepository

    @BeforeTest fun setUp() {
        db = Room.inMemoryDatabaseBuilder<AppDatabase>().configured()
        family = FamilyRepository(db, clock, { TimeZone.UTC })
        quizzes = QuizRepository(db, clock = clock, timeZone = { TimeZone.UTC })
    }

    @AfterTest fun tearDown() = db.close()

    private suspend fun ali(): Long {
        family.completeSetup("1234", Cities.all.first { it.name == "London" }, listOf(ChildDraft("Ali", Avatar.STAR, birthYear = 2015)))
        return db.childDao().getAll().single().id
    }

    @Test fun starsComeOnceAndTheBestScoreStays() = runTest {
        val id = ali()
        assertEquals(3, quizzes.finish(id, "yunus", 2).starsAwarded)
        assertEquals(0, quizzes.finish(id, "yunus", 5).starsAwarded)
        quizzes.finish(id, "yunus", 1)
        assertEquals(3, db.starLedgerDao().balance(id))

        val journey = assertNotNull(quizzes.journey(id).first())
        assertEquals(mapOf("yunus" to 5), journey.best)
        assertEquals(1, journey.finished)
        assertEquals(1, ReportRepository(db, clock, { TimeZone.UTC }).week(ReportWeek.of(quizzes.today())).children.single().seerah.quizzes)
    }

    @Test fun theParentsStarValueIsUsed() = runTest {
        val id = ali()
        family.changeStarRules(StarValue.QUIZ.with(family.starRules.first(), 7))
        assertEquals(7, quizzes.finish(id, "nuh", 4).starsAwarded)
    }

    @Test fun unknownQuizzesAndScoresAreRefused() = runTest {
        val id = ali()
        assertFailsWith<IllegalArgumentException> { quizzes.finish(id, "nobody", 1) }
        assertFailsWith<IllegalArgumentException> { quizzes.finish(id, "nuh", 6) }
        assertEquals(0, db.starLedgerDao().balance(id))
    }
}
