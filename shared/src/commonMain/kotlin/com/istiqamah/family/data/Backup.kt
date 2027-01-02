package com.istiqamah.family.data

import com.batoulapps.adhan2.CalculationMethod
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.data.db.DuaProgressEntity
import com.istiqamah.family.data.db.FamilyEntity
import com.istiqamah.family.data.db.GoodDeedEntity
import com.istiqamah.family.data.db.GoodDeedLogEntity
import com.istiqamah.family.data.db.PastTargetEntity
import com.istiqamah.family.data.db.QuizProgressEntity
import com.istiqamah.family.data.db.QuranPlanEntity
import com.istiqamah.family.data.db.QuranRangeEntity
import com.istiqamah.family.data.db.QuranSessionEntity
import com.istiqamah.family.data.db.RedemptionEntity
import com.istiqamah.family.data.db.RewardEntity
import com.istiqamah.family.data.db.SalahLogEntity
import com.istiqamah.family.data.db.SalahStepProgressEntity
import com.istiqamah.family.data.db.SeerahProgressEntity
import com.istiqamah.family.data.db.StarLedgerEntity
import com.istiqamah.family.data.db.StarValuesEntity
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.QuranRules
import com.istiqamah.family.domain.ReminderSettings
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.domain.TipFrequency
import com.istiqamah.family.domain.TipTime
import com.istiqamah.family.i18n.Language
import com.istiqamah.family.i18n.joinNames
import com.istiqamah.family.i18n.t
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Everything in a backup file. The tables are stored as they are, so a new column needs a default
 * value for older files to keep opening. The parent PIN is never written: a four-digit PIN could be
 * worked out from its hash, and restoring keeps or asks for the PIN of the phone it is restored on.
 */
@Serializable
data class Backup(
    val app: String,
    /** The database version of the app that wrote the file. */
    val version: Int,
    val savedOn: LocalDate,
    val family: BackupFamily,
    val children: List<ChildEntity>,
    val starValues: StarValuesEntity? = null,
    val pastTargets: List<PastTargetEntity> = emptyList(),
    val salahLogs: List<SalahLogEntity> = emptyList(),
    val starLedger: List<StarLedgerEntity> = emptyList(),
    val quranPlans: List<QuranPlanEntity> = emptyList(),
    val quranRanges: List<QuranRangeEntity> = emptyList(),
    val quranSessions: List<QuranSessionEntity> = emptyList(),
    val seerahProgress: List<SeerahProgressEntity> = emptyList(),
    val rewards: List<RewardEntity> = emptyList(),
    val redemptions: List<RedemptionEntity> = emptyList(),
    val goodDeeds: List<GoodDeedEntity> = emptyList(),
    val goodDeedLogs: List<GoodDeedLogEntity> = emptyList(),
    val duaProgress: List<DuaProgressEntity> = emptyList(),
    val salahSteps: List<SalahStepProgressEntity> = emptyList(),
    val quizProgress: List<QuizProgressEntity> = emptyList(),
    val seen: List<BackupSeen> = emptyList(),
    val reminders: BackupReminders? = null,
    val support: BackupSupport? = null,
    val coaching: BackupCoaching? = null,
) {
    /** "Ali, Yusuf and Maryam", to check it's the right file before restoring. */
    val names: String
        get() = joinNames(children.map { it.name })

    fun toJson(): String = json.encodeToString(serializer(), this)

    /** The values the app would crash on later, rather than refuse on the way into the database. */
    private fun check() {
        require(children.size in 1..MAX_CHILDREN)
        TimeZone.of(family.timeZoneId)
        CalculationMethod.valueOf(family.calculationMethod)
        require(family.latitude in -90.0..90.0 && family.longitude in -180.0..180.0)
        require((starValues?.toRules(family.starCap) ?: StarRules(dailyCap = family.starCap)).isValid)
        require(quranRanges.all { QuranRules.isValidRange(it.surah, it.ayahFrom, it.ayahTo) })
        require(quranPlans.all { plan -> plan.hifzPath.all { it in 1..114 } && plan.dailyGoal > 0 })
    }

    companion object {
        const val APP = "istiqamah-family"
        private val json = Json { ignoreUnknownKeys = true }

        /** Reads a backup file, or throws [BackupProblem] with a message for the parent. */
        fun parse(text: String): Backup {
            val root = runCatching { json.parseToJsonElement(text) as JsonObject }.getOrNull()
            val app = runCatching { root?.get("app")?.jsonPrimitive?.contentOrNull }.getOrNull()
            if (root == null || app != APP) throw BackupProblem(t("That file isn't an Istiqamah Family backup, or it is incomplete."))
            val version = runCatching { root["version"]?.jsonPrimitive?.intOrNull }.getOrNull()
            if (version != null && version > AppDatabase.VERSION) {
                throw BackupProblem(t("This backup was made by a newer version of the app. Update the app, then try again."))
            }
            return runCatching { json.decodeFromJsonElement<Backup>(root).also { it.check() } }
                .getOrElse { throw BackupProblem(t("That backup file is damaged and can't be restored.")) }
        }
    }
}

/** A message ready to show to the parent. */
class BackupProblem(override val message: String) : Exception(message)

/** [FamilyEntity] without the PIN. */
@Serializable
data class BackupFamily(
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val calculationMethod: String,
    val language: String,
    val starCap: Int,
    /** Older files don't have it: those families used the earlier time. */
    val asrTime: AsrTime = AsrTime.EARLIER,
) {
    constructor(f: FamilyEntity, language: Language) :
        this(f.cityName, f.latitude, f.longitude, f.timeZoneId, f.calculationMethod, language.code, f.starCap, f.asrTime)

    fun toEntity(pinHash: String) = FamilyEntity(
        pinHash = pinHash,
        cityName = cityName,
        latitude = latitude,
        longitude = longitude,
        timeZoneId = timeZoneId,
        calculationMethod = calculationMethod,
        language = language,
        starCap = starCap,
        asrTime = asrTime,
    )
}

/** Plants and badges a child has already been shown, so they aren't all celebrated again. */
@Serializable
data class BackupSeen(val childId: Long, val plants: Int, val badges: Long, val lanternWeeks: Int)

@Serializable
data class BackupReminders(
    val enabled: Boolean,
    val prayers: Set<Prayer>,
    val delayMinutes: Int,
    val tips: TipFrequency = ReminderSettings().tips,
    val tipTime: TipTime = ReminderSettings().tipTime,
) {
    constructor(s: ReminderSettings) : this(s.enabled, s.prayers, s.delayMinutes, s.tips, s.tipTime)

    fun toSettings() = ReminderSettings(
        enabled = enabled,
        prayers = prayers,
        delayMinutes = delayMinutes.takeIf { it in ReminderSettings.DELAYS } ?: ReminderSettings().delayMinutes,
        tips = tips,
        tipTime = tipTime,
    )
}

@Serializable
data class BackupSupport(val tipped: Boolean, val neverAsk: Boolean)

/** The parent lessons already read, by number. */
@Serializable
data class BackupCoaching(val read: Set<Int>)
