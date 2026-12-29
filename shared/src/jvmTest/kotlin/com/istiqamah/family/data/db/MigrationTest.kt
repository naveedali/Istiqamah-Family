package com.istiqamah.family.data.db

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.istiqamah.family.data.QuranRepository
import com.istiqamah.family.domain.QuranMode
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
}
