package com.istiqamah.family.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.batoulapps.adhan2.CalculationMethod
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.data.db.FamilyEntity
import com.istiqamah.family.data.db.PastTargetEntity
import com.istiqamah.family.data.db.QuranPlanEntity
import com.istiqamah.family.data.db.RewardEntity
import com.istiqamah.family.data.db.SalahLogEntity
import com.istiqamah.family.data.db.StarValuesEntity
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.ChildColours
import com.istiqamah.family.domain.Lanterns
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Pin
import com.istiqamah.family.domain.Praise
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.QuranMode
import com.istiqamah.family.domain.RewardDraft
import com.istiqamah.family.domain.RewardRules
import com.istiqamah.family.domain.RewardScope
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.domain.Targets
import com.istiqamah.family.domain.Track
import com.istiqamah.family.domain.isValidTarget
import com.istiqamah.family.i18n.t
import com.istiqamah.family.prayer.City
import com.istiqamah.family.prayer.PrayerTimesCalculator
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime

const val MAX_CHILDREN = 6

/** What the parent enters for each child during setup. */
data class ChildDraft(
    val name: String,
    val avatar: Avatar,
    val birthYear: Int,
    val tracks: Set<Track> = setOf(Track.SALAH, Track.QURAN, Track.SEERAH),
    val quranMode: QuranMode = QuranMode.HIFZ,
    /** Null means "use the age band's default". */
    val targetPrayers: Set<Prayer>? = null,
)

/** Result of a log, shown to the child: praise first, then stars. */
data class LogResult(
    val praise: String,
    val starsAwarded: Int,
    val waitingForApproval: Boolean,
    val cappedBy: Int,
    val lanternLit: Boolean,
)

/** The prayer's time hasn't started, so it can't be marked. */
class PrayerNotStartedException(prayer: Prayer) : IllegalStateException("$prayer hasn't started")

class FamilyRepository(
    private val db: AppDatabase,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val defaults: StarRules = StarRules(),
    private val prayerTimes: PrayerTimesCalculator = PrayerTimesCalculator(),
) {
    private val familyDao = db.familyDao()
    private val childDao = db.childDao()
    private val salahDao = db.salahLogDao()
    private val ledgerDao = db.starLedgerDao()
    private val quranDao = db.quranDao()
    private val rewardDao = db.rewardDao()
    private val stars = StarAwarder(db, defaults)

    fun today(): LocalDate = clock.now().toLocalDateTime(timeZone()).date
    fun currentYear(): Int = today().year

    val family: Flow<FamilyEntity?> = familyDao.observe()
    val children: Flow<List<ChildEntity>> = childDao.observeAll()

    /** The parent's star values, or the defaults until they change them. */
    val starRules: Flow<StarRules> = stars.observeRules()

    fun child(id: Long): Flow<ChildEntity?> = childDao.observe(id)

    // ---- Setup -------------------------------------------------------------------------------

    /** [rewards] come from the optional "First rewards" step; they are all shared or family goals. */
    suspend fun completeSetup(
        pin: String,
        city: City,
        children: List<ChildDraft>,
        rewards: List<RewardDraft> = emptyList(),
        asrTime: AsrTime = AsrTime.FOR_NEW_FAMILIES,
    ) {
        require(Pin.isValidFormat(pin)) { t("PIN must be {0} digits", Pin.LENGTH) }
        require(children.size in 1..MAX_CHILDREN) { t("Add between 1 and {0} children", MAX_CHILDREN) }
        db.useWriterConnection { tx ->
            tx.immediateTransaction {
                familyDao.upsert(
                    FamilyEntity(
                        pinHash = Pin.hash(pin),
                        cityName = city.label,
                        latitude = city.latitude,
                        longitude = city.longitude,
                        timeZoneId = city.timeZoneId,
                        calculationMethod = city.method.name,
                        starCap = defaults.dailyCap,
                        asrTime = asrTime,
                    ),
                )
                children.forEach { insertChild(it) }
                val now = clock.now().toEpochMilliseconds()
                rewards.filter { it.scope != RewardScope.CHILD && it.title.isNotBlank() && RewardRules.isValidPrice(it.price) }.forEach {
                    rewardDao.insertReward(RewardEntity(title = it.title.trim(), emoji = it.emoji, price = it.price, scope = it.scope, createdAt = now))
                }
            }
        }
    }

    suspend fun addChild(draft: ChildDraft): Long {
        require(draft.name.isNotBlank()) { t("Add a name") }
        return write {
            require(childDao.count() < MAX_CHILDREN) { t("A family can have up to {0} children", MAX_CHILDREN) }
            insertChild(draft)
        }
    }

    /** Every child gets a Quran plan from the start, in the mode chosen at setup. */
    private suspend fun insertChild(draft: ChildDraft): Long {
        val siblings = childDao.getAll()
        // A removed child leaves a gap, so take the next place and a colour nobody has.
        val order = (siblings.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val colour = ChildColours.all.firstOrNull { c -> siblings.none { it.colour == c } } ?: ChildColours.all[order % ChildColours.all.size]
        val id = childDao.insert(draft.toEntity(order, colour))
        quranDao.upsertPlan(QuranPlanEntity(childId = id, mode = draft.quranMode))
        return id
    }

    suspend fun setSelfLogging(childId: Long, enabled: Boolean) {
        val child = requireNotNull(childDao.get(childId))
        require(!enabled || child.ageBand.canSelfLog) { "Self logging starts at age 10" }
        childDao.update(child.copy(selfLogging = enabled))
    }

    suspend fun setTargetPrayers(childId: Long, prayers: Set<Prayer>) {
        val child = requireNotNull(childDao.get(childId))
        require(child.ageBand.isValidTarget(prayers)) { "Target doesn't fit ${child.ageBand.label}" }
        write { changeTarget(child, prayers) }
    }

    /**
     * Saves a parent's changes to a child. A new birth year can move the child to another age band,
     * which resets targets that no longer fit and ends self logging below age ten. Stars, logs and
     * progress are all kept, and lanterns already lit stay lit.
     */
    suspend fun updateChild(childId: Long, draft: ChildDraft) {
        require(draft.name.isNotBlank()) { t("Add a name") }
        write {
            val child = requireNotNull(childDao.get(childId)) { "No child $childId" }
            val next = draft.toEntity(child.sortOrder, child.colour)
            changeTarget(
                child.copy(
                    name = next.name,
                    avatar = next.avatar,
                    birthYear = next.birthYear,
                    ageBand = next.ageBand,
                    tracks = next.tracks,
                    quranMode = next.quranMode,
                    selfLogging = child.selfLogging && next.ageBand.canSelfLog,
                ),
                next.targetPrayers,
            )
            val plan = quranDao.plan(childId) ?: QuranPlanEntity(childId = childId, mode = draft.quranMode)
            quranDao.upsertPlan(plan.copy(mode = draft.quranMode))
        }
    }

    /** Updates [child] with a new target from today; earlier days keep the one they had. */
    private suspend fun changeTarget(child: ChildEntity, prayers: Set<Prayer>) {
        if (prayers != child.targetPrayers) {
            childDao.insertPastTarget(PastTargetEntity(child.id, today().minus(DatePeriod(days = 1)), child.targetPrayers))
        }
        childDao.update(child.copy(targetPrayers = prayers))
    }

    /** Deletes a child and everything recorded for them. The last child can't be removed. */
    suspend fun removeChild(childId: Long) = write {
        require(childDao.count() > 1) { t("A family needs at least one child") }
        childDao.delete(childId)
    }

    // ---- Settings ----------------------------------------------------------------------------

    suspend fun changePin(pin: String) {
        require(Pin.isValidFormat(pin)) { t("PIN must be {0} digits", Pin.LENGTH) }
        updateFamily { it.copy(pinHash = Pin.hash(pin)) }
    }

    /** Prayer times and reminders follow the new city from now on. */
    suspend fun changeCity(city: City) = updateFamily {
        it.copy(
            cityName = city.label,
            latitude = city.latitude,
            longitude = city.longitude,
            timeZoneId = city.timeZoneId,
            calculationMethod = city.method.name,
        )
    }

    /** Prayer times and reminders use it from now on. */
    suspend fun changeAsrTime(asrTime: AsrTime) = updateFamily { it.copy(asrTime = asrTime) }

    /** Applies to stars earned from now on. */
    suspend fun changeStarRules(rules: StarRules) {
        require(rules.isValid) { t("Star values must be between 0 and {0}", StarRules.MAX_VALUE) }
        write {
            db.starValuesDao().upsert(StarValuesEntity(rules))
            familyDao.upsert(requireNotNull(familyDao.get()).copy(starCap = rules.dailyCap))
        }
    }

    private suspend fun updateFamily(change: (FamilyEntity) -> FamilyEntity) = write {
        familyDao.upsert(change(requireNotNull(familyDao.get()) { "Not set up yet" }))
    }

    private suspend fun <T> write(block: suspend () -> T): T = db.useWriterConnection { tx -> tx.immediateTransaction { block() } }

    suspend fun verifyPin(pin: String): Boolean {
        val family = familyDao.get() ?: return false
        return Pin.verify(pin, family.pinHash)
    }

    private fun ChildDraft.toEntity(sortOrder: Int, colour: Long): ChildEntity {
        val band = AgeBand.forBirthYear(birthYear, currentYear())
        val target = targetPrayers?.takeIf { band.isValidTarget(it) } ?: band.defaultTargetPrayers
        return ChildEntity(
            name = name.trim(),
            avatar = avatar,
            birthYear = birthYear,
            ageBand = band,
            tracks = tracks + Track.SALAH,
            targetPrayers = target,
            quranMode = quranMode,
            colour = colour,
            selfLogging = false,
            sortOrder = sortOrder,
        )
    }

    // ---- Salah -------------------------------------------------------------------------------

    /** Today's prayers that can't be marked yet, and when each one can, on the clock in the family's city. */
    fun notStarted(family: FamilyEntity, now: Instant = clock.now()): Map<Prayer, LocalTime> {
        val cityZone = TimeZone.of(family.timeZoneId)
        return markableFrom(family, now.toLocalDateTime(timeZone()).date)
            .filterValues { it > now }
            .mapValues { (_, at) -> at.toLocalDateTime(cityZone).time }
    }

    /** [notStarted], kept current while it is watched. */
    val notStarted: Flow<Map<Prayer, LocalTime>> = combine(
        family,
        flow {
            while (true) {
                emit(clock.now())
                delay(30_000)
            }
        },
    ) { family, now -> family?.let { notStarted(it, now) }.orEmpty() }.distinctUntilChanged()

    private fun markableFrom(family: FamilyEntity, date: LocalDate): Map<Prayer, Instant> = prayerTimes.markableFrom(
        date = date,
        phoneZone = timeZone(),
        latitude = family.latitude,
        longitude = family.longitude,
        method = CalculationMethod.valueOf(family.calculationMethod),
        asrTime = family.asrTime,
    )

    /**
     * Logs one prayer, once its time has started; before that it throws [PrayerNotStartedException]. A parent's log is approved at once. A child's own log (from age ten, when
     * the parent has switched it on) waits in Approve requests and earns stars when approved.
     */
    suspend fun logSalah(
        childId: Long,
        prayer: Prayer,
        status: SalahStatus,
        loggedBy: LoggedBy,
        date: LocalDate = today(),
    ): LogResult = db.useWriterConnection { tx ->
        tx.immediateTransaction {
            val child = requireNotNull(childDao.get(childId)) { "No child $childId" }
            val family = requireNotNull(familyDao.get()) { "Not set up yet" }
            if (clock.now() < markableFrom(family, date).getValue(prayer)) throw PrayerNotStartedException(prayer)
            val needsApproval = loggedBy == LoggedBy.CHILD && child.selfLogging
            val existing = salahDao.find(childId, date, prayer)
            val log = SalahLogEntity(
                id = existing?.id ?: 0,
                childId = childId,
                date = date,
                prayer = prayer,
                status = status,
                loggedBy = loggedBy,
                approved = !needsApproval,
                loggedAtEpochMs = clock.now().toEpochMilliseconds(),
            )
            val logId = salahDao.upsert(log)
            val sourceId = salahSourceId(date, prayer)

            var awarded = 0
            var requested = 0
            if (needsApproval) {
                ledgerDao.removeEarning(childId, StarSource.SALAH, sourceId)
            } else {
                requested = stars.rules().starsFor(status)
                awarded = award(childId, date, StarSource.SALAH, sourceId, requested)
            }
            LogResult(
                praise = if (status.counts) Praise.lineFor(logId.toInt() + prayer.ordinal) else t("Let's try again next prayer, in sha Allah."),
                starsAwarded = awarded,
                waitingForApproval = needsApproval,
                cappedBy = requested - awarded,
                lanternLit = isLanternLit(child, date),
            )
        }
    }

    /** Clears a log made by mistake. Its stars go with it; nothing else is touched. */
    suspend fun clearSalah(childId: Long, prayer: Prayer, date: LocalDate = today()) {
        db.useWriterConnection { tx ->
            tx.immediateTransaction {
                salahDao.find(childId, date, prayer)?.let { salahDao.delete(it.id) }
                ledgerDao.removeEarning(childId, StarSource.SALAH, salahSourceId(date, prayer))
            }
        }
    }

    suspend fun approve(logId: Long) {
        db.useWriterConnection { tx ->
            tx.immediateTransaction<Unit> {
                val log = salahDao.get(logId) ?: return@immediateTransaction
                salahDao.upsert(log.copy(approved = true))
                award(log.childId, log.date, StarSource.SALAH, salahSourceId(log.date, log.prayer), stars.rules().starsFor(log.status))
            }
        }
    }

    /** "Ask Ali": the log is withdrawn so the child can talk it through and log again. */
    suspend fun decline(logId: Long) {
        salahDao.delete(logId)
    }

    private suspend fun award(childId: Long, date: LocalDate, source: StarSource, sourceId: String, requested: Int): Int =
        stars.award(childId, date, source, sourceId, requested)

    private suspend fun isLanternLit(child: ChildEntity, date: LocalDate): Boolean {
        val logs = salahDao.forChildOn(child.id, date)
        val target = child.targets(childDao.pastTargets(child.id)).on(date)
        return Lanterns.isLit(target, logs.countedPrayers())
    }

    // ---- Read models -------------------------------------------------------------------------

    val pendingApprovals: Flow<List<PendingApproval>> =
        combine(salahDao.observePending(), childDao.observeAll(), starRules) { logs, kids, rules ->
            val byId = kids.associateBy { it.id }
            logs.mapNotNull { log ->
                byId[log.childId]?.let { PendingApproval(log, it, rules.starsFor(log.status)) }
            }
        }

    fun dashboard(date: LocalDate): Flow<List<ChildSummary>> =
        combine(childDao.observeAll(), salahDao.observeForDate(date), balancesFlow()) { kids, logs, balances ->
            val logsByChild = logs.groupBy { it.childId }
            kids.map { child ->
                val childLogs = logsByChild[child.id].orEmpty()
                ChildSummary(
                    child = child,
                    age = AgeBand.ageOf(child.birthYear, date.year),
                    logs = childLogs.associateBy { it.prayer },
                    balance = balances[child.id] ?: 0,
                    lanternLit = Lanterns.isLit(child.targetPrayers, childLogs.countedPrayers()),
                )
            }
        }

    fun childToday(childId: Long, date: LocalDate): Flow<ChildToday?> {
        val week = Lanterns.weekOf(date)
        return combine(
            combine(childDao.observe(childId), childDao.observePastTargets(childId), ::Pair),
            salahDao.observeForChildBetween(childId, week.first(), week.last()),
            ledgerDao.observeEarnedOn(childId, date),
            ledgerDao.observeBalance(childId),
        ) { (child, past), weekLogs, earnedToday, balance ->
            child ?: return@combine null
            val targets = child.targets(past)
            val byDate = weekLogs.groupBy { it.date }
            val lanterns = week.map { day ->
                DayLantern(day, Lanterns.isLit(targets.on(day), byDate[day].orEmpty().countedPrayers()), isToday = day == date)
            }
            ChildToday(
                child = child,
                date = date,
                logs = byDate[date].orEmpty().associateBy { it.prayer },
                lanterns = lanterns,
                earnedToday = earnedToday,
                balance = balance,
                fullLanternWeek = Lanterns.isFullLanternWeek(lanterns.count { it.lit }),
            )
        }
    }

    private fun balancesFlow(): Flow<Map<Long, Int>> =
        ledgerDao.observeBalances().map { rows -> rows.associate { it.childId to it.balance } }

    companion object {
        fun salahSourceId(date: LocalDate, prayer: Prayer) = "$date:${prayer.name}"
    }
}

/** The child's target on any day, given the earlier targets a parent changed. */
fun ChildEntity.targets(past: List<PastTargetEntity>) = Targets(targetPrayers, past.associate { it.until to it.prayers })

/** The child as the settings form edits it. */
fun ChildEntity.toDraft() = ChildDraft(name, avatar, birthYear, tracks, quranMode, targetPrayers)

/** Prayers that count towards the lantern: done (in any way) and approved. */
fun List<SalahLogEntity>.countedPrayers(): Set<Prayer> =
    filter { it.approved && it.status.counts }.map { it.prayer }.toSet()

data class PendingApproval(val log: SalahLogEntity, val child: ChildEntity, val starsIfApproved: Int)

data class ChildSummary(
    val child: ChildEntity,
    val age: Int,
    val logs: Map<Prayer, SalahLogEntity>,
    val balance: Int,
    val lanternLit: Boolean,
)

data class DayLantern(val date: LocalDate, val lit: Boolean, val isToday: Boolean)

data class ChildToday(
    val child: ChildEntity,
    val date: LocalDate,
    val logs: Map<Prayer, SalahLogEntity>,
    val lanterns: List<DayLantern>,
    val earnedToday: Int,
    val balance: Int,
    val fullLanternWeek: Boolean,
) {
    val prayersDone: Int get() = child.targetPrayers.count { p -> logs[p]?.let { it.status.counts } == true }
    val firstStarOfDay: Boolean get() = earnedToday == 0
}
