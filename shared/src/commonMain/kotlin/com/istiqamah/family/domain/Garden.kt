package com.istiqamah.family.domain

import kotlinx.datetime.LocalDate

enum class PlantKind { SURAH, SEERAH_UNIT }

/**
 * One plant in a child's Jannah garden. Plants are computed from progress, never stored, and
 * nothing ever removes one: a memorised surah or a finished Seerah unit stays forever.
 * [variant] picks the drawing: the surah number for flowers and palms, the unit number (1 to 8)
 * for the larger trees.
 */
data class Plant(val kind: PlantKind, val key: String, val name: String, val label: String, val date: LocalDate, val variant: Int)

/** Where a plant sits, in grid cells plus a small fixed nudge, so the same garden always looks the same. */
data class PlantSpot(val row: Int, val column: Int, val dx: Float, val dy: Float, val scale: Float)

object Garden {
    const val PER_ROW = 5

    /**
     * The garden's plants in the order they grew: by date, then surahs before units, then by
     * number. [surahsDone] maps a surah to the day it was fully memorised; [unitsDone] a unit to
     * the day its last story was heard.
     */
    fun plants(surahsDone: Map<Int, LocalDate>, unitsDone: Map<Int, LocalDate>, unitTitle: (Int) -> String): List<Plant> {
        val surahs = surahsDone.map { (surah, date) ->
            val name = Surahs.name(surah)
            Plant(PlantKind.SURAH, "surah:$surah", name, "$name · memorised ${shortDate(date)}", date, surah)
        }
        val units = unitsDone.map { (unit, date) ->
            val name = "Unit $unit · ${unitTitle(unit)}"
            Plant(PlantKind.SEERAH_UNIT, "unit:$unit", name, "$name · completed ${shortDate(date)}", date, unit)
        }
        return (surahs + units).sortedWith(compareBy<Plant>({ it.date }, { it.kind.ordinal }, { it.variant }))
    }

    /** Rows of [PER_ROW], each plant nudged by a fixed amount from its key. */
    fun layout(plants: List<Plant>, perRow: Int = PER_ROW): List<PlantSpot> = plants.mapIndexed { i, plant ->
        val h = hash(plant.key)
        PlantSpot(
            row = i / perRow,
            column = i % perRow,
            dx = ((h and 0xFF) / 255f - 0.5f) * 0.3f,
            dy = (((h shr 8) and 0xFF) / 255f - 0.5f) * 0.2f,
            scale = 0.9f + ((h shr 16) and 0xFF) / 255f * 0.2f,
        )
    }

    /** Plants the child hasn't seen yet: the newest ones, beyond the [seen] count. */
    fun unseen(plants: List<Plant>, seen: Int): List<Plant> = plants.drop(seen.coerceIn(0, plants.size))

    /** The praise when new plants grow in. */
    fun growLine(newPlants: Int): String =
        if (newPlants == 1) "MashaAllah! A new plant grew in your garden 🌱" else "MashaAllah! $newPlants new plants grew in your garden 🌱"

    const val EMPTY_LINE = "Your first plant grows when you memorise a surah or finish a Seerah unit."

    /** FNV-1a: the same on every platform, unlike String.hashCode guarantees. */
    fun hash(text: String): Int {
        var h = 0x811C9DC5.toInt()
        text.forEach { c ->
            h = h xor c.code
            h *= 0x01000193
        }
        return h and 0x7FFFFFFF
    }

    private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    fun shortDate(date: LocalDate) = "${date.day} ${months[date.month.ordinal]}"
}
