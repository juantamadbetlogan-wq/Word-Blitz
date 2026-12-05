package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalGameStore
import com.example.data.WordRushRepository
import com.example.engine.PuzzleEngine
import com.example.model.GameMode
import com.example.model.GameRun
import com.example.model.LeaderboardEntry
import com.example.model.LocalPlayerStats
import com.example.model.LocalRunRecord
import com.example.model.PuzzleBoard
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class GameSessionState(
    val mode: GameMode,
    val board: PuzzleBoard,
    val rackLetters: List<Char>,
    val selectedRackIndices: List<Int> = emptyList(),
    val foundWords: List<String> = emptyList(),
    val score: Int = 0,
    val comboStreak: Int = 0,
    val remainingSeconds: Int,
    val totalSeconds: Int,
    val isFinished: Boolean = false,
    val timeBonusAwarded: Int = 0,
    val feedbackText: String? = null,
    val isFeedbackPositive: Boolean = true,
    val isNewPersonalBest: Boolean = false
) {
    val currentWord: String
        get() = selectedRackIndices.mapNotNull { rackLetters.getOrNull(it) }.joinToString("")
}

@OptIn(ExperimentalCoroutinesApi::class)
class WordRushViewModel(
    private val puzzleEngine: PuzzleEngine,
    private val localGameStore: LocalGameStore,
    private val repository: WordRushRepository?,
    val currentUserId: String?,
    val playerDisplayName: String,
    val isOnline: StateFlow<Boolean>
) : ViewModel() {

    val todayDate: String = puzzleEngine.todayDateString()

    val localStats: StateFlow<LocalPlayerStats> = localGameStore.offlineStats
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LocalPlayerStats()
        )

    val cloudProfile: StateFlow<UiState<UserProfile?>> =
        if (repository != null && !currentUserId.isNullOrBlank()) {
            repository.observeUserProfile(currentUserId)
                .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing profile", rootError)
                    emit(UiState.Error(rootError.message ?: "Unable to load profile"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading
                )
        } else {
            MutableStateFlow<UiState<UserProfile?>>(UiState.Success(null)).asStateFlow()
        }

    val cloudRecentRuns: StateFlow<UiState<List<GameRun>>> =
        if (repository != null && !currentUserId.isNullOrBlank()) {
            repository.observeRecentRuns(currentUserId)
                .map<List<GameRun>, UiState<List<GameRun>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing recent runs", rootError)
                    emit(UiState.Error(rootError.message ?: "Unable to load runs"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading
                )
        } else {
            MutableStateFlow<UiState<List<GameRun>>>(UiState.Success(emptyList())).asStateFlow()
        }

    private val _selectedLeaderboardMode = MutableStateFlow(GameMode.TIME_KILLER_45S)
    val selectedLeaderboardMode: StateFlow<GameMode> = _selectedLeaderboardMode.asStateFlow()

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        if (repository != null && !currentUserId.isNullOrBlank()) {
            _selectedLeaderboardMode
                .flatMapLatest { mode ->
                    repository.observeLeaderboard(mode, todayDate)
                        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing leaderboard", rootError)
                            emit(UiState.Error(rootError.message ?: "Unable to load leaderboard"))
                        }
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading
                )
        } else {
            MutableStateFlow<UiState<List<LeaderboardEntry>>>(UiState.Success(emptyList())).asStateFlow()
        }

    private val _selectedTimeKillerMode = MutableStateFlow(GameMode.TIME_KILLER_45S)
    val selectedTimeKillerMode: StateFlow<GameMode> = _selectedTimeKillerMode.asStateFlow()

    private val _activeSession = MutableStateFlow<GameSessionState?>(null)
    val activeSession: StateFlow<GameSessionState?> = _activeSession.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private var timerJob: Job? = null

    init {
        if (repository != null && !currentUserId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.ensureUserProfile(currentUserId, playerDisplayName)
                syncPendingOfflineRuns()
            }
            viewModelScope.launch {
                combine(isOnline, localGameStore.offlineStats) { online, stats ->
                    online to stats.pendingSyncRuns
                }.collect { (online, pending) ->
                    if (online && pending.isNotEmpty()) {
                        syncPendingOfflineRuns()
                    }
                }
            }
        }
    }

    fun selectTimeKillerMode(mode: GameMode) {
        if (mode != GameMode.DAILY_CHALLENGE) {
            _selectedTimeKillerMode.value = mode
        }
    }

    fun selectLeaderboardMode(mode: GameMode) {
        _selectedLeaderboardMode.value = mode
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun startNewGame(mode: GameMode) {
        timerJob?.cancel()
        val board = if (mode == GameMode.DAILY_CHALLENGE) {
            puzzleEngine.generateDailyPuzzle(todayDate)
        } else {
            puzzleEngine.generateTimeKillerPuzzle()
        }
        val session = GameSessionState(
            mode = mode,
            board = board,
            rackLetters = board.rackLetters,
            remainingSeconds = mode.durationSeconds,
            totalSeconds = mode.durationSeconds
        )
        _activeSession.value = session
        startTimer()
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _activeSession.value ?: break
                if (current.isFinished) break
                val nextSeconds = current.remainingSeconds - 1
                if (nextSeconds <= 0) {
                    finishRound(timeBonus = 0)
                    break
                } else {
                    _activeSession.update { state ->
                        state?.copy(remainingSeconds = nextSeconds)
                    }
                }
            }
        }
    }

    fun tapRackTile(index: Int) {
        _activeSession.update { state ->
            if (state == null || state.isFinished) return@update state
            if (index !in state.rackLetters.indices) return@update state
            if (index in state.selectedRackIndices) {
                // Tapping an already selected rack tile removes its last occurrence cleanly
                state.copy(
                    selectedRackIndices = state.selectedRackIndices - index,
                    feedbackText = null
                )
            } else {
                state.copy(
                    selectedRackIndices = state.selectedRackIndices + index,
                    feedbackText = null
                )
            }
        }
    }

    fun tapSlotIndex(slotPosition: Int) {
        _activeSession.update { state ->
            if (state == null || state.isFinished) return@update state
            if (slotPosition !in state.selectedRackIndices.indices) return@update state
            val updated = state.selectedRackIndices.toMutableList()
            updated.removeAt(slotPosition)
            state.copy(selectedRackIndices = updated, feedbackText = null)
        }
    }

    fun clearCurrentWord() {
        _activeSession.update { state ->
            if (state == null || state.isFinished) return@update state
            state.copy(selectedRackIndices = emptyList(), feedbackText = null)
        }
    }

    fun shuffleRack() {
        _activeSession.update { state ->
            if (state == null || state.isFinished) return@update state
            val shuffled = state.rackLetters.shuffled()
            state.copy(
                rackLetters = shuffled,
                selectedRackIndices = emptyList(),
                feedbackText = null
            )
        }
    }

    fun submitCurrentWord() {
        val current = _activeSession.value ?: return
        if (current.isFinished) return

        val candidate = current.currentWord
        if (candidate.length < 3) {
            _activeSession.update {
                it?.copy(
                    feedbackText = "Tap at least 3 letters",
                    isFeedbackPositive = false
                )
            }
            return
        }

        if (candidate in current.foundWords) {
            _activeSession.update {
                it?.copy(
                    selectedRackIndices = emptyList(),
                    feedbackText = "$candidate already found!",
                    isFeedbackPositive = false
                )
            }
            return
        }

        if (candidate in current.board.validWords) {
            val nextStreak = current.comboStreak + 1
            val points = puzzleEngine.scoreForWord(candidate, nextStreak)
            val updatedFound = listOf(candidate) + current.foundWords
            val nextScore = current.score + points
            val streakLabel = if (nextStreak >= 2) " • ${nextStreak}x Streak!" else ""
            val foundAll = updatedFound.size >= current.board.validWords.size

            _activeSession.update {
                it?.copy(
                    foundWords = updatedFound,
                    score = nextScore,
                    comboStreak = nextStreak,
                    selectedRackIndices = emptyList(),
                    feedbackText = "+$points pts for $candidate$streakLabel",
                    isFeedbackPositive = true
                )
            }
            if (foundAll) {
                timerJob?.cancel()
                val bonus = current.remainingSeconds * 3
                finishRound(timeBonus = bonus)
            }
        } else {
            _activeSession.update {
                it?.copy(
                    comboStreak = 0,
                    selectedRackIndices = emptyList(),
                    feedbackText = "$candidate not in dictionary",
                    isFeedbackPositive = false
                )
            }
        }
    }

    fun finishRoundEarly() {
        timerJob?.cancel()
        finishRound(timeBonus = 0)
    }

    private fun finishRound(timeBonus: Int) {
        val current = _activeSession.value ?: return
        if (current.isFinished) return

        val finalScore = current.score + timeBonus
        val statsSnapshot = localStats.value
        val previousBest = when (current.mode) {
            GameMode.TIME_KILLER_45S -> statsSnapshot.bestScore45s
            GameMode.TIME_KILLER_2M -> statsSnapshot.bestScore2m
            GameMode.TIME_KILLER_5M -> statsSnapshot.bestScore5m
            GameMode.DAILY_CHALLENGE -> 0
        }
        val isNewBest = current.mode != GameMode.DAILY_CHALLENGE && finalScore > 0 && finalScore > previousBest

        _activeSession.value = current.copy(
            score = finalScore,
            timeBonusAwarded = timeBonus,
            isFinished = true,
            selectedRackIndices = emptyList(),
            isNewPersonalBest = isNewBest,
            feedbackText = if (timeBonus > 0) "Cleared all words! +$timeBonus time bonus" else null,
            isFeedbackPositive = true
        )

        val record = LocalRunRecord(
            runId = "run_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            mode = current.mode,
            score = finalScore,
            wordsFoundCount = current.foundWords.size,
            totalPossibleWords = current.board.validWords.size,
            letters = current.board.rackString,
            durationSeconds = current.totalSeconds,
            challengeDate = current.board.challengeDate
        )

        viewModelScope.launch {
            val shouldQueueForCloud = repository == null || currentUserId.isNullOrBlank() || !isOnline.value
            localGameStore.recordRunLocally(record, queueForCloudSync = shouldQueueForCloud)

            if (repository != null && !currentUserId.isNullOrBlank()) {
                val result = repository.submitCompletedRun(currentUserId, playerDisplayName, record)
                if (result.isFailure) {
                    // Re-queue if cloud submission failed while offline/transiently unavailable
                    localGameStore.recordRunLocally(record, queueForCloudSync = true)
                    _syncMessage.value = "Saved offline — will sync when online."
                }
            }
        }
    }

    fun dismissSession() {
        timerJob?.cancel()
        _activeSession.value = null
    }

    fun replayWelcomeTutorial() {
        viewModelScope.launch {
            localGameStore.resetWelcomeForTutorial()
        }
    }

    private suspend fun syncPendingOfflineRuns() {
        val repo = repository ?: return
        val uid = currentUserId ?: return
        val stats = localGameStore.offlineStats.first()
        if (stats.pendingSyncRuns.isEmpty()) return

        val syncedIds = mutableSetOf<String>()
        for (pending in stats.pendingSyncRuns) {
            val result = repo.submitCompletedRun(uid, playerDisplayName, pending)
            if (result.isSuccess) {
                syncedIds.add(pending.runId)
            }
        }
        if (syncedIds.isNotEmpty()) {
            localGameStore.clearSyncedRuns(syncedIds)
            _syncMessage.value = "Synced ${syncedIds.size} offline game(s) to Global Leaderboard!"
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }

    private companion object {
        const val TAG = "WordRushVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
