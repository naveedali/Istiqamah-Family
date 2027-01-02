package com.istiqamah.family.data.db

import androidx.room.AutoMigration
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.TypeConverters
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

@Database(
    entities = [
        FamilyEntity::class, ChildEntity::class, SalahLogEntity::class, StarLedgerEntity::class,
        QuranPlanEntity::class, QuranRangeEntity::class, QuranSessionEntity::class, SeerahProgressEntity::class,
        RewardEntity::class, RedemptionEntity::class,
        GoodDeedEntity::class, GoodDeedLogEntity::class, DuaProgressEntity::class,
        SalahStepProgressEntity::class, QuizProgressEntity::class,
        PastTargetEntity::class, StarValuesEntity::class,
    ],
    version = AppDatabase.VERSION,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7), AutoMigration(from = 7, to = 8), AutoMigration(from = 8, to = 9)],
)
@TypeConverters(Converters::class)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun familyDao(): FamilyDao
    abstract fun childDao(): ChildDao
    abstract fun salahLogDao(): SalahLogDao
    abstract fun starLedgerDao(): StarLedgerDao
    abstract fun quranDao(): QuranDao
    abstract fun seerahDao(): SeerahDao
    abstract fun rewardDao(): RewardDao
    abstract fun goodDeedDao(): GoodDeedDao
    abstract fun duaDao(): DuaDao
    abstract fun salahLearningDao(): SalahLearningDao
    abstract fun quizDao(): QuizDao
    abstract fun starValuesDao(): StarValuesDao
    abstract fun backupDao(): BackupDao

    companion object {
        /** Also written into backup files, so an older app refuses a newer file. */
        const val VERSION = 9
        const val FILE_NAME = "istiqamah_family.db"
    }
}

// Room generates the actual implementations of this object for every platform.
@Suppress("NO_ACTUAL_FOR_EXPECT", "KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

fun RoomDatabase.Builder<AppDatabase>.configured(): AppDatabase =
    setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
