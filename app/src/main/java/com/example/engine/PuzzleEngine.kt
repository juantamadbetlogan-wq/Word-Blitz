package com.example.engine

import android.content.Context
import com.example.model.GameMode
import com.example.model.GridCell
import com.example.model.MegaCollapseResult
import com.example.model.MegaTile
import com.example.model.PlacedWord
import com.example.model.PoppedTileInfo
import com.example.model.TileBonusKind
import com.example.model.WordCategory
import com.example.model.WordSearchBoard
import com.example.model.megaWordCountForGridSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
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

    private val nextTileId = AtomicLong(1L)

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

    fun findBonusWordMatch(
        forward: String,
        reverse: String,
        cells: List<GridCell>,
        category: WordCategory,
        availableTopics: List<WordCategory> = WordCategory.starterTopics,
        colorIndex: Int = 0
    ): PlacedWord? {
        val poolTopics = availableTopics.ifEmpty { WordCategory.starterTopics }
        val dictionary = if (category == WordCategory.ALL) {
            poolTopics.flatMap { wordsForCategory(it) }.toSet()
        } else {
            wordsForCategory(category).toSet()
        }
        val matchedWord = when {
            forward in dictionary -> forward
            reverse in dictionary -> reverse
            else -> return null
        }
        val ordered = if (matchedWord == forward) cells else cells.reversed()
        return PlacedWord(
            word = matchedWord,
            startRow = ordered.first().row,
            startCol = ordered.first().col,
            endRow = ordered.last().row,
            endCol = ordered.last().col,
            colorIndex = colorIndex
        )
    }

    fun collapseMegaBoard(
        currentBoard: WordSearchBoard,
        poppedCells: Set<GridCell>,
        alreadyFoundWords: Set<String> = emptySet(),
        seed: Long = System.nanoTime(),
        availableTopics: List<WordCategory> = WordCategory.starterTopics,
        poppedColorIndex: Int = 0,
        expandBlastTiles: Boolean = false,
        spawnPowerTile: TileBonusKind? = null
    ): MegaCollapseResult {
        val rows = currentBoard.rows
        val cols = currentBoard.cols
        val rng = Random(seed)
        val poolTopics = availableTopics.ifEmpty { WordCategory.starterTopics }
        val allCategoryWords = if (currentBoard.category == WordCategory.ALL) {
            poolTopics.flatMap { wordsForCategory(it) }.distinct()
        } else {
            wordsForCategory(currentBoard.category)
        }
        val targetActiveWords = megaWordCountForGridSize(rows)

        val oldTiles = currentBoard.tileGrid ?: currentBoard.grid.map { rowChars ->
            rowChars.map { ch -> MegaTile(id = nextTileId.getAndIncrement(), char = ch, dropRows = 0) }
        }

        val triggeredPowers = mutableListOf<TileBonusKind>()
        val blastCenters = mutableListOf<GridCell>()
        poppedCells.forEach { cell ->
            if (cell.row in 0 until rows && cell.col in 0 until cols) {
                val kind = oldTiles[cell.row][cell.col].bonusKind
                if (kind != TileBonusKind.NONE) {
                    triggeredPowers.add(kind)
                    if (kind == TileBonusKind.BLAST) {
                        blastCenters.add(cell)
                    }
                }
            }
        }
        val effectivePoppedCells = if (expandBlastTiles && blastCenters.isNotEmpty()) {
            val expanded = poppedCells.toMutableSet()
            blastCenters.forEach { center ->
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        val nr = center.row + dr
                        val nc = center.col + dc
                        if (nr in 0 until rows && nc in 0 until cols) {
                            expanded.add(GridCell(nr, nc))
                        }
                    }
                }
            }
            expanded
        } else {
            poppedCells
        }

        val poppedTiles = mutableListOf<PoppedTileInfo>()

        // 1. Remove popped tiles and drop surviving tiles down via gravity (keeping tile IDs!)
        val matrix = Array<Array<MegaTile?>>(rows) { Array(cols) { null } }
        val emptyCountByCol = IntArray(cols)
        for (c in 0 until cols) {
            val surviving = mutableListOf<MegaTile>()
            for (r in 0 until rows) {
                val cell = GridCell(r, c)
                val oldTile = oldTiles[r][c]
                if (cell !in effectivePoppedCells) {
                    surviving.add(oldTile.copy(dropRows = 0))
                } else {
                    poppedTiles.add(
                        PoppedTileInfo(
                            tileId = oldTile.id,
                            row = r,
                            col = c,
                            char = oldTile.char,
                            colorIndex = poppedColorIndex,
                            bonusKind = oldTile.bonusKind
                        )
                    )
                }
            }
            val emptyCount = rows - surviving.size
            emptyCountByCol[c] = emptyCount
            for (i in surviving.indices) {
                matrix[emptyCount + i][c] = surviving[i]
            }
        }

        // 2. Scan which words still exist intact in the surviving tiles
        val survivingWords = scanWordsInTileMatrix(matrix, rows, cols, allCategoryWords)
        val activeWordsList = survivingWords.toMutableList()
        val activeNames = activeWordsList.map { it.word }.toMutableSet()

        // 3. Place new words into the newly emptied top slots (never mutating surviving tiles!)
        val prioritizedPool = (
            allCategoryWords.filter { it !in activeNames && it !in alreadyFoundWords }.shuffled(rng) +
                allCategoryWords.filter { it !in activeNames && it in alreadyFoundWords }.shuffled(rng)
            ).filter { it.length in 3..minOf(rows, cols) }

        val charOverlay = Array(rows) { r ->
            CharArray(cols) { c -> matrix[r][c]?.char ?: EMPTY }
        }

        for (word in prioritizedPool) {
            if (activeWordsList.size >= targetActiveWords) break
            val placed = tryPlaceWordIntoEmptySlots(
                word = word,
                charGrid = charOverlay,
                isLocked = { r, c -> matrix[r][c] != null },
                rows = rows,
                cols = cols,
                rng = rng,
                colorIndex = activeWordsList.size
            )
            if (placed != null) {
                commitWord(placed, charOverlay)
                activeWordsList.add(placed)
                activeNames.add(placed.word)
            }
        }

        // 4. Fill remaining empty top slots with new falling MegaTiles
        for (c in 0 until cols) {
            val dropDist = emptyCountByCol[c].coerceAtLeast(1)
            for (r in 0 until rows) {
                if (matrix[r][c] == null) {
                    val ch = if (charOverlay[r][c] != EMPTY) {
                        charOverlay[r][c]
                    } else {
                        WEIGHTED_ALPHABET[rng.nextInt(WEIGHTED_ALPHABET.length)]
                    }
                    matrix[r][c] = MegaTile(
                        id = nextTileId.getAndIncrement(),
                        char = ch,
                        dropRows = dropDist
                    )
                }
            }
        }

        // 5. Re-scan full board so chip list & hint coordinates stay 100% accurate
        val allFoundOnNewBoard = scanWordsInTileMatrix(matrix, rows, cols, allCategoryWords)
        if (allFoundOnNewBoard.size < 3) {
            // Automatic Candy-Crush-style Cascade Reshuffle so the player never hits a dead board
            val reshuffled = generateMegaBoard(
                category = currentBoard.category,
                gridSize = rows,
                targetWordCount = targetActiveWords,
                seed = seed xor 0x5EEDL,
                availableTopics = poolTopics
            ).copy(
                boardId = currentBoard.boardId,
                collapseGeneration = currentBoard.collapseGeneration + 1L
            )
            return MegaCollapseResult(
                board = reshuffled,
                poppedCells = effectivePoppedCells.toList(),
                poppedTiles = poppedTiles,
                triggeredPowerKinds = triggeredPowers.distinct(),
                didReshuffle = true
            )
        }

        val orderedWords = (
            allFoundOnNewBoard.filter { it.word !in alreadyFoundWords } +
                allFoundOnNewBoard.filter { it.word in alreadyFoundWords }
            ).take(targetActiveWords)
            .mapIndexed { idx, placed -> placed.copy(colorIndex = idx) }
            .sortedBy { it.word }

        injectPowerTileIfNeeded(
            matrix = matrix,
            activeWords = orderedWords,
            rows = rows,
            cols = cols,
            rng = rng,
            requestedKind = spawnPowerTile
        )

        val updatedTileGrid = matrix.map { rowArr -> rowArr.map { it!! } }
        val updatedCharGrid = updatedTileGrid.map { rowTiles -> rowTiles.map { it.char } }
        val nextBoard = currentBoard.copy(
            grid = updatedCharGrid,
            placedWords = orderedWords,
            tileGrid = updatedTileGrid,
            collapseGeneration = currentBoard.collapseGeneration + 1L
        )
        return MegaCollapseResult(
            board = nextBoard,
            poppedCells = effectivePoppedCells.toList(),
            poppedTiles = poppedTiles,
            triggeredPowerKinds = triggeredPowers.distinct(),
            didReshuffle = false
        )
    }

    fun collapseLevelBoard(
        currentBoard: WordSearchBoard,
        matchedWord: PlacedWord,
        alreadyFoundWords: List<PlacedWord>,
        seed: Long = System.nanoTime(),
        availableTopics: List<WordCategory> = WordCategory.starterTopics,
        expandBlastTiles: Boolean = false,
        spawnPowerTile: TileBonusKind? = null
    ): MegaCollapseResult {
        val rows = currentBoard.rows
        val cols = currentBoard.cols
        val rng = Random(seed)
        val matchedCells = matchedWord.cells().toSet()

        val oldTiles = currentBoard.tileGrid ?: currentBoard.grid.map { rowChars ->
            rowChars.map { ch -> MegaTile(id = nextTileId.getAndIncrement(), char = ch, dropRows = 0) }
        }
        val triggeredPowers = mutableListOf<TileBonusKind>()
        val blastCenters = mutableListOf<GridCell>()
        matchedCells.forEach { cell ->
            if (cell.row in 0 until rows && cell.col in 0 until cols) {
                val kind = oldTiles[cell.row][cell.col].bonusKind
                if (kind != TileBonusKind.NONE) {
                    triggeredPowers.add(kind)
                    if (kind == TileBonusKind.BLAST) {
                        blastCenters.add(cell)
                    }
                }
            }
        }
        val poppedCells = if (expandBlastTiles && blastCenters.isNotEmpty()) {
            val expanded = matchedCells.toMutableSet()
            blastCenters.forEach { center ->
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        val nr = center.row + dr
                        val nc = center.col + dc
                        if (nr in 0 until rows && nc in 0 until cols) {
                            expanded.add(GridCell(nr, nc))
                        }
                    }
                }
            }
            expanded
        } else {
            matchedCells
        }
        val poppedTiles = mutableListOf<PoppedTileInfo>()

        // 1. Pop matched cells and drop surviving tiles downward via gravity
        val matrix = Array<Array<MegaTile?>>(rows) { Array(cols) { null } }
        val emptyCountByCol = IntArray(cols)
        for (c in 0 until cols) {
            val surviving = mutableListOf<MegaTile>()
            for (r in 0 until rows) {
                val cell = GridCell(r, c)
                val oldTile = oldTiles[r][c]
                if (cell !in poppedCells) {
                    surviving.add(oldTile.copy(dropRows = 0))
                } else {
                    poppedTiles.add(
                        PoppedTileInfo(
                            tileId = oldTile.id,
                            row = r,
                            col = c,
                            char = oldTile.char,
                            colorIndex = matchedWord.colorIndex,
                            bonusKind = oldTile.bonusKind
                        )
                    )
                }
            }
            val emptyCount = rows - surviving.size
            emptyCountByCol[c] = emptyCount
            for (i in surviving.indices) {
                matrix[emptyCount + i][c] = surviving[i]
            }
        }

        val foundByName = alreadyFoundWords.associateBy { it.word }
        val remainingTargets = currentBoard.placedWords.filter { it.word !in foundByName }

        if (remainingTargets.isEmpty()) {
            for (c in 0 until cols) {
                val dropDist = emptyCountByCol[c].coerceAtLeast(1)
                for (r in 0 until rows) {
                    if (matrix[r][c] == null) {
                        matrix[r][c] = MegaTile(
                            id = nextTileId.getAndIncrement(),
                            char = WEIGHTED_ALPHABET[rng.nextInt(WEIGHTED_ALPHABET.length)],
                            dropRows = dropDist
                        )
                    }
                }
            }
            val updatedTileGrid = matrix.map { rowArr -> rowArr.map { it!! } }
            val updatedCharGrid = updatedTileGrid.map { rowTiles -> rowTiles.map { it.char } }
            val nextBoard = currentBoard.copy(
                grid = updatedCharGrid,
                tileGrid = updatedTileGrid,
                collapseGeneration = currentBoard.collapseGeneration + 1L
            )
            return MegaCollapseResult(
                board = nextBoard,
                poppedCells = poppedCells.toList(),
                poppedTiles = poppedTiles,
                triggeredPowerKinds = triggeredPowers.distinct(),
                didReshuffle = false
            )
        }

        // 2. Re-locate remaining target words that survived gravity intact
        val survivingWords = scanWordsInTileMatrix(
            matrix = matrix,
            rows = rows,
            cols = cols,
            candidateWords = remainingTargets.map { it.word }
        )
        val resolvedRemaining = LinkedHashMap<String, PlacedWord>()
        val protectedCells = mutableSetOf<GridCell>()
        for (placed in survivingWords) {
            val originalColor = remainingTargets.firstOrNull { it.word == placed.word }?.colorIndex ?: placed.colorIndex
            val withColor = placed.copy(colorIndex = originalColor)
            resolvedRemaining[placed.word] = withColor
            protectedCells.addAll(withColor.cells())
        }

        // 3. Repair any remaining target words that were broken by overlapping popped tiles
        val brokenTargets = remainingTargets.filter { it.word !in resolvedRemaining }
        if (brokenTargets.isNotEmpty()) {
            val charOverlay = Array(rows) { r ->
                CharArray(cols) { c -> matrix[r][c]?.char ?: EMPTY }
            }
            val poolTopics = availableTopics.ifEmpty { WordCategory.starterTopics }
            val fallbackPool = (
                if (currentBoard.category == WordCategory.ALL) {
                    poolTopics.flatMap { wordsForCategory(it) }.distinct()
                } else {
                    wordsForCategory(currentBoard.category)
                }
                ).filter { it !in foundByName && it !in resolvedRemaining && it.length in 3..minOf(rows, cols) }
                .shuffled(rng)

            for (broken in brokenTargets) {
                val placedInEmpty = tryPlaceWordIntoEmptySlots(
                    word = broken.word,
                    charGrid = charOverlay,
                    isLocked = { r, c -> matrix[r][c] != null },
                    rows = rows,
                    cols = cols,
                    rng = rng,
                    colorIndex = broken.colorIndex
                )
                val placedWord = placedInEmpty ?: tryPlaceWordAvoidingProtected(
                    word = broken.word,
                    charGrid = charOverlay,
                    protectedCells = protectedCells,
                    rows = rows,
                    cols = cols,
                    rng = rng,
                    colorIndex = broken.colorIndex
                )
                if (placedWord != null) {
                    commitWordToMatrixAndOverlay(placedWord, charOverlay, matrix, emptyCountByCol)
                    resolvedRemaining[placedWord.word] = placedWord
                    protectedCells.addAll(placedWord.cells())
                } else {
                    // Replace only if the exact word could not geometrically fit around intact targets
                    var replacementPlaced: PlacedWord? = null
                    for (candidate in fallbackPool) {
                        if (candidate in resolvedRemaining || candidate in foundByName) continue
                        val candidateFit = tryPlaceWordIntoEmptySlots(
                            word = candidate,
                            charGrid = charOverlay,
                            isLocked = { r, c -> matrix[r][c] != null },
                            rows = rows,
                            cols = cols,
                            rng = rng,
                            colorIndex = broken.colorIndex
                        ) ?: tryPlaceWordAvoidingProtected(
                            word = candidate,
                            charGrid = charOverlay,
                            protectedCells = protectedCells,
                            rows = rows,
                            cols = cols,
                            rng = rng,
                            colorIndex = broken.colorIndex
                        )
                        if (candidateFit != null) {
                            replacementPlaced = candidateFit
                            break
                        }
                    }
                    if (replacementPlaced != null) {
                        commitWordToMatrixAndOverlay(replacementPlaced, charOverlay, matrix, emptyCountByCol)
                        resolvedRemaining[replacementPlaced.word] = replacementPlaced
                        protectedCells.addAll(replacementPlaced.cells())
                    }
                }
            }
        }

        // 4. Fill any remaining empty top slots with falling MegaTiles
        for (c in 0 until cols) {
            val dropDist = emptyCountByCol[c].coerceAtLeast(1)
            for (r in 0 until rows) {
                if (matrix[r][c] == null) {
                    matrix[r][c] = MegaTile(
                        id = nextTileId.getAndIncrement(),
                        char = WEIGHTED_ALPHABET[rng.nextInt(WEIGHTED_ALPHABET.length)],
                        dropRows = dropDist
                    )
                }
            }
        }

        val unfoundRemaining = resolvedRemaining.values.toList()
        injectPowerTileIfNeeded(
            matrix = matrix,
            activeWords = unfoundRemaining,
            rows = rows,
            cols = cols,
            rng = rng,
            requestedKind = spawnPowerTile
        )

        val updatedTileGrid = matrix.map { rowArr -> rowArr.map { it!! } }
        val updatedCharGrid = updatedTileGrid.map { rowTiles -> rowTiles.map { it.char } }
        val finalPlacedWords = (alreadyFoundWords + unfoundRemaining).sortedBy { it.word }
        val nextBoard = currentBoard.copy(
            grid = updatedCharGrid,
            placedWords = finalPlacedWords,
            tileGrid = updatedTileGrid,
            collapseGeneration = currentBoard.collapseGeneration + 1L
        )
        return MegaCollapseResult(
            board = nextBoard,
            poppedCells = poppedCells.toList(),
            poppedTiles = poppedTiles,
            triggeredPowerKinds = triggeredPowers.distinct(),
            didReshuffle = false
        )
    }

    fun remixBoard(
        currentBoard: WordSearchBoard,
        alreadyFoundWords: List<PlacedWord> = emptyList(),
        isMegaMode: Boolean = false,
        seed: Long = System.nanoTime(),
        availableTopics: List<WordCategory> = WordCategory.starterTopics
    ): WordSearchBoard {
        val rng = Random(seed)
        val rows = currentBoard.rows
        val cols = currentBoard.cols
        val poolTopics = availableTopics.ifEmpty { WordCategory.starterTopics }
        if (isMegaMode) {
            return generateMegaBoard(
                category = currentBoard.category,
                gridSize = rows,
                targetWordCount = megaWordCountForGridSize(rows),
                seed = seed,
                availableTopics = poolTopics
            ).copy(
                boardId = currentBoard.boardId,
                collapseGeneration = currentBoard.collapseGeneration + 1L
            )
        }

        val foundByName = alreadyFoundWords.associateBy { it.word }
        val remainingTargets = currentBoard.placedWords.filter { it.word !in foundByName }
        val grid = Array(rows) { CharArray(cols) { EMPTY } }
        val rePlaced = mutableListOf<PlacedWord>()
        for (target in remainingTargets.shuffled(rng)) {
            val placed = tryPlaceWord(target.word, grid, rows, cols, rng, target.colorIndex)
            if (placed != null) {
                rePlaced.add(placed)
            }
        }
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (grid[r][c] == EMPTY) {
                    grid[r][c] = WEIGHTED_ALPHABET[rng.nextInt(WEIGHTED_ALPHABET.length)]
                }
            }
        }
        val powerMap = assignInitialPowerTiles(rePlaced, rows, cols, rng)
        val charGrid = grid.map { it.toList() }
        val tileGrid = charGrid.mapIndexed { r, rowChars ->
            rowChars.mapIndexed { c, ch ->
                MegaTile(
                    id = nextTileId.getAndIncrement(),
                    char = ch,
                    dropRows = rows,
                    bonusKind = powerMap[GridCell(r, c)] ?: TileBonusKind.NONE
                )
            }
        }
        return currentBoard.copy(
            grid = charGrid,
            placedWords = (alreadyFoundWords + rePlaced).sortedBy { it.word },
            tileGrid = tileGrid,
            collapseGeneration = currentBoard.collapseGeneration + 1L
        )
    }

    private fun injectPowerTileIfNeeded(
        matrix: Array<Array<MegaTile?>>,
        activeWords: List<PlacedWord>,
        rows: Int,
        cols: Int,
        rng: Random,
        requestedKind: TileBonusKind?
    ) {
        if (activeWords.isEmpty()) return
        var existingPowerCount = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if ((matrix[r][c]?.bonusKind ?: TileBonusKind.NONE) != TileBonusKind.NONE) {
                    existingPowerCount++
                }
            }
        }
        val chosenKind = requestedKind ?: if (existingPowerCount < 2 && rng.nextInt(100) < 60) {
            val choices = listOf(TileBonusKind.GOLD_2X, TileBonusKind.TIME_PLUS, TileBonusKind.BLAST)
            choices[rng.nextInt(choices.size)]
        } else {
            null
        }
        if (chosenKind == null) return

        val candidateCells = activeWords
            .shuffled(rng)
            .flatMap { pw ->
                val cells = pw.cells()
                if (cells.size >= 3) listOf(cells[cells.size / 2]) + cells else cells
            }
            .distinct()
        val targetCell = candidateCells.firstOrNull { cell ->
            matrix[cell.row][cell.col]?.bonusKind == TileBonusKind.NONE
        } ?: return
        val tile = matrix[targetCell.row][targetCell.col] ?: return
        matrix[targetCell.row][targetCell.col] = tile.copy(bonusKind = chosenKind)
    }

    private fun assignInitialPowerTiles(
        placedWords: List<PlacedWord>,
        rows: Int,
        cols: Int,
        rng: Random
    ): Map<GridCell, TileBonusKind> {
        if (placedWords.isEmpty()) return emptyMap()
        val desiredKinds = listOf(
            TileBonusKind.GOLD_2X,
            TileBonusKind.BLAST,
            TileBonusKind.TIME_PLUS
        )
        val result = LinkedHashMap<GridCell, TileBonusKind>()
        val shuffledWords = placedWords.shuffled(rng)
        var kindIdx = 0
        for (pw in shuffledWords) {
            if (kindIdx >= desiredKinds.size) break
            val cells = pw.cells().filter { it.row in 0 until rows && it.col in 0 until cols }
            val midCell = cells.getOrNull(cells.size / 2) ?: continue
            if (midCell !in result) {
                result[midCell] = desiredKinds[kindIdx]
                kindIdx++
            }
        }
        return result
    }

    private fun tryPlaceWordAvoidingProtected(
        word: String,
        charGrid: Array<CharArray>,
        protectedCells: Set<GridCell>,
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
                var emptyOrMatchCount = 0
                for (i in word.indices) {
                    val rr = startR + dr * i
                    val cc = startC + dc * i
                    val existing = charGrid[rr][cc]
                    val cell = GridCell(rr, cc)
                    if (cell in protectedCells && existing != word[i]) {
                        valid = false
                        break
                    }
                    if (existing == EMPTY || existing == word[i]) {
                        emptyOrMatchCount++
                    }
                }
                if (valid) {
                    val candidate = PlacedWord(word, startR, startC, endR, endC, colorIndex)
                    if (emptyOrMatchCount == word.length) {
                        return candidate
                    }
                    if (fallback == null) {
                        fallback = candidate
                    }
                }
            }
        }
        return fallback
    }

    private fun commitWordToMatrixAndOverlay(
        placed: PlacedWord,
        charOverlay: Array<CharArray>,
        matrix: Array<Array<MegaTile?>>,
        emptyCountByCol: IntArray
    ) {
        val dr = placed.endRow.compareTo(placed.startRow)
        val dc = placed.endCol.compareTo(placed.startCol)
        for (i in placed.word.indices) {
            val rr = placed.startRow + dr * i
            val cc = placed.startCol + dc * i
            val ch = placed.word[i]
            charOverlay[rr][cc] = ch
            val existingTile = matrix[rr][cc]
            if (existingTile == null) {
                matrix[rr][cc] = MegaTile(
                    id = nextTileId.getAndIncrement(),
                    char = ch,
                    dropRows = emptyCountByCol[cc].coerceAtLeast(1)
                )
            } else if (existingTile.char != ch) {
                matrix[rr][cc] = MegaTile(
                    id = nextTileId.getAndIncrement(),
                    char = ch,
                    dropRows = 1
                )
            }
        }
    }

    private fun tryPlaceWordIntoEmptySlots(
        word: String,
        charGrid: Array<CharArray>,
        isLocked: (Int, Int) -> Boolean,
        rows: Int,
        cols: Int,
        rng: Random,
        colorIndex: Int
    ): PlacedWord? {
        val dirs = DIRECTIONS.shuffled(rng)
        val positions = buildList {
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if (!isLocked(r, c) || charGrid[r][c] == word[0]) {
                        add(r to c)
                    }
                }
            }
        }.shuffled(rng)

        for ((dr, dc) in dirs) {
            for ((startR, startC) in positions) {
                val endR = startR + dr * (word.length - 1)
                val endC = startC + dc * (word.length - 1)
                if (endR !in 0 until rows || endC !in 0 until cols) continue

                var valid = true
                var usesEmptySlot = false
                for (i in word.indices) {
                    val rr = startR + dr * i
                    val cc = startC + dc * i
                    val existing = charGrid[rr][cc]
                    if (existing != EMPTY && existing != word[i]) {
                        valid = false
                        break
                    }
                    if (!isLocked(rr, cc) && existing == EMPTY) {
                        usesEmptySlot = true
                    }
                }
                if (valid && usesEmptySlot) {
                    return PlacedWord(word, startR, startC, endR, endC, colorIndex)
                }
            }
        }
        return null
    }

    private fun scanWordsInTileMatrix(
        matrix: Array<Array<MegaTile?>>,
        rows: Int,
        cols: Int,
        candidateWords: List<String>
    ): List<PlacedWord> {
        val wordSet = candidateWords
            .map { it.trim().uppercase(Locale.US) }
            .filter { it.length in 3..minOf(rows, cols) }
            .toSet()
        if (wordSet.isEmpty()) return emptyList()
        val maxLen = wordSet.maxOf { it.length }
        val found = LinkedHashMap<String, PlacedWord>()

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (matrix[r][c] == null) continue
                for ((dr, dc) in DIRECTIONS) {
                    val sb = StringBuilder()
                    for (step in 0 until maxLen) {
                        val nr = r + dr * step
                        val nc = c + dc * step
                        if (nr !in 0 until rows || nc !in 0 until cols) break
                        val tile = matrix[nr][nc] ?: break
                        sb.append(tile.char)
                        if (step >= 2) {
                            val candidate = sb.toString()
                            if (candidate in wordSet && candidate !in found) {
                                found[candidate] = PlacedWord(
                                    word = candidate,
                                    startRow = r,
                                    startCol = c,
                                    endRow = nr,
                                    endCol = nc,
                                    colorIndex = found.size
                                )
                            }
                        }
                    }
                }
            }
        }
        return found.values.toList()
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

        val sortedPlaced = placedWords.sortedBy { it.word }
        val powerMap = assignInitialPowerTiles(sortedPlaced, rows, cols, rng)
        val charGrid = grid.map { row -> row.toList() }
        val tileGrid = charGrid.mapIndexed { r, rowChars ->
            rowChars.mapIndexed { c, ch ->
                MegaTile(
                    id = nextTileId.getAndIncrement(),
                    char = ch,
                    dropRows = rows,
                    bonusKind = powerMap[GridCell(r, c)] ?: TileBonusKind.NONE
                )
            }
        }
        return WordSearchBoard(
            boardId = UUID.randomUUID().toString(),
            themeName = themeName,
            category = category,
            rows = rows,
            cols = cols,
            grid = charGrid,
            placedWords = sortedPlaced,
            challengeDate = challengeDate,
            tileGrid = tileGrid,
            collapseGeneration = 1L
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
