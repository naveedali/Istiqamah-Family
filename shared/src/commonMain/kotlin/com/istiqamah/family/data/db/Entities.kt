package com.istiqamah.family.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.HifzRange
import com.istiqamah.family.domain.LessonProgress
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.QuranMode
import com.istiqamah.family.domain.QuranRules
import com.istiqamah.family.domain.QuranSessionType
import com.istiqamah.family.domain.RangeStage
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.domain.Track
import kotlinx.datetime.LocalDate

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
    val language: String = "en",
    val starCap: Int,
) {
    companion object {
        const val SINGLE_FAMILY_ID = 1L
    }
}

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
