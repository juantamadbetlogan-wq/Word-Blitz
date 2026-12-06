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
    val description: String
) {
    ALL("ALL", "All Topics", "Mixed word search across every category"),
    ANIMALS("ANIMALS", "Animals", "Wildlife, birds, jungle & ocean creatures"),
    GEOGRAPHY("GEOGRAPHY", "Geography", "Rivers, canyons, oceans & landforms"),
    SPACE("SPACE", "Space", "Planets, stars, orbits & deep cosmos"),
    FOOD("FOOD", "Food", "Fruits, spices, baked treats & kitchen"),
    SPORTS("SPORTS", "Sports", "Games, matches, arenas & champions"),
    SCIENCE("SCIENCE", "Science", "Atoms, labs, energy & discovery"),
    MUSIC("MUSIC", "Music", "Instruments, rhythm, chords & melody");

    companion object {
        val selectableTopics: List<WordCategory>
            get() = entries.filter { it != ALL }

        fun fromId(raw: String?): WordCategory {
            return entries.firstOrNull { it.id == raw } ?: ALL
        }
    }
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
    val bestScore45s: Long = 0L,
    val bestScore2m: Long = 0L,
    val bestScore5m: Long = 0L,
    val bestScoreSolo: Long = 0L,
    val totalScore: Long = 0L,
    val totalWordsFound: Long = 0L,
    val gamesPlayed: Long = 0L,
    val dailyStreak: Long = 0L,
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
