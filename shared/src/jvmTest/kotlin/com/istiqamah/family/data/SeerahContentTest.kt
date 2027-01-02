package com.istiqamah.family.data

import com.istiqamah.family.domain.SeerahLibrary
import com.istiqamah.family.domain.SeerahRelease
import com.istiqamah.family.i18n.Language
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Checks the bundled lessons, so a replacement file from a teacher can't break the app. */
class SeerahContentTest {
    private val library = SeerahLibrary.parse(File("src/commonMain/composeResources/files/seerah/en.json").readText())

    @Test fun fortyLessonsInEightUnitsInOrder() {
        assertEquals((1..8).toList(), library.units.map { it.number })
        assertEquals((1..40).toList(), library.lessons.map { it.id })
        assertEquals((1..40).toList(), library.lessons.map { it.order })
        assertEquals(listOf(7, 5, 6, 4, 4, 5, 5, 4), library.units.map { library.lessonsIn(it.number).size })
        assertTrue(library.lessons.zipWithNext().all { (a, b) -> a.unit <= b.unit }, "units run in order")
    }

    @Test fun keyScreenLessonIsWhereItShouldBe() {
        val hira = library.lesson(8)
        assertEquals("The cave of Hira", hira.title)
        assertEquals("Revelation", library.unit(hira.unit).title)
    }

    @Test fun everyLessonIsComplete() {
        library.lessons.forEach { lesson ->
            val name = "Lesson ${lesson.id}"
            assertTrue(lesson.title.isNotBlank(), name)
            assertTrue(lesson.wordCount in 300..550, "$name has ${lesson.wordCount} words")
            assertTrue(lesson.readMinutes in 3..5, "$name reads in ${lesson.readMinutes} minutes")
            assertEquals(3, lesson.questions.size, name)
            assertTrue(lesson.questions.all { it.isNotBlank() }, name)
            assertTrue(lesson.activity.label.isNotBlank() && lesson.activity.label.length <= 14, "$name activity label")
            assertTrue(lesson.activity.text.isNotBlank(), name)
            assertTrue(lesson.source.isNotBlank(), name)
            assertFalse(lesson.reviewed, "$name: only a teacher marks a lesson reviewed")
        }
    }

    @Test fun releaseBuildsHaveTheFirstStoriesInBothLanguages() = runTest {
        val content = SeerahContent(SeerahRelease.OPEN_STORIES)
        Language.entries.forEach { language ->
            assertEquals(SeerahRelease.OPEN_STORIES.toList(), content.library(language).lessons.map { it.order }, "numbered from 1 with no gaps")
        }
        assertEquals(1, SeerahRelease.OPEN_STORIES.first)
    }

    @Test fun theAppLoadsTheBundledFile() = runTest {
        assertEquals(40, SeerahContent().library().lessons.size)
    }
}
