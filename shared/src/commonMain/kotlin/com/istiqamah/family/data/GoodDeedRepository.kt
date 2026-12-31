package com.istiqamah.family.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.data.db.GoodDeedEntity
import com.istiqamah.family.data.db.GoodDeedLogEntity
import com.istiqamah.family.domain.DeedDraft
import com.istiqamah.family.domain.GoodDeedRules
import com.istiqamah.family.domain.Praise
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.domain.Track
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.t
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Good deeds: habits a parent chooses for each child. A child ticks them in kid mode, one star a
 * day each. Choosing, ordering and archiving habits are parent actions (behind the PIN).
 */
class GoodDeedRepository(
    private val db: AppDatabase,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    defaults: StarRules = StarRules(),
) {
    private val childDao = db.childDao()
    private val deedDao = db.goodDeedDao()
    private val stars = StarAwarder(db, defaults)

    fun today(): LocalDate = clock.now().toLocalDateTime(timeZone()).date

    fun day(childId: Long, date: LocalDate): Flow<DeedsDay?> =
        combine(childDao.observe(childId), deedDao.observeDeeds(childId), deedDao.observeLogsOn(date)) { child, deeds, logs ->
            child ?: return@combine null
            DeedsDay(child, deeds, logs.filter { it.childId == childId }.map { it.deedId }.toSet())
        }

    /** One line per child for the dashboard, such as "Good deeds: 2 of 4 today". */
    fun summaries(date: LocalDate): Flow<Map<Long, String>> =
        combine(childDao.observeAll(), deedDao.observeAllActive(), deedDao.observeLogsOn(date), AppLanguage.changes) { kids, deeds, logs, _ ->
            val done = logs.map { it.deedId }.toSet()
            val byChild = deeds.groupBy { it.childId }
            kids.associate { child ->
                val mine = byChild[child.id].orEmpty()
                child.id to if (mine.isEmpty()) t("Good deeds: none chosen yet") else t("Good deeds: {0} of {1} today", mine.count { it.id in done }, mine.size)
            }
        }

    // ---- Parent ------------------------------------------------------------------------------

    /** Switches the track on or off. Habits, ticks and stars are kept either way. */
    suspend fun setEnabled(childId: Long, enabled: Boolean) = write {
        val child = requireNotNull(childDao.get(childId)) { "No child $childId" }
        childDao.update(child.copy(tracks = if (enabled) child.tracks + Track.GOOD_DEEDS else child.tracks - Track.GOOD_DEEDS))
    }

    /** Adds a habit, or brings back an archived one with the same name. */
    suspend fun add(childId: Long, draft: DeedDraft) = write {
        val title = GoodDeedRules.storedTitle(draft.title.trim())
        require(GoodDeedRules.isValidTitle(title)) { t("A habit needs a name of up to {0} letters", GoodDeedRules.MAX_TITLE) }
        val all = deedDao.deeds(childId)
        val same = all.firstOrNull { it.title.equals(title, ignoreCase = true) }
        if (same?.active == true) return@write
        require(all.count { it.active } < GoodDeedRules.MAX_ACTIVE) { t("Up to {0} habits at a time", GoodDeedRules.MAX_ACTIVE) }
        val last = (all.maxOfOrNull { it.sortOrder } ?: -1) + 1
        if (same != null) {
            deedDao.updateDeed(same.copy(active = true, emoji = draft.emoji, sortOrder = last))
        } else {
            deedDao.insertDeed(GoodDeedEntity(childId = childId, title = title, emoji = draft.emoji, sortOrder = last))
        }
    }

    suspend fun archive(deedId: Long) = write {
        deedDao.deed(deedId)?.let { deedDao.updateDeed(it.copy(active = false)) }
        Unit
    }

    /** Moves an active habit one place up (-1) or down (+1). */
    suspend fun move(deedId: Long, by: Int) = write {
        val deed = deedDao.deed(deedId) ?: return@write
        val active = deedDao.deeds(deed.childId).filter { it.active }
        val other = active.getOrNull(active.indexOfFirst { it.id == deedId } + by) ?: return@write
        deedDao.updateDeed(deed.copy(sortOrder = other.sortOrder))
        deedDao.updateDeed(other.copy(sortOrder = deed.sortOrder))
    }

    // ---- Ticks -------------------------------------------------------------------------------

    /** Ticks a habit for today. Ticking it again changes nothing and shows no new stars. */
    suspend fun tick(childId: Long, deedId: Long): LogResult = write {
        val deed = deedDao.deed(deedId)
        require(deed != null && deed.childId == childId && deed.active) { "No active habit $deedId for child $childId" }
        val date = today()
        val isNew = deedDao.insertLog(GoodDeedLogEntity(childId, deedId, date)) != -1L
        val requested = if (isNew) stars.rules().goodDeed else 0
        val awarded = if (isNew) stars.award(childId, date, StarSource.GOOD_DEED, sourceId(deedId, date), requested) else 0
        LogResult(
            praise = Praise.deedLineFor(deedId.toInt() + date.day),
            starsAwarded = awarded,
            waitingForApproval = false,
            cappedBy = requested - awarded,
            lanternLit = false,
        )
    }

    /** Takes back today's tick and its star, like clearing a prayer. Earlier days can't be changed. */
    suspend fun untick(childId: Long, deedId: Long) = write {
        val date = today()
        deedDao.deleteLog(childId, deedId, date)
        stars.remove(childId, StarSource.GOOD_DEED, sourceId(deedId, date))
    }

    private suspend fun <T> write(block: suspend () -> T): T = db.useWriterConnection { tx -> tx.immediateTransaction { block() } }

    companion object {
        /** Ledger key: one earning per habit per day. */
        fun sourceId(deedId: Long, date: LocalDate) = "$deedId:$date"
    }
}

/** A child's habits and which are ticked on the day being shown. */
data class DeedsDay(val child: ChildEntity, val all: List<GoodDeedEntity>, val done: Set<Long>) {
    val enabled: Boolean get() = Track.GOOD_DEEDS in child.tracks
    val active: List<GoodDeedEntity> get() = all.filter { it.active }

    /** Suggestions not already on the list. */
    val suggestions: List<DeedDraft>
        get() = GoodDeedRules.SUGGESTIONS.filter { s -> active.none { it.title.equals(s.title, ignoreCase = true) } }
}
