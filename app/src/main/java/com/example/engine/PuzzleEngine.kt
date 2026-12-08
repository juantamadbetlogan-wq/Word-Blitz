package com.example.engine

import android.content.Context
import com.example.model.GameMode
import com.example.model.GridCell
import com.example.model.PlacedWord
import com.example.model.WordCategory
import com.example.model.WordSearchBoard
import com.example.model.megaWordCountForGridSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.random.Random

@Suppress("UNUSED_PARAMETER")
class PuzzleEngine(context: Context? = null) {

    fun todayDateString(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(Date())
    }

    fun generateTimeKillerBoard(
        gridSize: Int,
        wordCount: Int,
        category: WordCategory = WordCategory.ALL,
        seed: Long = System.nanoTime(),
        availableTopics: List<WordCategory> = WordCategory.starterTopics
    ): WordSearchBoard {
        val rng = Random(seed)
        val poolTopics = availableTopics.ifEmpty { WordCategory.starterTopics }
        val resolvedCategory = if (category == WordCategory.ALL) {
            poolTopics[rng.nextInt(poolTopics.size)]
        } else {
            category
        }
        return buildWordSearchGrid(
            themeName = resolvedCategory.displayName,
            category = resolvedCategory,
            candidateWords = wordsForCategory(resolvedCategory),
            rows = gridSize,
            cols = gridSize,
            targetWordCount = wordCount,
            rng = rng,
            challengeDate = null
        )
    }

    fun generateSoloBoard(
        category: WordCategory,
        levelNumber: Int,
        seed: Long = System.nanoTime(),
        availableTopics: List<WordCategory> = WordCategory.starterTopics
    ): WordSearchBoard {
        val rng = Random(seed)
        val poolTopics = availableTopics.ifEmpty { WordCategory.starterTopics }
        val resolvedCategory = if (category == WordCategory.ALL) {
            poolTopics[(levelNumber - 1).coerceAtLeast(0) % poolTopics.size]
        } else {
            category
        }
        val (gridSize, wordCount) = when {
            levelNumber <= 2 -> 8 to 6
            levelNumber <= 5 -> 9 to 8
            else -> 10 to 10
        }
        return buildWordSearchGrid(
            themeName = resolvedCategory.displayName,
            category = resolvedCategory,
            candidateWords = wordsForCategory(resolvedCategory),
            rows = gridSize,
            cols = gridSize,
            targetWordCount = wordCount,
            rng = rng,
            challengeDate = null
        )
    }

    fun generateMegaBoard(
        category: WordCategory = WordCategory.ALL,
        gridSize: Int = 12,
        targetWordCount: Int = megaWordCountForGridSize(gridSize),
        seed: Long = System.nanoTime(),
        availableTopics: List<WordCategory> = WordCategory.starterTopics
    ): WordSearchBoard {
        val safeGridSize = gridSize.coerceIn(8, 12)
        val safeWordCount = targetWordCount.coerceIn(8, 32)
        val rng = Random(seed)
        val poolTopics = availableTopics.ifEmpty { WordCategory.starterTopics }
        val candidates = if (category == WordCategory.ALL) {
            poolTopics.flatMap { wordsForCategory(it) }.distinct()
        } else {
            wordsForCategory(category)
        }
        val baseTitle = if (category == WordCategory.ALL) "Mega Mix" else "${category.displayName} Mega"
        return buildWordSearchGrid(
            themeName = "$baseTitle ${safeGridSize}×${safeGridSize}",
            category = category,
            candidateWords = candidates,
            rows = safeGridSize,
            cols = safeGridSize,
            targetWordCount = safeWordCount,
            rng = rng,
            challengeDate = null
        )
    }

    fun generateDailyBoard(dateString: String = todayDateString()): WordSearchBoard {
        val topics = WordCategory.selectableTopics
        val hash = abs(dateString.hashCode())
        val category = topics[hash % topics.size]
        val rng = Random(dateString.hashCode().toLong() * 31L + 17L)
        return buildWordSearchGrid(
            themeName = category.displayName,
            category = category,
            candidateWords = wordsForCategory(category),
            rows = 9,
            cols = 9,
            targetWordCount = 8,
            rng = rng,
            challengeDate = dateString
        )
    }

    fun generateChallengeBoard(
        mode: GameMode,
        category: WordCategory,
        boardSeed: Long,
        boardIndex: Int
    ): WordSearchBoard {
        val gridSize = if (mode == GameMode.TIME_KILLER_45S) 8 else 9
        val wordCount = if (mode == GameMode.TIME_KILLER_45S) 6 else 8
        val combinedSeed =
            boardSeed * 6364136223846793005L + boardIndex.toLong() * 1442695040888963407L + 97L
        val rng = Random(combinedSeed)
        val topics = WordCategory.starterTopics
        val resolvedCategory = if (category == WordCategory.ALL) {
            val idx = (abs(boardSeed % topics.size).toInt() + boardIndex) % topics.size
            topics[idx]
        } else {
            category
        }
        return buildWordSearchGrid(
            themeName = resolvedCategory.displayName,
            category = resolvedCategory,
            candidateWords = wordsForCategory(resolvedCategory),
            rows = gridSize,
            cols = gridSize,
            targetWordCount = wordCount,
            rng = rng,
            challengeDate = null
        )
    }

    private fun buildWordSearchGrid(
        themeName: String,
        category: WordCategory,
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
            category = category,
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

    private fun wordsForCategory(category: WordCategory): List<String> {
        return CATEGORY_WORDS[category] ?: CATEGORY_WORDS.values.flatten()
    }

    companion object {
        private const val EMPTY = '\u0000'
        private const val WEIGHTED_ALPHABET =
            "AAAAAAAAABBCCDDDDEEEEEEEEEEEEFFGGGHHIIIIIIIIIJKLLLLMMNNNNNNOOOOOOOOPPQRRRRRRSSSSSSTTTTTTUUUUVVWWXYYZ"

        private val DIRECTIONS = listOf(
            0 to 1,
            1 to 0,
            1 to 1,
            -1 to 1,
            0 to -1,
            -1 to 0,
            1 to -1,
            -1 to -1
        )

        private val CATEGORY_WORDS: Map<WordCategory, List<String>> = mapOf(
            WordCategory.ANIMALS to listOf(
                "TIGER", "EAGLE", "PANDA", "OTTER", "FALCON", "WOLF", "ZEBRA", "KOALA",
                "LION", "HAWK", "DEER", "FOX", "WHALE", "SHARK", "DOLPHIN", "PANTHER",
                "JAGUAR", "CHEETAH", "GIRAFFE", "BADGER", "BEAVER", "COBRA", "PENGUIN", "RABBIT",
                "MONKEY", "PARROT", "RAVEN", "LYNX", "MOOSE", "BISON", "CAMEL", "SEAL"
            ),
            WordCategory.GEOGRAPHY to listOf(
                "RIVER", "CANYON", "ISLAND", "VALLEY", "OCEAN", "DESERT", "GLACIER", "SUMMIT",
                "HARBOR", "DELTA", "FOREST", "FJORD", "PLATEAU", "CORAL", "COAST", "VOLCANO",
                "TUNDRA", "LAGOON", "PRAIRIE", "CREEK", "GORGE", "PLAIN", "CRATER", "MEADOW",
                "ATOLL", "REEF", "BASIN", "RIDGE", "CLIFF", "MARSH", "BAYOU", "STRAIT"
            ),
            WordCategory.SPACE to listOf(
                "PLANET", "GALAXY", "STAR", "COMET", "ORBIT", "MOON", "SOLAR", "NEBULA",
                "METEOR", "COSMOS", "NOVA", "SPACE", "SATURN", "ECLIPSE", "QUASAR", "ROCKET",
                "PULSAR", "VENUS", "MARS", "JUPITER", "URANUS", "CRATER", "LUNAR", "ASTRAL",
                "APOGEE", "ZENITH", "AURORA", "PHOTON", "ROVER", "PROBE", "STELLAR", "CORONA"
            ),
            WordCategory.FOOD to listOf(
                "MANGO", "ROAST", "SPICE", "TOAST", "PASTA", "BREAD", "HONEY", "CREAM",
                "APPLE", "BERRY", "SAUCE", "SUGAR", "PIZZA", "OLIVE", "MELON", "NOODLE",
                "GARLIC", "GINGER", "LEMON", "PEACH", "WAFFLE", "BAGEL", "CHEESE", "BUTTER",
                "PEPPER", "BASIL", "SALAD", "STEAK", "TACO", "PRETZEL", "MUFFIN", "COCOA"
            ),
            WordCategory.SPORTS to listOf(
                "SOCCER", "TENNIS", "HOCKEY", "SPRINT", "TROPHY", "GOAL", "COACH", "MEDAL",
                "BOXING", "GOLF", "ROWING", "SURFING", "RELAY", "ARENA", "PITCH", "VOLLEY",
                "RUGBY", "SKIING", "DIVING", "KARATE", "HURDLE", "TRACK", "DERBY", "LEAGUE",
                "JAVELIN", "SCORE", "FINALS", "TEAM", "RACQUET", "HELMET", "SKATE", "ARCHERY"
            ),
            WordCategory.SCIENCE to listOf(
                "ATOM", "PROTON", "ENERGY", "LASER", "PRISM", "MAGNET", "CELL", "OXYGEN",
                "GRAVITY", "QUARTZ", "FOSSIL", "GENOME", "NEURON", "PHOTON", "SOLAR", "ORBITAL",
                "PLASMA", "OPTICS", "FORCE", "MASS", "JOULE", "WATT", "NEWTON", "THEORY",
                "LAB", "DATA", "TEST", "COMPASS", "STATIC", "INERTIA", "SPECTRUM", "RADAR"
            ),
            WordCategory.MUSIC to listOf(
                "RHYTHM", "CHORD", "PIANO", "GUITAR", "TEMPO", "MELODY", "SONG", "BEAT",
                "FLUTE", "DRUM", "VIOLIN", "NOTE", "CELLO", "CHORUS", "TRUMPET", "SONATA",
                "OPERA", "JAZZ", "BLUES", "LYRIC", "HARP", "BANJO", "SAX", "ORGAN",
                "WALTZ", "ARIA", "TUNING", "SCALE", "OCTAVE", "TREBLE", "BASS", "ENCORE"
            ),
            WordCategory.BIOLOGY to listOf(
                "ENZYME", "MITOSIS", "CELL", "GENOME", "FLORA", "FAUNA", "SPORE", "POLLEN",
                "TISSUE", "ORGAN", "XYLEM", "PLASMA", "MEMBRANE", "MICROBE", "BIOME", "NUCLEUS",
                "AMINO", "PROTEIN", "FUNGI", "ALGAE", "STOMA", "PHLOEM", "FOSSIL", "SPECIES",
                "HERB", "CORAL", "LARVA", "GILL", "NERVE", "BLOOD", "HEART", "BONE"
            ),
            WordCategory.CHEMISTRY to listOf(
                "CARBON", "SODIUM", "ALKALI", "ACID", "VALENCE", "ISOTOPE", "POLYMER", "ETHANOL",
                "TITRATE", "CRYSTAL", "IONIC", "SOLVENT", "ALLOY", "CATALYST", "HELIUM", "NEON",
                "ARGON", "BORON", "SILICON", "COPPER", "ZINC", "COBALT", "NICKEL", "OZONE",
                "OXIDE", "ESTER", "BENZENE", "MOLAR", "ANODE", "CATHODE", "SALT", "SULFUR"
            ),
            WordCategory.MATH to listOf(
                "ALGEBRA", "VECTOR", "MATRIX", "PRIME", "RADIUS", "TANGENT", "PRISM", "FRACTION",
                "FACTOR", "POLYGON", "CHORD", "COSINE", "BINARY", "MEDIAN", "VERTEX", "DECIMAL",
                "ANGLE", "RATIO", "GRAPH", "SINE", "SLOPE", "SPHERE", "CUBE", "CONE",
                "INTEGRAL", "LIMIT", "THEOREM", "SCALAR", "DIGIT", "SUM", "ROOT", "ARC"
            ),
            WordCategory.POLITICS to listOf(
                "SENATE", "BALLOT", "TREATY", "CIVIC", "STATUTE", "VETO", "COUNCIL", "CABINET",
                "REFORM", "ELECTOR", "QUORUM", "ENACT", "CHARTER", "POLICY", "SUMMIT", "DELEGATE",
                "VOTER", "MAYOR", "DECREE", "GOVERN", "FORUM", "BILL", "COURT", "CENSUS",
                "RIGHTS", "STATE", "NATION", "EMBASSY", "DIPLOMAT", "CHAMBER", "TARIFF", "ACT"
            ),
            WordCategory.HISTORY to listOf(
                "EMPIRE", "RELIC", "DYNASTY", "CHRONO", "ARCHIVE", "FORTRESS", "COLONY", "PHARAOH",
                "KNIGHT", "MONARCH", "GUILD", "BRONZE", "SCROLL", "TEMPLE", "ANCIENT", "HERITAGE",
                "VIKING", "SPARTA", "ROME", "CASTLE", "ARMOR", "CROWN", "TREATY", "FEUDAL",
                "ERA", "EPOCH", "ARTIFACT", "VOYAGE", "MUSEUM", "SCEPTRE", "PYRAMID", "TRIBUTE"
            )
        )
    }
}
