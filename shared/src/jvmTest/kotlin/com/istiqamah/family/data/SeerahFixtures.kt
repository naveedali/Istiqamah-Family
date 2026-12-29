package com.istiqamah.family.data

/** A small library for tests: two units of two lessons. The real content has its own test. */
object SeerahFixtures {
    private fun lesson(id: Int, unit: Int) = """
        {"id": $id, "unit": $unit, "order": $id, "title": "Lesson $id",
         "story": ["One two three four five.", "Six seven eight nine ten."],
         "questions": ["Q1?", "Q2?", "Q3?"],
         "activity": {"label": "Draw it", "text": "Draw a picture."},
         "source": "Test source", "reviewed": false}
    """.trimIndent()

    val JSON = """
        {"units": [{"number": 1, "title": "Makkah childhood"}, {"number": 2, "title": "Revelation"}],
         "lessons": [${lesson(3, 2)}, ${lesson(1, 1)}, ${lesson(2, 1)}, ${lesson(4, 2)}]}
    """.trimIndent()
}
