package com.istiqamah.family.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.DuaStage
import com.istiqamah.family.domain.HifzRange
import com.istiqamah.family.domain.LessonProgress
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.QuranMode
import com.istiqamah.family.domain.QuranRules
import com.istiqamah.family.domain.QuranSessionType
import com.istiqamah.family.domain.RangeStage
import com.istiqamah.family.domain.RedemptionStatus
import com.istiqamah.family.domain.RewardScope
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.SalahStepStage
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.domain.Track
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/** One row in v1. The city is chosen by name; the app never asks for GPS. */
@Entity(tableName = "family")
data class FamilyEntity(
    @PrimaryKey val id: Long = SINGLE_FAMILY_ID,
    val pinHash: String,
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val calculationMethod: String,
    /** Not read by the app: the language is per phone, in [com.istiqamah.family.i18n.LanguageRepository]. */
    val language: String = "en",
    val starCap: Int,
    /** Added later: families from before the choice existed keep the earlier time they always had. */
    @ColumnInfo(defaultValue = "EARLIER") val asrTime: AsrTime = AsrTime.EARLIER,
) {
    companion object {
        const val SINGLE_FAMILY_ID = 1L
    }
}

@Serializable
@Entity(tableName = "child")
data class ChildEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val avatar: Avatar,
    val birthYear: Int,
    val ageBand: AgeBand,
    val tracks: Set<Track>,
    val targetPrayers: Set<Prayer>,
    val quranMode: QuranMode,
    val colour: Long,
    /** From age ten, the parent can let the child log in kid mode. Logs then wait for approval. */
    val selfLogging: Boolean,
    val sortOrder: Int,
)

/** One row per child per prayer per day. */
@Serializable
@Entity(
    tableName = "salah_log",
    indices = [Index(value = ["childId", "date", "prayer"], unique = true), Index("date")],
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class SalahLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val childId: Long,
    val date: LocalDate,
    val prayer: Prayer,
    val status: SalahStatus,
    val loggedBy: LoggedBy,
    val approved: Boolean,
    val loggedAtEpochMs: Long,
)

/**
 * Stars ledger. Earning entries are positive and keyed by their source, so correcting a log on
 * the same day replaces its entry rather than stacking a second one. Spending is the only
 * negative source. Balances are always rebuilt by summing this table.
 */
@Serializable
@Entity(
    tableName = "star_ledger",
    indices = [Index(value = ["childId", "source", "sourceId"], unique = true), Index(value = ["childId", "date"])],
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class StarLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val childId: Long,
    val date: LocalDate,
    val source: StarSource,
    val sourceId: String,
    val stars: Int,
)

/** A child's Quran plan. Created at setup; [mode] mirrors [ChildEntity.quranMode]. */
@Serializable
@Entity(
    tableName = "quran_plan",
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class QuranPlanEntity(
    @PrimaryKey val childId: Long,
    val mode: QuranMode,
    /** Reading mode: pages a day. */
    val dailyGoal: Int = QuranRules.DEFAULT_DAILY_PAGES,
    /** Qaida mode: the current Noorani Qaida lesson, 1 to 17. */
    val qaidaLesson: Int = 1,
    /** Hifz mode: surah numbers in the order the child will learn them. */
    val hifzPath: List<Int> = QuranRules.DEFAULT_HIFZ_PATH,
)

/** A span of ayahs being learnt or already memorised. */
@Serializable
@Entity(
    tableName = "quran_range",
    indices = [Index("childId"), Index(value = ["childId", "nextReview"])],
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class QuranRangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val childId: Long,
    val surah: Int,
    val ayahFrom: Int,
    val ayahTo: Int,
    val stage: RangeStage,
    val startedOn: LocalDate,
    val memorisedOn: LocalDate? = null,
    val nextReview: LocalDate? = null,
    /** How many revisions have been done since memorising. */
    val reviewStep: Int = 0,
    /** Position of the surah on the path when the range was started. */
    val pathOrder: Int,
) {
    fun toRule() = HifzRange(surah, ayahFrom, ayahTo, stage, memorisedOn)
    val label: String get() = QuranRules.label(surah, ayahFrom, ayahTo)
}

/** One Quran session. Qaida, reading and hifz practice have at most one row per child per day. */
@Serializable
@Entity(
    tableName = "quran_session",
    indices = [Index(value = ["childId", "date"])],
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class QuranSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val childId: Long,
    val date: LocalDate,
    val type: QuranSessionType,
    /** Qaida: the lesson. Reading: pages. Hifz practice and revision: 1. */
    val amount: Int,
    val rangeId: Long? = null,
    val teacherNote: String = "",
)

/** A child's progress on one Seerah lesson. Each step's date is set once; stars come with it. */
@Serializable
@Entity(
    tableName = "seerah_progress",
    primaryKeys = ["childId", "lessonId"],
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class SeerahProgressEntity(
    val childId: Long,
    val lessonId: Int,
    val heardOn: LocalDate? = null,
    val answeredOn: LocalDate? = null,
    val activityOn: LocalDate? = null,
) {
    fun toRule() = LessonProgress(lessonId, heardOn, answeredOn, activityOn)
}

/** A reward a parent offers. Archived rewards stay so spending history still names them. */
@Serializable
@Entity(
    tableName = "reward",
    indices = [Index("childId")],
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class RewardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val emoji: String,
    /** Stars to redeem it, or the pooled target for a family goal. */
    val price: Int,
    val scope: RewardScope,
    /** Only for [RewardScope.CHILD]. */
    val childId: Long? = null,
    val active: Boolean = true,
    val createdAt: Long,
)

/**
 * A child's request to spend stars. For a family goal it is a contribution of [price] stars.
 * Stars only move when a parent approves: a SPEND ledger entry of -price keyed by this id.
 */
@Serializable
@Entity(
    tableName = "redemption",
    indices = [Index("rewardId"), Index("childId"), Index("status")],
    foreignKeys = [
        ForeignKey(entity = RewardEntity::class, parentColumns = ["id"], childColumns = ["rewardId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class RedemptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rewardId: Long,
    val childId: Long,
    /** The price when asked, so a later price change doesn't alter a request. */
    val price: Int,
    val requestedAt: Long,
    val decidedAt: Long? = null,
    val status: RedemptionStatus = RedemptionStatus.PENDING,
)

/** A habit a parent chose for one child. Archived habits stay so past weeks still count them. */
@Serializable
@Entity(
    tableName = "good_deed",
    indices = [Index("childId")],
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class GoodDeedEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val childId: Long,
    val title: String,
    val emoji: String,
    val active: Boolean = true,
    val sortOrder: Int,
)

/** A habit done on one day. The key allows one tick per habit per day. */
@Serializable
@Entity(
    tableName = "good_deed_log",
    primaryKeys = ["childId", "deedId", "date"],
    indices = [Index("deedId"), Index("date")],
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = GoodDeedEntity::class, parentColumns = ["id"], childColumns = ["deedId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class GoodDeedLogEntity(val childId: Long, val deedId: Long, val date: LocalDate)

/** A child's progress on one bundled dua. No row means not started. */
@Serializable
@Entity(
    tableName = "dua_progress",
    primaryKeys = ["childId", "duaId"],
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class DuaProgressEntity(
    val childId: Long,
    val duaId: String,
    val stage: DuaStage,
    val memorisedOn: LocalDate? = null,
)

/** A quiz the child has finished. [doneOn] is the first time, when the stars came. */
@Serializable
@Entity(
    tableName = "quiz_progress",
    primaryKeys = ["childId", "quizId"],
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class QuizProgressEntity(
    val childId: Long,
    val quizId: String,
    val doneOn: LocalDate,
    /** The most questions answered right first time. */
    val best: Int,
)

/** A child's progress on one step of learning to pray. No row means not started. */
@Serializable
@Entity(
    tableName = "salah_step_progress",
    primaryKeys = ["childId", "stepId"],
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class SalahStepProgressEntity(
    val childId: Long,
    val stepId: String,
    val stage: SalahStepStage,
    val learntOn: LocalDate? = null,
)

/**
 * The prayers a child was aiming for on the days up to and including [until]. Written when a parent
 * changes the target, so lanterns and badges already earned are never judged by the new one.
 */
@Serializable
@Entity(
    tableName = "past_target",
    primaryKeys = ["childId", "until"],
    foreignKeys = [
        ForeignKey(entity = ChildEntity::class, parentColumns = ["id"], childColumns = ["childId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class PastTargetEntity(
    val childId: Long,
    val until: LocalDate,
    val prayers: Set<Prayer>,
)

/** The parent's star values: one row, or none while they are the defaults. The daily cap is on [FamilyEntity]. */
@Serializable
@Entity(tableName = "star_values")
data class StarValuesEntity(
    @PrimaryKey val id: Long = FamilyEntity.SINGLE_FAMILY_ID,
    val prayed: Int,
    val prayedWithFamily: Int,
    val prayedLate: Int,
    val quranSession: Int,
    val hifzMemorised: Int,
    val revisionOnTime: Int,
    val seerahHeard: Int,
    val seerahAnswered: Int,
    val seerahActivity: Int,
    val goodDeed: Int,
    val duaMemorised: Int,
    val salahStepLearnt: Int,
    /** Added later: the default is for values saved before, in the table and in backups. */
    @ColumnInfo(defaultValue = "3") val quizFinished: Int = 3,
) {
    constructor(rules: StarRules) : this(
        prayed = rules.prayed,
        prayedWithFamily = rules.prayedWithFamily,
        prayedLate = rules.prayedLate,
        quranSession = rules.quranSession,
        hifzMemorised = rules.hifzMemorised,
        revisionOnTime = rules.revisionOnTime,
        seerahHeard = rules.seerahHeard,
        seerahAnswered = rules.seerahAnswered,
        seerahActivity = rules.seerahActivity,
        goodDeed = rules.goodDeed,
        duaMemorised = rules.duaMemorised,
        salahStepLearnt = rules.salahStepLearnt,
        quizFinished = rules.quizFinished,
    )

    fun toRules(dailyCap: Int) = StarRules(
        prayed = prayed,
        prayedWithFamily = prayedWithFamily,
        prayedLate = prayedLate,
        quranSession = quranSession,
        hifzMemorised = hifzMemorised,
        revisionOnTime = revisionOnTime,
        seerahHeard = seerahHeard,
        seerahAnswered = seerahAnswered,
        seerahActivity = seerahActivity,
        goodDeed = goodDeed,
        duaMemorised = duaMemorised,
        salahStepLearnt = salahStepLearnt,
        quizFinished = quizFinished,
        dailyCap = dailyCap,
    )
}
