package com.istiqamah.family.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.QuizProgressEntity
import com.istiqamah.family.domain.Praise
import com.istiqamah.family.domain.Quiz
import com.istiqamah.family.domain.QuizLibrary
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.Language
import com.istiqamah.family.resources.Res
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Loads the bundled quizzes once per language. A teacher's reviewed file can replace en.json or ur.json without code changes. */
class QuizContent(private val load: suspend (Language) -> String = { Res.readBytes(path(it)).decodeToString() }) {
    private val mutex = Mutex()
    private val cached = mutableMapOf<Language, QuizLibrary>()

    /** Changing the language only changes the words: ids, order and right answers are the same in every file. */
    suspend fun library(language: Language = AppLanguage.current): QuizLibrary = mutex.withLock {
        cached.getOrPut(language) { QuizLibrary.parse(load(language)) }
    }

    /** The library in the app's language, again each time that changes. */
    val libraryFlow: Flow<QuizLibrary> = AppLanguage.changes.map { library(it) }

    companion object {
        fun path(language: Language) = "files/quizzes/${language.code}.json"
    }
}

/** Quizzes about the prophets. Finishing one earns stars once; playing it again can only better the score. */
class QuizRepository(
    private val db: AppDatabase,
    private val content: QuizContent = QuizContent(),
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    defaults: StarRules = StarRules(),
) {
    private val childDao = db.childDao()
    private val quizDao = db.quizDao()
    private val stars = StarAwarder(db, defaults)

    fun today(): LocalDate = clock.now().toLocalDateTime(timeZone()).date

    fun journey(childId: Long): Flow<QuizJourney?> =
        combine(childDao.observe(childId), quizDao.observeProgress(childId), content.libraryFlow) { child, rows, library ->
            child ?: return@combine null
            QuizJourney(child.name, library, rows.associate { it.quizId to it.best })
        }

    suspend fun finish(childId: Long, quizId: String, rightFirstTime: Int): LogResult {
        val quizzes = content.library().quizzes
        val number = quizzes.indexOfFirst { it.id == quizId }
        require(number >= 0) { "No quiz $quizId" }
        require(rightFirstTime in 0..quizzes[number].questions.size) { "$rightFirstTime right in $quizId" }
        val praise = Praise.quizLineFor(number)
        return db.useWriterConnection { tx ->
            tx.immediateTransaction {
                val before = quizDao.progress(childId, quizId)
                if (before != null) {
                    quizDao.upsert(before.copy(best = maxOf(before.best, rightFirstTime)))
                    return@immediateTransaction LogResult(praise, 0, waitingForApproval = false, cappedBy = 0, lanternLit = false)
                }
                val date = today()
                quizDao.upsert(QuizProgressEntity(childId, quizId, date, rightFirstTime))
                val requested = stars.rules().quizFinished
                val awarded = stars.award(childId, date, StarSource.QUIZ, quizId, requested)
                LogResult(praise, awarded, waitingForApproval = false, cappedBy = requested - awarded, lanternLit = false)
            }
        }
    }
}

/** [best] holds the finished quizzes only: how many questions were right first time, at best. */
data class QuizJourney(val childName: String, val library: QuizLibrary, val best: Map<String, Int>) {
    val finished: Int get() = library.quizzes.count { it.id in best }

    fun isFinished(quiz: Quiz): Boolean = quiz.id in best
}
