package com.istiqamah.family.domain

import com.istiqamah.family.i18n.msg
import com.istiqamah.family.i18n.t

/** The five daily prayers, in order. */
enum class Prayer(private val english: String) {
    FAJR(msg("Fajr")),
    DHUHR(msg("Dhuhr")),
    ASR(msg("Asr")),
    MAGHRIB(msg("Maghrib")),
    ISHA(msg("Isha")),
    ;

    val displayName: String get() = t(english)
}

/**
 * One-tap prayer status. [MISSED] is private to the parent and never costs stars.
 */
enum class SalahStatus {
    PRAYED,
    PRAYED_WITH_FAMILY,
    PRAYED_LATE,
    MISSED,
    ;

    val counts: Boolean get() = this != MISSED
}

/**
 * When Asr starts, which the schools of fiqh count differently. The database and backup files keep
 * the name, so never rename one.
 */
enum class AsrTime(private val title: String, private val rule: String) {
    HANAFI(
        msg("Later time (Hanafi)"),
        msg("When a shadow is twice as long as the object, plus the shadow it had at noon."),
    ),
    EARLIER(
        msg("Earlier time (Shafi'i, Maliki and Hanbali)"),
        msg("When a shadow is as long as the object, plus the shadow it had at noon."),
    ),
    ;

    val label: String get() = t(title)
    val explanation: String get() = t(rule)

    companion object {
        /** Already chosen when a new family sets up. Families from before the choice existed keep [EARLIER]. */
        val FOR_NEW_FAMILIES = HANAFI
    }
}

/** Who made a log entry. Logs made by a child in kid mode may need parent approval. */
enum class LoggedBy { PARENT, CHILD }

/** Learning tracks a parent can switch on per child. */
enum class Track { SALAH, QURAN, SEERAH, GOOD_DEEDS }

enum class QuranMode(private val english: String) {
    QAIDA(msg("Qaida")), READING(msg("Reading")), HIFZ(msg("Hifz"));

    val label: String get() = t(english)
}

/** Where a ledger entry came from. Spending is the only negative source. */
enum class StarSource { SALAH, QURAN, HIFZ_MEMORISED, REVISION, SEERAH_HEARD, SEERAH_ANSWERED, SEERAH_ACTIVITY, GOOD_DEED, DUA_MEMORISED, SALAH_STEP, QUIZ, SPEND }

/**
 * Drawn avatars only; children's photos are never stored. The database and backup files keep the
 * name, so never rename or remove one. Only use emoji that Android 8 already has.
 */
enum class Avatar(val emoji: String) {
    LANTERN("🏮"), MOON("🌙"), STAR("⭐"), TREE("🌳"), CAMEL("🐪"), BOOK("📖"), FLOWER("🌸"), BIRD("🐦"),
    MASJID("🕌"), PALM("🌴"), SUNFLOWER("🌻"), EARTH("🌍"), BOAT("⛵"), ROCKET("🚀"), BALL("⚽"), BICYCLE("🚲"),
    CAT("🐱"), LION("🦁"), ELEPHANT("🐘"), SHEEP("🐑"), WHALE("🐳"), TURTLE("🐢"), BEE("🐝"), BUTTERFLY("🦋"),
}

/** Soft colours used to tell siblings apart. Stored as ARGB. */
object ChildColours {
    val all: List<Long> = listOf(0xFFD7E8DF, 0xFFF6E7BE, 0xFFEADCEB, 0xFFDCE6F2, 0xFFF4DDD3, 0xFFE3E6CF)
}
