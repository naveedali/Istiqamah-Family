package com.istiqamah.family.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.DuaProgressEntity
import com.istiqamah.family.domain.Dua
import com.istiqamah.family.domain.DuaLibrary
import com.istiqamah.family.domain.DuaStage
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.resources.Res
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/** Loads the bundled duas once. A teacher's reviewed file can replace en.json without code changes. */
class DuaContent(private val load: suspend () -> String = { Res.readBytes(PATH).decodeToString() }) {
    private val mutex = Mutex()
    private var cached: DuaLibrary? = null

    suspend fun library(): DuaLibrary = mutex.withLock { cached ?: DuaLibrary.parse(load()).also { cached = it } }

    companion object {
        const val PATH = "files/duas/en.json"
    }
}

/** Everyday duas. Children read them; only a parent (behind the PIN) records what is memorised. */
class DuaRepository(
    private val db: AppDatabase,
    private val content: DuaContent = DuaContent(),
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    defaults: StarRules = StarRules(),
) {
    private val childDao = db.childDao()
    private val duaDao = db.duaDao()
    private val stars = StarAwarder(db, defaults)

    fun today(): LocalDate = clock.now().toLocalDateTime(timeZone()).date

    fun journey(childId: Long): Flow<DuaJourney?> =
        combine(childDao.observe(childId), duaDao.observeProgress(childId), flow { emit(content.library()) }) { child, rows, library ->
            child ?: return@combine null
            DuaJourney(child.name, library.duas, rows.associate { it.duaId to it.stage })
        }

    /** Duas memorised by each child, for the dashboard. */
    fun memorisedCounts(): Flow<Map<Long, Int>> = duaDao.observeAllProgress().map { rows ->
        rows.filter { it.stage == DuaStage.MEMORISED }.groupingBy { it.childId }.eachCount()
    }

    /**
     * Records where a child is with a dua; null is "not started". Memorising earns stars once:
     * leaving that stage, to correct a mistake, takes them back. Returns the stars awarded.
     */
    suspend fun setStage(childId: Long, duaId: String, stage: DuaStage?): Int {
        require(content.library().duas.any { it.id == duaId }) { "No dua $duaId" }
        return db.useWriterConnection { tx ->
            tx.immediateTransaction {
                if (duaDao.progress(childId, duaId)?.stage == stage) return@immediateTransaction 0
                val date = today()
                if (stage == null) {
                    duaDao.delete(childId, duaId)
                } else {
                    duaDao.upsert(DuaProgressEntity(childId, duaId, stage, date.takeIf { stage == DuaStage.MEMORISED }))
                }
                if (stage == DuaStage.MEMORISED) {
                    stars.award(childId, date, StarSource.DUA_MEMORISED, duaId, stars.rules().duaMemorised)
                } else {
                    stars.remove(childId, StarSource.DUA_MEMORISED, duaId)
                    0
                }
            }
        }
    }
}

data class DuaJourney(val childName: String, val duas: List<Dua>, val stages: Map<String, DuaStage>) {
    val memorised: Int get() = duas.count { stages[it.id] == DuaStage.MEMORISED }
}
