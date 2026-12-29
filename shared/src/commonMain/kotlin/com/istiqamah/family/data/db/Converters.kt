package com.istiqamah.family.data.db

import androidx.room.TypeConverter
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.Track
import kotlinx.datetime.LocalDate

class Converters {
    @TypeConverter
    fun localDateToString(date: LocalDate): String = date.toString()

    @TypeConverter
    fun stringToLocalDate(value: String): LocalDate = LocalDate.parse(value)

    @TypeConverter
    fun prayersToString(prayers: Set<Prayer>): String = prayers.sortedBy { it.ordinal }.joinToString(",") { it.name }

    @TypeConverter
    fun stringToPrayers(value: String): Set<Prayer> =
        value.split(',').filter { it.isNotBlank() }.map { Prayer.valueOf(it) }.toSet()

    @TypeConverter
    fun tracksToString(tracks: Set<Track>): String = tracks.sortedBy { it.ordinal }.joinToString(",") { it.name }

    @TypeConverter
    fun stringToTracks(value: String): Set<Track> =
        value.split(',').filter { it.isNotBlank() }.map { Track.valueOf(it) }.toSet()

    @TypeConverter
    fun intsToString(values: List<Int>): String = values.joinToString(",")

    @TypeConverter
    fun stringToInts(value: String): List<Int> = value.split(',').filter { it.isNotBlank() }.map { it.trim().toInt() }
}
