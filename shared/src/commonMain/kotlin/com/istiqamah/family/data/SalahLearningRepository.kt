package com.istiqamah.family.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.SalahStepProgressEntity
import com.istiqamah.family.domain.SalahGuide
import com.istiqamah.family.domain.SalahSection
import com.istiqamah.family.domain.SalahStepStage
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.Language
import com.istiqamah.family.i18n.t
import com.istiqamah.family.resources.Res
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Loads the bundled steps once per language. A teacher\'s reviewed file can replace en.json or ur.json without code changes. */
class SalahLearningContent(private val load: suspend (Language) -> String = { Res.readBytes(path(it)).decodeToString() }) {
    private val mutex = Mutex()
    private val cached = mutableMapOf<Language, SalahGuide>()

    /** Changing the language only changes the words: ids, order and Arabic are the same in every file. */
    suspend fun guide(language: Language = AppLanguage.current): SalahGuide = mutex.withLock {
        cached.getOrPut(language) { SalahGuide.parse(load(language)) }
    }

    /** The guide in the app's language, again each time that changes. */
    val guideFlow: Flow<SalahGuide> = AppLanguage.changes.map { guide(it) }
    companion object {
        fun path(language: Language) = "files/salah/${language.code}.json"
    }
}

/** Learning to pray. Children read the steps; only a parent (behind the PIN) records what is learnt. */
class SalahLearningRepository(
    private val db: AppDatabase,
    private val content: SalahLearningContent = SalahLearningContent(),
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    defaults: StarRules = StarRules(),
) {
    private val childDao = db.childDao()
    private val learningDao = db.salahLearningDao()
    private val stars = StarAwarder(db, defaults)

    fun today(): LocalDate = clock.now().toLocalDateTime(timeZone()).date

    fun journey(childId: Long): Flow<SalahLearningJourney?> =
        combine(childDao.observe(childId), learningDao.observeProgress(childId), content.guideFlow) { child, rows, guide ->
            child ?: return@combine null
            SalahLearningJourney(child.name, guide.sections, rows.associate { it.stepId to it.stage })
        }

    /** One line per child for the dashboard, such as "Learning to pray: 12 of 43 steps". */
    fun summaries(): Flow<Map<Long, String>> =
        combine(childDao.observeAll(), learningDao.observeAllProgress(), content.guideFlow) { kids, rows, guide ->
            val steps = guide.steps.map { it.id }.toSet()
            val learnt = rows.filter { it.stage == SalahStepStage.LEARNT && it.stepId in steps }.groupingBy { it.childId }.eachCount()
            kids.associate { it.id to t("Learning to pray: {0} of {1} steps", learnt[it.id] ?: 0, steps.size) }
        }

    /**
     * Records where a child is with a step; null is "not started". Learning a step earns stars once:
     * leaving that stage, to correct a mistake, takes them back. Returns the stars awarded.
     */
    suspend fun setStage(childId: Long, stepId: String, stage: SalahStepStage?): Int {
        require(content.guide().steps.any { it.id == stepId }) { "No prayer step $stepId" }
        return write {
            if (learningDao.progress(childId, stepId)?.stage == stage) return@write 0
            val date = today()
            if (stage == null) {
                learningDao.delete(childId, stepId)
            } else {
                learningDao.upsert(SalahStepProgressEntity(childId, stepId, stage, date.takeIf { stage == SalahStepStage.LEARNT }))
            }
            if (stage == SalahStepStage.LEARNT) {
                stars.award(childId, date, StarSource.SALAH_STEP, stepId, stars.rules().salahStepLearnt)
            } else {
                stars.remove(childId, StarSource.SALAH_STEP, stepId)
                0
            }
        }
    }

    /**
     * For a child who could already do a whole section before using the app. It gives no stars and no
     * date, so it doesn't fill the daily cap or count as this week's learning.
     */
    suspend fun markAlreadyKnown(childId: Long, sectionId: String) {
        val section = requireNotNull(content.guide().sections.firstOrNull { it.id == sectionId }) { "No prayer section $sectionId" }
        write {
            section.steps.forEach { step ->
                if (learningDao.progress(childId, step.id)?.stage != SalahStepStage.LEARNT) {
                    learningDao.upsert(SalahStepProgressEntity(childId, step.id, SalahStepStage.LEARNT))
                }
            }
        }
    }

    private suspend fun <T> write(block: suspend () -> T): T = db.useWriterConnection { tx -> tx.immediateTransaction { block() } }
}

data class SalahLearningJourney(val childName: String, val sections: List<SalahSection>, val stages: Map<String, SalahStepStage>) {
    val total: Int get() = sections.sumOf { it.steps.size }
    val learnt: Int get() = sections.sumOf(::learntIn)

    fun learntIn(section: SalahSection): Int = section.steps.count { stages[it.id] == SalahStepStage.LEARNT }
}
