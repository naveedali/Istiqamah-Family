package com.istiqamah.family.data.db

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.GoodDeedRepository
import com.istiqamah.family.data.QuranRepository
import com.istiqamah.family.data.QuizRepository
import com.istiqamah.family.data.SalahLearningRepository
import com.istiqamah.family.data.SeerahContent
import com.istiqamah.family.data.SeerahFixtures
import com.istiqamah.family.data.SeerahRepository
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.domain.DeedDraft
import com.istiqamah.family.domain.QuranMode
import com.istiqamah.family.domain.SalahStepStage
import com.istiqamah.family.domain.StarRules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class MigrationTest {
    private val dir = Files.createTempDirectory("istiqamah-migration").toFile()
    private val dbFile = File(dir, "migration-test.db")

    private val helper = MigrationTestHelper(
        schemaDirectoryPath = File("schemas").toPath(),
        databasePath = dbFile.toPath(),
        driver = BundledSQLiteDriver(),
        databaseClass = AppDatabase::class,
    )

    @AfterTest fun tearDown() {
        dir.deleteRecursively()
    }

    @Test fun version1DataSurvivesAndChildrenGetAPlanOnFirstUse() = runTest {
        helper.createDatabase(1).apply {
            execSQL(
                "INSERT INTO child (id, name, avatar, birthYear, ageBand, tracks, targetPrayers, quranMode, colour, selfLogging, sortOrder) " +
                    "VALUES (1, 'Ali', 'STAR', 2015, 'YOUNG_PRACTISER', 'SALAH,QURAN', 'FAJR,DHUHR', 'QAIDA', 0, 0, 0)",
            )
            close()
        }
        helper.runMigrationsAndValidate(2).close()
        helper.runMigrationsAndValidate(3).close()
        helper.runMigrationsAndValidate(4).close()
        helper.runMigrationsAndValidate(5).close()
        helper.runMigrationsAndValidate(6).close()
        helper.runMigrationsAndValidate(7).close()
        helper.runMigrationsAndValidate(8).close()
        helper.runMigrationsAndValidate(9).close()

        val db = Room.databaseBuilder<AppDatabase>(name = dbFile.absolutePath).configured()
        try {
            val quran = QuranRepository(db)
            val journey = assertNotNull(quran.journey(1, LocalDate(2026, 12, 20)).first())
            assertEquals("Ali", journey.child.name)
            assertEquals(QuranMode.QAIDA, journey.mode, "plan defaults to the child's v1 Quran mode")
            quran.logQaidaPractice(1)
            assertEquals(QuranMode.QAIDA, db.quranDao().plan(1)?.mode, "the plan row is created on first use")
        } finally {
            db.close()
        }
    }

    @Test fun version2QuranDataSurvivesAndSeerahStartsEmpty() = runTest {
        helper.createDatabase(2).apply {
            execSQL(
                "INSERT INTO child (id, name, avatar, birthYear, ageBand, tracks, targetPrayers, quranMode, colour, selfLogging, sortOrder) " +
                    "VALUES (1, 'Ali', 'STAR', 2015, 'YOUNG_PRACTISER', 'SALAH,QURAN,SEERAH', 'FAJR,DHUHR', 'HIFZ', 0, 0, 0)",
            )
            execSQL("INSERT INTO quran_plan (childId, mode, dailyGoal, qaidaLesson, hifzPath) VALUES (1, 'HIFZ', 2, 1, '1,114,113')")
            execSQL(
                "INSERT INTO quran_range (id, childId, surah, ayahFrom, ayahTo, stage, startedOn, memorisedOn, nextReview, reviewStep, pathOrder) " +
                    "VALUES (1, 1, 1, 1, 7, 'MEMORISED', '2026-12-01', '2026-12-05', '2026-12-06', 0, 0)",
            )
            close()
        }
        helper.runMigrationsAndValidate(3).close()
        helper.runMigrationsAndValidate(4).close()
        helper.runMigrationsAndValidate(5).close()
        helper.runMigrationsAndValidate(6).close()
        helper.runMigrationsAndValidate(7).close()
        helper.runMigrationsAndValidate(8).close()
        helper.runMigrationsAndValidate(9).close()

        val db = Room.databaseBuilder<AppDatabase>(name = dbFile.absolutePath).configured()
        try {
            assertEquals(listOf(1, 114, 113), db.quranDao().plan(1)?.hifzPath)
            assertEquals(1, db.quranDao().ranges(1).size)
            val seerah = SeerahRepository(db, SeerahContent { SeerahFixtures.JSON })
            val journey = assertNotNull(seerah.journey(1, LocalDate(2026, 12, 20)).first())
            assertEquals(0, journey.heardCount)
            assertEquals(1, journey.nextLesson?.id)
        } finally {
            db.close()
        }
    }

    @Test fun version3StarsAndSeerahSurviveAndRewardsStartEmpty() = runTest {
        helper.createDatabase(3).apply {
            execSQL(
                "INSERT INTO child (id, name, avatar, birthYear, ageBand, tracks, targetPrayers, quranMode, colour, selfLogging, sortOrder) " +
                    "VALUES (1, 'Ali', 'STAR', 2015, 'YOUNG_PRACTISER', 'SALAH,SEERAH', 'FAJR,DHUHR', 'HIFZ', 0, 0, 0)",
            )
            execSQL("INSERT INTO star_ledger (id, childId, date, source, sourceId, stars) VALUES (1, 1, '2026-12-20', 'SALAH', '2026-12-20:FAJR', 3)")
            execSQL("INSERT INTO seerah_progress (childId, lessonId, heardOn, answeredOn, activityOn) VALUES (1, 8, '2026-12-20', NULL, NULL)")
            close()
        }
        helper.runMigrationsAndValidate(4).close()
        helper.runMigrationsAndValidate(5).close()
        helper.runMigrationsAndValidate(6).close()
        helper.runMigrationsAndValidate(7).close()
        helper.runMigrationsAndValidate(8).close()
        helper.runMigrationsAndValidate(9).close()

        val db = Room.databaseBuilder<AppDatabase>(name = dbFile.absolutePath).configured()
        try {
            assertEquals(3, db.starLedgerDao().balance(1))
            assertEquals(LocalDate(2026, 12, 20), db.seerahDao().progress(1, 8)?.heardOn)
            assertEquals(0, db.rewardDao().observeRewards().first().size, "existing families get no rewards automatically")
        } finally {
            db.close()
        }
    }

    @Test fun version4RewardsAndStarsSurviveAndGoodDeedsStartEmpty() = runTest {
        helper.createDatabase(4).apply {
            execSQL(
                "INSERT INTO child (id, name, avatar, birthYear, ageBand, tracks, targetPrayers, quranMode, colour, selfLogging, sortOrder) " +
                    "VALUES (1, 'Ali', 'STAR', 2015, 'YOUNG_PRACTISER', 'SALAH,GOOD_DEEDS', 'FAJR,DHUHR', 'HIFZ', 0, 0, 0)",
            )
            execSQL("INSERT INTO star_ledger (id, childId, date, source, sourceId, stars) VALUES (1, 1, '2026-12-20', 'SALAH', '2026-12-20:FAJR', 3)")
            execSQL("INSERT INTO reward (id, title, emoji, price, scope, childId, active, createdAt) VALUES (1, 'Park trip', '🌳', 80, 'SHARED', NULL, 1, 0)")
            close()
        }
        helper.runMigrationsAndValidate(5).close()
        helper.runMigrationsAndValidate(6).close()
        helper.runMigrationsAndValidate(7).close()
        helper.runMigrationsAndValidate(8).close()
        helper.runMigrationsAndValidate(9).close()

        val db = Room.databaseBuilder<AppDatabase>(name = dbFile.absolutePath).configured()
        try {
            assertEquals("Park trip", db.rewardDao().reward(1)?.title)
            val deeds = GoodDeedRepository(db)
            assertEquals(0, assertNotNull(deeds.day(1, deeds.today()).first()).all.size)
            deeds.add(1, DeedDraft("Help at home", "🧹"))
            deeds.tick(1, db.goodDeedDao().deeds(1).single().id)
            assertEquals(4, db.starLedgerDao().balance(1), "old stars plus the new one")
            assertEquals(0, db.duaDao().allProgress().size)
        } finally {
            db.close()
        }
    }

    @Test fun version5DuasAndStarsSurviveAndPrayerStepsStartEmpty() = runTest {
        helper.createDatabase(5).apply {
            execSQL(
                "INSERT INTO child (id, name, avatar, birthYear, ageBand, tracks, targetPrayers, quranMode, colour, selfLogging, sortOrder) " +
                    "VALUES (1, 'Ali', 'STAR', 2015, 'YOUNG_PRACTISER', 'SALAH,GOOD_DEEDS', 'FAJR,DHUHR', 'HIFZ', 0, 0, 0)",
            )
            execSQL("INSERT INTO star_ledger (id, childId, date, source, sourceId, stars) VALUES (1, 1, '2026-12-20', 'DUA_MEMORISED', 'waking-up', 5)")
            execSQL("INSERT INTO dua_progress (childId, duaId, stage, memorisedOn) VALUES (1, 'waking-up', 'MEMORISED', '2026-12-20')")
            close()
        }
        helper.runMigrationsAndValidate(6).close()
        helper.runMigrationsAndValidate(7).close()
        helper.runMigrationsAndValidate(8).close()
        helper.runMigrationsAndValidate(9).close()

        val db = Room.databaseBuilder<AppDatabase>(name = dbFile.absolutePath).configured()
        try {
            assertEquals(1, db.duaDao().allProgress().size)
            val learning = SalahLearningRepository(db)
            assertEquals(0, assertNotNull(learning.journey(1).first()).learnt)
            learning.setStage(1, "wudu-face", SalahStepStage.LEARNT)
            assertEquals(7, db.starLedgerDao().balance(1), "old stars plus the new ones")
        } finally {
            db.close()
        }
    }

    @Test fun version6StarsAndCapSurviveAndStarValuesStartAtTheDefaults() = runTest {
        helper.createDatabase(6).apply {
            execSQL(
                "INSERT INTO family (id, pinHash, cityName, latitude, longitude, timeZoneId, calculationMethod, language, starCap) " +
                    "VALUES (1, 'x', 'London, United Kingdom', 51.5, -0.1, 'Europe/London', 'MUSLIM_WORLD_LEAGUE', 'en', 25)",
            )
            execSQL(
                "INSERT INTO child (id, name, avatar, birthYear, ageBand, tracks, targetPrayers, quranMode, colour, selfLogging, sortOrder) " +
                    "VALUES (1, 'Ali', 'STAR', 2015, 'YOUNG_PRACTISER', 'SALAH', 'FAJR,DHUHR', 'HIFZ', 0, 0, 0)",
            )
            execSQL("INSERT INTO star_ledger (id, childId, date, source, sourceId, stars) VALUES (1, 1, '2026-12-20', 'SALAH', '2026-12-20:FAJR', 3)")
            close()
        }
        helper.runMigrationsAndValidate(7).close()
        helper.runMigrationsAndValidate(8).close()
        helper.runMigrationsAndValidate(9).close()

        val db = Room.databaseBuilder<AppDatabase>(name = dbFile.absolutePath).configured()
        try {
            assertEquals(3, db.starLedgerDao().balance(1))
            assertEquals(StarRules(dailyCap = 25), FamilyRepository(db).starRules.first())
            assertEquals(AsrTime.EARLIER, db.familyDao().get()?.asrTime, "existing families keep the Asr time they had")
            assertEquals(0, db.childDao().pastTargets(1).size)
        } finally {
            db.close()
        }
    }

    @Test fun version7StarValuesSurviveAndQuizzesStartEmpty() = runTest {
        val old = StarRules(prayed = 9)
        helper.createDatabase(7).apply {
            execSQL(
                "INSERT INTO child (id, name, avatar, birthYear, ageBand, tracks, targetPrayers, quranMode, colour, selfLogging, sortOrder) " +
                    "VALUES (1, 'Ali', 'STAR', 2015, 'YOUNG_PRACTISER', 'SEERAH', 'FAJR,DHUHR', 'HIFZ', 0, 0, 0)",
            )
            execSQL(
                "INSERT INTO star_values (id, prayed, prayedWithFamily, prayedLate, quranSession, hifzMemorised, revisionOnTime, " +
                    "seerahHeard, seerahAnswered, seerahActivity, goodDeed, duaMemorised, salahStepLearnt) VALUES (1, 9, 3, 1, 2, 10, 2, 2, 2, 3, 1, 5, 2)",
            )
            close()
        }
        helper.runMigrationsAndValidate(8).close()
        helper.runMigrationsAndValidate(9).close()

        val db = Room.databaseBuilder<AppDatabase>(name = dbFile.absolutePath).configured()
        try {
            assertEquals(old, FamilyRepository(db).starRules.first(), "the parent's values, and the default for quizzes")
            assertEquals(3, QuizRepository(db).finish(1, "yunus", 5).starsAwarded)
        } finally {
            db.close()
        }
    }
}
