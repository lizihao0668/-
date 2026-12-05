package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.PronunciationEngine
import com.example.data.PrinceProgressRepository
import com.example.data.WordCatalogRepository
import com.example.model.DailyCheckInRecord
import com.example.model.LearningStage
import com.example.model.PrinceMedalsCatalog
import com.example.model.UiState
import com.example.model.UserLearningProfile
import com.example.model.WordItem
import com.example.model.WordProgressRecord
import com.example.model.WordStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class QuizQuestionType {
    LISTEN_PICK,
    WORD_TO_MEANING,
    SPELLING_TILES
}

data class QuizQuestion(
    val wordItem: WordItem,
    val type: QuizQuestionType,
    val options: List<WordItem> = emptyList(),
    val scrambledLetters: List<Char> = emptyList()
)

enum class SessionPhase {
    FLASHCARDS,
    QUIZ,
    SUMMARY
}

data class StudySessionState(
    val isActive: Boolean = false,
    val isMistakeDrill: Boolean = false,
    val stageTitle: String = "",
    val phase: SessionPhase = SessionPhase.FLASHCARDS,
    val words: List<WordItem> = emptyList(),
    val flashcardIndex: Int = 0,
    val questions: List<QuizQuestion> = emptyList(),
    val questionIndex: Int = 0,
    val selectedOptionIndex: Int? = null,
    val spellingInputIndices: List<Int> = emptyList(),
    val lastAnswerCorrect: Boolean? = null,
    val correctCount: Int = 0,
    val wrongWordIds: Set<String> = emptySet(),
    val newlyUnlockedMedals: List<String> = emptyList(),
    val isSavingResult: Boolean = false
) {
    val currentFlashcard: WordItem? get() = words.getOrNull(flashcardIndex)
    val currentQuestion: QuizQuestion? get() = questions.getOrNull(questionIndex)
}

data class PrinceDashboardData(
    val profile: UserLearningProfile,
    val allWords: List<WordItem>,
    val progressByWordId: Map<String, WordProgressRecord>,
    val checkInsByDate: Map<String, DailyCheckInRecord>,
    val todayDateKey: String,
    val todayReviewedCount: Int,
    val todayGoalMet: Boolean,
    val activeMistakes: List<WordItem>,
    val masteredCountByStage: Map<LearningStage, Int>,
    val totalCountByStage: Map<LearningStage, Int>
)

class PrinceViewModel(
    private val currentUserId: String,
    private val displayName: String,
    private val catalogRepo: WordCatalogRepository,
    private val progressRepo: PrinceProgressRepository,
    val pronunciationEngine: PronunciationEngine
) : ViewModel() {

    private val _allWords = MutableStateFlow<List<WordItem>>(emptyList())
    private val _selectedStage = MutableStateFlow(LearningStage.STAGE_1_STARTER)
    val selectedStage: StateFlow<LearningStage> = _selectedStage.asStateFlow()

    private val _session = MutableStateFlow(StudySessionState())
    val session: StateFlow<StudySessionState> = _session.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val dashboardState: StateFlow<UiState<PrinceDashboardData>> = combine(
        progressRepo.observeUserProfile(currentUserId),
        progressRepo.observeWordProgress(currentUserId),
        progressRepo.observeCheckIns(currentUserId),
        _allWords
    ) { profileOrNull, progressList, checkInList, words ->
        val profile = profileOrNull ?: UserLearningProfile(
            userId = currentUserId,
            displayName = displayName.ifBlank { "小王子" }
        )
        val progressMap = progressList.associateBy { it.wordId }
        val checkInMap = checkInList.associateBy { it.dateKey }
        val todayKey = PrinceProgressRepository.todayDateKey()
        val todayCheckIn = checkInMap[todayKey]
        val activeMistakes = words.filter { item ->
            progressMap[item.id]?.status == WordStatus.MISTAKE.name
        }
        val masteredByStage = LearningStage.entries.associateWith { stage ->
            words.count { w ->
                w.stage == stage && progressMap[w.id]?.status == WordStatus.MASTERED.name
            }
        }
        val totalByStage = LearningStage.entries.associateWith { stage ->
            words.count { it.stage == stage }
        }
        PrinceDashboardData(
            profile = profile,
            allWords = words,
            progressByWordId = progressMap,
            checkInsByDate = checkInMap,
            todayDateKey = todayKey,
            todayReviewedCount = todayCheckIn?.wordsReviewed ?: 0,
            todayGoalMet = todayCheckIn?.goalMet == true,
            activeMistakes = activeMistakes,
            masteredCountByStage = masteredByStage,
            totalCountByStage = totalByStage
        )
    }
        .mapSuccessWithFirestoreCatch("dashboard")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { catalogRepo.getAllWords() }
            _allWords.value = loaded
        }
        viewModelScope.launch {
            val result = progressRepo.ensureUserProfile(currentUserId, displayName)
            if (result.isFailure) {
                _feedbackMessage.value = "云端同步暂时不可用，请检查网络连接"
            }
        }
    }

    fun selectStage(stage: LearningStage) {
        _selectedStage.value = stage
    }

    fun speakWord(text: String, slow: Boolean = false) {
        val currentData = (dashboardState.value as? UiState.Success)?.data
        val defaultRate = currentData?.profile?.speechRatePercent ?: 100
        val effectiveRate = if (slow) 75 else defaultRate
        pronunciationEngine.speak(text, effectiveRate)
    }

    fun startDailyStudy(stage: LearningStage = _selectedStage.value) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val goal = data.profile.dailyGoal.coerceIn(5, 50)
        val stageWords = data.allWords.filter { it.stage == stage }
        val unmasteredInStage = stageWords.filter {
            data.progressByWordId[it.id]?.status != WordStatus.MASTERED.name
        }
        val mistakesInStage = unmasteredInStage.filter {
            data.progressByWordId[it.id]?.status == WordStatus.MISTAKE.name
        }
        val freshInStage = unmasteredInStage.filter {
            data.progressByWordId[it.id]?.status != WordStatus.MISTAKE.name
        }
        val picked = (mistakesInStage + freshInStage + stageWords).distinctBy { it.id }.take(goal)
        if (picked.isEmpty()) {
            _feedbackMessage.value = "词库正在准备中，请稍候再试"
            return
        }
        _session.value = StudySessionState(
            isActive = true,
            isMistakeDrill = false,
            stageTitle = "${stage.titleZh} · 今日 ${picked.size} 词",
            phase = SessionPhase.FLASHCARDS,
            words = picked,
            flashcardIndex = 0
        )
        speakWord(picked.first().word)
    }

    fun startMistakeDrill() {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val mistakes = data.activeMistakes.take(15)
        if (mistakes.isEmpty()) {
            _feedbackMessage.value = "太棒了，错题本目前已经清空！"
            return
        }
        val questions = buildMixedQuestions(mistakes, data.allWords)
        _session.value = StudySessionState(
            isActive = true,
            isMistakeDrill = true,
            stageTitle = "错题专项特训 (${mistakes.size}词)",
            phase = SessionPhase.QUIZ,
            words = mistakes,
            questions = questions,
            questionIndex = 0
        )
        if (questions.firstOrNull()?.type == QuizQuestionType.LISTEN_PICK) {
            speakWord(questions.first().wordItem.word)
        }
    }

    fun advanceFlashcard(markToMistake: Boolean = false) {
        val current = _session.value
        val word = current.currentFlashcard ?: return
        if (markToMistake) {
            viewModelScope.launch {
                progressRepo.markWordAsMistake(
                    userId = currentUserId,
                    wordId = word.id,
                    dateKey = PrinceProgressRepository.todayDateKey()
                )
            }
        }
        val nextIndex = current.flashcardIndex + 1
        if (nextIndex < current.words.size) {
            _session.update { it.copy(flashcardIndex = nextIndex) }
            speakWord(current.words[nextIndex].word)
        } else {
            val allWords = (dashboardState.value as? UiState.Success)?.data?.allWords ?: current.words
            val questions = buildMixedQuestions(current.words, allWords)
            _session.update {
                it.copy(
                    phase = SessionPhase.QUIZ,
                    questions = questions,
                    questionIndex = 0,
                    selectedOptionIndex = null,
                    spellingInputIndices = emptyList(),
                    lastAnswerCorrect = null
                )
            }
            if (questions.firstOrNull()?.type == QuizQuestionType.LISTEN_PICK) {
                speakWord(questions.first().wordItem.word)
            }
        }
    }

    fun previousFlashcard() {
        val current = _session.value
        if (current.flashcardIndex > 0) {
            val prev = current.flashcardIndex - 1
            _session.update { it.copy(flashcardIndex = prev) }
            speakWord(current.words[prev].word)
        }
    }

    fun submitMultipleChoiceOption(optionIndex: Int) {
        val current = _session.value
        if (current.lastAnswerCorrect != null) return
        val question = current.currentQuestion ?: return
        val picked = question.options.getOrNull(optionIndex) ?: return
        val isCorrect = picked.id == question.wordItem.id
        recordQuizOutcome(question.wordItem, isCorrect, selectedOptionIndex = optionIndex)
    }

    fun tapSpellingTile(tileIndex: Int) {
        val current = _session.value
        if (current.lastAnswerCorrect != null) return
        if (current.spellingInputIndices.contains(tileIndex)) return
        _session.update { it.copy(spellingInputIndices = it.spellingInputIndices + tileIndex) }
    }

    fun popSpellingTile() {
        val current = _session.value
        if (current.lastAnswerCorrect != null) return
        if (current.spellingInputIndices.isEmpty()) return
        _session.update { it.copy(spellingInputIndices = it.spellingInputIndices.dropLast(1)) }
    }

    fun clearSpellingInput() {
        val current = _session.value
        if (current.lastAnswerCorrect != null) return
        _session.update { it.copy(spellingInputIndices = emptyList()) }
    }

    fun hintSpellingLetter() {
        val current = _session.value
        if (current.lastAnswerCorrect != null) return
        val question = current.currentQuestion ?: return
        val target = question.wordItem.word.lowercase()
        val nextPos = current.spellingInputIndices.size
        if (nextPos >= target.length) return
        val neededChar = target[nextPos]
        val availableIdx = question.scrambledLetters.indices.firstOrNull { idx ->
            !current.spellingInputIndices.contains(idx) && question.scrambledLetters[idx] == neededChar
        } ?: return
        _session.update { it.copy(spellingInputIndices = it.spellingInputIndices + availableIdx) }
    }

    fun submitSpellingAnswer() {
        val current = _session.value
        if (current.lastAnswerCorrect != null) return
        val question = current.currentQuestion ?: return
        val typed = current.spellingInputIndices
            .mapNotNull { question.scrambledLetters.getOrNull(it) }
            .joinToString("")
        val isCorrect = typed.equals(question.wordItem.word, ignoreCase = true)
        recordQuizOutcome(question.wordItem, isCorrect, selectedOptionIndex = null)
    }

    private fun recordQuizOutcome(
        wordItem: WordItem,
        isCorrect: Boolean,
        selectedOptionIndex: Int?
    ) {
        val isMistakeDrill = _session.value.isMistakeDrill
        _session.update { state ->
            state.copy(
                selectedOptionIndex = selectedOptionIndex,
                lastAnswerCorrect = isCorrect,
                correctCount = if (isCorrect) state.correctCount + 1 else state.correctCount,
                wrongWordIds = if (isCorrect) state.wrongWordIds else state.wrongWordIds + wordItem.id
            )
        }
        viewModelScope.launch {
            progressRepo.recordWordAttempt(
                userId = currentUserId,
                wordId = wordItem.id,
                isCorrect = isCorrect,
                todayDateKey = PrinceProgressRepository.todayDateKey(),
                graduateOnCorrect = isMistakeDrill
            )
        }
        speakWord(wordItem.word)
    }

    fun nextQuizQuestion() {
        val current = _session.value
        val nextIdx = current.questionIndex + 1
        if (nextIdx < current.questions.size) {
            _session.update {
                it.copy(
                    questionIndex = nextIdx,
                    selectedOptionIndex = null,
                    spellingInputIndices = emptyList(),
                    lastAnswerCorrect = null
                )
            }
            val nextQ = current.questions[nextIdx]
            if (nextQ.type == QuizQuestionType.LISTEN_PICK) {
                speakWord(nextQ.wordItem.word)
            }
        } else {
            finishSession()
        }
    }

    private fun finishSession() {
        val snapshot = _session.value
        _session.update { it.copy(phase = SessionPhase.SUMMARY, isSavingResult = true) }
        viewModelScope.launch {
            val result = progressRepo.syncCheckInAndMedals(
                userId = currentUserId,
                dateKey = PrinceProgressRepository.todayDateKey(),
                wordsReviewedDelta = snapshot.words.size,
                quizCorrectDelta = snapshot.correctCount,
                forceGoalMet = !snapshot.isMistakeDrill
            )
            val newMedals = result.getOrDefault(emptyList())
            if (result.isFailure) {
                _feedbackMessage.value = "本次成绩保存失败，请检查网络"
            }
            _session.update {
                it.copy(
                    isSavingResult = false,
                    newlyUnlockedMedals = newMedals
                )
            }
        }
    }

    fun closeSession() {
        pronunciationEngine.stop()
        _session.value = StudySessionState()
    }

    fun performManualCheckIn() {
        viewModelScope.launch {
            val result = progressRepo.syncCheckInAndMedals(
                userId = currentUserId,
                dateKey = PrinceProgressRepository.todayDateKey(),
                wordsReviewedDelta = 0,
                quizCorrectDelta = 0,
                forceGoalMet = true
            )
            result.onSuccess { newMedals ->
                _feedbackMessage.value = if (newMedals.isNotEmpty()) {
                    "今日打卡成功！并解锁了 ${newMedals.size} 枚新勋章！"
                } else {
                    "今日打卡成功，继续保持连胜吧！"
                }
            }.onFailure {
                _feedbackMessage.value = "打卡同步失败，请稍后重试"
            }
        }
    }

    fun markMistakeMastered(wordId: String) {
        viewModelScope.launch {
            val res = progressRepo.markWordMastered(currentUserId, wordId)
            if (res.isSuccess) {
                val today = PrinceProgressRepository.todayDateKey()
                progressRepo.syncCheckInAndMedals(
                    userId = currentUserId,
                    dateKey = today,
                    wordsReviewedDelta = 0,
                    quizCorrectDelta = 0,
                    forceGoalMet = false
                )
                _feedbackMessage.value = "已移出错题本，真棒！"
            } else {
                _feedbackMessage.value = "更新状态失败，请稍后重试"
            }
        }
    }

    fun toggleWordMistake(wordId: String) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val status = data.progressByWordId[wordId]?.status
        viewModelScope.launch {
            if (status == WordStatus.MISTAKE.name) {
                progressRepo.markWordMastered(currentUserId, wordId)
                _feedbackMessage.value = "已标为掌握"
            } else {
                progressRepo.markWordAsMistake(
                    userId = currentUserId,
                    wordId = wordId,
                    dateKey = PrinceProgressRepository.todayDateKey()
                )
                _feedbackMessage.value = "已加入错题本重点复习"
            }
        }
    }

    fun updatePreferences(dailyGoal: Int, speechRatePercent: Int) {
        viewModelScope.launch {
            val res = progressRepo.updateSettings(currentUserId, dailyGoal, speechRatePercent)
            _feedbackMessage.value = if (res.isSuccess) {
                "学习设置已保存"
            } else {
                "设置保存失败，请重试"
            }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    private fun buildMixedQuestions(
        sessionWords: List<WordItem>,
        pool: List<WordItem>
    ): List<QuizQuestion> {
        return sessionWords.mapIndexed { index, target ->
            val type = when {
                target.word.length in 2..10 && index % 3 == 2 -> QuizQuestionType.SPELLING_TILES
                index % 3 == 0 -> QuizQuestionType.LISTEN_PICK
                else -> QuizQuestionType.WORD_TO_MEANING
            }
            if (type == QuizQuestionType.SPELLING_TILES) {
                val letters = target.word.lowercase().toList().shuffled()
                QuizQuestion(
                    wordItem = target,
                    type = type,
                    scrambledLetters = letters
                )
            } else {
                val distractors = pool
                    .filter { it.id != target.id }
                    .sortedBy { if (it.stage == target.stage) 0 else 1 }
                    .shuffled()
                    .take(3)
                val options = (distractors + target).shuffled()
                QuizQuestion(
                    wordItem = target,
                    type = type,
                    options = options
                )
            }
        }
    }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.mapSuccessWithFirestoreCatch(
        tagSuffix: String
    ): kotlinx.coroutines.flow.Flow<UiState<T>> =
        kotlinx.coroutines.flow.flow {
            try {
                collect { value -> emit(UiState.Success(value)) }
            } catch (error: Throwable) {
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("PrinceVM_$tagSuffix", "Error observing stream", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "加载学习数据时出现问题，请重试"))
            }
        }

    override fun onCleared() {
        super.onCleared()
        pronunciationEngine.stop()
    }
}
