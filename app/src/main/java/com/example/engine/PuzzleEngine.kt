package com.example.engine

import android.content.Context
import com.example.model.GameMode
import com.example.model.GridCell
import com.example.model.PlacedWord
import com.example.model.WordSearchBoard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.random.Random

@Suppress("UNUSED_PARAMETER")
class PuzzleEngine(context: Context) {

    fun todayDateString(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(Date())
    }

    fun generateTimeKillerBoard(
        gridSize: Int,
        wordCount: Int,
        seed: Long = System.nanoTime()
    ): WordSearchBoard {
        val rng = Random(seed)
        val theme = THEMED_POOLS[rng.nextInt(THEMED_POOLS.size)]
        return buildWordSearchGrid(
            themeName = theme.first,
            candidateWords = theme.second,
            rows = gridSize,
            cols = gridSize,
            targetWordCount = wordCount,
            rng = rng,
            challengeDate = null
        )
    }

    fun generateDailyBoard(dateString: String = todayDateString()): WordSearchBoard {
        val hash = abs(dateString.hashCode())
        val theme = THEMED_POOLS[hash % THEMED_POOLS.size]
        val rng = Random(dateString.hashCode().toLong() * 31L + 17L)
        return buildWordSearchGrid(
            themeName = theme.first,
            candidateWords = theme.second,
            rows = 9,
            cols = 9,
            targetWordCount = 8,
            rng = rng,
            challengeDate = dateString
        )
    }

    fun generateDuelBoard(
        mode: GameMode,
        boardSeed: Long,
        boardIndex: Int
    ): WordSearchBoard {
        val gridSize = if (mode == GameMode.TIME_KILLER_45S) 8 else 9
        val wordCount = if (mode == GameMode.TIME_KILLER_45S) 6 else 8
        val combinedSeed = boardSeed * 6364136223846793005L + boardIndex.toLong() * 1442695040888963407L + 97L
        val rng = Random(combinedSeed)
        val themeIndex = ((abs(boardSeed % THEMED_POOLS.size).toInt() + boardIndex) % THEMED_POOLS.size)
        val theme = THEMED_POOLS[themeIndex]
        return buildWordSearchGrid(
            themeName = theme.first,
            candidateWords = theme.second,
            rows = gridSize,
            cols = gridSize,
            targetWordCount = wordCount,
            rng = rng,
            challengeDate = null
        )
    }

    private fun buildWordSearchGrid(
        themeName: String,
        candidateWords: List<String>,
        rows: Int,
        cols: Int,
        targetWordCount: Int,
        rng: Random,
        challengeDate: String?
    ): WordSearchBoard {
        val grid = Array(rows) { CharArray(cols) { EMPTY } }
        val placedWords = mutableListOf<PlacedWord>()

        val pool = candidateWords
            .map { it.trim().uppercase(Locale.US) }
            .filter { it.length in 3..minOf(rows, cols) }
            .distinct()
            .shuffled(rng)

        for (word in pool) {
            if (placedWords.size >= targetWordCount) break
            val placed = tryPlaceWord(word, grid, rows, cols, rng, placedWords.size)
            if (placed != null) {
                placedWords.add(placed)
            }
        }

        // Fill remaining empty cells with weighted letters
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (grid[r][c] == EMPTY) {
                    grid[r][c] = WEIGHTED_ALPHABET[rng.nextInt(WEIGHTED_ALPHABET.length)]
                }
            }
        }

        return WordSearchBoard(
            boardId = UUID.randomUUID().toString(),
            themeName = themeName,
            rows = rows,
            cols = cols,
            grid = grid.map { row -> row.toList() },
            placedWords = placedWords.sortedBy { it.word },
            challengeDate = challengeDate
        )
    }

    private fun tryPlaceWord(
        word: String,
        grid: Array<CharArray>,
        rows: Int,
        cols: Int,
        rng: Random,
        colorIndex: Int
    ): PlacedWord? {
        val dirs = DIRECTIONS.shuffled(rng)
        val positions = buildList {
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    add(r to c)
                }
            }
        }.shuffled(rng)

        // Prefer placements that overlap an existing letter at least once for a real crossword feel
        var fallback: PlacedWord? = null
        for ((dr, dc) in dirs) {
            for ((startR, startC) in positions) {
                val endR = startR + dr * (word.length - 1)
                val endC = startC + dc * (word.length - 1)
                if (endR !in 0 until rows || endC !in 0 until cols) continue

                var valid = true
                var overlaps = 0
                for (i in word.indices) {
                    val rr = startR + dr * i
                    val cc = startC + dc * i
                    val existing = grid[rr][cc]
                    if (existing != EMPTY && existing != word[i]) {
                        valid = false
                        break
                    }
                    if (existing == word[i]) overlaps++
                }
                if (valid) {
                    val candidate = PlacedWord(word, startR, startC, endR, endC, colorIndex)
                    if (overlaps > 0) {
                        commitWord(candidate, grid)
                        return candidate
                    } else if (fallback == null) {
                        fallback = candidate
                    }
                }
            }
        }

        if (fallback != null) {
            commitWord(fallback, grid)
            return fallback
        }
        return null
    }

    private fun commitWord(placed: PlacedWord, grid: Array<CharArray>) {
        val dr = placed.endRow.compareTo(placed.startRow)
        val dc = placed.endCol.compareTo(placed.startCol)
        for (i in placed.word.indices) {
            grid[placed.startRow + dr * i][placed.startCol + dc * i] = placed.word[i]
        }
    }

    fun extractLineCells(start: GridCell, end: GridCell): List<GridCell> {
        val dr = end.row.compareTo(start.row)
        val dc = end.col.compareTo(start.col)
        val rowDiff = abs(end.row - start.row)
        val colDiff = abs(end.col - start.col)
        if (rowDiff != 0 && colDiff != 0 && rowDiff != colDiff) {
            return emptyList()
        }
        val steps = maxOf(rowDiff, colDiff)
        return (0..steps).map { step ->
            GridCell(start.row + dr * step, start.col + dc * step)
        }
    }

    fun scoreForWord(word: String, comboStreak: Int): Int {
        val base = when {
            word.length <= 4 -> 50
            word.length == 5 -> 80
            word.length == 6 -> 110
            else -> 150
        }
        val bonus = (comboStreak.coerceAtLeast(1) - 1).coerceAtMost(5) * 15
        return base + bonus
    }

    companion object {
        private const val EMPTY = '\u0000'
        private const val WEIGHTED_ALPHABET =
            "AAAAAAAAABBCCDDDDEEEEEEEEEEEEFFGGGHHIIIIIIIIIJKLLLLMMNNNNNNOOOOOOOOPPQRRRRRRSSSSSSTTTTTTUUUUVVWWXYYZ"

        // Horizontal, vertical, and diagonal in all 8 directions (preferring readable forward directions slightly)
        private val DIRECTIONS = listOf(
            0 to 1,   // right
            1 to 0,   // down
            1 to 1,   // down-right
            -1 to 1,  // up-right
            0 to -1,  // left
            -1 to 0,  // up
            1 to -1,  // down-left
            -1 to -1  // up-left
        )

        private val THEMED_POOLS: List<Pair<String, List<String>>> = listOf(
            "WordPlay" to listOf("SEARCH", "WORD", "PLAY", "GAME", "LIKE", "ENJOY", "LOVE", "HINT", "FIND", "GRID", "TILE", "RUSH"),
            "Cosmos" to listOf("PLANET", "GALAXY", "STAR", "COMET", "ORBIT", "MOON", "SOLAR", "NEBULA", "METEOR", "COSMOS", "NOVA", "SPACE"),
            "Ocean" to listOf("OCEAN", "WHALE", "CORAL", "WAVE", "SHARK", "TIDE", "REEF", "SHELL", "ANCHOR", "DOLPHIN", "PEARL", "COAST"),
            "Nature" to listOf("FOREST", "RIVER", "CANYON", "MEADOW", "LEAF", "BLOOM", "TRAIL", "VALLEY", "PEAK", "CEDAR", "STREAM", "MOSS"),
            "Weather" to listOf("STORM", "BREEZE", "CLOUD", "RAIN", "THUNDER", "FROST", "SUNNY", "MIST", "SLEET", "WIND", "HAIL", "SHINE"),
            "Kitchen" to listOf("BAKE", "ROAST", "SPICE", "TOAST", "PLATE", "SPOON", "CREAM", "HONEY", "BREAD", "FRUIT", "SAUCE", "SUGAR"),
            "Travel" to listOf("TRAIN", "FLIGHT", "BRIDGE", "HARBOR", "HOTEL", "TICKET", "ROUTE", "MAP", "ISLAND", "COMPASS", "CITY", "TOUR"),
            "Music" to listOf("RHYTHM", "CHORD", "PIANO", "GUITAR", "TEMPO", "MELODY", "SONG", "BEAT", "FLUTE", "DRUM", "VIOLIN", "NOTE"),
            "Gems" to listOf("CRYSTAL", "AMBER", "RUBY", "PEARL", "EMERALD", "GOLD", "SILVER", "JADE", "OPAL", "TOPAZ", "QUARTZ", "JEWEL"),
            "Animals" to listOf("TIGER", "EAGLE", "PANDA", "OTTER", "FALCON", "WOLF", "ZEBRA", "KOALA", "LION", "HAWK", "DEER", "FOX"),
            "Castle" to listOf("CASTLE", "CROWN", "KNIGHT", "SHIELD", "TOWER", "MOAT", "THRONE", "BANNER", "ROYAL", "SWORD", "CREST", "KING"),
            "Arcade" to listOf("SCORE", "LEVEL", "BONUS", "QUEST", "SPEED", "TIMER", "WINNER", "STREAK", "ARCADE", "POWER", "BADGE", "FLASH")
        )
    }
}
