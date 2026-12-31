package com.istiqamah.family.ui.quran

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.QuranJourney
import com.istiqamah.family.data.QuranRepository
import com.istiqamah.family.data.SeerahRepository
import com.istiqamah.family.domain.QuranMode
import com.istiqamah.family.domain.RangeProposal
import com.istiqamah.family.i18n.t
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Parent-side Quran journey for one child. Every change here is a parent action. */
class QuranViewModel(
    private val childId: Long,
    private val repository: QuranRepository,
    seerah: SeerahRepository,
) : ViewModel() {

    val journey: StateFlow<QuranJourney?> = repository.journey(childId, repository.today())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Garden plants grown this month: memorised surahs plus completed Seerah units. */
    val gardenPlants: StateFlow<Int> = combine(journey, seerah.unitsCompletedThisMonth(childId, repository.today())) { j, units ->
        (j?.plantsThisMonth ?: 0) + units
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** A short line shown after an action, such as "+2 ★ for today's practice". */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun setMode(mode: QuranMode) = run { repository.setMode(childId, mode) }

    fun practiseHifz() = run { say(repository.logHifzPractice(childId).starsAwarded, t("practice")) }

    fun practiseQaida() = run { say(repository.logQaidaPractice(childId).starsAwarded, t("Qaida practice")) }

    fun completeLesson() = run {
        repository.completeQaidaLesson(childId)
        _message.value = t("Moved on to the next lesson, MashaAllah")
    }

    fun savePages(pages: Int) = run {
        val result = repository.saveReadingPages(childId, pages)
        if (pages == 0) _message.value = t("Saved: no pages today") else say(result.starsAwarded, t("reading"))
    }

    fun setGoal(pages: Int) = run { repository.setDailyGoal(childId, pages) }

    fun saveNote(note: String) = run {
        repository.saveTeacherNote(childId, note)
        _message.value = t("Teacher's note saved")
    }

    fun startRange(proposal: RangeProposal) = run {
        repository.startRange(childId, proposal.surah, proposal.ayahFrom, proposal.ayahTo)
        _message.value = t("Started learning, bismillah")
    }

    fun markMemorised(rangeId: Long) = run {
        val stars = repository.markMemorised(rangeId)
        _message.value = if (stars > 0) t("Memorised, MashaAllah! +{0} ★", stars) else t("Memorised, MashaAllah! (today's stars are all collected)")
    }

    fun markRevised(rangeId: Long) = run {
        val stars = repository.markRevised(rangeId)
        _message.value = if (stars > 0) t("Revision done +{0} ★", stars) else t("Revision done")
    }

    fun move(index: Int, by: Int) = run { repository.movePath(childId, index, by) }

    fun resetPath() = run { repository.resetPath(childId) }

    private fun say(stars: Int, what: String) {
        _message.value = if (stars > 0) t("+{0} ★ for {1}", stars, what) else t("Saved. Today's {0} stars are already in", what)
    }

    /** Rule violations (an overlapping range, say) are shown, not thrown. */
    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: IllegalArgumentException) {
                _message.value = e.message ?: t("That didn't work")
            }
        }
    }
}
