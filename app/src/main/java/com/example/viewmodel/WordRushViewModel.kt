package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalGameStore
import com.example.data.WordRushRepository
import com.example.engine.PuzzleEngine
import com.example.model.CategoryRecord
import com.example.model.DuelChallenge
import com.example.model.DuelStatus
import com.example.model.GameMode
import com.example.model.GameRun
import com.example.model.GridCell
import com.example.model.LeaderboardEntry
import com.example.model.LocalPlayerStats
import com.example.model.LocalRunRecord
import com.example.model.MEGA_MAX_DURATION_MINUTES
import com.example.model.MEGA_MAX_DURATION_SECONDS
import com.example.model.MEGA_MIN_DURATION_MINUTES
import com.example.model.MEGA_MIN_DURATION_SECONDS
import com.example.model.MegaCategoryRecord
import com.example.model.PlacedWord
import com.example.model.PoppedTileInfo
import com.example.model.TileBonusKind
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WordCategory
import com.example.model.WordSearchBoard
import com.example.model.defaultHintsForMode
import com.example.model.megaGridSpecForDuration
import com.example.util.AvatarCatalog
import com.example.util.BackgroundMusicPlayer
import com.example.util.MusicTrack
import com.example.util.SoundEffects
import com.example.util.VoiceCoach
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs

data class ChallengeSessionInfo(
    val challengeId: String? = null, // null when Challenger is creating; non-null when Opponent responds
    val isChallenger: Boolean,
    val opponentId: String,
    val opponentName: String,
    val boardSeed: Long,
    val targetScoreToBeat: Int? = null,
    val targetWordsToBeat: Int = 0,
    val targetBoardsToBeat: Int = 0
)

enum class GameplayEffectKind {
    NONE,
    WORD_FOUND,
    COMBO_STREAK,
    BOARD_CLEARED,
    NEW_RECORD,
    MISTAKE
}

data class GameSessionState(
    val mode: GameMode,
    val category: WordCategory,
    val board: WordSearchBoard,
    val foundWords: List<PlacedWord> = emptyList(),
    val hintedCell: GridCell? = null,
    val hintsRemaining: Int = defaultHintsForMode(mode),
    val levelNumber: Int = 1,
    val boardsCleared: Int = 0,
    val totalWordsFoundInRun: Int = 0,
    val totalWordsInRun: Int = 0,
    val score: Int = 0,
    val comboStreak: Int = 0,
    val remainingSeconds: Int,
    val totalSeconds: Int,
    val elapsedSeconds: Int = 0,
    val isPausedForAd: Boolean = false,
    val isFinished: Boolean = false,
    val timeBonusAwarded: Int = 0,
    val feedbackText: String? = null,
    val isFeedbackPositive: Boolean = true,
    val isNewPersonalBest: Boolean = false,
    val surpassedCategoryRecord: Boolean = false,
    val surpassedFromHolder: String? = null,
    val surpassedFromScore: Int = 0,
    val surpassedMegaRecord: Boolean = false,
    val surpassedMegaFromHolder: String? = null,
    val surpassedMegaFromWords: Int = 0,
    val effectEventId: Long = 0L,
    val lastEffectKind: GameplayEffectKind = GameplayEffectKind.NONE,
    val lastPraiseText: String? = null,
    val lastPointsDelta: Int = 0,
    val coinsEarnedInSession: Int = 0,
    val megaPoppedCells: List<GridCell> = emptyList(),
    val poppedTiles: List<PoppedTileInfo> = emptyList(),
    val megaPoppedColorIndex: Int = 0,
    val megaFoundWordHistory: Set<String> = emptySet(),
    val megaReshuffledLastMove: Boolean = false,
    val isBoardClearing: Boolean = false,
    val remixesRemaining: Int = 2,
    val luckyWord: String? = null,
    val feverProgress: Float = 0f,
    val feverSecondsLeft: Int = 0,
    val powerTilesTriggeredCount: Int = 0,
    val bonusSecondsEarnedInSession: Int = 0,
    val maxComboReached: Int = 0,
    val challengeInfo: ChallengeSessionInfo? = null
) {
    val foundWordNames: Set<String>
        get() = foundWords.map { it.word }.toSet()

    val isUntimed: Boolean
        get() = mode == GameMode.SOLO_CATEGORY

    val isFeverActive: Boolean
        get() = feverSecondsLeft > 0

    val scoreMultiplier: Int
        get() = if (isFeverActive) 3 else 1
}

@OptIn(ExperimentalCoroutinesApi::class)
class WordRushViewModel(
    private val puzzleEngine: PuzzleEngine,
    private val localGameStore: LocalGameStore,
    private val repository: WordRushRepository?,
    val currentUserId: String?,
    val playerDisplayName: String,
    val isOnline: StateFlow<Boolean>,
    private val soundEffects: SoundEffects = SoundEffects(),
    private val voiceCoach: VoiceCoach? = null,
    private val backgroundMusicPlayer: BackgroundMusicPlayer? = null
) : ViewModel() {

    val todayDate: String = puzzleEngine.todayDateString()

    val soundEnabled: StateFlow<Boolean> = localGameStore.soundEnabled
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = true
        )

    val musicEnabled: StateFlow<Boolean> = localGameStore.musicEnabled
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
                    Log.w(TAG, "Error observing challenges", firestoreError ?: error)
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

    val categoryRecords: StateFlow<Map<WordCategory, CategoryRecord>> =
        if (repository != null && !currentUserId.isNullOrBlank()) {
            repository.observeCategoryRecords()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing category records", firestoreError ?: error)
                    emit(emptyMap())
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.Eagerly,
                    initialValue = emptyMap()
                )
        } else {
            MutableStateFlow<Map<WordCategory, CategoryRecord>>(emptyMap()).asStateFlow()
        }

    val megaRecords: StateFlow<Map<WordCategory, MegaCategoryRecord>> =
        if (repository != null && !currentUserId.isNullOrBlank()) {
            repository.observeMegaRecords()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing mega records", firestoreError ?: error)
                    emit(emptyMap())
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.Eagerly,
                    initialValue = emptyMap()
                )
        } else {
            MutableStateFlow<Map<WordCategory, MegaCategoryRecord>>(emptyMap()).asStateFlow()
        }

    private val _selectedTimeKillerMode = MutableStateFlow(GameMode.TIME_KILLER_45S)
    val selectedTimeKillerMode: StateFlow<GameMode> = _selectedTimeKillerMode.asStateFlow()

    private val _megaGridDurationSeconds = MutableStateFlow(120)
    val megaGridDurationSeconds: StateFlow<Int> = _megaGridDurationSeconds.asStateFlow()

    private val _selectedCategory = MutableStateFlow(WordCategory.ALL)
    val selectedCategory: StateFlow<WordCategory> = _selectedCategory.asStateFlow()

    private val _activeSession = MutableStateFlow<GameSessionState?>(null)
    val activeSession: StateFlow<GameSessionState?> = _activeSession.asStateFlow()

    // Incremented every time a board/level is cleared to trigger an interstitial ad safely
    private val _levelClearedAdSignal = MutableStateFlow(0L)
    val levelClearedAdSignal: StateFlow<Long> = _levelClearedAdSignal.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private var timerJob: Job? = null
    private var boardTransitionJob: Job? = null
    private val notifiedChallengeIds = mutableSetOf<String>()
    private var lastBroadcastedCategoryHighScore: Int = 0
    private var lastBroadcastedMegaWords: Int = 0

    init {
        viewModelScope.launch {
            soundEnabled.collect { enabled ->
                soundEffects.isEnabled = enabled
                voiceCoach?.isEnabled = enabled
            }
        }
        viewModelScope.launch {
            musicEnabled.collect { enabled ->
                backgroundMusicPlayer?.setMusicEnabled(enabled)
            }
        }
        viewModelScope.launch {
            _activeSession
                .map { it?.isPausedForAd == true }
                .distinctUntilChanged()
                .collect { pausedForAd ->
                    backgroundMusicPlayer?.setPausedForAd(pausedForAd)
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
                cloudProfile.collect { state ->
                    val profile = (state as? UiState.Success)?.data ?: return@collect
                    localGameStore.hydrateFromCloudIfFresh(
                        cloudAvatarId = profile.avatarId,
                        cloudCoins = profile.coins.toInt(),
                        cloudChallengesCount = profile.challengesCount.toInt(),
                        cloudUnlocked = profile.unlockedCategories.toSet()
                    )
                }
            }
            viewModelScope.launch {
                duelChallenges.collect { challenges ->
                    challenges
                        .filter { it.opponentId == currentUserId && it.parsedStatus == DuelStatus.PENDING }
                        .forEach { invite ->
                            if (notifiedChallengeIds.add(invite.id)) {
                                soundEffects.playChallengeInvite()
                            }
                        }
                }
            }
        }
    }

    fun toggleSound() {
        val next = !soundEnabled.value
        soundEffects.isEnabled = next
        voiceCoach?.isEnabled = next
        viewModelScope.launch {
            localGameStore.setSoundEnabled(next)
            if (next) {
                soundEffects.playHint()
            }
        }
    }

    fun toggleMusic() {
        val next = !musicEnabled.value
        backgroundMusicPlayer?.setMusicEnabled(next)
        viewModelScope.launch {
            localGameStore.setMusicEnabled(next)
        }
    }

    fun setAppInForeground(inForeground: Boolean) {
        backgroundMusicPlayer?.setForeground(inForeground)
        if (!inForeground) {
            voiceCoach?.stopSpeaking()
        }
    }

    fun onSwipeCellChanged() {
        soundEffects.playSwipeTick()
    }

    fun selectTimeKillerMode(mode: GameMode) {
        if (mode == GameMode.TIME_KILLER_45S || mode == GameMode.TIME_KILLER_2M || mode == GameMode.TIME_KILLER_5M) {
            _selectedTimeKillerMode.value = mode
            backgroundMusicPlayer?.setTrackForMode(mode)
        }
    }

    fun setMegaGridDurationMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(MEGA_MIN_DURATION_MINUTES, MEGA_MAX_DURATION_MINUTES)
        _megaGridDurationSeconds.value = clamped * 60
    }

    fun setMegaGridDurationSeconds(seconds: Int) {
        val roundedMinutes = ((seconds + 30) / 60).coerceIn(MEGA_MIN_DURATION_MINUTES, MEGA_MAX_DURATION_MINUTES)
        _megaGridDurationSeconds.value = roundedMinutes * 60
    }

    fun isCategoryUnlocked(category: WordCategory): Boolean {
        val stats = localStats.value
        return category.isUnlocked(stats.challengesCount, stats.unlockedCategories)
    }

    fun selectCategory(category: WordCategory) {
        if (isCategoryUnlocked(category)) {
            _selectedCategory.value = category
        }
    }

    fun unlockCategoryWithCoins(category: WordCategory) {
        viewModelScope.launch {
            val (unlocked, updatedStats) = localGameStore.unlockCategoryWithCoins(category)
            if (unlocked) {
                soundEffects.playBoardCleared()
                _selectedCategory.value = category
                _syncMessage.value = "${category.displayName} unlocked!"
                if (repository != null && !currentUserId.isNullOrBlank()) {
                    repository.syncProgressionToCloud(
                        userId = currentUserId,
                        avatarId = updatedStats.avatarId,
                        coins = updatedStats.coins,
                        challengesCount = updatedStats.challengesCount,
                        unlockedCategories = updatedStats.unlockedCategories
                    )
                }
            } else {
                soundEffects.playInvalidSwipe()
                _syncMessage.value = "Need ${category.unlockCostCoins} coins (or challenge ${category.requiredChallenges} players)!"
            }
        }
    }

    fun grantRewardedAdCoins(amount: Int = 50) {
        viewModelScope.launch {
            val updated = localGameStore.addCoins(amount)
            soundEffects.playBoardCleared()
            _syncMessage.value = "Ad Reward: +$amount Coins earned!"
            if (repository != null && !currentUserId.isNullOrBlank()) {
                repository.syncProgressionToCloud(
                    userId = currentUserId,
                    avatarId = updated.avatarId,
                    coins = updated.coins,
                    challengesCount = updated.challengesCount,
                    unlockedCategories = updated.unlockedCategories
                )
            }
        }
    }

    fun selectPresetAvatar(presetId: String) {
        val safeAvatar = AvatarCatalog.sanitizeAvatarId(presetId)
        viewModelScope.launch {
            localGameStore.setAvatarId(safeAvatar)
            soundEffects.playHint()
            _syncMessage.value = "Avatar updated!"
            if (repository != null && !currentUserId.isNullOrBlank()) {
                repository.updateUserAvatarAcrossLeaderboard(currentUserId, safeAvatar, todayDate)
            }
        }
    }

    fun setCustomGalleryAvatar(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val encoded = AvatarCatalog.encodeGalleryUriToAvatarId(appContext, uri)
            if (encoded == null) {
                soundEffects.playInvalidSwipe()
                _syncMessage.value = "Could not load selected image."
                return@launch
            }
            localGameStore.setAvatarId(encoded)
            soundEffects.playBoardCleared()
            _syncMessage.value = "Custom photo saved for Leaderboard!"
            if (repository != null && !currentUserId.isNullOrBlank()) {
                repository.updateUserAvatarAcrossLeaderboard(currentUserId, encoded, todayDate)
            }
        }
    }

    fun selectLeaderboardMode(mode: GameMode) {
        _selectedLeaderboardMode.value = mode
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    // --- Standard, Solo Category & Daily Gameplay ---

    fun startNewGame(mode: GameMode, category: WordCategory = _selectedCategory.value) {
        timerJob?.cancel()
        boardTransitionJob?.cancel()
        lastBroadcastedCategoryHighScore = 0
        lastBroadcastedMegaWords = 0
        val effectiveCategory = when {
            mode == GameMode.DAILY_CHALLENGE -> WordCategory.ALL
            isCategoryUnlocked(category) -> category
            else -> WordCategory.ALL
        }
        val duration = if (mode == GameMode.MEGA_GRID) {
            megaGridSpecForDuration(_megaGridDurationSeconds.value).durationSeconds
        } else {
            mode.durationSeconds
        }
        val board = createBoard(
            mode = mode,
            category = effectiveCategory,
            levelNumber = 1,
            challengeInfo = null,
            boardIndex = 0,
            durationSeconds = duration
        )
        backgroundMusicPlayer?.setTrackForMode(mode)
        _activeSession.value = GameSessionState(
            mode = mode,
            category = effectiveCategory,
            board = board,
            hintsRemaining = defaultHintsForMode(mode),
            levelNumber = 1,
            totalWordsInRun = board.placedWords.size,
            remainingSeconds = duration,
            totalSeconds = duration,
            elapsedSeconds = 0,
            luckyWord = pickLuckyWord(board, emptySet())
        )
        startTimer()
    }

    // --- Low-Cost Async Challenge Mode (2 Firestore writes total) ---

    fun startOutgoingChallenge(
        opponent: LeaderboardEntry,
        mode: GameMode,
        category: WordCategory
    ) {
        if (currentUserId.isNullOrBlank() || opponent.userId.isBlank() || opponent.userId == currentUserId) {
            return
        }
        val effectiveCategory = if (isCategoryUnlocked(category)) category else WordCategory.ALL
        timerJob?.cancel()
        boardTransitionJob?.cancel()
        lastBroadcastedCategoryHighScore = 0
        lastBroadcastedMegaWords = 0
        val challengeMode = if (mode == GameMode.TIME_KILLER_2M) GameMode.TIME_KILLER_2M else GameMode.TIME_KILLER_45S
        val boardSeed = abs(System.nanoTime() xor System.currentTimeMillis())
        val challengeInfo = ChallengeSessionInfo(
            challengeId = null,
            isChallenger = true,
            opponentId = opponent.userId,
            opponentName = opponent.displayName,
            boardSeed = boardSeed
        )
        val board = puzzleEngine.generateChallengeBoard(
            mode = challengeMode,
            category = effectiveCategory,
            boardSeed = boardSeed,
            boardIndex = 0
        )
        soundEffects.playBoardCleared()
        backgroundMusicPlayer?.setTrackForMode(challengeMode)
        _activeSession.value = GameSessionState(
            mode = challengeMode,
            category = effectiveCategory,
            board = board,
            hintsRemaining = defaultHintsForMode(challengeMode),
            levelNumber = 1,
            totalWordsInRun = board.placedWords.size,
            remainingSeconds = challengeMode.durationSeconds,
            totalSeconds = challengeMode.durationSeconds,
            elapsedSeconds = 0,
            luckyWord = pickLuckyWord(board, emptySet()),
            challengeInfo = challengeInfo
        )
        startTimer()
    }

    fun playIncomingChallenge(challenge: DuelChallenge) {
        val uid = currentUserId ?: return
        if (challenge.id.isBlank() || challenge.opponentId != uid) return
        timerJob?.cancel()
        boardTransitionJob?.cancel()
        lastBroadcastedCategoryHighScore = 0
        lastBroadcastedMegaWords = 0

        val challengeMode = challenge.parsedMode
        val category = challenge.parsedCategory
        val challengeInfo = ChallengeSessionInfo(
            challengeId = challenge.id,
            isChallenger = false,
            opponentId = challenge.challengerId,
            opponentName = challenge.challengerName,
            boardSeed = challenge.boardSeed,
            targetScoreToBeat = challenge.challengerScore.toInt(),
            targetWordsToBeat = challenge.challengerWords.toInt(),
            targetBoardsToBeat = challenge.challengerBoards.toInt()
        )
        val board = puzzleEngine.generateChallengeBoard(
            mode = challengeMode,
            category = category,
            boardSeed = challenge.boardSeed,
            boardIndex = 0
        )
        val duration = challenge.durationSeconds.toInt().coerceIn(30, 300)
        soundEffects.playBoardCleared()
        backgroundMusicPlayer?.setTrackForMode(challengeMode)
        _activeSession.value = GameSessionState(
            mode = challengeMode,
            category = category,
            board = board,
            hintsRemaining = defaultHintsForMode(challengeMode),
            levelNumber = 1,
            totalWordsInRun = board.placedWords.size,
            remainingSeconds = duration,
            totalSeconds = duration,
            elapsedSeconds = 0,
            luckyWord = pickLuckyWord(board, emptySet()),
            challengeInfo = challengeInfo
        )
        startTimer()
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

    private fun createBoard(
        mode: GameMode,
        category: WordCategory,
        levelNumber: Int,
        challengeInfo: ChallengeSessionInfo?,
        boardIndex: Int,
        durationSeconds: Int = mode.durationSeconds
    ): WordSearchBoard {
        if (challengeInfo != null) {
            return puzzleEngine.generateChallengeBoard(
                mode = mode,
                category = category,
                boardSeed = challengeInfo.boardSeed,
                boardIndex = boardIndex
            )
        }
        val statsSnapshot = localStats.value
        val availableTopics = WordCategory.unlockedTopics(
            challengesCount = statsSnapshot.challengesCount,
            unlockedCategoryIds = statsSnapshot.unlockedCategories
        )
        return when (mode) {
            GameMode.TIME_KILLER_45S -> puzzleEngine.generateTimeKillerBoard(
                gridSize = 8,
                wordCount = 6,
                category = category,
                availableTopics = availableTopics
            )
            GameMode.TIME_KILLER_2M -> puzzleEngine.generateTimeKillerBoard(
                gridSize = 9,
                wordCount = 8,
                category = category,
                availableTopics = availableTopics
            )
            GameMode.TIME_KILLER_5M -> puzzleEngine.generateTimeKillerBoard(
                gridSize = 10,
                wordCount = 10,
                category = category,
                availableTopics = availableTopics
            )
            GameMode.SOLO_CATEGORY -> puzzleEngine.generateSoloBoard(
                category = category,
                levelNumber = levelNumber,
                availableTopics = availableTopics
            )
            GameMode.MEGA_GRID -> {
                val spec = megaGridSpecForDuration(durationSeconds)
                puzzleEngine.generateMegaBoard(
                    category = category,
                    gridSize = spec.gridSize,
                    targetWordCount = spec.targetWordCount,
                    availableTopics = availableTopics
                )
            }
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
                if (current.isPausedForAd || current.isBoardClearing) continue

                val nextFeverSeconds = (current.feverSecondsLeft - 1).coerceAtLeast(0)
                val nextFeverProgress = when {
                    nextFeverSeconds > 0 -> 1f
                    current.feverSecondsLeft > 0 && nextFeverSeconds == 0 -> 0f
                    else -> (current.feverProgress - 0.08f).coerceAtLeast(0f)
                }

                if (current.isUntimed) {
                    _activeSession.update { state ->
                        state?.copy(
                            elapsedSeconds = state.elapsedSeconds + 1,
                            feverSecondsLeft = nextFeverSeconds,
                            feverProgress = nextFeverProgress
                        )
                    }
                } else {
                    val nextSeconds = current.remainingSeconds - 1
                    if (nextSeconds <= 0) {
                        finishRound(timeBonus = 0)
                        break
                    } else {
                        if (nextSeconds <= 5) {
                            soundEffects.playCountdownTick()
                        }
                        _activeSession.update { state ->
                            state?.copy(
                                remainingSeconds = nextSeconds,
                                elapsedSeconds = state.elapsedSeconds + 1,
                                feverSecondsLeft = nextFeverSeconds,
                                feverProgress = nextFeverProgress
                            )
                        }
                    }
                }
            }
        }
    }

    fun pauseForAd() {
        _activeSession.update { it?.copy(isPausedForAd = true) }
    }

    fun onLevelClearedAdClosed() {
        _activeSession.update { it?.copy(isPausedForAd = false) }
    }

    fun grantAdHintAndResume() {
        val current = _activeSession.value ?: return
        soundEffects.playHint()
        val unfound = current.board.placedWords.firstOrNull { it.word !in current.foundWordNames }
        if (unfound != null) {
            // Reward +1 Hint and immediately highlight one word letter for smooth UX
            _activeSession.update {
                it?.copy(
                    isPausedForAd = false,
                    hintedCell = GridCell(unfound.startRow, unfound.startCol),
                    feedbackText = "Ad Reward: +1 Hint! ${unfound.word} starts at gold",
                    isFeedbackPositive = true
                )
            }
        } else {
            _activeSession.update {
                it?.copy(
                    isPausedForAd = false,
                    hintsRemaining = it.hintsRemaining + 1,
                    feedbackText = "Ad Reward: +1 Hint added!",
                    isFeedbackPositive = true
                )
            }
        }
    }

    fun onRewardedAdUnavailable(message: String) {
        _activeSession.update {
            it?.copy(
                isPausedForAd = false,
                feedbackText = message,
                isFeedbackPositive = false
            )
        }
    }

    fun readDraggedWord(start: GridCell, end: GridCell): String {
        val board = _activeSession.value?.board ?: return ""
        val cells = puzzleEngine.extractLineCells(start, end)
        if (cells.isEmpty()) return ""
        return cells.mapNotNull { cell ->
            board.grid.getOrNull(cell.row)?.getOrNull(cell.col)
        }.joinToString("")
    }

    fun submitSelection(start: GridCell, end: GridCell) {
        val current = _activeSession.value ?: return
        if (current.isFinished || current.isPausedForAd || current.isBoardClearing) return

        val cells = puzzleEngine.extractLineCells(start, end)
        if (cells.size < 3) return

        val forward = cells.mapNotNull { c ->
            current.board.grid.getOrNull(c.row)?.getOrNull(c.col)
        }.joinToString("")
        val reverse = forward.reversed()

        if (current.mode == GameMode.MEGA_GRID) {
            val statsSnapshot = localStats.value
            val availableTopics = WordCategory.unlockedTopics(
                challengesCount = statsSnapshot.challengesCount,
                unlockedCategoryIds = statsSnapshot.unlockedCategories
            )
            val matched = current.board.placedWords.firstOrNull { placed ->
                placed.word == forward || placed.word == reverse
            } ?: puzzleEngine.findBonusWordMatch(
                forward = forward,
                reverse = reverse,
                cells = cells,
                category = current.category,
                availableTopics = availableTopics,
                colorIndex = current.comboStreak
            )

            if (matched == null) {
                soundEffects.playInvalidSwipe()
                val mistakePhrase = voiceCoach?.speakMistake() ?: "Not quite!"
                _activeSession.update {
                    it?.copy(
                        comboStreak = 0,
                        feverProgress = if (it.isFeverActive) 1f else (it.feverProgress * 0.5f),
                        megaPoppedCells = emptyList(),
                        poppedTiles = emptyList(),
                        megaReshuffledLastMove = false,
                        feedbackText = "$mistakePhrase ($forward)",
                        isFeedbackPositive = false,
                        effectEventId = it.effectEventId + 1L,
                        lastEffectKind = GameplayEffectKind.MISTAKE,
                        lastPraiseText = mistakePhrase,
                        lastPointsDelta = 0
                    )
                }
                return
            }

            val nextStreak = current.comboStreak + 1
            val nextWordsFoundInRun = current.totalWordsFoundInRun + 1
            val updatedHistory = current.megaFoundWordHistory + matched.word
            val hitLuckyWord = matched.word == current.luckyWord
            val waveCleared = nextWordsFoundInRun % 10 == 0
            val requestedSpawn = when {
                hitLuckyWord -> TileBonusKind.BLAST
                nextStreak >= 3 && nextStreak % 2 == 1 -> TileBonusKind.GOLD_2X
                else -> null
            }

            val collapseResult = puzzleEngine.collapseMegaBoard(
                currentBoard = current.board,
                poppedCells = matched.cells().toSet(),
                alreadyFoundWords = updatedHistory,
                availableTopics = availableTopics,
                poppedColorIndex = matched.colorIndex,
                expandBlastTiles = true,
                spawnPowerTile = requestedSpawn
            )

            val triggered = collapseResult.triggeredPowerKinds
            val wasFeverActive = current.isFeverActive
            val nextFeverSeconds = when {
                wasFeverActive -> (current.feverSecondsLeft + 1).coerceAtMost(10)
                (current.feverProgress + if (matched.word.length >= 6 || triggered.isNotEmpty()) 0.45f else 0.34f) >= 1f -> 10
                else -> 0
            }
            val justActivatedFever = !wasFeverActive && nextFeverSeconds > 0
            val nextFeverProgress = if (nextFeverSeconds > 0) {
                1f
            } else {
                (current.feverProgress + if (matched.word.length >= 6 || triggered.isNotEmpty()) 0.45f else 0.34f).coerceAtMost(1f)
            }

            val basePoints = puzzleEngine.scoreForWord(matched.word, nextStreak)
            val feverMult = if (wasFeverActive || justActivatedFever) 3 else 1
            val goldMult = if (TileBonusKind.GOLD_2X in triggered) 2 else 1
            val blastBonus = if (TileBonusKind.BLAST in triggered) 75 else 0
            val luckyBonus = if (hitLuckyWord) 100 else 0
            val points = basePoints * feverMult * goldMult + blastBonus + luckyBonus
            val nextScore = current.score + points

            val timeAdded = if (TileBonusKind.TIME_PLUS in triggered) 5 else 0
            val milestoneCoins = if (nextWordsFoundInRun % 5 == 0) 10 else 0
            val powerCoins = (if (TileBonusKind.GOLD_2X in triggered) 5 else 0) +
                (if (TileBonusKind.BLAST in triggered) 3 else 0) +
                (if (TileBonusKind.TIME_PLUS in triggered) 3 else 0)
            val luckyCoins = if (hitLuckyWord) 10 else 0
            val feverCoins = if (nextFeverSeconds > 0) 2 else 0
            val totalCoinsAwarded = milestoneCoins + powerCoins + luckyCoins + feverCoins

            if (totalCoinsAwarded > 0) {
                viewModelScope.launch {
                    localGameStore.addCoins(totalCoinsAwarded)
                }
            }

            when {
                justActivatedFever -> soundEffects.playFeverActivated()
                TileBonusKind.BLAST in triggered -> soundEffects.playPowerTileTriggered(isBlast = true)
                triggered.isNotEmpty() || hitLuckyWord -> soundEffects.playPowerTileTriggered(isBlast = false)
                collapseResult.didReshuffle -> soundEffects.playBoardCleared()
                else -> soundEffects.playWordFound(nextStreak)
            }

            val praise = when {
                justActivatedFever -> voiceCoach?.speakFeverRush() ?: "FEVER RUSH! 3x!"
                TileBonusKind.BLAST in triggered -> voiceCoach?.speakPowerTile("Mega blast!") ?: "MEGA BLAST!"
                TileBonusKind.GOLD_2X in triggered -> voiceCoach?.speakPowerTile("Double gold!") ?: "2x GOLD!"
                TileBonusKind.TIME_PLUS in triggered -> voiceCoach?.speakPowerTile("Bonus time!") ?: "+5s TIME!"
                hitLuckyWord -> voiceCoach?.speakLuckyWord() ?: "CROWN BONUS!"
                collapseResult.didReshuffle -> "Cascade Shuffle!"
                else -> voiceCoach?.speakWordFound(matched.word, nextStreak)
                    ?: defaultPraiseForWord(matched.word, nextStreak)
            }

            val bonusBadges = buildList {
                if (justActivatedFever) add("FEVER 3x!")
                else if (wasFeverActive) add("3x FEVER")
                if (TileBonusKind.GOLD_2X in triggered) add("2x GOLD")
                if (TileBonusKind.BLAST in triggered) add("BLAST!")
                if (timeAdded > 0) add("+${timeAdded}s")
                if (hitLuckyWord) add("CROWN +$luckyBonus")
                if (nextStreak >= 2) add("${nextStreak}x")
            }
            val badgeText = if (bonusBadges.isNotEmpty()) " • ${bonusBadges.joinToString(" • ")}" else ""
            val nextLuckyWord = if (hitLuckyWord || collapseResult.board.placedWords.none { it.word == current.luckyWord }) {
                pickLuckyWord(collapseResult.board, emptySet())
            } else {
                current.luckyWord
            }

            _activeSession.update {
                it?.copy(
                    board = collapseResult.board,
                    foundWords = emptyList(),
                    hintedCell = null,
                    boardsCleared = if (waveCleared) it.boardsCleared + 1 else it.boardsCleared,
                    totalWordsFoundInRun = nextWordsFoundInRun,
                    totalWordsInRun = maxOf(it.totalWordsInRun, nextWordsFoundInRun + collapseResult.board.placedWords.size),
                    score = nextScore,
                    comboStreak = nextStreak,
                    remainingSeconds = (it.remainingSeconds + timeAdded).coerceAtMost(it.totalSeconds + 60),
                    megaPoppedCells = collapseResult.poppedCells,
                    poppedTiles = collapseResult.poppedTiles,
                    megaPoppedColorIndex = matched.colorIndex,
                    megaFoundWordHistory = updatedHistory,
                    megaReshuffledLastMove = collapseResult.didReshuffle,
                    luckyWord = nextLuckyWord,
                    feverProgress = nextFeverProgress,
                    feverSecondsLeft = nextFeverSeconds,
                    powerTilesTriggeredCount = it.powerTilesTriggeredCount + triggered.size,
                    bonusSecondsEarnedInSession = it.bonusSecondsEarnedInSession + timeAdded,
                    maxComboReached = maxOf(it.maxComboReached, nextStreak),
                    feedbackText = if (collapseResult.didReshuffle) {
                        "+$points pts for ${matched.word} • Cascade Shuffle!"
                    } else {
                        "+$points pts for ${matched.word}$badgeText"
                    },
                    isFeedbackPositive = true,
                    effectEventId = it.effectEventId + 1L,
                    lastEffectKind = if (collapseResult.didReshuffle || justActivatedFever || TileBonusKind.BLAST in triggered) {
                        GameplayEffectKind.BOARD_CLEARED
                    } else if (nextStreak >= 2 || triggered.isNotEmpty() || hitLuckyWord) {
                        GameplayEffectKind.COMBO_STREAK
                    } else {
                        GameplayEffectKind.WORD_FOUND
                    },
                    lastPraiseText = praise,
                    lastPointsDelta = points,
                    coinsEarnedInSession = it.coinsEarnedInSession + totalCoinsAwarded
                )
            }
            checkAndBroadcastCategoryRecord(current.category, nextScore, nextWordsFoundInRun)
            checkMegaRecordLive(current.category, nextWordsFoundInRun, nextScore)
            return
        }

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
                val mistakePhrase = voiceCoach?.speakMistake() ?: "Not quite!"
                _activeSession.update {
                    it?.copy(
                        comboStreak = 0,
                        feverProgress = if (it.isFeverActive) 1f else (it.feverProgress * 0.5f),
                        feedbackText = "$mistakePhrase ($forward)",
                        isFeedbackPositive = false,
                        effectEventId = it.effectEventId + 1L,
                        lastEffectKind = GameplayEffectKind.MISTAKE,
                        lastPraiseText = mistakePhrase,
                        lastPointsDelta = 0
                    )
                }
            }
            return
        }

        val nextStreak = current.comboStreak + 1
        val updatedFound = current.foundWords + matched
        val nextWordsFoundInRun = current.totalWordsFoundInRun + 1
        val clearedBoard = updatedFound.size >= current.board.placedWords.size
        val hitLuckyWord = matched.word == current.luckyWord

        val statsSnapshot = localStats.value
        val availableTopics = WordCategory.unlockedTopics(
            challengesCount = statsSnapshot.challengesCount,
            unlockedCategoryIds = statsSnapshot.unlockedCategories
        )
        val collapseSeed = if (current.challengeInfo != null) {
            current.board.boardId.hashCode().toLong() * 31L + current.board.collapseGeneration + 7L
        } else {
            System.nanoTime()
        }
        val requestedSpawn = when {
            hitLuckyWord -> TileBonusKind.BLAST
            nextStreak >= 3 && nextStreak % 2 == 1 -> TileBonusKind.GOLD_2X
            else -> null
        }
        val collapseResult = puzzleEngine.collapseLevelBoard(
            currentBoard = current.board,
            matchedWord = matched,
            alreadyFoundWords = updatedFound,
            seed = collapseSeed,
            availableTopics = availableTopics,
            expandBlastTiles = true,
            spawnPowerTile = requestedSpawn
        )

        val triggered = collapseResult.triggeredPowerKinds
        val wasFeverActive = current.isFeverActive
        val nextFeverSeconds = when {
            wasFeverActive -> (current.feverSecondsLeft + 1).coerceAtMost(10)
            (current.feverProgress + if (matched.word.length >= 6 || triggered.isNotEmpty()) 0.45f else 0.34f) >= 1f -> 10
            else -> 0
        }
        val justActivatedFever = !wasFeverActive && nextFeverSeconds > 0
        val nextFeverProgress = if (nextFeverSeconds > 0) {
            1f
        } else {
            (current.feverProgress + if (matched.word.length >= 6 || triggered.isNotEmpty()) 0.45f else 0.34f).coerceAtMost(1f)
        }

        val basePoints = puzzleEngine.scoreForWord(matched.word, nextStreak)
        val feverMult = if (wasFeverActive || justActivatedFever) 3 else 1
        val goldMult = if (TileBonusKind.GOLD_2X in triggered) 2 else 1
        val blastBonus = if (TileBonusKind.BLAST in triggered) 75 else 0
        val luckyBonus = if (hitLuckyWord) 100 else 0
        val untimedTimeSubBonus = if (current.isUntimed && TileBonusKind.TIME_PLUS in triggered) 100 else 0
        val points = basePoints * feverMult * goldMult + blastBonus + luckyBonus + untimedTimeSubBonus
        val nextScore = current.score + points

        val timeAdded = if (!current.isUntimed && TileBonusKind.TIME_PLUS in triggered) 5 else 0
        val powerCoins = (if (TileBonusKind.GOLD_2X in triggered) 5 else 0) +
            (if (TileBonusKind.BLAST in triggered) 3 else 0) +
            (if (TileBonusKind.TIME_PLUS in triggered) (if (current.isUntimed) 8 else 3) else 0)
        val luckyCoins = if (hitLuckyWord) 10 else 0
        val feverCoins = if (nextFeverSeconds > 0) 2 else 0
        val wordActionCoins = powerCoins + luckyCoins + feverCoins

        val bonusBadges = buildList {
            if (justActivatedFever) add("FEVER 3x!")
            else if (wasFeverActive) add("3x FEVER")
            if (TileBonusKind.GOLD_2X in triggered) add("2x GOLD")
            if (TileBonusKind.BLAST in triggered) add("BLAST!")
            if (timeAdded > 0) add("+${timeAdded}s")
            else if (untimedTimeSubBonus > 0) add("+8🪙")
            if (hitLuckyWord) add("CROWN +$luckyBonus")
            if (nextStreak >= 2) add("${nextStreak}x")
        }
        val badgeText = if (bonusBadges.isNotEmpty()) " • ${bonusBadges.joinToString(" • ")}" else ""
        val updatedFoundNames = updatedFound.map { it.word }.toSet()
        val nextLuckyWord = if (hitLuckyWord || collapseResult.board.placedWords.none { it.word == current.luckyWord && it.word !in updatedFoundNames }) {
            pickLuckyWord(collapseResult.board, updatedFoundNames)
        } else {
            current.luckyWord
        }

        if (clearedBoard) {
            soundEffects.playBoardCleared()
            val clearPhrase = voiceCoach?.speakBoardCleared() ?: "Level Cleared!"
            val clearCoins = (if (current.mode == GameMode.DAILY_CHALLENGE) 35 else 25) + wordActionCoins
            viewModelScope.launch {
                localGameStore.incrementCategoryClear(current.board.category)
                localGameStore.addCoins(clearCoins)
            }

            if (current.mode == GameMode.DAILY_CHALLENGE) {
                val updatedRemaining = current.remainingSeconds + timeAdded
                val dailyTimeBonus = updatedRemaining * 4
                timerJob?.cancel()
                _activeSession.update {
                    it?.copy(
                        board = collapseResult.board,
                        foundWords = updatedFound,
                        hintedCell = null,
                        boardsCleared = it.boardsCleared + 1,
                        totalWordsFoundInRun = nextWordsFoundInRun,
                        score = nextScore,
                        comboStreak = nextStreak,
                        remainingSeconds = updatedRemaining,
                        megaPoppedCells = collapseResult.poppedCells,
                        poppedTiles = collapseResult.poppedTiles,
                        megaPoppedColorIndex = matched.colorIndex,
                        isBoardClearing = true,
                        luckyWord = null,
                        feverProgress = nextFeverProgress,
                        feverSecondsLeft = nextFeverSeconds,
                        powerTilesTriggeredCount = it.powerTilesTriggeredCount + triggered.size,
                        bonusSecondsEarnedInSession = it.bonusSecondsEarnedInSession + timeAdded,
                        maxComboReached = maxOf(it.maxComboReached, nextStreak),
                        feedbackText = "+$points pts & +$clearCoins coins!",
                        isFeedbackPositive = true,
                        effectEventId = it.effectEventId + 1L,
                        lastEffectKind = GameplayEffectKind.BOARD_CLEARED,
                        lastPraiseText = clearPhrase,
                        lastPointsDelta = points,
                        coinsEarnedInSession = it.coinsEarnedInSession + clearCoins
                    )
                }
                checkAndBroadcastCategoryRecord(current.category, nextScore, nextWordsFoundInRun)
                boardTransitionJob?.cancel()
                boardTransitionJob = viewModelScope.launch {
                    delay(BOARD_CLEAR_CELEBRATION_MS)
                    finishRound(timeBonus = dailyTimeBonus)
                    _levelClearedAdSignal.value = _levelClearedAdSignal.value + 1L
                }
            } else {
                val clearBonus = 150
                val updatedScore = nextScore + clearBonus
                val nextLevel = current.levelNumber + 1
                val nextBoardsCleared = current.boardsCleared + 1
                _activeSession.update {
                    it?.copy(
                        board = collapseResult.board,
                        foundWords = updatedFound,
                        hintedCell = null,
                        totalWordsFoundInRun = nextWordsFoundInRun,
                        score = updatedScore,
                        comboStreak = nextStreak,
                        remainingSeconds = if (it.isUntimed) it.remainingSeconds else (it.remainingSeconds + timeAdded).coerceAtMost(it.totalSeconds + 60),
                        megaPoppedCells = collapseResult.poppedCells,
                        poppedTiles = collapseResult.poppedTiles,
                        megaPoppedColorIndex = matched.colorIndex,
                        isBoardClearing = true,
                        luckyWord = null,
                        feverProgress = nextFeverProgress,
                        feverSecondsLeft = nextFeverSeconds,
                        powerTilesTriggeredCount = it.powerTilesTriggeredCount + triggered.size,
                        bonusSecondsEarnedInSession = it.bonusSecondsEarnedInSession + timeAdded,
                        maxComboReached = maxOf(it.maxComboReached, nextStreak),
                        feedbackText = "Level ${current.levelNumber} cleared! +$clearBonus pts • +$clearCoins coins",
                        isFeedbackPositive = true,
                        effectEventId = it.effectEventId + 1L,
                        lastEffectKind = GameplayEffectKind.BOARD_CLEARED,
                        lastPraiseText = "Level ${current.levelNumber} Cleared!",
                        lastPointsDelta = points + clearBonus,
                        coinsEarnedInSession = it.coinsEarnedInSession + clearCoins
                    )
                }
                checkAndBroadcastCategoryRecord(current.category, updatedScore, nextWordsFoundInRun)
                boardTransitionJob?.cancel()
                boardTransitionJob = viewModelScope.launch {
                    delay(BOARD_CLEAR_CELEBRATION_MS)
                    val latest = _activeSession.value ?: return@launch
                    if (latest.isFinished) return@launch
                    val nextBoard = createBoard(
                        mode = latest.mode,
                        category = latest.category,
                        levelNumber = nextLevel,
                        challengeInfo = latest.challengeInfo,
                        boardIndex = nextBoardsCleared,
                        durationSeconds = latest.totalSeconds
                    )
                    _activeSession.update { state ->
                        state?.copy(
                            board = nextBoard,
                            foundWords = emptyList(),
                            hintedCell = null,
                            megaPoppedCells = emptyList(),
                            poppedTiles = emptyList(),
                            isBoardClearing = false,
                            remixesRemaining = (state.remixesRemaining + 1).coerceAtMost(3),
                            luckyWord = pickLuckyWord(nextBoard, emptySet()),
                            levelNumber = nextLevel,
                            boardsCleared = nextBoardsCleared,
                            totalWordsInRun = state.totalWordsInRun + nextBoard.placedWords.size,
                            isPausedForAd = true
                        )
                    }
                    _levelClearedAdSignal.value = _levelClearedAdSignal.value + 1L
                }
            }
        } else {
            if (wordActionCoins > 0) {
                viewModelScope.launch {
                    localGameStore.addCoins(wordActionCoins)
                }
            }
            when {
                justActivatedFever -> soundEffects.playFeverActivated()
                TileBonusKind.BLAST in triggered -> soundEffects.playPowerTileTriggered(isBlast = true)
                triggered.isNotEmpty() || hitLuckyWord -> soundEffects.playPowerTileTriggered(isBlast = false)
                else -> soundEffects.playWordFound(nextStreak)
            }
            val praise = when {
                justActivatedFever -> voiceCoach?.speakFeverRush() ?: "FEVER RUSH! 3x!"
                TileBonusKind.BLAST in triggered -> voiceCoach?.speakPowerTile("Mega blast!") ?: "MEGA BLAST!"
                TileBonusKind.GOLD_2X in triggered -> voiceCoach?.speakPowerTile("Double gold!") ?: "2x GOLD!"
                TileBonusKind.TIME_PLUS in triggered -> voiceCoach?.speakPowerTile(
                    if (current.isUntimed) "Bonus treasure!" else "Bonus time!"
                ) ?: (if (current.isUntimed) "+8 COINS!" else "+5s TIME!")
                hitLuckyWord -> voiceCoach?.speakLuckyWord() ?: "CROWN BONUS!"
                else -> voiceCoach?.speakWordFound(matched.word, nextStreak)
                    ?: defaultPraiseForWord(matched.word, nextStreak)
            }
            _activeSession.update {
                it?.copy(
                    board = collapseResult.board,
                    foundWords = updatedFound,
                    hintedCell = null,
                    totalWordsFoundInRun = nextWordsFoundInRun,
                    score = nextScore,
                    comboStreak = nextStreak,
                    remainingSeconds = if (it.isUntimed) it.remainingSeconds else (it.remainingSeconds + timeAdded).coerceAtMost(it.totalSeconds + 60),
                    megaPoppedCells = collapseResult.poppedCells,
                    poppedTiles = collapseResult.poppedTiles,
                    megaPoppedColorIndex = matched.colorIndex,
                    luckyWord = nextLuckyWord,
                    feverProgress = nextFeverProgress,
                    feverSecondsLeft = nextFeverSeconds,
                    powerTilesTriggeredCount = it.powerTilesTriggeredCount + triggered.size,
                    bonusSecondsEarnedInSession = it.bonusSecondsEarnedInSession + timeAdded,
                    maxComboReached = maxOf(it.maxComboReached, nextStreak),
                    coinsEarnedInSession = it.coinsEarnedInSession + wordActionCoins,
                    feedbackText = "+$points pts for ${matched.word}$badgeText",
                    isFeedbackPositive = true,
                    effectEventId = it.effectEventId + 1L,
                    lastEffectKind = if (justActivatedFever || TileBonusKind.BLAST in triggered) {
                        GameplayEffectKind.BOARD_CLEARED
                    } else if (nextStreak >= 2 || triggered.isNotEmpty() || hitLuckyWord) {
                        GameplayEffectKind.COMBO_STREAK
                    } else {
                        GameplayEffectKind.WORD_FOUND
                    },
                    lastPraiseText = praise,
                    lastPointsDelta = points
                )
            }
            checkAndBroadcastCategoryRecord(current.category, nextScore, nextWordsFoundInRun)
        }
    }

    fun remixCurrentBoard() {
        val current = _activeSession.value ?: return
        if (current.isFinished || current.isPausedForAd || current.isBoardClearing) return
        if (current.remixesRemaining <= 0) {
            soundEffects.playInvalidSwipe()
            _activeSession.update {
                it?.copy(
                    feedbackText = "No shuffles left this round!",
                    isFeedbackPositive = false
                )
            }
            return
        }
        val statsSnapshot = localStats.value
        val availableTopics = WordCategory.unlockedTopics(
            challengesCount = statsSnapshot.challengesCount,
            unlockedCategoryIds = statsSnapshot.unlockedCategories
        )
        val remixed = puzzleEngine.remixBoard(
            currentBoard = current.board,
            alreadyFoundWords = current.foundWords,
            isMegaMode = current.mode == GameMode.MEGA_GRID,
            availableTopics = availableTopics
        )
        soundEffects.playBoardCleared()
        val remainingRemixes = current.remixesRemaining - 1
        _activeSession.update { state ->
            state?.copy(
                board = remixed,
                hintedCell = null,
                megaPoppedCells = emptyList(),
                poppedTiles = emptyList(),
                remixesRemaining = remainingRemixes,
                luckyWord = pickLuckyWord(remixed, state.foundWordNames),
                feedbackText = "Board Shuffled! ($remainingRemixes left)",
                isFeedbackPositive = true
            )
        }
    }

    private fun pickLuckyWord(board: WordSearchBoard, excludedWords: Set<String>): String? {
        val candidates = board.placedWords.filter { it.word !in excludedWords }
        if (candidates.isEmpty()) return null
        return candidates.firstOrNull { it.word.length in 4..6 }?.word ?: candidates.first().word
    }

    private fun defaultPraiseForWord(word: String, streak: Int): String = when {
        streak >= 5 || word.length >= 7 -> "Spectacular!"
        streak >= 3 -> "Superb!"
        streak == 2 -> "Awesome!"
        else -> "Nice!"
    }

    private fun checkAndBroadcastCategoryRecord(
        category: WordCategory,
        newScore: Int,
        totalWords: Int
    ) {
        if (newScore <= 0) return
        val existing = categoryRecords.value[category]
        val existingHigh = (existing?.highScore ?: 0L).toInt()
        val existingHolder = existing?.holderName
        val existingHolderUid = existing?.holderUid

        val currentState = _activeSession.value ?: return
        val justSurpassedAnother = !currentState.surpassedCategoryRecord &&
            existingHigh > 0 &&
            newScore > existingHigh &&
            existingHolderUid != currentUserId

        val claimedNewRecord = newScore > existingHigh

        if (justSurpassedAnother) {
            soundEffects.playChallengeInvite()
            voiceCoach?.speakNewCategoryRecord()
            _activeSession.update {
                it?.copy(
                    surpassedCategoryRecord = true,
                    surpassedFromHolder = existingHolder,
                    surpassedFromScore = existingHigh,
                    effectEventId = it.effectEventId + 1L,
                    lastEffectKind = GameplayEffectKind.NEW_RECORD,
                    lastPraiseText = "New #1 Record!"
                )
            }
        } else if (claimedNewRecord && !currentState.surpassedCategoryRecord && existingHigh == 0) {
            _activeSession.update {
                it?.copy(surpassedCategoryRecord = true)
            }
        }

        if (claimedNewRecord &&
            newScore > lastBroadcastedCategoryHighScore &&
            repository != null &&
            !currentUserId.isNullOrBlank()
        ) {
            lastBroadcastedCategoryHighScore = newScore
            viewModelScope.launch {
                repository.claimCategoryHighScore(
                    category = category,
                    userId = currentUserId,
                    displayName = playerDisplayName,
                    score = newScore,
                    wordsFound = totalWords
                )
            }
        }
    }

    private fun checkMegaRecordLive(
        category: WordCategory,
        wordsFound: Int,
        score: Int
    ) {
        if (wordsFound <= 0) return
        val existing = megaRecords.value[category]
        val existingWords = (existing?.wordsFound ?: 0L).toInt()
        val existingHolder = existing?.holderName
        val existingHolderUid = existing?.holderUid
        val currentState = _activeSession.value ?: return

        val justSurpassedAnother = !currentState.surpassedMegaRecord &&
            existingWords > 0 &&
            wordsFound > existingWords &&
            existingHolderUid != currentUserId

        if (justSurpassedAnother) {
            soundEffects.playChallengeInvite()
            voiceCoach?.speakNewCategoryRecord()
            _activeSession.update {
                it?.copy(
                    surpassedMegaRecord = true,
                    surpassedMegaFromHolder = existingHolder,
                    surpassedMegaFromWords = existingWords,
                    effectEventId = it.effectEventId + 1L,
                    lastEffectKind = GameplayEffectKind.NEW_RECORD,
                    lastPraiseText = "New Mega Record!"
                )
            }
            if (repository != null && !currentUserId.isNullOrBlank() && wordsFound > lastBroadcastedMegaWords) {
                lastBroadcastedMegaWords = wordsFound
                viewModelScope.launch {
                    repository.claimMegaCategoryRecord(
                        category = category,
                        userId = currentUserId,
                        displayName = playerDisplayName,
                        wordsFound = wordsFound,
                        score = score,
                        durationSeconds = currentState.totalSeconds
                    )
                }
            }
        } else if (existingWords == 0 && !currentState.surpassedMegaRecord) {
            _activeSession.update {
                it?.copy(surpassedMegaRecord = true)
            }
        }
    }

    fun useHint() {
        val current = _activeSession.value ?: return
        if (current.isFinished || current.isPausedForAd) return
        if (current.hintsRemaining <= 0) {
            soundEffects.playInvalidSwipe()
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
        boardTransitionJob?.cancel()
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
            GameMode.SOLO_CATEGORY -> statsSnapshot.bestScoreSolo
            GameMode.MEGA_GRID -> statsSnapshot.bestWordsMega
            GameMode.DAILY_CHALLENGE -> 0
        }
        val isNewBest = when (current.mode) {
            GameMode.DAILY_CHALLENGE -> false
            GameMode.MEGA_GRID -> current.totalWordsFoundInRun > 0 && current.totalWordsFoundInRun > previousBest
            else -> finalScore > 0 && finalScore > previousBest
        }
        val challenge = current.challengeInfo
        val isChallengeWin = if (challenge?.targetScoreToBeat != null) {
            finalScore >= challenge.targetScoreToBeat
        } else {
            finalScore > 0
        }
        soundEffects.playRoundComplete(isWin = isChallengeWin)

        val currentRecord = categoryRecords.value[current.category]
        val currentHigh = (currentRecord?.highScore ?: 0L).toInt()
        val finalSurpassed = current.surpassedCategoryRecord ||
            (timeBonus > 0 && finalScore > currentHigh && currentHigh > 0 && currentRecord?.holderUid != currentUserId) ||
            (timeBonus > 0 && finalScore > 0 && currentHigh == 0)

        val currentMega = megaRecords.value[current.category]
        val currentMegaWords = (currentMega?.wordsFound ?: 0L).toInt()
        val currentMegaScore = (currentMega?.score ?: 0L).toInt()
        val finalSurpassedMega = current.mode == GameMode.MEGA_GRID && current.totalWordsFoundInRun > 0 && (
            current.surpassedMegaRecord ||
                current.totalWordsFoundInRun > currentMegaWords ||
                (current.totalWordsFoundInRun == currentMegaWords && finalScore > currentMegaScore)
            )

        val wordCoins = (current.totalWordsFoundInRun * 2).coerceAtLeast(if (current.totalWordsFoundInRun > 0) 5 else 0)
        val recordCoins = if (isNewBest || finalSurpassed || finalSurpassedMega) 20 else 0
        val endRoundCoins = wordCoins + recordCoins

        _activeSession.value = current.copy(
            score = finalScore,
            timeBonusAwarded = timeBonus,
            isPausedForAd = false,
            isBoardClearing = false,
            isFinished = true,
            hintedCell = null,
            isNewPersonalBest = isNewBest,
            surpassedCategoryRecord = finalSurpassed,
            surpassedMegaRecord = finalSurpassedMega,
            coinsEarnedInSession = current.coinsEarnedInSession + endRoundCoins,
            feedbackText = if (timeBonus > 0) "Daily Grid Cleared! +$timeBonus speed bonus" else null,
            isFeedbackPositive = true
        )

        if (endRoundCoins > 0) {
            viewModelScope.launch {
                val updated = localGameStore.addCoins(endRoundCoins)
                if (repository != null && !currentUserId.isNullOrBlank()) {
                    repository.syncProgressionToCloud(
                        userId = currentUserId,
                        avatarId = updated.avatarId,
                        coins = updated.coins,
                        challengesCount = updated.challengesCount,
                        unlockedCategories = updated.unlockedCategories
                    )
                }
            }
        }

        if (timeBonus > 0) {
            checkAndBroadcastCategoryRecord(current.category, finalScore, current.totalWordsFoundInRun)
        }

        if (current.mode == GameMode.MEGA_GRID &&
            current.totalWordsFoundInRun > 0 &&
            repository != null &&
            !currentUserId.isNullOrBlank()
        ) {
            val shouldWriteMega = current.totalWordsFoundInRun > currentMegaWords ||
                (current.totalWordsFoundInRun == currentMegaWords && finalScore > currentMegaScore) ||
                (currentMega?.holderUid == currentUserId &&
                    current.totalWordsFoundInRun >= currentMegaWords &&
                    finalScore > currentMegaScore)
            if (shouldWriteMega) {
                viewModelScope.launch {
                    repository.claimMegaCategoryRecord(
                        category = current.category,
                        userId = currentUserId,
                        displayName = playerDisplayName,
                        wordsFound = current.totalWordsFoundInRun,
                        score = finalScore,
                        durationSeconds = current.totalSeconds
                    )
                }
            }
        }

        // Submit Challenge Result (1 single Firestore write!) and progress 3/5/8 Challenge Tasks
        if (challenge != null && repository != null && !currentUserId.isNullOrBlank()) {
            viewModelScope.launch {
                if (challenge.isChallenger) {
                    val res = repository.submitCompletedChallenge(
                        challengerId = currentUserId,
                        challengerName = playerDisplayName,
                        opponentId = challenge.opponentId,
                        opponentName = challenge.opponentName,
                        mode = current.mode,
                        category = current.category,
                        boardSeed = challenge.boardSeed,
                        score = finalScore,
                        wordsFound = current.totalWordsFoundInRun,
                        boardsCleared = current.boardsCleared
                    )
                    if (res.isSuccess) {
                        val (milestone, updatedStats) = localGameStore.recordChallengeCompleted()
                        repository.syncProgressionToCloud(
                            userId = currentUserId,
                            avatarId = updatedStats.avatarId,
                            coins = updatedStats.coins,
                            challengesCount = updatedStats.challengesCount,
                            unlockedCategories = updatedStats.unlockedCategories
                        )
                        if (milestone.completedTiers.isNotEmpty()) {
                            soundEffects.playChallengeInvite()
                            val unlockedNames = milestone.unlockedCategories.joinToString(" & ") { it.displayName }
                            _syncMessage.value =
                                "Task Complete (${milestone.newChallengesCount} challenges)! Unlocked $unlockedNames + ${milestone.bonusCoinsAwarded} coins!"
                        } else {
                            _syncMessage.value =
                                "Challenge sent to ${challenge.opponentName} (${milestone.newChallengesCount} total challenges)!"
                        }
                    }
                } else if (!challenge.challengeId.isNullOrBlank()) {
                    val res = repository.completeReceivedChallenge(
                        challengeId = challenge.challengeId,
                        score = finalScore,
                        wordsFound = current.totalWordsFoundInRun,
                        boardsCleared = current.boardsCleared
                    )
                    if (res.isSuccess) {
                        _syncMessage.value = "Challenge result submitted!"
                    }
                }
            }
        }

        val recordedDuration = if (current.isUntimed) {
            current.elapsedSeconds.coerceAtLeast(1)
        } else {
            current.totalSeconds.coerceAtLeast(1)
        }

        // Only save run stats/leaderboard if player played Solo/Timed/Daily (or also save Challenge score to mode leaderboard!)
        if (finalScore > 0 || !current.isUntimed) {
            persistCompletedRun(
                mode = current.mode,
                score = finalScore,
                wordsFound = current.totalWordsFoundInRun,
                totalWords = current.totalWordsInRun,
                themeCode = current.board.themeCode,
                durationSeconds = recordedDuration,
                categoryId = current.category.id,
                challengeDate = current.board.challengeDate
            )
        }
    }

    fun dismissSession() {
        timerJob?.cancel()
        boardTransitionJob?.cancel()
        backgroundMusicPlayer?.setTrack(MusicTrack.HOME_CHILL)
        _activeSession.value = null
    }

    private fun persistCompletedRun(
        mode: GameMode,
        score: Int,
        wordsFound: Int,
        totalWords: Int,
        themeCode: String,
        durationSeconds: Int,
        categoryId: String,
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
            categoryId = categoryId,
            challengeDate = challengeDate
        )

        viewModelScope.launch {
            val shouldQueueForCloud = repository == null || currentUserId.isNullOrBlank() || !isOnline.value
            localGameStore.recordRunLocally(record, queueForCloudSync = shouldQueueForCloud)

            if (repository != null && !currentUserId.isNullOrBlank()) {
                val avatarId = localStats.value.avatarId
                val result = repository.submitCompletedRun(currentUserId, playerDisplayName, record, avatarId)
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
            val result = repo.submitCompletedRun(uid, playerDisplayName, pending, stats.avatarId)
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
        boardTransitionJob?.cancel()
        soundEffects.release()
        voiceCoach?.release()
        backgroundMusicPlayer?.release()
    }

    private companion object {
        const val TAG = "WordRushVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val BOARD_CLEAR_CELEBRATION_MS = 560L
    }
}
