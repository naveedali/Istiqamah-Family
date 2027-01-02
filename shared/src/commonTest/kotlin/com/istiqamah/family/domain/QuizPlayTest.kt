package com.istiqamah.family.domain

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class QuizPlayTest {
    private val choice = QuizQuestion(QuizKind.CHOICE, "Q", listOf("right", "a", "b"), why = "w", source = "s")
    private val untrue = QuizQuestion(QuizKind.TRUE_FALSE, "Q", isTrue = false, why = "w", source = "s")
    private val order = QuizQuestion(QuizKind.ORDER, "Q", listOf("1", "2", "3"), why = "w", source = "s")
    private fun start(vararg q: QuizQuestion) = QuizPlay.start(Quiz("x", "🌊", "X", intro = listOf("i"), questions = q.toList()), Random(1))

    @Test fun aWrongTapOnlyMeansTryingAgain() {
        val play = start(choice, untrue).tap(2)
        assertEquals(setOf(2), play.wrong)
        assertFalse(play.answered)
        assertEquals(play, play.next(), "no skipping ahead")

        val answered = play.tap(0)
        assertTrue(answered.answered)
        assertEquals(0, answered.rightFirstTime)
        assertEquals(answered, answered.tap(1), "an answered question doesn't change")
    }

    @Test fun rightFirstTimeCountsAcrossQuestions() {
        val end = start(choice, untrue, order).tap(0).next().tap(1).next().tap(0).tap(1).tap(2)
        assertTrue(end.answered && end.isLast)
        assertEquals(3, end.rightFirstTime)
        assertEquals(end, end.next())
    }

    @Test fun eventsAreTappedInOrder() {
        val play = start(order).tap(0).tap(2)
        assertEquals(listOf(0), play.tapped)
        assertEquals(setOf(2), play.wrong)
        val end = play.tap(1).tap(2)
        assertEquals(listOf(0, 1, 2), end.tapped, "a card that was too early can still come later")
        assertTrue(end.answered)
        assertEquals(0, end.rightFirstTime)
    }

    @Test fun eventsNeverStartInTheRightOrder() {
        repeat(50) { seed ->
            val shown = QuizPlay.start(start(order).quiz, Random(seed)).shown
            assertNotEquals(listOf(0, 1, 2), shown)
            assertEquals(setOf(0, 1, 2), shown.toSet())
        }
    }
}
