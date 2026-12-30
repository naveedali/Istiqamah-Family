package com.istiqamah.family.prayer

import com.istiqamah.family.resources.Res

/**
 * Every place with more than about 1,000 people, bundled with the app so that search works offline.
 *
 * The file is kept as bytes and scanned for each search, because 170,000 objects would be too much
 * memory for an older phone. Its format is described in tools/cities/build_cities.py.
 */
class CityDirectory private constructor(private val bytes: ByteArray) {
    private class Region(val countryCode: String, val country: String, val name: String) {
        /** What a parent might add after the city, as in "Birmingham UK". */
        val words = " " + listOf(name, country, COUNTRY_ALIASES[countryCode].orEmpty()).joinToString(" ") { fold(it) }
    }

    private val zones = mutableListOf<String>()
    private val regions = mutableListOf<Region>()

    /** Where each place's line starts, biggest place first. The last entry is the end of the file. */
    private val lines: IntArray

    init {
        var at = 0
        while (bytes[at] != NEWLINE) {
            val end = indexOf(NEWLINE, at)
            val fields = bytes.decodeToString(at, end).split('\t')
            if (fields[0] == "Z") zones += fields[1] else regions += Region(fields[1], fields[2], fields[3])
            at = end + 1
        }
        at++
        var count = 0
        for (i in at until bytes.size) if (bytes[i] == NEWLINE) count++
        lines = IntArray(count + 1)
        lines[0] = at
        var next = 1
        for (i in at until bytes.size) if (bytes[i] == NEWLINE) lines[next++] = i + 1
    }

    val size: Int get() = lines.size - 1

    /**
     * Places matching [query], best first: the exact name, then names that start with it (or every
     * place in it, for a country), then places where each word matches the name, region or country.
     * Bigger places come first within each group.
     */
    fun search(query: String, limit: Int = 50): List<City> {
        val folded = fold(query)
        if (folded.isEmpty()) return emptyList()
        val whole = folded.encodeToByteArray()
        val words = folded.split(' ')
        val needles = words.map { it.encodeToByteArray() }
        val inRegion = words.map { word -> BooleanArray(regions.size) { " $word" in regions[it].words } }
        val isCountry = BooleanArray(regions.size) { fold(regions[it].country) == folded }

        val groups = List(4) { mutableListOf<Int>() }
        for (line in 0 until size) {
            val group = rank(lines[line], whole, needles, inRegion, isCountry) ?: continue
            if (groups[group].size < limit) groups[group] += line
            if (groups[0].size == limit) break
        }
        return groups.flatten().take(limit).map(::cityAt)
    }

    internal fun cityAt(line: Int): City {
        val fields = bytes.decodeToString(lines[line], lines[line + 1] - 1).split('\t')
        val region = regions[fields[0].toInt()]
        val district = fields.getOrNull(6).orEmpty()
        return City(
            name = fields[2],
            country = region.country,
            latitude = fields[3].toDouble(),
            longitude = fields[4].toDouble(),
            timeZoneId = zones[fields[5].toInt()],
            method = Cities.methodFor(region.countryCode),
            region = listOf(district, region.name).filter { it.isNotEmpty() && it != fields[2] }.distinct().joinToString(),
        )
    }

    /** The searchable form of the place's own name, as stored in the file. */
    internal fun storedNameAt(line: Int): String =
        bytes.decodeToString(lines[line], lines[line + 1] - 1).split('\t')[1].substringBefore('|')

    /** 0 exact name, 1 name starts with the query or the query is the country, 2 every word matches, 3 only the region or country, null no match. */
    private fun rank(
        start: Int,
        whole: ByteArray,
        words: List<ByteArray>,
        inRegion: List<BooleanArray>,
        isCountry: BooleanArray,
    ): Int? {
        var at = start
        var region = 0
        while (bytes[at] != TAB) region = region * 10 + (bytes[at++] - ZERO)
        val names = at + 1
        val namesEnd = indexOf(TAB, names)

        var startsWithQuery = false
        var name = names
        while (name < namesEnd) {
            if (matches(whole, name)) {
                val after = bytes[name + whole.size]
                if (after == TAB || after == BAR) return 0
                startsWithQuery = true
            }
            while (name < namesEnd && bytes[name] != BAR) name++
            name++
        }
        if (startsWithQuery || isCountry[region]) return 1

        var anyInName = false
        for (i in words.indices) {
            if (hasWord(words[i], names, namesEnd)) anyInName = true else if (!inRegion[i][region]) return null
        }
        return if (anyInName) 2 else 3
    }

    private fun hasWord(word: ByteArray, from: Int, to: Int): Boolean {
        for (i in from..to - word.size) {
            if (bytes[i] == word[0] && (i == from || bytes[i - 1] == SPACE || bytes[i - 1] == BAR) && matches(word, i)) return true
        }
        return false
    }

    private fun matches(text: ByteArray, at: Int): Boolean {
        if (at + text.size >= bytes.size) return false
        for (i in text.indices) if (bytes[at + i] != text[i]) return false
        return true
    }

    private fun indexOf(byte: Byte, from: Int): Int {
        var i = from
        while (bytes[i] != byte) i++
        return i
    }

    companion object {
        private const val PATH = "files/cities/cities.tsv"
        private const val NEWLINE = '\n'.code.toByte()
        private const val TAB = '\t'.code.toByte()
        private const val BAR = '|'.code.toByte()
        private const val SPACE = ' '.code.toByte()
        private const val ZERO = '0'.code.toByte()

        private val COUNTRY_ALIASES = mapOf(
            "GB" to "UK Great Britain England",
            "US" to "USA America",
            "AE" to "UAE Emirates",
            "SA" to "KSA",
            "TR" to "Turkey",
            "NL" to "Holland",
            "CI" to "Cote d'Ivoire",
            "CD" to "DRC",
        )

        suspend fun load(): CityDirectory = CityDirectory(Res.readBytes(PATH))

        private val letters: Map<Char, String> = buildMap {
            fun put(plain: String, accented: String) = accented.forEach { put(it, plain) }
            put("a", "àáâãäåāăąạảấầẩậắằặẵẫ")
            put("ae", "æ")
            put("b", "ɓ")
            put("c", "çćċčĉ")
            put("d", "ðďđḍḏḑɗ")
            put("e", "èéêëēĕėęěəẻẽếềểễệẹ")
            put("g", "ğġģĝǧ")
            put("h", "ħḥḩẖĥ")
            put("i", "ìíîïĩīĭįıḯỉị")
            put("j", "ĵ")
            put("k", "ķḳḵƙ")
            put("l", "ĺļľł")
            put("n", "ñńņňṅṉŋ")
            put("o", "òóôõöøōŏőơǫọỏốồổỗộớờợởỡ")
            put("oe", "œ")
            put("r", "ŕřṟŗ")
            put("s", "śşšșṣŝ")
            put("ss", "ß")
            put("t", "ţťțṭṯŧ")
            put("th", "þ")
            put("u", "ùúûüũūŭůűųưụủứừửữự")
            put("w", "ŵ")
            put("y", "ýÿỳỷỹŷỵ")
            put("z", "źżžẕẓ")
            put("и", "й")
            put("υ", "ύ")
            // One spelling for letters that Arabic and Urdu keyboards type differently.
            put("ا", "آأإ")
            put("ه", "ةھہۂۃ")
            put("و", "ؤ")
            put("ک", "ك")
            put("ی", "ئىي")
            put("ے", "ۓ")
            put("ە", "ۀ")
            // Apostrophes vanish, so "Sana'a" and "Sanaa" are the same.
            put("", "'’‘`´ʻʼʿʾ′ʹ")
        }

        private fun isMark(c: Char) = c in '\u0300'..'\u036F' || c in '\u064B'..'\u065F' || c == '\u0670'

        /** Lower case without accents or punctuation. Must match `fold` in tools/cities/build_cities.py. */
        internal fun fold(text: String): String {
            val out = StringBuilder()
            for (c in text.lowercase()) {
                if (isMark(c)) continue
                val plain = letters[c]
                when {
                    plain != null -> out.append(plain)
                    c.isLetterOrDigit() -> out.append(c)
                    out.isNotEmpty() && out.last() != ' ' -> out.append(' ')
                }
            }
            return out.toString().trim()
        }
    }
}
