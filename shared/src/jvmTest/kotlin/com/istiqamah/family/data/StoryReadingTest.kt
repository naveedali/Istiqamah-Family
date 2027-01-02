package com.istiqamah.family.data

import com.istiqamah.family.ui.seerah.StoryPicture
import com.istiqamah.family.ui.seerah.StoryPictures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class StoryReadingTest {
    @Test fun nightModeIsRememberedOnThisPhone() {
        val store = InMemorySettingsStore()
        val mode = StoryNightMode(store)
        assertFalse(mode.on.value, "stories start on the day page")
        mode.set(true)
        assertTrue(mode.on.value)
        assertTrue(StoryNightMode(store).on.value)
        mode.set(false)
        assertFalse(StoryNightMode(store).on.value)
    }

    @Test fun everyStoryHasItsPictures() = runTest {
        val used = SeerahContent().library().lessons.flatMap { lesson ->
            val pictures = StoryPictures.forLesson(lesson.id)
            val all = pictures.after.values + pictures.cover
            assertTrue(all.size >= 2, "Lesson ${lesson.id}")
            assertEquals(all.size, all.toSet().size, "Lesson ${lesson.id} shows a picture once")
            assertTrue(pictures.after.keys.all { it in 0 until lesson.story.lastIndex }, "Lesson ${lesson.id}: pictures sit between its paragraphs")
            all
        }
        assertEquals(StoryPicture.entries.toSet(), used.toSet(), "every picture is used")
    }
}
