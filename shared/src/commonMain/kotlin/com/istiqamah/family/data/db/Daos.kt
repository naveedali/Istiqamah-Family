package com.istiqamah.family.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

@Dao
interface FamilyDao {
    @Query("SELECT * FROM family WHERE id = 1")
    fun observe(): Flow<FamilyEntity?>

    @Query("SELECT * FROM family WHERE id = 1")
    suspend fun get(): FamilyEntity?

    @Upsert
    suspend fun upsert(family: FamilyEntity)
}

@Dao
interface ChildDao {
    @Query("SELECT * FROM child ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<ChildEntity>>

    @Query("SELECT * FROM child ORDER BY sortOrder, id")
    suspend fun getAll(): List<ChildEntity>

    @Query("SELECT * FROM child WHERE id = :id")
    fun observe(id: Long): Flow<ChildEntity?>

    @Query("SELECT * FROM child WHERE id = :id")
    suspend fun get(id: Long): ChildEntity?

    @Query("SELECT COUNT(*) FROM child")
    suspend fun count(): Int

    @Insert
    suspend fun insert(child: ChildEntity): Long

    @Update
    suspend fun update(child: ChildEntity)
}

@Dao
interface SalahLogDao {
    @Query("SELECT * FROM salah_log WHERE date = :date")
    fun observeForDate(date: LocalDate): Flow<List<SalahLogEntity>>

    @Query("SELECT * FROM salah_log WHERE childId = :childId AND date BETWEEN :from AND :to")
    fun observeForChildBetween(childId: Long, from: LocalDate, to: LocalDate): Flow<List<SalahLogEntity>>

    @Query("SELECT * FROM salah_log WHERE childId = :childId AND date = :date AND prayer = :prayer")
    suspend fun find(childId: Long, date: LocalDate, prayer: com.istiqamah.family.domain.Prayer): SalahLogEntity?

    @Query("SELECT * FROM salah_log WHERE childId = :childId AND date = :date")
    suspend fun forChildOn(childId: Long, date: LocalDate): List<SalahLogEntity>

    @Query("SELECT * FROM salah_log WHERE id = :id")
    suspend fun get(id: Long): SalahLogEntity?

    @Query("SELECT * FROM salah_log WHERE approved = 0 ORDER BY loggedAtEpochMs")
    fun observePending(): Flow<List<SalahLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: SalahLogEntity): Long

    @Query("DELETE FROM salah_log WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface StarLedgerDao {
    @Query("SELECT COALESCE(SUM(stars), 0) FROM star_ledger WHERE childId = :childId AND date = :date AND stars > 0")
    fun observeEarnedOn(childId: Long, date: LocalDate): Flow<Int>

    @Query(
        "SELECT COALESCE(SUM(stars), 0) FROM star_ledger WHERE childId = :childId AND date = :date AND stars > 0 " +
            "AND NOT (source = :source AND sourceId = :sourceId)",
    )
    suspend fun earnedOnExcluding(childId: Long, date: LocalDate, source: com.istiqamah.family.domain.StarSource, sourceId: String): Int

    @Query("SELECT COALESCE(SUM(stars), 0) FROM star_ledger WHERE childId = :childId")
    fun observeBalance(childId: Long): Flow<Int>

    @Query("SELECT childId, COALESCE(SUM(stars), 0) AS balance FROM star_ledger GROUP BY childId")
    fun observeBalances(): Flow<List<ChildBalance>>

    @Query("SELECT * FROM star_ledger WHERE childId = :childId ORDER BY date DESC, id DESC")
    fun observeHistory(childId: Long): Flow<List<StarLedgerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: StarLedgerEntity)

    @Query("DELETE FROM star_ledger WHERE childId = :childId AND source = :source AND sourceId = :sourceId AND stars > 0")
    suspend fun removeEarning(childId: Long, source: com.istiqamah.family.domain.StarSource, sourceId: String)
}

data class ChildBalance(val childId: Long, val balance: Int)

@Dao
interface QuranDao {
    @Query("SELECT * FROM quran_plan WHERE childId = :childId")
    fun observePlan(childId: Long): Flow<QuranPlanEntity?>

    @Query("SELECT * FROM quran_plan")
    fun observePlans(): Flow<List<QuranPlanEntity>>

    @Query("SELECT * FROM quran_plan WHERE childId = :childId")
    suspend fun plan(childId: Long): QuranPlanEntity?

    @Upsert
    suspend fun upsertPlan(plan: QuranPlanEntity)

    @Query("SELECT * FROM quran_range WHERE childId = :childId ORDER BY pathOrder, surah, ayahFrom")
    fun observeRanges(childId: Long): Flow<List<QuranRangeEntity>>

    @Query("SELECT * FROM quran_range ORDER BY pathOrder, surah, ayahFrom")
    fun observeAllRanges(): Flow<List<QuranRangeEntity>>

    @Query("SELECT * FROM quran_range WHERE childId = :childId")
    suspend fun ranges(childId: Long): List<QuranRangeEntity>

    @Query("SELECT * FROM quran_range WHERE id = :id")
    suspend fun range(id: Long): QuranRangeEntity?

    @Insert
    suspend fun insertRange(range: QuranRangeEntity): Long

    @Update
    suspend fun updateRange(range: QuranRangeEntity)

    @Query("SELECT * FROM quran_session WHERE childId = :childId AND date = :date ORDER BY id")
    fun observeSessionsOn(childId: Long, date: LocalDate): Flow<List<QuranSessionEntity>>

    @Query("SELECT * FROM quran_session WHERE date = :date")
    fun observeAllSessionsOn(date: LocalDate): Flow<List<QuranSessionEntity>>

    @Query("SELECT * FROM quran_session WHERE childId = :childId AND date = :date AND type = :type LIMIT 1")
    suspend fun session(childId: Long, date: LocalDate, type: com.istiqamah.family.domain.QuranSessionType): QuranSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: QuranSessionEntity): Long
}

@Dao
interface SeerahDao {
    @Query("SELECT * FROM seerah_progress WHERE childId = :childId")
    fun observeProgress(childId: Long): Flow<List<SeerahProgressEntity>>

    @Query("SELECT * FROM seerah_progress")
    fun observeAllProgress(): Flow<List<SeerahProgressEntity>>

    @Query("SELECT * FROM seerah_progress WHERE childId = :childId AND lessonId = :lessonId")
    suspend fun progress(childId: Long, lessonId: Int): SeerahProgressEntity?

    @Upsert
    suspend fun upsert(progress: SeerahProgressEntity)
}
