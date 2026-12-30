package com.istiqamah.family.data

import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.StarLedgerEntity
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.domain.capStars
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate

/**
 * Writes earnings to the star ledger under the daily cap. Each earning is keyed by its source,
 * so awarding the same source again replaces the entry instead of adding a second one.
 */
internal class StarAwarder(db: AppDatabase, private val defaults: StarRules) {
    private val familyDao = db.familyDao()
    private val valuesDao = db.starValuesDao()
    private val ledgerDao = db.starLedgerDao()

    /** The parent's star values, or the defaults until they change them. */
    suspend fun rules(): StarRules {
        val cap = familyDao.get()?.starCap ?: defaults.dailyCap
        return valuesDao.get()?.toRules(cap) ?: defaults.copy(dailyCap = cap)
    }

    fun observeRules(): Flow<StarRules> = combine(familyDao.observe(), valuesDao.observe()) { family, values ->
        val cap = family?.starCap ?: defaults.dailyCap
        values?.toRules(cap) ?: defaults.copy(dailyCap = cap)
    }

    /** Returns the stars actually awarded after the cap. Zero removes any earlier entry. */
    suspend fun award(childId: Long, date: LocalDate, source: StarSource, sourceId: String, requested: Int): Int {
        val cap = familyDao.get()?.starCap ?: defaults.dailyCap
        val elsewhere = ledgerDao.earnedOnExcluding(childId, date, source, sourceId)
        val stars = capStars(requested, elsewhere, cap)
        if (stars > 0) {
            ledgerDao.put(StarLedgerEntity(childId = childId, date = date, source = source, sourceId = sourceId, stars = stars))
        } else {
            ledgerDao.removeEarning(childId, source, sourceId)
        }
        return stars
    }

    suspend fun remove(childId: Long, source: StarSource, sourceId: String) = ledgerDao.removeEarning(childId, source, sourceId)
}
