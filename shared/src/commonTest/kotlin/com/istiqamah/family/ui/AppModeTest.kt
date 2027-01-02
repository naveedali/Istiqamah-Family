package com.istiqamah.family.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class AppModeTest {
    @Test fun kidScreensAreKidMode() {
        assertEquals(AppMode.Kid(3), AppMode.forRoute(KidModeRoute(3)))
        assertEquals(AppMode.Kid(3), AppMode.forRoute(KidShopRoute(3)))
        assertEquals(AppMode.Kid(3), AppMode.forRoute(GardenRoute(3, kidMode = true)))
        assertEquals(AppMode.Parent, AppMode.forRoute(GardenRoute(3, kidMode = false)))
        assertEquals(AppMode.Kid(3), AppMode.forRoute(SeerahLessonRoute(3, lessonId = 8, kidMode = true)))
        assertEquals(AppMode.Kid(3), AppMode.forRoute(QuizzesRoute(3, kidMode = true)))
        assertEquals(AppMode.Kid(3), AppMode.forRoute(QuizRoute(3, "nuh", kidMode = true)))
        assertEquals(AppMode.Kid(3), AppMode.forRoute(DuasRoute(3, kidMode = true)))
        assertEquals(AppMode.Kid(3), AppMode.forRoute(SalahLearningRoute(3, kidMode = true)))
    }

    @Test fun everythingElseIsParentMode() {
        assertEquals(AppMode.Parent, AppMode.forRoute(SeerahLessonRoute(3, lessonId = 8, kidMode = false)))
        assertEquals(AppMode.Parent, AppMode.forRoute(QuizRoute(3, "nuh", kidMode = false)))
        assertEquals(AppMode.Parent, AppMode.forRoute(DashboardRoute))
        assertEquals(AppMode.Parent, AppMode.forRoute(ApprovalsRoute))
        assertEquals(AppMode.Parent, AppMode.forRoute(SupportRoute))
        assertEquals(AppMode.Parent, AppMode.forRoute(QuranRoute(3)))
        assertEquals(AppMode.Parent, AppMode.forRoute(DuasRoute(3, kidMode = false)))
        assertEquals(AppMode.Parent, AppMode.forRoute(SalahLearningRoute(3, kidMode = false)))
        assertEquals(AppMode.Parent, AppMode.forRoute(GoodDeedsRoute(3)))
        assertEquals(AppMode.Parent, AppMode.forRoute(SeerahRoute(3)))
        assertEquals(AppMode.Parent, AppMode.forRoute(null))
    }
}
