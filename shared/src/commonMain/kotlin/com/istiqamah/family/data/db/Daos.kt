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

    /** Everything recorded for the child goes too (foreign keys cascade). */
    @Query("DELETE FROM child WHERE id = :id")
    suspend fun delete(id: Long)

    /** Keeps the first entry for a day: changing a target twice in one day has one "before". */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPastTarget(target: PastTargetEntity)

    @Query("SELECT * FROM past_target WHERE childId = :childId")
    fun observePastTargets(childId: Long): Flow<List<PastTargetEntity>>

    @Query("SELECT * FROM past_target WHERE childId = :childId")
    suspend fun pastTargets(childId: Long): List<PastTargetEntity>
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

    @Query("SELECT * FROM salah_log WHERE date BETWEEN :from AND :to")
    suspend fun between(from: LocalDate, to: LocalDate): List<SalahLogEntity>

    @Query("SELECT * FROM salah_log WHERE childId = :childId")
    fun observeForChild(childId: Long): Flow<List<SalahLogEntity>>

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

    @Query(
        "SELECT childId, COALESCE(SUM(CASE WHEN stars > 0 THEN stars ELSE 0 END), 0) AS earned, " +
            "COALESCE(SUM(CASE WHEN stars < 0 THEN -stars ELSE 0 END), 0) AS spent FROM star_ledger GROUP BY childId",
    )
    fun observeTotals(): Flow<List<ChildStarTotals>>

    @Query("SELECT COALESCE(SUM(stars), 0) FROM star_ledger WHERE childId = :childId")
    suspend fun balance(childId: Long): Int

    @Query("SELECT childId, COALESCE(SUM(stars), 0) AS balance FROM star_ledger GROUP BY childId")
    fun observeBalances(): Flow<List<ChildBalance>>

    @Query("SELECT * FROM star_ledger WHERE date BETWEEN :from AND :to")
    suspend fun between(from: LocalDate, to: LocalDate): List<StarLedgerEntity>

    @Query("SELECT childId, COALESCE(SUM(stars), 0) AS balance FROM star_ledger WHERE date <= :to GROUP BY childId")
    suspend fun balancesUpTo(to: LocalDate): List<ChildBalance>

    @Query("SELECT * FROM star_ledger WHERE childId = :childId ORDER BY date DESC, id DESC")
    fun observeHistory(childId: Long): Flow<List<StarLedgerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: StarLedgerEntity)

    @Query("DELETE FROM star_ledger WHERE childId = :childId AND source = :source AND sourceId = :sourceId AND stars > 0")
    suspend fun removeEarning(childId: Long, source: com.istiqamah.family.domain.StarSource, sourceId: String)
}

data class ChildBalance(val childId: Long, val balance: Int)

data class ChildDate(val childId: Long, val date: LocalDate)

/** Earned counts positive entries, spent the SPEND entries; the balance is their difference. */
data class ChildStarTotals(val childId: Long, val earned: Int, val spent: Int) {
    val balance: Int get() = earned - spent
}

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

    @Query("SELECT * FROM quran_session WHERE date BETWEEN :from AND :to")
    suspend fun sessionsBetween(from: LocalDate, to: LocalDate): List<QuranSessionEntity>

    @Query("SELECT childId, MAX(date) AS date FROM quran_session WHERE date <= :to AND amount > 0 GROUP BY childId")
    suspend fun lastSessionDates(to: LocalDate): List<ChildDate>

    @Query("SELECT * FROM quran_range")
    suspend fun allRanges(): List<QuranRangeEntity>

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

    @Query("SELECT * FROM seerah_progress")
    suspend fun allProgress(): List<SeerahProgressEntity>

    @Query("SELECT * FROM seerah_progress WHERE childId = :childId AND lessonId = :lessonId")
    suspend fun progress(childId: Long, lessonId: Int): SeerahProgressEntity?

    @Upsert
    suspend fun upsert(progress: SeerahProgressEntity)
}

@Dao
interface RewardDao {
    @Query("SELECT * FROM reward ORDER BY active DESC, price, id")
    fun observeRewards(): Flow<List<RewardEntity>>

    @Query("SELECT * FROM reward WHERE id = :id")
    suspend fun reward(id: Long): RewardEntity?

    @Query("SELECT * FROM reward WHERE scope = 'CHILD' AND childId = :childId AND active = 1")
    suspend fun childRewards(childId: Long): List<RewardEntity>

    @Insert
    suspend fun insertReward(reward: RewardEntity): Long

    @Update
    suspend fun updateReward(reward: RewardEntity)

    @Query("SELECT * FROM redemption ORDER BY requestedAt DESC, id DESC")
    fun observeRedemptions(): Flow<List<RedemptionEntity>>

    @Query("SELECT * FROM redemption WHERE id = :id")
    suspend fun redemption(id: Long): RedemptionEntity?

    @Query("SELECT * FROM redemption WHERE childId = :childId AND status = 'PENDING'")
    suspend fun pendingFor(childId: Long): List<RedemptionEntity>

    @Query("SELECT * FROM redemption WHERE rewardId = :rewardId AND status = 'PENDING'")
    suspend fun pendingForReward(rewardId: Long): List<RedemptionEntity>

    @Insert
    suspend fun insertRedemption(redemption: RedemptionEntity): Long

    @Update
    suspend fun updateRedemption(redemption: RedemptionEntity)
}

@Dao
interface GoodDeedDao {
    @Query("SELECT * FROM good_deed WHERE childId = :childId ORDER BY sortOrder, id")
    fun observeDeeds(childId: Long): Flow<List<GoodDeedEntity>>

    @Query("SELECT * FROM good_deed WHERE active = 1")
    fun observeAllActive(): Flow<List<GoodDeedEntity>>

    @Query("SELECT * FROM good_deed WHERE childId = :childId ORDER BY sortOrder, id")
    suspend fun deeds(childId: Long): List<GoodDeedEntity>

    @Query("SELECT * FROM good_deed WHERE id = :id")
    suspend fun deed(id: Long): GoodDeedEntity?

    @Insert
    suspend fun insertDeed(deed: GoodDeedEntity): Long

    @Update
    suspend fun updateDeed(deed: GoodDeedEntity)

    @Query("SELECT * FROM good_deed_log WHERE date = :date")
    fun observeLogsOn(date: LocalDate): Flow<List<GoodDeedLogEntity>>

    @Query("SELECT * FROM good_deed_log WHERE date BETWEEN :from AND :to")
    suspend fun logsBetween(from: LocalDate, to: LocalDate): List<GoodDeedLogEntity>

    /** Returns -1 when the habit was already ticked that day. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLog(log: GoodDeedLogEntity): Long

    @Query("DELETE FROM good_deed_log WHERE childId = :childId AND deedId = :deedId AND date = :date")
    suspend fun deleteLog(childId: Long, deedId: Long, date: LocalDate)
}

@Dao
interface DuaDao {
    @Query("SELECT * FROM dua_progress WHERE childId = :childId")
    fun observeProgress(childId: Long): Flow<List<DuaProgressEntity>>

    @Query("SELECT * FROM dua_progress")
    fun observeAllProgress(): Flow<List<DuaProgressEntity>>

    @Query("SELECT * FROM dua_progress")
    suspend fun allProgress(): List<DuaProgressEntity>

    @Query("SELECT * FROM dua_progress WHERE childId = :childId AND duaId = :duaId")
    suspend fun progress(childId: Long, duaId: String): DuaProgressEntity?

    @Upsert
    suspend fun upsert(progress: DuaProgressEntity)

    @Query("DELETE FROM dua_progress WHERE childId = :childId AND duaId = :duaId")
    suspend fun delete(childId: Long, duaId: String)
}

@Dao
interface SalahLearningDao {
    @Query("SELECT * FROM salah_step_progress WHERE childId = :childId")
    fun observeProgress(childId: Long): Flow<List<SalahStepProgressEntity>>

    @Query("SELECT * FROM salah_step_progress")
    fun observeAllProgress(): Flow<List<SalahStepProgressEntity>>

    @Query("SELECT * FROM salah_step_progress")
    suspend fun allProgress(): List<SalahStepProgressEntity>

    @Query("SELECT * FROM salah_step_progress WHERE childId = :childId AND stepId = :stepId")
    suspend fun progress(childId: Long, stepId: String): SalahStepProgressEntity?

    @Upsert
    suspend fun upsert(progress: SalahStepProgressEntity)

    @Query("DELETE FROM salah_step_progress WHERE childId = :childId AND stepId = :stepId")
    suspend fun delete(childId: Long, stepId: String)
}

@Dao
interface QuizDao {
    @Query("SELECT * FROM quiz_progress WHERE childId = :childId")
    fun observeProgress(childId: Long): Flow<List<QuizProgressEntity>>

    @Query("SELECT * FROM quiz_progress WHERE doneOn BETWEEN :from AND :to")
    suspend fun doneBetween(from: LocalDate, to: LocalDate): List<QuizProgressEntity>

    @Query("SELECT * FROM quiz_progress WHERE childId = :childId AND quizId = :quizId")
    suspend fun progress(childId: Long, quizId: String): QuizProgressEntity?

    @Upsert
    suspend fun upsert(progress: QuizProgressEntity)
}

@Dao
interface StarValuesDao {
    @Query("SELECT * FROM star_values WHERE id = 1")
    fun observe(): Flow<StarValuesEntity?>

    @Query("SELECT * FROM star_values WHERE id = 1")
    suspend fun get(): StarValuesEntity?

    @Upsert
    suspend fun upsert(values: StarValuesEntity)
}

/** Whole tables, for saving and restoring a backup file. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM child")
    suspend fun children(): List<ChildEntity>

    @Query("SELECT * FROM past_target")
    suspend fun pastTargets(): List<PastTargetEntity>

    @Query("SELECT * FROM salah_log")
    suspend fun salahLogs(): List<SalahLogEntity>

    @Query("SELECT * FROM star_ledger")
    suspend fun starLedger(): List<StarLedgerEntity>

    @Query("SELECT * FROM quran_plan")
    suspend fun quranPlans(): List<QuranPlanEntity>

    @Query("SELECT * FROM quran_range")
    suspend fun quranRanges(): List<QuranRangeEntity>

    @Query("SELECT * FROM quran_session")
    suspend fun quranSessions(): List<QuranSessionEntity>

    @Query("SELECT * FROM seerah_progress")
    suspend fun seerahProgress(): List<SeerahProgressEntity>

    @Query("SELECT * FROM reward")
    suspend fun rewards(): List<RewardEntity>

    @Query("SELECT * FROM redemption")
    suspend fun redemptions(): List<RedemptionEntity>

    @Query("SELECT * FROM good_deed")
    suspend fun goodDeeds(): List<GoodDeedEntity>

    @Query("SELECT * FROM good_deed_log")
    suspend fun goodDeedLogs(): List<GoodDeedLogEntity>

    @Query("SELECT * FROM dua_progress")
    suspend fun duaProgress(): List<DuaProgressEntity>

    @Query("SELECT * FROM salah_step_progress")
    suspend fun salahSteps(): List<SalahStepProgressEntity>

    @Query("SELECT * FROM quiz_progress")
    suspend fun quizProgress(): List<QuizProgressEntity>

    @Insert
    suspend fun insertChildren(rows: List<ChildEntity>)

    @Insert
    suspend fun insertPastTargets(rows: List<PastTargetEntity>)

    @Insert
    suspend fun insertSalahLogs(rows: List<SalahLogEntity>)

    @Insert
    suspend fun insertStarLedger(rows: List<StarLedgerEntity>)

    @Insert
    suspend fun insertQuranPlans(rows: List<QuranPlanEntity>)

    @Insert
    suspend fun insertQuranRanges(rows: List<QuranRangeEntity>)

    @Insert
    suspend fun insertQuranSessions(rows: List<QuranSessionEntity>)

    @Insert
    suspend fun insertSeerahProgress(rows: List<SeerahProgressEntity>)

    @Insert
    suspend fun insertRewards(rows: List<RewardEntity>)

    @Insert
    suspend fun insertRedemptions(rows: List<RedemptionEntity>)

    @Insert
    suspend fun insertGoodDeeds(rows: List<GoodDeedEntity>)

    @Insert
    suspend fun insertGoodDeedLogs(rows: List<GoodDeedLogEntity>)

    @Insert
    suspend fun insertDuaProgress(rows: List<DuaProgressEntity>)

    @Insert
    suspend fun insertSalahSteps(rows: List<SalahStepProgressEntity>)

    @Insert
    suspend fun insertQuizProgress(rows: List<QuizProgressEntity>)

    /** Takes everything recorded for the children with it. */
    @Query("DELETE FROM child")
    suspend fun deleteChildren()

    @Query("DELETE FROM reward")
    suspend fun deleteRewards()

    @Query("DELETE FROM star_values")
    suspend fun deleteStarValues()
}
