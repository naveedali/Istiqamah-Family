package com.istiqamah.family.ui.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.LogResult
import com.istiqamah.family.data.QuizJourney
import com.istiqamah.family.data.QuizRepository
import com.istiqamah.family.domain.Quiz
import com.istiqamah.family.domain.QuizPlay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class QuizViewModel(private val childId: Long, private val repository: QuizRepository) : ViewModel() {
    val journey: StateFlow<QuizJourney?> = repository.journey(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Null until the child presses Start. */
    private val _play = MutableStateFlow<QuizPlay?>(null)
    val play: StateFlow<QuizPlay?> = _play.asStateFlow()

    /** Praise and stars, once every question is answered. */
    private val _result = MutableStateFlow<LogResult?>(null)
    val result: StateFlow<LogResult?> = _result.asStateFlow()

    private var finishing = false

    fun start(quiz: Quiz) {
        finishing = false
        _result.value = null
        _play.value = QuizPlay.start(quiz)
    }

    fun tap(option: Int) = _play.update { it?.tap(option) }

    fun next() {
        val play = _play.value?.takeIf { it.answered } ?: return
        if (!play.isLast) {
            _play.value = play.next()
        } else if (!finishing) {
            finishing = true // A double tap must not finish it twice.
            viewModelScope.launch { _result.value = repository.finish(childId, play.quiz.id, play.rightFirstTime) }
        }
    }
}
