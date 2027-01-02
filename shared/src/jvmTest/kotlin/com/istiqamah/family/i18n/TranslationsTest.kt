package com.istiqamah.family.i18n

import com.istiqamah.family.data.CoachingContent
import com.istiqamah.family.data.DuaContent
import com.istiqamah.family.data.InMemorySettingsStore
import com.istiqamah.family.data.QuizContent
import com.istiqamah.family.data.SalahLearningContent
import com.istiqamah.family.data.SeerahContent
import com.istiqamah.family.domain.Surahs
import com.istiqamah.family.ui.format.daysShort
import com.istiqamah.family.ui.format.formatDate
import com.istiqamah.family.ui.format.formatTime
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/** Finds every text by reading the source, so a new one can't ship without its Urdu. */
class TranslationsTest {
    private val quoted = """"((?:[^"\\]|\\.)*)""""
    private val call = Regex("""(?<![\w.])(?:t|msg)\(\s*$quoted""")
    private val pluralCall = Regex("""(?<![\w.])plural\(\s*[^"]*?,\s*$quoted,\s*$quoted""")
    private val comment = Regex("""(?m)^\s*(?:/?\*.*|//.*)$""")
    private val placeholder = Regex("""\{\d\}""")

    private val sources = File("src").listFiles().orEmpty().filter { it.name.endsWith("Main") }
        .flatMap { it.walk().filter { file -> file.extension == "kt" } }
        .associate { it.name to comment.replace(it.readText(), "") }

    private val used: Set<String> = sources.values.flatMap { code ->
        call.findAll(code).map { it.groupValues[1] } +
            pluralCall.findAll(code).flatMap { listOf(it.groupValues[1], it.groupValues[2]) }
    }.map { it.replace("\\\"", "\"").replace("\\n", "\n").replace("\\u2066", "\u2066").replace("\\u2069", "\u2069") }.toSet()

    @Test fun everyTextHasItsUrdu() {
        assertTrue(used.size > 500, "found ${used.size} texts")
        assertEquals(emptySet(), used - urduText.keys, "add these to UrduText.kt")
        assertEquals(emptySet(), urduText.keys - used, "no longer used, so remove them from UrduText.kt")
    }

    @Test fun placeholdersSurviveTranslation() {
        fun marks(text: String) = placeholder.findAll(text).map { it.value }.toSet()
        assertEquals(emptyList(), urduText.filter { (english, urdu) -> marks(english) != marks(urdu) }.keys.toList())
    }

    @Test fun screensHaveNoUntranslatedText() {
        val bare = Regex("""\bText\(\s*"[^"$]*[A-Za-z]{2}[^"]*"""")
        assertEquals(emptyList(), sources.flatMap { (name, code) -> bare.findAll(code).map { "$name: ${it.value}" } })
    }

    @Test fun everySurahHasAnUrduName() {
        assertEquals(Surahs.all.size, urduSurahNames.size)
        assertEquals(114, urduSurahNames.toSet().size)
    }
}

/** The Urdu lessons, duas and prayer steps must be the same items as the English, in the same order. */
class UrduContentTest {
    private val latin = Regex("[A-Za-z]")

    @Test fun duasMatch() = runTest {
        val english = DuaContent().library(Language.ENGLISH).duas
        val urdu = DuaContent().library(Language.URDU).duas
        assertEquals(english.map { listOf(it.id, it.emoji, it.arabic) }, urdu.map { listOf(it.id, it.emoji, it.arabic) })
        urdu.forEach {
            assertTrue(it.title.isNotBlank() && it.meaning.isNotBlank() && it.source.isNotBlank(), it.id)
            assertFalse(latin.containsMatchIn(it.title + it.meaning + it.source), "${it.id} is all in Urdu")
            assertFalse(it.reviewed, "${it.id}: only a teacher marks a dua reviewed")
        }
    }

    @Test fun parentLessonsMatch() = runTest {
        val english = CoachingContent().guide(Language.ENGLISH).lessons
        val urdu = CoachingContent().guide(Language.URDU).lessons
        assertEquals(english.map { it.id to it.emoji }, urdu.map { it.id to it.emoji })
        english.zip(urdu).forEach { (en, ur) ->
            val pairs = listOf(
                en.title to ur.title, en.idea to ur.idea, en.insteadOf to ur.insteadOf, en.trySaying to ur.trySaying,
                en.today to ur.today, en.teaching to ur.teaching, en.note to ur.note, en.source to ur.source,
            )
            assertTrue(pairs.all { (a, b) -> (a == null) == (b == null) }, "Lesson ${en.id} has the same parts")
            assertFalse(latin.containsMatchIn(pairs.joinToString { it.second.orEmpty() }), "Lesson ${en.id} is all in Urdu")
            assertFalse(en.reviewed || ur.reviewed, "Lesson ${en.id}: only a teacher marks a lesson reviewed")
        }
    }

    @Test fun prayerStepsMatch() = runTest {
        val english = SalahLearningContent().guide(Language.ENGLISH)
        val urdu = SalahLearningContent().guide(Language.URDU)
        assertEquals(english.sections.map { s -> s.id to s.steps.size }, urdu.sections.map { s -> s.id to s.steps.size })
        english.steps.zip(urdu.steps).forEach { (en, ur) ->
            assertEquals(listOf(en.id, en.emoji, en.pose, en.arabic), listOf(ur.id, ur.emoji, ur.pose, ur.arabic))
            val pairs = listOf(en.title to ur.title, en.how to ur.how, en.meaning to ur.meaning, en.times to ur.times, en.note to ur.note, en.source to ur.source)
            assertTrue(pairs.all { (a, b) -> (a == null) == (b == null) }, "${en.id} has the same parts")
            assertFalse(latin.containsMatchIn(pairs.joinToString { it.second.orEmpty() }), "${en.id} is all in Urdu")
            assertFalse(ur.reviewed, "${en.id}: only a teacher marks a step reviewed")
        }
    }

    @Test fun quizzesMatch() = runTest {
        val english = QuizContent().library(Language.ENGLISH).quizzes
        val urdu = QuizContent().library(Language.URDU).quizzes
        assertEquals(english.map { listOf(it.id, it.emoji, it.unit, it.intro.size) }, urdu.map { listOf(it.id, it.emoji, it.unit, it.intro.size) })
        english.zip(urdu).forEach { (en, ur) ->
            assertEquals(en.questions.map { listOf(it.kind, it.isTrue, it.options.size) }, ur.questions.map { listOf(it.kind, it.isTrue, it.options.size) }, en.id)
            val text = ur.intro + ur.title + ur.questions.flatMap { it.options + it.ask + it.why + it.source }
            assertTrue(text.all { it.isNotBlank() }, en.id)
            assertFalse(latin.containsMatchIn(text.joinToString()), "${en.id} is all in Urdu")
            assertFalse(ur.reviewed, "${en.id}: only a teacher marks a quiz reviewed")
        }
    }

    @Test fun seerahLessonsMatch() = runTest {
        val english = SeerahContent().library(Language.ENGLISH)
        val urdu = SeerahContent().library(Language.URDU)
        assertEquals(english.units.map { it.number }, urdu.units.map { it.number })
        assertEquals(english.lessons.size, urdu.lessons.size)
        english.lessons.zip(urdu.lessons).forEach { (en, ur) ->
            val name = "Lesson ${en.id}"
            assertEquals(listOf(en.id, en.unit, en.order), listOf(ur.id, ur.unit, ur.order))
            assertEquals(en.story.size to en.questions.size, ur.story.size to ur.questions.size, name)
            assertTrue(ur.activity.label.length <= 20, "$name activity label")
            val text = (ur.story + ur.questions + ur.title + ur.activity.label + ur.activity.text + ur.source)
            assertTrue(text.all { it.isNotBlank() }, name)
            assertFalse(latin.containsMatchIn(text.joinToString()), "$name is all in Urdu")
            assertFalse(ur.reviewed, "$name: only a teacher marks a lesson reviewed")
        }
    }
}

class LanguageTest {
    @AfterTest fun backToEnglish() {
        AppLanguage.current = Language.ENGLISH
    }

    @Test fun followsThePhoneUntilTheParentChooses() {
        val store = InMemorySettingsStore()
        LanguageRepository(store) { "ur" }
        assertEquals(Language.URDU, AppLanguage.current)
        LanguageRepository(store) { "fr" }
        assertEquals(Language.ENGLISH, AppLanguage.current, "a language we don't have yet falls back to English")

        LanguageRepository(store) { "en" }.choose(Language.URDU)
        LanguageRepository(store) { "en" }
        assertEquals(Language.URDU, AppLanguage.current, "the choice is remembered")
    }

    @Test fun aBackupSetsTheLanguageOnlyWhenNoneWasChosen() {
        val fresh = LanguageRepository(InMemorySettingsStore()) { "en" }
        fresh.adopt("xx")
        assertFalse(fresh.isChosen)
        fresh.adopt("ur")
        assertEquals(Language.URDU, AppLanguage.current)

        val chosen = LanguageRepository(InMemorySettingsStore()) { "en" }
        chosen.choose(Language.ENGLISH)
        chosen.adopt("ur")
        assertEquals(Language.ENGLISH, AppLanguage.current)
    }

    @Test fun textsFillInAndCount() {
        assertEquals("Fajr is in", t("{0} is in", t("Fajr")))
        assertEquals("Ali, Yusuf and Maryam", joinNames(listOf("Ali", "Yusuf", "Maryam")))
        AppLanguage.current = Language.URDU
        assertEquals("فجر", t("Fajr"))
        assertEquals("Ali، Yusuf اور Maryam", joinNames(listOf("Ali", "Yusuf", "Maryam")))
        assertEquals("not in the list", t("not in the list"), "an unknown text stays readable")
        assertEquals("الفاتحہ", Surahs.get(1).name)
        assertEquals("\u2066+2 ★\u2069", ltr("+2 ★"))
    }

    @Test fun datesAndTimesReadNaturallyInUrdu() {
        AppLanguage.current = Language.URDU
        assertEquals("صبح 5:07", formatTime(LocalTime(5, 7)))
        assertEquals("دوپہر 12:30", formatTime(LocalTime(12, 30)))
        assertEquals("شام 6:02", formatTime(LocalTime(18, 2)))
        assertEquals("رات 12:15", formatTime(LocalTime(0, 15)))
        assertEquals("20 دسمبر 2026", formatDate(LocalDate(2026, 12, 20)))
        assertEquals(7, daysShort.size)
    }
}
