package com.example.engine

import android.content.Context
import com.example.R
import com.example.model.PuzzleBoard
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

class PuzzleEngine(context: Context) {
    private val appContext = context.applicationContext

    private val dictionary: Set<String> by lazy {
        loadDictionary()
    }

    private fun loadDictionary(): Set<String> {
        val words = HashSet<String>(4096)
        appContext.resources.openRawResource(R.raw.word_list).use { inputStream ->
            BufferedReader(InputStreamReader(inputStream)).use { reader ->
                reader.forEachLine { line ->
                    line.trim()
                        .split(Regex("\\s+"))
                        .forEach { token ->
                            val upper = token.trim().uppercase(Locale.US)
                            if (upper.length in 3..8 && upper.all { it in 'A'..'Z' }) {
                                words.add(upper)
                            }
                        }
                }
            }
        }
        return words
    }

    fun todayDateString(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(Date())
    }

    fun generateTimeKillerPuzzle(seed: Long = System.nanoTime()): PuzzleBoard {
        val rng = Random(seed)
        val baseWord = CURATED_RACKS[rng.nextInt(CURATED_RACKS.size)]
        return buildBoard(baseWord, rng, challengeDate = null)
    }

    fun generateDailyPuzzle(dateString: String = todayDateString()): PuzzleBoard {
        val hash = abs(dateString.hashCode())
        val baseWord = CURATED_RACKS[hash % CURATED_RACKS.size]
        val rng = Random(dateString.hashCode().toLong() * 31L + 7L)
        return buildBoard(baseWord, rng, challengeDate = dateString)
    }

    private fun buildBoard(
        baseWord: String,
        rng: Random,
        challengeDate: String?
    ): PuzzleBoard {
        val upper = baseWord.uppercase(Locale.US)
        val validWords = findAllValidWords(upper)
        val chars = upper.toMutableList()
        repeat(4) {
            chars.shuffle(rng)
            if (chars.joinToString("") != upper) return@repeat
        }
        if (chars.joinToString("") == upper && chars.size >= 2) {
            val tmp = chars[0]
            chars[0] = chars[chars.lastIndex]
            chars[chars.lastIndex] = tmp
        }
        return PuzzleBoard(
            rackLetters = chars,
            validWords = validWords,
            challengeDate = challengeDate
        )
    }

    fun findAllValidWords(rack: String): Set<String> {
        val rackCounts = IntArray(26)
        rack.uppercase(Locale.US).forEach { ch ->
            if (ch in 'A'..'Z') rackCounts[ch - 'A']++
        }
        val matches = LinkedHashSet<String>()
        for (word in dictionary) {
            if (word.length in 3..rack.length && canFormWord(word, rackCounts)) {
                matches.add(word)
            }
        }
        // Always include the root word itself if 3..8 letters
        val normalizedRack = rack.uppercase(Locale.US)
        if (normalizedRack.length in 3..8) {
            matches.add(normalizedRack)
        }
        return matches.sortedWith(compareBy<String> { it.length }.thenBy { it }).toSet()
    }

    private fun canFormWord(word: String, rackCounts: IntArray): Boolean {
        val needed = IntArray(26)
        for (i in word.indices) {
            val idx = word[i] - 'A'
            if (idx !in 0..25) return false
            needed[idx]++
            if (needed[idx] > rackCounts[idx]) return false
        }
        return true
    }

    fun scoreForWord(word: String, comboStreak: Int): Int {
        val base = when (word.length) {
            3 -> 30
            4 -> 60
            5 -> 110
            6 -> 180
            else -> 300
        }
        val streakBonus = (comboStreak.coerceAtLeast(1) - 1).coerceAtMost(5) * 10
        return base + streakBonus
    }

    companion object {
        private val CURATED_RACKS = listOf(
            "STREAMS",
            "PLANETS",
            "TRAINED",
            "GARDENS",
            "CHAPTER",
            "PAINTER",
            "STORAGE",
            "TEACHER",
            "PLAYERS",
            "FRIENDS",
            "CASTLES",
            "FLOWERS",
            "LANTERN",
            "SPARKLE",
            "STARING",
            "MASTERS",
            "PRINTER",
            "CLEANER",
            "SMARTER",
            "BRIGHTS",
            "STAPLED",
            "RETAINS",
            "STAINED",
            "PARTIES",
            "CHARMED",
            "MARKETS",
            "BASKETS",
            "CARPETS",
            "PARCELS",
            "PORTALS",
            "CREATES",
            "DESIGNS",
            "STRANGE",
            "RANGERS",
            "TRADERS",
            "PLATES",
            "CLOUDS",
            "DREAMS",
            "LIGHTS",
            "TRAILS",
            "STONES",
            "BRAINS",
            "HEARTS",
            "SMARTS",
            "FLAMES"
        )
    }
}
