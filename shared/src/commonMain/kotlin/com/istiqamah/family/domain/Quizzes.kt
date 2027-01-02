package com.istiqamah.family.domain

import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The bundled quizzes: one for each prophet (some share one), then one for each unit of the Seerah library.
 * Kept as data, like the stories, so a teacher can correct it or add a quiz without code changes.
 */
@Serializable
data class QuizLibrary(val quizzes: List<Quiz>) {
    val prophets: List<Quiz> get() = quizzes.filter { it.unit == null }
    val seerah: List<Quiz> get() = quizzes.filter { it.unit != null }

    fun find(id: String): Quiz? = quizzes.firstOrNull { it.id == id }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): QuizLibrary = json.decodeFromString(text)
    }
}

@Serializable
data class Quiz(
    /** Saved with the child's progress, so it must never change. */
    val id: String,
    /** A thing from the story, never a person: prophets are not drawn. */
    val emoji: String,
    val title: String,
    /** The Seerah unit the questions come from; null for the other prophets. */
    val unit: Int? = null,
    /** Read before the questions, one string per paragraph. */
    val intro: List<String>,
    val questions: List<QuizQuestion>,
    /** False until a qualified teacher has checked the text. */
    val reviewed: Boolean = false,
)

enum class QuizKind { CHOICE, TRUE_FALSE, ORDER }

@Serializable
data class QuizQuestion(
    val kind: QuizKind,
    val ask: String,
    /** [QuizKind.CHOICE]: the right answer first. [QuizKind.ORDER]: in the right order. They are mixed up when shown. */
    val options: List<String> = emptyList(),
    /** Only for [QuizKind.TRUE_FALSE]. */
    val isTrue: Boolean = true,
    /** Shown once the question is answered. */
    val why: String,
    val source: String,
) {
    /** True and false are the options 0 and 1. */
    val optionCount: Int get() = if (kind == QuizKind.TRUE_FALSE) 2 else options.size

    /** The options to tap, one after another. */
    val solution: List<Int>
        get() = when (kind) {
            QuizKind.CHOICE -> listOf(0)
            QuizKind.TRUE_FALSE -> listOf(if (isTrue) 0 else 1)
            QuizKind.ORDER -> options.indices.toList()
        }
}

/** One go at a quiz. A wrong tap costs nothing: the child simply tries again until it is right. */
data class QuizPlay(
    val quiz: Quiz,
    val index: Int,
    /** The options of this question, in the order they are shown. */
    val shown: List<Int>,
    val tapped: List<Int> = emptyList(),
    /** Wrong taps since the last right one. */
    val wrong: Set<Int> = emptySet(),
    val missed: Boolean = false,
    val rightFirstTime: Int = 0,
) {
    val question: QuizQuestion get() = quiz.questions[index]
    val answered: Boolean get() = tapped.size == question.solution.size
    val isLast: Boolean get() = index == quiz.questions.lastIndex

    fun tap(option: Int): QuizPlay = when {
        answered || option in tapped || option in wrong -> this
        option != question.solution[tapped.size] -> copy(wrong = wrong + option, missed = true)
        else -> copy(tapped = tapped + option, wrong = emptySet()).let {
            if (it.answered && !missed) it.copy(rightFirstTime = rightFirstTime + 1) else it
        }
    }

    fun next(random: Random = Random): QuizPlay =
        if (!answered || isLast) this else QuizPlay(quiz, index + 1, mixed(quiz.questions[index + 1], random), rightFirstTime = rightFirstTime)

    companion object {
        fun start(quiz: Quiz, random: Random = Random) = QuizPlay(quiz, 0, mixed(quiz.questions.first(), random))

        private fun mixed(question: QuizQuestion, random: Random): List<Int> {
            val inOrder = (0 until question.optionCount).toList()
            if (question.kind == QuizKind.TRUE_FALSE) return inOrder
            val mixed = inOrder.shuffled(random)
            // Events already in the right order would give the answer away.
            return if (question.kind == QuizKind.ORDER && mixed == inOrder) mixed.reversed() else mixed
        }
    }
}
