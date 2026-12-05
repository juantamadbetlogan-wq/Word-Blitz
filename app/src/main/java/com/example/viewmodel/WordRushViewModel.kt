package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalGameStore
import com.example.data.WordRushRepository
import com.example.engine.PuzzleEngine
import com.example.model.DuelChallenge
import com.example.model.DuelStatus
import com.example.model.GameMode
import com.example.model.GameRun
import com.example.model.GridCell
import com.example.model.LeaderboardEntry
import com.example.model.LocalPlayerStats
import com.example.model.LocalRunRecord
import com.example.model.PlacedWord
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WordSearchBoard
import com.example.model.defaultHintsForMode
import com.example.util.SoundEffects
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class GameSessionState(
    val mode: GameMode,
    val board: WordSearchBoard,
    val foundWords: List<PlacedWord> = emptyList(),
    val hintedCell: GridCell? = null,
    val hintsRemaining: Int = defaultHintsForMode(mode),
    val boardsCleared: Int = 0,
    val totalWordsFoundInRun: Int = 0,
    val totalWordsInRun: Int = 0,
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
    val foundWordNames: Set<String>
        get() = foundWords.map { it.word }.toSet()
}

data class DuelSessionState(
    val challengeId: String,
    val mode: GameMode,
    val boardSeed: Long,
    val isChallenger: Boolean,
    val myName: String,
    val opponentName: String,
    val board: WordSearchBoard,
    val opponentBoard: WordSearchBoard,
    val foundWords: List<PlacedWord> = emptyList(),
    val hintedCell: GridCell? = null,
    val hintsRemaining: Int = defaultHintsForMode(mode),
    val myBoardsCleared: Int = 0,
    val myWordsFoundInRun: Int = 0,
    val myTotalWordsInRun: Int = 0,
    val myScore: Int = 0,
    val myComboStreak: Int = 0,
    val opponentScore: Int = 0,
    val opponentWords: Int = 0,
    val opponentBoards: Int = 0,
    val opponentLastWord: String = "",
    val opponentDone: Boolean = false,
    val remainingSeconds: Int,
    val totalSeconds: Int,
    val isFinished: Boolean = false,
    val feedbackText: String? = null,
    val isFeedbackPositive: Boolean = true
) {
    val foundWordNames: Set<String>
        get() = foundWords.map { it.word }.toSet()
}

@OptIn(ExperimentalCoroutinesApi::class)
class WordRushViewModel(
    private val puzzleEngine: PuzzleEngine,
    private val localGameStore: LocalGameStore,
    private val repository: WordRushRepository?,
    val currentUserId: String?,
    val playerDisplayName: String,
    val isOnline: StateFlow<Boolean>,
    private val soundEffects: SoundEffects = SoundEffects()
) : ViewModel() {

    val todayDate: String = puzzleEngine.todayDateString()

    val soundEnabled: StateFlow<Boolean> = localGameStore.soundEnabled
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = true
        )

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

    val duelChallenges: StateFlow<List<DuelChallenge>> =
        if (repository != null && !currentUserId.isNullOrBlank()) {
            repository.observeDuelChallenges(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing duel challenges", firestoreError ?: error)
                    emit(emptyList())
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.Eagerly,
                    initialValue = emptyList()
                )
        } else {
            MutableStateFlow<List<DuelChallenge>>(emptyList()).asStateFlow()
        }

    private val _selectedTimeKillerMode = MutableStateFlow(GameMode.TIME_KILLER_45S)
    val selectedTimeKillerMode: StateFlow<GameMode> = _selectedTimeKillerMode.asStateFlow()

    private val _activeSession = MutableStateFlow<GameSessionState?>(null)
    val activeSession: StateFlow<GameSessionState?> = _activeSession.asStateFlow()

    private val _activeDuelSession = MutableStateFlow<DuelSessionState?>(null)
    val activeDuelSession: StateFlow<DuelSessionState?> = _activeDuelSession.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private var timerJob: Job? = null
    private var duelTimerJob: Job? = null
    private val notifiedInviteIds = mutableSetOf<String>()
    private val launchedDuelIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            soundEnabled.collect { enabled ->
                soundEffects.isEnabled = enabled
            }
        }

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
            viewModelScope.launch {
                duelChallenges.collect { challenges ->
                    handleDuelChallengeUpdates(challenges, currentUserId)
                }
            }
        }
    }

    private fun handleDuelChallengeUpdates(challenges: List<DuelChallenge>, uid: String) {
        // 1. Play chime for newly received incoming PENDING invites
        challenges
            .filter { it.opponentId == uid && it.parsedStatus == DuelStatus.PENDING }
            .forEach { invite ->
                if (notifiedInviteIds.add(invite.id)) {
                    soundEffects.playChallengeInvite()
                }
            }

        // 2. Sync active duel session with opponent's live Firestore updates
        val currentDuel = _activeDuelSession.value
        if (currentDuel != null) {
            val updatedDoc = challenges.firstOrNull { it.id == currentDuel.challengeId }
            if (updatedDoc != null) {
                val oppScore = if (currentDuel.isChallenger) updatedDoc.opponentScore.toInt() else updatedDoc.challengerScore.toInt()
                val oppWords = if (currentDuel.isChallenger) updatedDoc.opponentWords.toInt() else updatedDoc.challengerWords.toInt()
                val oppBoards = if (currentDuel.isChallenger) updatedDoc.opponentBoards.toInt() else updatedDoc.challengerBoards.toInt()
                val oppLastWord = if (currentDuel.isChallenger) updatedDoc.opponentLastWord else updatedDoc.challengerLastWord
                val oppDone = if (currentDuel.isChallenger) updatedDoc.opponentDone else updatedDoc.challengerDone

                val oppBoard = if (oppBoards != currentDuel.opponentBoards) {
                    puzzleEngine.generateDuelBoard(currentDuel.mode, currentDuel.boardSeed, oppBoards)
                } else {
                    currentDuel.opponentBoard
                }

                _activeDuelSession.update { state ->
                    state?.copy(
                        opponentScore = oppScore,
                        opponentWords = oppWords,
                        opponentBoards = oppBoards,
                        opponentBoard = oppBoard,
                        opponentLastWord = oppLastWord,
                        opponentDone = oppDone
                    )
                }
            }
            return
        }

        // 3. Auto-launch when an invited/created challenge transitions to ACTIVE
        val readyDuel = challenges.firstOrNull {
            it.parsedStatus == DuelStatus.ACTIVE && it.id !in launchedDuelIds
        }
        if (readyDuel != null && _activeSession.value == null) {
            startDuelSession(readyDuel, uid)
        }
    }

    fun toggleSound() {
        val next = !soundEnabled.value
        soundEffects.isEnabled = next
        viewModelScope.launch {
            localGameStore.setSoundEnabled(next)
            if (next) {
                soundEffects.playHint()
            }
        }
    }

    fun onSwipeCellChanged() {
        soundEffects.playSwipeTick()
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

    // --- Solo Gameplay ---

    fun startNewGame(mode: GameMode) {
        if (_activeDuelSession.value != null) return
        timerJob?.cancel()
        val board = createBoardForMode(mode)
        _activeSession.value = GameSessionState(
            mode = mode,
            board = board,
            hintsRemaining = defaultHintsForMode(mode),
            totalWordsInRun = board.placedWords.size,
            remainingSeconds = mode.durationSeconds,
            totalSeconds = mode.durationSeconds
        )
        startTimer()
    }

    private fun createBoardForMode(mode: GameMode): WordSearchBoard {
        return when (mode) {
            GameMode.TIME_KILLER_45S -> puzzleEngine.generateTimeKillerBoard(gridSize = 8, wordCount = 6)
            GameMode.TIME_KILLER_2M -> puzzleEngine.generateTimeKillerBoard(gridSize = 9, wordCount = 8)
            GameMode.TIME_KILLER_5M -> puzzleEngine.generateTimeKillerBoard(gridSize = 10, wordCount = 10)
            GameMode.DAILY_CHALLENGE -> puzzleEngine.generateDailyBoard(todayDate)
        }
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
                    if (nextSeconds <= 5) {
                        soundEffects.playCountdownTick()
                    }
                    _activeSession.update { state ->
                        state?.copy(remainingSeconds = nextSeconds)
                    }
                }
            }
        }
    }

    fun readDraggedWord(start: GridCell, end: GridCell): String {
        val board = _activeSession.value?.board ?: _activeDuelSession.value?.board ?: return ""
        val cells = puzzleEngine.extractLineCells(start, end)
        if (cells.isEmpty()) return ""
        return cells.mapNotNull { cell ->
            board.grid.getOrNull(cell.row)?.getOrNull(cell.col)
        }.joinToString("")
    }

    fun submitSelection(start: GridCell, end: GridCell) {
        val current = _activeSession.value ?: return
        if (current.isFinished) return

        val cells = puzzleEngine.extractLineCells(start, end)
        if (cells.size < 3) return

        val forward = cells.mapNotNull { c ->
            current.board.grid.getOrNull(c.row)?.getOrNull(c.col)
        }.joinToString("")
        val reverse = forward.reversed()

        val alreadyFoundNames = current.foundWordNames
        val matched = current.board.placedWords.firstOrNull { placed ->
            placed.word !in alreadyFoundNames &&
                (placed.word == forward || placed.word == reverse)
        }

        if (matched == null) {
            val alreadyFound = current.board.placedWords.any {
                it.word in alreadyFoundNames && (it.word == forward || it.word == reverse)
            }
            if (!alreadyFound) {
                soundEffects.playInvalidSwipe()
                _activeSession.update {
                    it?.copy(
                        comboStreak = 0,
                        feedbackText = "$forward — keep searching!",
                        isFeedbackPositive = false
                    )
                }
            }
            return
        }

        val nextStreak = current.comboStreak + 1
        val points = puzzleEngine.scoreForWord(matched.word, nextStreak)
        val updatedFound = current.foundWords + matched
        val nextScore = current.score + points
        val nextWordsFoundInRun = current.totalWordsFoundInRun + 1
        val clearedBoard = updatedFound.size >= current.board.placedWords.size
        val streakSuffix = if (nextStreak >= 2) " • ${nextStreak}x Streak!" else ""

        if (clearedBoard) {
            soundEffects.playBoardCleared()
            if (current.mode == GameMode.DAILY_CHALLENGE) {
                _activeSession.update {
                    it?.copy(
                        foundWords = updatedFound,
                        hintedCell = null,
                        boardsCleared = it.boardsCleared + 1,
                        totalWordsFoundInRun = nextWordsFoundInRun,
                        score = nextScore,
                        comboStreak = nextStreak,
                        feedbackText = "+$points pts for ${matched.word}!",
                        isFeedbackPositive = true
                    )
                }
                timerJob?.cancel()
                finishRound(timeBonus = current.remainingSeconds * 4)
            } else {
                val clearBonus = 150
                val nextBoard = createBoardForMode(current.mode)
                _activeSession.update {
                    it?.copy(
                        board = nextBoard,
                        foundWords = emptyList(),
                        hintedCell = null,
                        boardsCleared = it.boardsCleared + 1,
                        totalWordsFoundInRun = nextWordsFoundInRun,
                        totalWordsInRun = it.totalWordsInRun + nextBoard.placedWords.size,
                        score = nextScore + clearBonus,
                        comboStreak = nextStreak,
                        feedbackText = "Grid cleared! +$clearBonus bonus — new grid!",
                        isFeedbackPositive = true
                    )
                }
            }
        } else {
            soundEffects.playWordFound(nextStreak)
            _activeSession.update {
                it?.copy(
                    foundWords = updatedFound,
                    hintedCell = null,
                    totalWordsFoundInRun = nextWordsFoundInRun,
                    score = nextScore,
                    comboStreak = nextStreak,
                    feedbackText = "+$points pts for ${matched.word}$streakSuffix",
                    isFeedbackPositive = true
                )
            }
        }
    }

    fun useHint() {
        val current = _activeSession.value ?: return
        if (current.isFinished) return
        if (current.hintsRemaining <= 0) {
            soundEffects.playInvalidSwipe()
            _activeSession.update {
                it?.copy(
                    feedbackText = "No hints remaining this round!",
                    isFeedbackPositive = false
                )
            }
            return
        }
        val unfound = current.board.placedWords.firstOrNull { it.word !in current.foundWordNames }
            ?: return
        val remaining = current.hintsRemaining - 1
        soundEffects.playHint()
        _activeSession.update {
            it?.copy(
                hintedCell = GridCell(unfound.startRow, unfound.startCol),
                hintsRemaining = remaining,
                feedbackText = "Hint ($remaining left): ${unfound.word} starts at the gold letter",
                isFeedbackPositive = true
            )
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
        soundEffects.playRoundComplete(isWin = finalScore > 0)

        _activeSession.value = current.copy(
            score = finalScore,
            timeBonusAwarded = timeBonus,
            isFinished = true,
            hintedCell = null,
            isNewPersonalBest = isNewBest,
            feedbackText = if (timeBonus > 0) "Daily Grid Cleared! +$timeBonus speed bonus" else null,
            isFeedbackPositive = true
        )

        persistCompletedRun(
            mode = current.mode,
            score = finalScore,
            wordsFound = current.totalWordsFoundInRun,
            totalWords = current.totalWordsInRun,
            themeCode = current.board.themeCode,
            durationSeconds = current.totalSeconds,
            challengeDate = current.board.challengeDate
        )
    }

    fun dismissSession() {
        timerJob?.cancel()
        _activeSession.value = null
    }

    // --- 1v1 Leaderboard Challenges & Real-Time Split-Screen Duel ---

    fun sendChallenge(opponent: LeaderboardEntry, mode: GameMode) {
        val repo = repository ?: return
        val uid = currentUserId ?: return
        if (opponent.userId.isBlank() || opponent.userId == uid) return

        val duelMode = if (mode == GameMode.TIME_KILLER_2M) GameMode.TIME_KILLER_2M else GameMode.TIME_KILLER_45S
        val boardSeed = kotlin.math.abs(System.nanoTime() xor System.currentTimeMillis())

        viewModelScope.launch {
            val result = repo.createDuelChallenge(
                challengerId = uid,
                challengerName = playerDisplayName,
                opponentId = opponent.userId,
                opponentName = opponent.displayName,
                mode = duelMode,
                boardSeed = boardSeed
            )
            if (result.isSuccess) {
                soundEffects.playHint()
                _syncMessage.value = "Challenge sent to ${opponent.displayName}!"
            } else {
                _syncMessage.value = "Couldn't send challenge. Check your connection."
            }
        }
    }

    fun acceptChallenge(challenge: DuelChallenge) {
        val repo = repository ?: return
        val uid = currentUserId ?: return
        if (challenge.id.isBlank()) return
        viewModelScope.launch {
            val result = repo.acceptDuelChallenge(challenge.id)
            if (result.isSuccess) {
                startDuelSession(challenge, uid)
            } else {
                _syncMessage.value = "Challenge is no longer available."
            }
        }
    }

    fun declineChallenge(challenge: DuelChallenge) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.declineDuelChallenge(challenge.id)
        }
    }

    fun cancelChallenge(challenge: DuelChallenge) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.cancelDuelChallenge(challenge.id)
        }
    }

    private fun startDuelSession(challenge: DuelChallenge, uid: String) {
        if (!launchedDuelIds.add(challenge.id)) return
        duelTimerJob?.cancel()
        timerJob?.cancel()
        _activeSession.value = null

        val duelMode = challenge.parsedMode
        val isChallenger = challenge.challengerId == uid
        val initialBoard = puzzleEngine.generateDuelBoard(duelMode, challenge.boardSeed, 0)
        val oppBoards = if (isChallenger) challenge.opponentBoards.toInt() else challenge.challengerBoards.toInt()
        val oppBoard = puzzleEngine.generateDuelBoard(duelMode, challenge.boardSeed, oppBoards)
        val duration = challenge.durationSeconds.toInt().coerceIn(30, 300)

        soundEffects.playBoardCleared()

        _activeDuelSession.value = DuelSessionState(
            challengeId = challenge.id,
            mode = duelMode,
            boardSeed = challenge.boardSeed,
            isChallenger = isChallenger,
            myName = if (isChallenger) challenge.challengerName else challenge.opponentName,
            opponentName = if (isChallenger) challenge.opponentName else challenge.challengerName,
            board = initialBoard,
            opponentBoard = oppBoard,
            hintsRemaining = defaultHintsForMode(duelMode),
            myTotalWordsInRun = initialBoard.placedWords.size,
            opponentScore = if (isChallenger) challenge.opponentScore.toInt() else challenge.challengerScore.toInt(),
            opponentWords = if (isChallenger) challenge.opponentWords.toInt() else challenge.challengerWords.toInt(),
            opponentBoards = oppBoards,
            opponentLastWord = if (isChallenger) challenge.opponentLastWord else challenge.challengerLastWord,
            opponentDone = if (isChallenger) challenge.opponentDone else challenge.challengerDone,
            remainingSeconds = duration,
            totalSeconds = duration
        )

        duelTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _activeDuelSession.value ?: break
                if (current.isFinished) break
                val nextSeconds = current.remainingSeconds - 1
                if (nextSeconds <= 0) {
                    finishDuelRound()
                    break
                } else {
                    if (nextSeconds <= 5) {
                        soundEffects.playCountdownTick()
                    }
                    _activeDuelSession.update { it?.copy(remainingSeconds = nextSeconds) }
                }
            }
        }
    }

    fun submitDuelSelection(start: GridCell, end: GridCell) {
        val current = _activeDuelSession.value ?: return
        if (current.isFinished) return

        val cells = puzzleEngine.extractLineCells(start, end)
        if (cells.size < 3) return

        val forward = cells.mapNotNull { c ->
            current.board.grid.getOrNull(c.row)?.getOrNull(c.col)
        }.joinToString("")
        val reverse = forward.reversed()

        val alreadyFoundNames = current.foundWordNames
        val matched = current.board.placedWords.firstOrNull { placed ->
            placed.word !in alreadyFoundNames &&
                (placed.word == forward || placed.word == reverse)
        }

        if (matched == null) {
            val alreadyFound = current.board.placedWords.any {
                it.word in alreadyFoundNames && (it.word == forward || it.word == reverse)
            }
            if (!alreadyFound) {
                soundEffects.playInvalidSwipe()
                _activeDuelSession.update {
                    it?.copy(
                        myComboStreak = 0,
                        feedbackText = "$forward — keep searching!",
                        isFeedbackPositive = false
                    )
                }
            }
            return
        }

        val nextStreak = current.myComboStreak + 1
        val points = puzzleEngine.scoreForWord(matched.word, nextStreak)
        val updatedFound = current.foundWords + matched
        val nextWordsFound = current.myWordsFoundInRun + 1
        val clearedBoard = updatedFound.size >= current.board.placedWords.size
        val clearBonus = if (clearedBoard) 150 else 0
        val nextScore = current.myScore + points + clearBonus
        val nextBoardsCleared = if (clearedBoard) current.myBoardsCleared + 1 else current.myBoardsCleared

        if (clearedBoard) {
            soundEffects.playBoardCleared()
            val nextBoard = puzzleEngine.generateDuelBoard(current.mode, current.boardSeed, nextBoardsCleared)
            _activeDuelSession.update {
                it?.copy(
                    board = nextBoard,
                    foundWords = emptyList(),
                    hintedCell = null,
                    myBoardsCleared = nextBoardsCleared,
                    myWordsFoundInRun = nextWordsFound,
                    myTotalWordsInRun = it.myTotalWordsInRun + nextBoard.placedWords.size,
                    myScore = nextScore,
                    myComboStreak = nextStreak,
                    feedbackText = "Grid cleared! +$clearBonus bonus — race ahead!",
                    isFeedbackPositive = true
                )
            }
        } else {
            soundEffects.playWordFound(nextStreak)
            val streakSuffix = if (nextStreak >= 2) " • ${nextStreak}x" else ""
            _activeDuelSession.update {
                it?.copy(
                    foundWords = updatedFound,
                    hintedCell = null,
                    myWordsFoundInRun = nextWordsFound,
                    myScore = nextScore,
                    myComboStreak = nextStreak,
                    feedbackText = "+$points pts for ${matched.word}$streakSuffix",
                    isFeedbackPositive = true
                )
            }
        }

        repository?.let { repo ->
            viewModelScope.launch {
                repo.updateDuelProgress(
                    challengeId = current.challengeId,
                    isChallenger = current.isChallenger,
                    score = nextScore,
                    wordsFound = nextWordsFound,
                    boardsCleared = nextBoardsCleared,
                    lastWord = matched.word,
                    done = false,
                    markCompleted = false
                )
            }
        }
    }

    fun useDuelHint() {
        val current = _activeDuelSession.value ?: return
        if (current.isFinished) return
        if (current.hintsRemaining <= 0) {
            soundEffects.playInvalidSwipe()
            _activeDuelSession.update {
                it?.copy(
                    feedbackText = "No hints left in this duel!",
                    isFeedbackPositive = false
                )
            }
            return
        }
        val unfound = current.board.placedWords.firstOrNull { it.word !in current.foundWordNames }
            ?: return
        val remaining = current.hintsRemaining - 1
        soundEffects.playHint()
        _activeDuelSession.update {
            it?.copy(
                hintedCell = GridCell(unfound.startRow, unfound.startCol),
                hintsRemaining = remaining,
                feedbackText = "Hint ($remaining left): ${unfound.word} starts at gold!",
                isFeedbackPositive = true
            )
        }
    }

    fun finishDuelEarly() {
        duelTimerJob?.cancel()
        finishDuelRound()
    }

    private fun finishDuelRound() {
        val current = _activeDuelSession.value ?: return
        if (current.isFinished) return

        soundEffects.playRoundComplete(isWin = current.myScore >= current.opponentScore)
        _activeDuelSession.update { it?.copy(isFinished = true, hintedCell = null) }

        repository?.let { repo ->
            viewModelScope.launch {
                repo.updateDuelProgress(
                    challengeId = current.challengeId,
                    isChallenger = current.isChallenger,
                    score = current.myScore,
                    wordsFound = current.myWordsFoundInRun,
                    boardsCleared = current.myBoardsCleared,
                    lastWord = "",
                    done = true,
                    markCompleted = current.opponentDone
                )
            }
        }

        persistCompletedRun(
            mode = current.mode,
            score = current.myScore,
            wordsFound = current.myWordsFoundInRun,
            totalWords = current.myTotalWordsInRun,
            themeCode = current.board.themeCode,
            durationSeconds = current.totalSeconds,
            challengeDate = null
        )
    }

    fun dismissDuelSession() {
        duelTimerJob?.cancel()
        _activeDuelSession.value = null
    }

    private fun persistCompletedRun(
        mode: GameMode,
        score: Int,
        wordsFound: Int,
        totalWords: Int,
        themeCode: String,
        durationSeconds: Int,
        challengeDate: String?
    ) {
        val record = LocalRunRecord(
            runId = "run_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            mode = mode,
            score = score,
            wordsFoundCount = wordsFound,
            totalPossibleWords = totalWords.coerceAtLeast(1),
            letters = themeCode,
            durationSeconds = durationSeconds,
            challengeDate = challengeDate
        )

        viewModelScope.launch {
            val shouldQueueForCloud = repository == null || currentUserId.isNullOrBlank() || !isOnline.value
            localGameStore.recordRunLocally(record, queueForCloudSync = shouldQueueForCloud)

            if (repository != null && !currentUserId.isNullOrBlank()) {
                val result = repository.submitCompletedRun(currentUserId, playerDisplayName, record)
                if (result.isFailure) {
                    localGameStore.recordRunLocally(record, queueForCloudSync = true)
                    _syncMessage.value = "Saved offline — will sync when online."
                }
            }
        }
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
        duelTimerJob?.cancel()
        soundEffects.release()
    }

    private companion object {
        const val TAG = "WordRushVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
