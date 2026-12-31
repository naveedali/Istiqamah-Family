package com.istiqamah.family.data

import androidx.room.Room
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.configured
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.DeedDraft
import com.istiqamah.family.domain.DuaLibrary
import com.istiqamah.family.domain.DuaStage
import com.istiqamah.family.domain.GoodDeedRules
import com.istiqamah.family.domain.ReportWeek
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.domain.Track
import com.istiqamah.family.prayer.Cities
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
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone

class GoodDeedsAndDuasTest {
    private var now = Instant.parse("2026-12-30T14:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = this@GoodDeedsAndDuasTest.now
    }
    private lateinit var db: AppDatabase
    private lateinit var deeds: GoodDeedRepository
    private lateinit var duas: DuaRepository
    private var ali = 0L

    @BeforeTest fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder<AppDatabase>().configured()
        deeds = GoodDeedRepository(db, clock, { TimeZone.UTC })
        duas = DuaRepository(db, DuaContent(), clock, { TimeZone.UTC })
        FamilyRepository(db, clock, { TimeZone.UTC }).completeSetup(
            pin = "1234",
            city = Cities.all.first { it.name == "London" },
            children = listOf(ChildDraft("Ali", Avatar.STAR, birthYear = 2015), ChildDraft("Sara", Avatar.MOON, birthYear = 2018)),
        )
        ali = db.childDao().getAll().first().id
    }

    @AfterTest fun tearDown() = db.close()

    private suspend fun balance() = db.starLedgerDao().balance(ali)
    private suspend fun day() = assertNotNull(deeds.day(ali, deeds.today()).first())
    private suspend fun add(title: String): Long {
        deeds.add(ali, DeedDraft(title, "⭐"))
        return day().active.first { it.title == title }.id
    }

    @Test fun theTrackCanBeSwitchedOnAfterSetupAndOffAgain() = runTest {
        assertFalse(day().enabled)
        deeds.setEnabled(ali, true)
        val habit = add("Help at home")
        deeds.setEnabled(ali, false)
        assertFalse(day().enabled)
        assertEquals(setOf(Track.SALAH, Track.QURAN, Track.SEERAH), day().child.tracks, "other tracks stay")
        assertEquals(listOf(habit), day().active.map { it.id }, "habits are kept")
    }

    @Test fun aTickEarnsOneStarADayAndUntickingTakesItBack() = runTest {
        val habit = add("Help at home")
        val result = deeds.tick(ali, habit)
        assertEquals(1, result.starsAwarded)
        assertTrue(result.praise.isNotBlank())
        assertEquals(0, deeds.tick(ali, habit).starsAwarded, "ticking again earns nothing")
        assertEquals(1, balance())
        deeds.untick(ali, habit)
        assertEquals(0, balance())
        assertTrue(day().done.isEmpty())
        deeds.tick(ali, habit)
        now += 1.days
        assertTrue(day().done.isEmpty(), "a new day starts unticked")
        deeds.untick(ali, habit)
        assertEquals(1, balance(), "yesterday's star is safe")
        deeds.tick(ali, habit)
        assertEquals(2, balance())
    }

    @Test fun habitsRespectTheDailyCap() = runTest {
        db.familyDao().upsert(assertNotNull(db.familyDao().get()).copy(starCap = 1))
        deeds.tick(ali, add("One"))
        val second = deeds.tick(ali, add("Two"))
        assertEquals(0, second.starsAwarded)
        assertEquals(1, second.cappedBy)
        assertEquals(2, day().done.size, "the deed still counts as done")
    }

    @Test fun habitsCanBeOrderedArchivedAndBroughtBack() = runTest {
        val a = add("A")
        val b = add("B")
        val c = add("C")
        deeds.move(c, -1)
        assertEquals(listOf(a, c, b), day().active.map { it.id })
        deeds.move(a, -1)
        assertEquals(listOf(a, c, b), day().active.map { it.id }, "the first can't move up")
        deeds.archive(c)
        deeds.move(b, -1)
        assertEquals(listOf(b, a), day().active.map { it.id }, "archived habits are skipped")
        deeds.add(ali, DeedDraft(" c ", "🌱"))
        assertEquals(listOf(b, a, c), day().active.map { it.id }, "the same habit returns, with its history")
        assertFailsWith<IllegalArgumentException> { deeds.archive(c).also { deeds.tick(ali, c) } }
    }

    @Test fun habitsAreLimitedNamedAndNotDuplicated() = runTest {
        assertFailsWith<IllegalArgumentException> { add("  ") }
        repeat(GoodDeedRules.MAX_ACTIVE) { add("Habit $it") }
        deeds.add(ali, DeedDraft("habit 0", "⭐"))
        assertEquals(GoodDeedRules.MAX_ACTIVE, day().active.size)
        assertFailsWith<IllegalArgumentException> { deeds.add(ali, DeedDraft("One more", "⭐")) }
    }

    @Test fun oneChildCantTickAnothersHabit() = runTest {
        val sara = db.childDao().getAll().last().id
        val habit = add("Help at home")
        assertFailsWith<IllegalArgumentException> { deeds.tick(sara, habit) }
    }

    @Test fun memorisingADuaEarnsOnceAndACorrectionTakesItBack() = runTest {
        val five = StarRules().duaMemorised
        assertEquals(0, duas.setStage(ali, "before-eating", DuaStage.LEARNING))
        assertEquals(five, duas.setStage(ali, "before-eating", DuaStage.MEMORISED))
        assertEquals(0, duas.setStage(ali, "before-eating", DuaStage.MEMORISED))
        assertEquals(five, balance())
        assertEquals(1, duas.journey(ali).first()?.memorised)
        assertEquals(mapOf(ali to 1), duas.memorisedCounts().first())
        duas.setStage(ali, "before-eating", DuaStage.LEARNING)
        assertEquals(0, balance())
        duas.setStage(ali, "before-eating", null)
        assertTrue(db.duaDao().allProgress().isEmpty())
        assertFailsWith<IllegalArgumentException> { duas.setStage(ali, "no-such-dua", DuaStage.LEARNING) }
    }

    @Test fun theWeeklyReportCountsDeedsAndDuas() = runTest {
        val a = add("A")
        val b = add("B")
        deeds.tick(ali, a)
        deeds.tick(ali, b)
        deeds.archive(b)
        now += 1.days
        deeds.tick(ali, a)
        duas.setStage(ali, "waking-up", DuaStage.MEMORISED)
        val report = ReportRepository(db, clock, { TimeZone.UTC }).week(ReportWeek.of(deeds.today()))
        assertEquals(GoodDeedsWeek(done = 3, duasMemorised = 1), report.children.first().goodDeeds)
        assertEquals(GoodDeedsWeek(0, 0), report.children.last().goodDeeds)
    }
}

/** Checks the bundled duas, so a replacement file from a teacher can't break the app. */
class DuaContentTest {
    private val library = DuaLibrary.parse(File("src/commonMain/composeResources/files/duas/en.json").readText())

    @Test fun everyDuaIsComplete() {
        assertEquals(17, library.duas.size)
        assertEquals(library.duas.size, library.duas.map { it.id }.toSet().size, "ids are unique")
        library.duas.forEach { dua ->
            assertTrue(dua.arabic.any { it in '\u0621'..'\u064A' }, "${dua.id} has Arabic")
            assertFalse(dua.arabic.any { it in 'A'..'z' }, "${dua.id} Arabic has no Latin letters")
            assertTrue(listOf(dua.title, dua.emoji, dua.transliteration.orEmpty(), dua.meaning, dua.source).all { it.isNotBlank() }, dua.id)
            assertFalse(dua.reviewed, "${dua.id}: only a teacher marks a dua reviewed")
        }
    }

    @Test fun theAppLoadsTheBundledFile() = runTest {
        assertEquals(library, DuaContent().library())
    }
}
