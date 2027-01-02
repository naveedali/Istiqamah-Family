package com.istiqamah.family.data

import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.data.db.SalahLogEntity
import com.istiqamah.family.domain.Badge
import com.istiqamah.family.domain.BadgeInput
import com.istiqamah.family.domain.Badges
import com.istiqamah.family.domain.Garden
import com.istiqamah.family.domain.HifzRange
import com.istiqamah.family.domain.LessonProgress
import com.istiqamah.family.domain.Plant
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.QuranRules
import com.istiqamah.family.domain.SeerahLibrary
import com.istiqamah.family.domain.SeerahRules
import com.istiqamah.family.domain.Targets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.datetime.LocalDate

/** A child's garden and badges, computed from the existing tables each time. */
data class GardenState(
    val child: ChildEntity,
    val plants: List<Plant>,
    val badges: List<Badge>,
) {
    val earned: List<Badge> get() = badges.filter { it.earned }
    val locked: List<Badge> get() = badges.filter { !it.earned }
}

class GardenRepository(
    private val db: AppDatabase,
    private val content: SeerahContent,
    private val seen: GardenSeenStore,
) {
    private val library: Flow<SeerahLibrary> = content.libraryFlow

    fun garden(childId: Long): Flow<GardenState> = combine(
        combine(db.childDao().observe(childId).filterNotNull(), db.childDao().observePastTargets(childId), ::Pair),
        db.salahLogDao().observeForChild(childId),
        db.quranDao().observeRanges(childId),
        db.seerahDao().observeProgress(childId),
        library,
    ) { (child, past), logs, ranges, progress, library ->
        build(child, logs, ranges.map { it.toRule() }, progress.map { it.toRule() }, library, child.targets(past))
    }

    fun seenPlants(childId: Long): Int = seen.plants(childId)
    fun markPlantsSeen(childId: Long, count: Int) = seen.markPlants(childId, count)
    fun unseenBadges(state: GardenState): List<Badge> =
        Badges.unseen(state.badges, seen.badgeIds(state.child.id), seen.lanternWeeks(state.child.id))
    fun markBadgesSeen(state: GardenState) = seen.markBadges(state.child.id, state.earned)

    companion object {
        fun build(
            child: ChildEntity,
            logs: List<SalahLogEntity>,
            ranges: List<HifzRange>,
            progress: List<LessonProgress>,
            library: SeerahLibrary,
            targets: Targets = Targets(child.targetPrayers),
        ): GardenState {
            val surahsDone = ranges.map { it.surah }.distinct()
                .mapNotNull { s -> QuranRules.completedOn(s, ranges)?.let { s to it } }.toMap()
            val unitsDone = library.whole.units
                .mapNotNull { u -> SeerahRules.unitCompletedOn(library, u.number, progress)?.let { u.number to it } }.toMap()
            val counted: Map<LocalDate, Set<Prayer>> = logs
                .filter { it.approved && it.status.counts }
                .groupBy { it.date }
                .mapValues { (_, l) -> l.map { it.prayer }.toSet() }
            val input = BadgeInput(
                targets = targets,
                counted = counted,
                surahsDone = surahsDone,
                firstStoryHeard = progress.mapNotNull { it.heardOn }.minOrNull(),
                // A unit with stories still to be opened can't be finished yet, so it isn't shown as a goal.
                units = library.whole.units.filter { it.number in unitsDone || library.isFullyOpen(it.number) },
                unitsDone = unitsDone,
                unitProgress = library.whole.units.associate { u -> u.number to (SeerahRules.heardIn(library, u.number, progress) to library.lessonsIn(u.number).size) },
            )
            return GardenState(
                child = child,
                plants = Garden.plants(surahsDone, unitsDone) { library.unit(it).title },
                badges = Badges.all(input),
            )
        }
    }
}

/** What each child has already seen, in the small key-value store (no database change). */
class GardenSeenStore(private val store: SettingsStore) {
    fun plants(childId: Long): Int = store.getLong("garden_seen_$childId")?.toInt() ?: 0
    fun markPlants(childId: Long, count: Int) = store.putLong("garden_seen_$childId", count.toLong())

    fun badgeIds(childId: Long): Set<String> {
        val mask = store.getLong("badges_seen_$childId") ?: 0L
        return IDS.filterIndexed { i, _ -> mask and (1L shl i) != 0L }.toSet()
    }

    fun lanternWeeks(childId: Long): Int = store.getLong("lantern_weeks_seen_$childId")?.toInt() ?: 0

    fun markBadges(childId: Long, earned: List<Badge>) {
        val ids = badgeIds(childId) + earned.map { it.id }
        store.putLong("badges_seen_$childId", IDS.foldIndexed(0L) { i, mask, id -> if (id in ids) mask or (1L shl i) else mask })
        earned.firstOrNull { it.id == "lantern_week" }?.let { store.putLong("lantern_weeks_seen_$childId", it.times.toLong()) }
    }

    /** What this child has seen, for a backup file. */
    fun snapshot(childId: Long) = BackupSeen(
        childId = childId,
        plants = plants(childId),
        badges = store.getLong("badges_seen_$childId") ?: 0L,
        lanternWeeks = lanternWeeks(childId),
    )

    fun restore(seen: BackupSeen) {
        markPlants(seen.childId, seen.plants)
        store.putLong("badges_seen_${seen.childId}", seen.badges)
        store.putLong("lantern_weeks_seen_${seen.childId}", seen.lanternWeeks.toLong())
    }

    companion object {
        /** Fixed order: a badge's bit never moves. */
        val IDS = listOf("full_day", "first_surah", "first_story", "lantern_week", "fajr_40", "juz_amma") + (1..8).map { "unit_$it" }
    }
}
