package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class GameMode(
    val id: String,
    val title: String,
    val shortLabel: String,
    val durationSeconds: Int,
    val subtitle: String
) {
    TIME_KILLER_45S(
        id = "TIME_KILLER_45S",
        title = "Blitz (< 1 Min)",
        shortLabel = "45s Blitz",
        durationSeconds = 45,
        subtitle = "Under 1 minute! Fast 8x8 word search"
    ),
    TIME_KILLER_2M(
        id = "TIME_KILLER_2M",
        title = "2-Min Rush",
        shortLabel = "2 Min",
        durationSeconds = 120,
        subtitle = "Classic 2-minute multi-grid word search"
    ),
    TIME_KILLER_5M(
        id = "TIME_KILLER_5M",
        title = "5-Min Marathon",
        shortLabel = "5 Min",
        durationSeconds = 300,
        subtitle = "Clear as many grids as possible in 5 minutes"
    ),
    SOLO_CATEGORY(
        id = "SOLO_CATEGORY",
        title = "Solo Category",
        shortLabel = "Solo",
        durationSeconds = 0,
        subtitle = "Untimed category levels — clear boards without limit"
    ),
    DAILY_CHALLENGE(
        id = "DAILY_CHALLENGE",
        title = "Daily Challenge",
        shortLabel = "Daily",
        durationSeconds = 120,
        subtitle = "Today's shared global word search grid"
    );

    companion object {
        fun fromId(raw: String?): GameMode {
            return entries.firstOrNull { it.id == raw } ?: TIME_KILLER_45S
        }
    }
}

enum class WordCategory(
    val id: String,
    val displayName: String,
    val description: String,
    val requiredChallenges: Int = 0,
    val unlockCostCoins: Int = 0
) {
    ALL("ALL", "All Topics", "Mixed word search across unlocked categories"),
    ANIMALS("ANIMALS", "Animals", "Wildlife, birds, jungle & ocean creatures"),
    GEOGRAPHY("GEOGRAPHY", "Geography", "Rivers, canyons, oceans & landforms"),
    SPACE("SPACE", "Space", "Planets, stars, orbits & deep cosmos"),
    FOOD("FOOD", "Food", "Fruits, spices, baked treats & kitchen"),
    SPORTS("SPORTS", "Sports", "Games, matches, arenas & champions"),
    MUSIC("MUSIC", "Music", "Instruments, rhythm, chords & melody"),
    SCIENCE(
        id = "SCIENCE",
        displayName = "Science",
        description = "Atoms, labs, energy & discovery",
        requiredChallenges = 3,
        unlockCostCoins = 150
    ),
    BIOLOGY(
        id = "BIOLOGY",
        displayName = "Biology",
        description = "Cells, genetics, ecosystems & flora",
        requiredChallenges = 3,
        unlockCostCoins = 150
    ),
    CHEMISTRY(
        id = "CHEMISTRY",
        displayName = "Chemistry",
        description = "Elements, reactions, acids & molecules",
        requiredChallenges = 5,
        unlockCostCoins = 250
    ),
    MATH(
        id = "MATH",
        displayName = "Math",
        description = "Algebra, geometry, primes & calculus",
        requiredChallenges = 5,
        unlockCostCoins = 250
    ),
    POLITICS(
        id = "POLITICS",
        displayName = "Politics",
        description = "Senates, treaties, ballots & civic law",
        requiredChallenges = 8,
        unlockCostCoins = 350
    ),
    HISTORY(
        id = "HISTORY",
        displayName = "History",
        description = "Empires, relics, treaties & eras",
        requiredChallenges = 8,
        unlockCostCoins = 350
    );

    val isStarterFree: Boolean
        get() = requiredChallenges == 0 && unlockCostCoins == 0

    fun isUnlocked(challengesCount: Int, unlockedCategoryIds: Set<String>): Boolean {
        return isStarterFree || id in unlockedCategoryIds || challengesCount >= requiredChallenges
    }

    companion object {
        val selectableTopics: List<WordCategory>
            get() = entries.filter { it != ALL }

        val starterTopics: List<WordCategory>
            get() = entries.filter { it != ALL && it.isStarterFree }

        fun unlockedTopics(challengesCount: Int, unlockedCategoryIds: Set<String>): List<WordCategory> {
            return selectableTopics.filter { it.isUnlocked(challengesCount, unlockedCategoryIds) }
                .ifEmpty { starterTopics }
        }

        fun fromId(raw: String?): WordCategory {
            return entries.firstOrNull { it.id == raw } ?: ALL
        }
    }
}

enum class ChallengeTaskTier(
    val targetChallenges: Int,
    val title: String,
    val rewardCoins: Int,
    val unlockedCategories: List<WordCategory>,
    val rewardSummary: String
) {
    TIER_3(
        targetChallenges = 3,
        title = "Challenge 3 Players",
        rewardCoins = 100,
        unlockedCategories = listOf(WordCategory.SCIENCE, WordCategory.BIOLOGY),
        rewardSummary = "Unlocks Science & Biology + 100 Coins"
    ),
    TIER_5(
        targetChallenges = 5,
        title = "Challenge 5 Players",
        rewardCoins = 180,
        unlockedCategories = listOf(WordCategory.CHEMISTRY, WordCategory.MATH),
        rewardSummary = "Unlocks Chemistry & Math + 180 Coins"
    ),
    TIER_8(
        targetChallenges = 8,
        title = "Challenge 8 Players",
        rewardCoins = 300,
        unlockedCategories = listOf(WordCategory.POLITICS, WordCategory.HISTORY),
        rewardSummary = "Unlocks Politics & History + 300 Coins"
    )
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val avatarId: String = "preset:1",
    val bestScore45s: Long = 0L,
    val bestScore2m: Long = 0L,
    val bestScore5m: Long = 0L,
    val bestScoreSolo: Long = 0L,
    val totalScore: Long = 0L,
    val totalWordsFound: Long = 0L,
    val gamesPlayed: Long = 0L,
    val dailyStreak: Long = 0L,
    val coins: Long = 50L,
    val challengesCount: Long = 0L,
    val unlockedCategories: List<String> = emptyList(),
    val lastDailyDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameRun(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = GameMode.TIME_KILLER_45S.id,
    val score: Long = 0L,
    val wordsFoundCount: Long = 0L,
    val totalPossibleWords: Long = 1L,
    val letters: String = "",
    val durationSeconds: Long = 45L,
    val challengeDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val avatarId: String = "preset:1",
    val mode: String = GameMode.TIME_KILLER_45S.id,
    val score: Long = 0L,
    val wordsFoundCount: Long = 0L,
    val challengeDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CategoryRecord(
    @DocumentId val id: String = "",
    val categoryId: String = WordCategory.ALL.id,
    val holderUid: String = "",
    val holderName: String = "Player",
    val highScore: Long = 0L,
    val wordsFound: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: WordCategory
        get() = WordCategory.fromId(categoryId)
}

data class LocalRunRecord(
    val runId: String,
    val mode: GameMode,
    val score: Int,
    val wordsFoundCount: Int,
    val totalPossibleWords: Int,
    val letters: String,
    val durationSeconds: Int,
    val categoryId: String = WordCategory.ALL.id,
    val challengeDate: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class LocalPlayerStats(
    val bestScore45s: Int = 0,
    val bestScore2m: Int = 0,
    val bestScore5m: Int = 0,
    val bestScoreSolo: Int = 0,
    val totalScore: Int = 0,
    val totalWordsFound: Int = 0,
    val gamesPlayed: Int = 0,
    val dailyStreak: Int = 0,
    val lastDailyDate: String? = null,
    val coins: Int = 50,
    val challengesCount: Int = 0,
    val unlockedCategories: Set<String> = emptySet(),
    val claimedTaskTiers: Set<Int> = emptySet(),
    val avatarId: String = "preset:1",
    val categoryClears: Map<String, Int> = emptyMap(),
    val recentRuns: List<LocalRunRecord> = emptyList(),
    val pendingSyncRuns: List<LocalRunRecord> = emptyList()
)

data class GridCell(
    val row: Int,
    val col: Int
)

data class PlacedWord(
    val word: String,
    val startRow: Int,
    val startCol: Int,
    val endRow: Int,
    val endCol: Int,
    val colorIndex: Int
) {
    fun cells(): List<GridCell> {
        val dr = endRow.compareTo(startRow)
        val dc = endCol.compareTo(startCol)
        val steps = maxOf(kotlin.math.abs(endRow - startRow), kotlin.math.abs(endCol - startCol))
        return (0..steps).map { step ->
            GridCell(startRow + dr * step, startCol + dc * step)
        }
    }
}

data class WordSearchBoard(
    val boardId: String,
    val themeName: String,
    val category: WordCategory = WordCategory.ALL,
    val rows: Int,
    val cols: Int,
    val grid: List<List<Char>>,
    val placedWords: List<PlacedWord>,
    val challengeDate: String? = null
) {
    val themeCode: String
        get() = themeName.uppercase().replace(Regex("[^A-Z0-9]"), "").take(16).padEnd(4, 'X')
}

fun defaultHintsForMode(mode: GameMode): Int = when (mode) {
    GameMode.TIME_KILLER_45S -> 1
    GameMode.TIME_KILLER_2M -> 2
    GameMode.TIME_KILLER_5M -> 3
    GameMode.SOLO_CATEGORY -> 2
    GameMode.DAILY_CHALLENGE -> 2
}

enum class DuelStatus {
    PENDING,
    ACTIVE,
    COMPLETED,
    DECLINED,
    CANCELLED;

    companion object {
        fun fromRaw(raw: String?): DuelStatus {
            return entries.firstOrNull { it.name == raw } ?: PENDING
        }
    }
}

@Keep
@IgnoreExtraProperties
data class DuelChallenge(
    @DocumentId val id: String = "",
    val challengerId: String = "",
    val challengerName: String = "Player",
    val opponentId: String = "",
    val opponentName: String = "Opponent",
    val participantUids: List<String> = emptyList(),
    val status: String = DuelStatus.PENDING.name,
    val modeId: String = GameMode.TIME_KILLER_45S.id,
    val categoryId: String = WordCategory.ALL.id,
    val durationSeconds: Long = 45L,
    val boardSeed: Long = 0L,
    val challengerScore: Long = 0L,
    val challengerWords: Long = 0L,
    val challengerBoards: Long = 0L,
    val challengerLastWord: String = "",
    val challengerDone: Boolean = false,
    val opponentScore: Long = 0L,
    val opponentWords: Long = 0L,
    val opponentBoards: Long = 0L,
    val opponentLastWord: String = "",
    val opponentDone: Boolean = false,
    @ServerTimestamp val startedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: DuelStatus
        get() = DuelStatus.fromRaw(status)

    val parsedMode: GameMode
        get() = GameMode.fromId(modeId)

    val parsedCategory: WordCategory
        get() = WordCategory.fromId(categoryId)
}
