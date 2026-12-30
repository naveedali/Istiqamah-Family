package com.istiqamah.family.domain

/** The five daily prayers, in order. */
enum class Prayer(val displayName: String) {
    FAJR("Fajr"),
    DHUHR("Dhuhr"),
    ASR("Asr"),
    MAGHRIB("Maghrib"),
    ISHA("Isha"),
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

/** Who made a log entry. Logs made by a child in kid mode may need parent approval. */
enum class LoggedBy { PARENT, CHILD }

/** Learning tracks a parent can switch on per child. */
enum class Track { SALAH, QURAN, SEERAH, GOOD_DEEDS }

enum class QuranMode { QAIDA, READING, HIFZ }

/** Where a ledger entry came from. Spending is the only negative source. */
enum class StarSource { SALAH, QURAN, HIFZ_MEMORISED, REVISION, SEERAH_HEARD, SEERAH_ANSWERED, SEERAH_ACTIVITY, GOOD_DEED, DUA_MEMORISED, SALAH_STEP, SPEND }

/** Drawn avatars only; children's photos are never stored. */
enum class Avatar(val emoji: String) {
    LANTERN("🏮"), MOON("🌙"), STAR("⭐"), TREE("🌳"), CAMEL("🐪"), BOOK("📖"), FLOWER("🌸"), BIRD("🐦"),
}

/** Soft colours used to tell siblings apart. Stored as ARGB. */
object ChildColours {
    val all: List<Long> = listOf(0xFFD7E8DF, 0xFFF6E7BE, 0xFFEADCEB, 0xFFDCE6F2, 0xFFF4DDD3, 0xFFE3E6CF)
}
