package com.example

import com.example.engine.PuzzleEngine
import com.example.model.GameMode
import com.example.model.GridCell
import com.example.model.MEGA_MAX_DURATION_MINUTES
import com.example.model.MEGA_MAX_DURATION_SECONDS
import com.example.model.MEGA_MIN_DURATION_MINUTES
import com.example.model.MEGA_MIN_DURATION_SECONDS
import com.example.model.MegaCategoryRecord
import com.example.model.PlacedWord
import com.example.model.TileBonusKind
import com.example.model.WordCategory
import com.example.model.formatMegaDurationShort
import com.example.model.formatMegaDurationWords
import com.example.model.megaGridSpecForDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleEngineTest {
    @Test
    fun gameModesIncludeUnderOneMinuteTwoMinFiveMinSoloMegaAndDaily() {
        assertTrue(GameMode.TIME_KILLER_45S.durationSeconds < 60)
        assertEquals(120, GameMode.TIME_KILLER_2M.durationSeconds)
        assertEquals(300, GameMode.TIME_KILLER_5M.durationSeconds)
        assertEquals(0, GameMode.SOLO_CATEGORY.durationSeconds)
        assertEquals(120, GameMode.MEGA_GRID.durationSeconds)
        assertEquals("MEGA_GRID", GameMode.MEGA_GRID.id)
        assertEquals("DAILY_CHALLENGE", GameMode.DAILY_CHALLENGE.id)
    }

    @Test
    fun wordCategoriesIncludeAnimalsGeographyAndAcademicSubjects() {
        assertTrue(WordCategory.selectableTopics.contains(WordCategory.ANIMALS))
        assertTrue(WordCategory.selectableTopics.contains(WordCategory.GEOGRAPHY))
        assertTrue(WordCategory.selectableTopics.contains(WordCategory.SCIENCE))
        assertTrue(WordCategory.selectableTopics.contains(WordCategory.BIOLOGY))
        assertTrue(WordCategory.selectableTopics.contains(WordCategory.CHEMISTRY))
        assertTrue(WordCategory.selectableTopics.contains(WordCategory.MATH))
        assertTrue(WordCategory.selectableTopics.contains(WordCategory.POLITICS))
        assertTrue(WordCategory.selectableTopics.contains(WordCategory.HISTORY))
        assertTrue(WordCategory.selectableTopics.size >= 12)
    }

    @Test
    fun challengeTasksUnlockCategoriesAt3_5_8MilestonesOrCoins() {
        assertTrue(WordCategory.ANIMALS.isUnlocked(challengesCount = 0, unlockedCategoryIds = emptySet()))
        assertTrue(!WordCategory.SCIENCE.isUnlocked(challengesCount = 2, unlockedCategoryIds = emptySet()))
        assertTrue(WordCategory.SCIENCE.isUnlocked(challengesCount = 3, unlockedCategoryIds = emptySet()))
        assertTrue(WordCategory.BIOLOGY.isUnlocked(challengesCount = 3, unlockedCategoryIds = emptySet()))
        assertTrue(!WordCategory.CHEMISTRY.isUnlocked(challengesCount = 4, unlockedCategoryIds = emptySet()))
        assertTrue(WordCategory.CHEMISTRY.isUnlocked(challengesCount = 5, unlockedCategoryIds = emptySet()))
        assertTrue(WordCategory.MATH.isUnlocked(challengesCount = 5, unlockedCategoryIds = emptySet()))
        assertTrue(!WordCategory.POLITICS.isUnlocked(challengesCount = 7, unlockedCategoryIds = emptySet()))
        assertTrue(WordCategory.POLITICS.isUnlocked(challengesCount = 8, unlockedCategoryIds = emptySet()))
        assertTrue(WordCategory.HISTORY.isUnlocked(challengesCount = 8, unlockedCategoryIds = emptySet()))
        assertTrue(WordCategory.HISTORY.isUnlocked(challengesCount = 0, unlockedCategoryIds = setOf("HISTORY")))
    }

    @Test
    fun placedWordCellsCoversExactDiagonalPath() {
        val placed = PlacedWord("WORD", 0, 0, 3, 3, 0)
        assertEquals(
            listOf(GridCell(0, 0), GridCell(1, 1), GridCell(2, 2), GridCell(3, 3)),
            placed.cells()
        )
    }

    @Test
    fun megaGridGeneratesDynamicSizesFrom8x8To12x12WithMinuteOnlyFormatting() {
        assertEquals(1, MEGA_MIN_DURATION_MINUTES)
        assertEquals(4, MEGA_MAX_DURATION_MINUTES)
        assertEquals(60, MEGA_MIN_DURATION_SECONDS)
        assertEquals(240, MEGA_MAX_DURATION_SECONDS)

        assertEquals("1 minute", formatMegaDurationWords(60))
        assertEquals("2 minutes", formatMegaDurationWords(120))
        assertEquals("3 minutes", formatMegaDurationWords(180))
        assertEquals("4 minutes", formatMegaDurationWords(240))
        assertEquals("1m", formatMegaDurationShort(60))
        assertEquals("2m", formatMegaDurationShort(120))
        assertEquals("3m", formatMegaDurationShort(180))
        assertEquals("4m", formatMegaDurationShort(240))

        val spec40 = megaGridSpecForDuration(40)
        val spec1m = megaGridSpecForDuration(60)
        val spec2m = megaGridSpecForDuration(120)
        val spec3m = megaGridSpecForDuration(180)
        val spec4m = megaGridSpecForDuration(240)
        assertEquals(8, spec40.gridSize)
        assertEquals(8, spec1m.gridSize)
        assertEquals(10, spec2m.gridSize)
        assertEquals(11, spec3m.gridSize)
        assertEquals(12, spec4m.gridSize)
        assertTrue(spec1m.gridSize < spec2m.gridSize && spec2m.gridSize < spec3m.gridSize && spec3m.gridSize < spec4m.gridSize)

        val engine = PuzzleEngine()
        val board8 = engine.generateMegaBoard(
            category = WordCategory.SCIENCE,
            gridSize = spec1m.gridSize,
            targetWordCount = spec1m.targetWordCount,
            seed = 42L
        )
        assertEquals(8, board8.rows)
        assertEquals(8, board8.cols)
        assertTrue(board8.placedWords.size >= 10)

        val board10 = engine.generateMegaBoard(
            category = WordCategory.SCIENCE,
            gridSize = spec2m.gridSize,
            targetWordCount = spec2m.targetWordCount,
            seed = 42L
        )
        assertEquals(10, board10.rows)
        assertEquals(10, board10.cols)
        assertTrue(board10.placedWords.size >= 14)

        val board12 = engine.generateMegaBoard(
            category = WordCategory.ALL,
            gridSize = spec4m.gridSize,
            targetWordCount = spec4m.targetWordCount,
            seed = 99L,
            availableTopics = WordCategory.selectableTopics
        )
        assertEquals(12, board12.rows)
        assertEquals(12, board12.cols)
        assertTrue(board12.grid.all { it.size == 12 })
        assertTrue(board12.placedWords.size >= 24)

        val record = MegaCategoryRecord(
            categoryId = WordCategory.SCIENCE.id,
            holderUid = "u1",
            holderName = "Alice",
            wordsFound = 24L,
            score = 1850L,
            durationSeconds = 180L
        )
        assertEquals(WordCategory.SCIENCE, record.parsedCategory)
        assertEquals(180L, record.durationSeconds)
    }

    @Test
    fun megaGridTileCollapsePreservesSurvivingIdsAndSpawnsNewTopTiles() {
        val engine = PuzzleEngine()
        val initial = engine.generateMegaBoard(
            category = WordCategory.SCIENCE,
            gridSize = 8,
            targetWordCount = 12,
            seed = 1234L
        )
        val initialTiles = initial.tileGrid
        assertNotNull(initialTiles)
        initialTiles!!
        assertEquals(1L, initial.collapseGeneration)
        assertEquals(8, initialTiles.size)
        assertTrue(initialTiles.all { row -> row.size == 8 && row.all { it.dropRows == 8 } })
        val allInitialIds = initialTiles.flatten().map { it.id }.toSet()
        assertEquals(64, allInitialIds.size)

        // Ensure tile chars match grid chars
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                assertEquals(initial.grid[r][c], initialTiles[r][c].char)
            }
        }

        val targetWord = initial.placedWords.first()
        val poppedCells = targetWord.cells().toSet()
        val poppedIds = poppedCells.map { initialTiles[it.row][it.col].id }.toSet()

        val result = engine.collapseMegaBoard(
            currentBoard = initial,
            poppedCells = poppedCells,
            alreadyFoundWords = setOf(targetWord.word),
            seed = 5678L
        )
        val next = result.board
        val nextTiles = next.tileGrid
        assertNotNull(nextTiles)
        nextTiles!!
        assertEquals(2L, next.collapseGeneration)
        assertEquals(poppedCells.size, result.poppedCells.size)

        val allNextIds = nextTiles.flatten().map { it.id }.toSet()
        assertEquals(64, allNextIds.size)

        if (!result.didReshuffle) {
            // None of the popped tile IDs should remain
            assertTrue(poppedIds.none { it in allNextIds })

            // Verify per-column gravity: surviving tiles keep their IDs and shift down cleanly,
            // and empty slots at the top receive fresh tile IDs with dropRows == emptyCount.
            for (c in 0 until 8) {
                val expectedSurviving = (0 until 8)
                    .filter { r -> GridCell(r, c) !in poppedCells }
                    .map { r -> initialTiles[r][c] }
                val emptyCount = 8 - expectedSurviving.size
                for (r in 0 until emptyCount) {
                    val spawned = nextTiles[r][c]
                    assertTrue(spawned.id !in allInitialIds)
                    assertEquals(emptyCount.coerceAtLeast(1), spawned.dropRows)
                }
                for (i in expectedSurviving.indices) {
                    val landed = nextTiles[emptyCount + i][c]
                    assertEquals(expectedSurviving[i].id, landed.id)
                    assertEquals(expectedSurviving[i].char, landed.char)
                    assertEquals(0, landed.dropRows)
                }
            }
        }

        // Verify next.grid stays synced with tileGrid and all placedWords match actual board letters
        assertTrue(next.placedWords.size >= 3)
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                assertEquals(next.grid[r][c], nextTiles[r][c].char)
            }
        }
        for (pw in next.placedWords) {
            val spelled = pw.cells().map { cell -> next.grid[cell.row][cell.col] }.joinToString("")
            assertEquals(pw.word, spelled)
        }
    }

    @Test
    fun megaGridBonusWordMatchAcceptsForwardAndReverseCategoryWordsOnly() {
        val engine = PuzzleEngine()
        val cells = listOf(
            GridCell(1, 1),
            GridCell(1, 2),
            GridCell(1, 3),
            GridCell(1, 4)
        )

        val forwardMatch = engine.findBonusWordMatch(
            forward = "ATOM",
            reverse = "MOTA",
            cells = cells,
            category = WordCategory.SCIENCE
        )
        assertNotNull(forwardMatch)
        assertEquals("ATOM", forwardMatch!!.word)
        assertEquals(1, forwardMatch.startRow)
        assertEquals(1, forwardMatch.startCol)
        assertEquals(1, forwardMatch.endRow)
        assertEquals(4, forwardMatch.endCol)

        val reverseMatch = engine.findBonusWordMatch(
            forward = "MOTA",
            reverse = "ATOM",
            cells = cells,
            category = WordCategory.SCIENCE
        )
        assertNotNull(reverseMatch)
        assertEquals("ATOM", reverseMatch!!.word)
        assertEquals(1, reverseMatch.startRow)
        assertEquals(4, reverseMatch.startCol)
        assertEquals(1, reverseMatch.endRow)
        assertEquals(1, reverseMatch.endCol)

        val invalidMatch = engine.findBonusWordMatch(
            forward = "ZZZZ",
            reverse = "ZZZZ",
            cells = cells,
            category = WordCategory.SCIENCE
        )
        assertNull(invalidMatch)
    }

    @Test
    fun allGameModesInitializeTileGridAndCollapseAcrossSequentialMatches() {
        val engine = PuzzleEngine()
        val boards = listOf(
            engine.generateTimeKillerBoard(gridSize = 8, wordCount = 6, category = WordCategory.ANIMALS, seed = 11L),
            engine.generateTimeKillerBoard(gridSize = 9, wordCount = 8, category = WordCategory.GEOGRAPHY, seed = 22L),
            engine.generateTimeKillerBoard(gridSize = 10, wordCount = 10, category = WordCategory.SPACE, seed = 33L),
            engine.generateSoloBoard(category = WordCategory.FOOD, levelNumber = 1, seed = 44L),
            engine.generateDailyBoard(dateString = "2026-12-08"),
            engine.generateChallengeBoard(
                mode = GameMode.TIME_KILLER_45S,
                category = WordCategory.SPORTS,
                boardSeed = 55L,
                boardIndex = 0
            )
        )

        boards.forEach { board ->
            val tiles = board.tileGrid
            assertNotNull(tiles)
            tiles!!
            assertEquals(1L, board.collapseGeneration)
            assertEquals(board.rows, tiles.size)
            assertTrue(tiles.all { row -> row.size == board.cols && row.all { it.dropRows == board.rows } })
            val uniqueIds = tiles.flatten().map { it.id }.toSet()
            assertEquals(board.rows * board.cols, uniqueIds.size)
        }

        // Simulate clearing an entire 8x8 Time Killer board word by word using collapseLevelBoard
        var currentBoard = boards.first()
        val initialTargetCount = currentBoard.placedWords.size
        val foundSoFar = mutableListOf<PlacedWord>()

        for (step in 0 until initialTargetCount) {
            val foundNames = foundSoFar.map { it.word }.toSet()
            val nextTarget = currentBoard.placedWords.first { it.word !in foundNames }
            val preCollapseTiles = currentBoard.tileGrid!!
            foundSoFar.add(nextTarget)

            val collapseResult = engine.collapseLevelBoard(
                currentBoard = currentBoard,
                matchedWord = nextTarget,
                alreadyFoundWords = foundSoFar.toList(),
                seed = 700L + step
            )

            assertEquals(nextTarget.cells().size, collapseResult.poppedCells.size)
            assertEquals(nextTarget.cells().size, collapseResult.poppedTiles.size)
            collapseResult.poppedTiles.forEach { popped ->
                assertEquals(preCollapseTiles[popped.row][popped.col].id, popped.tileId)
                assertEquals(preCollapseTiles[popped.row][popped.col].char, popped.char)
                assertEquals(nextTarget.colorIndex, popped.colorIndex)
            }

            currentBoard = collapseResult.board
            assertEquals(step + 2L, currentBoard.collapseGeneration)
            assertEquals(initialTargetCount, currentBoard.placedWords.size)

            val nextTiles = currentBoard.tileGrid!!
            assertEquals(currentBoard.rows * currentBoard.cols, nextTiles.flatten().map { it.id }.toSet().size)
            for (r in 0 until currentBoard.rows) {
                for (c in 0 until currentBoard.cols) {
                    assertEquals(currentBoard.grid[r][c], nextTiles[r][c].char)
                }
            }

            // Every unfound word remaining in placedWords must spell out accurately at its updated coordinates
            val updatedFoundNames = foundSoFar.map { it.word }.toSet()
            currentBoard.placedWords
                .filter { it.word !in updatedFoundNames }
                .forEach { unfound ->
                    val spelled = unfound.cells().map { cell -> currentBoard.grid[cell.row][cell.col] }.joinToString("")
                    assertEquals(unfound.word, spelled)
                }
        }
    }

    @Test
    fun initialBoardsPlacePowerTilesOnPlayableWordCells() {
        val engine = PuzzleEngine()
        val boards = listOf(
            engine.generateMegaBoard(WordCategory.SCIENCE, gridSize = 10, targetWordCount = 14, seed = 101L),
            engine.generateTimeKillerBoard(gridSize = 8, wordCount = 6, category = WordCategory.ANIMALS, seed = 202L),
            engine.generateSoloBoard(category = WordCategory.BIOLOGY, levelNumber = 1, seed = 303L)
        )

        boards.forEach { board ->
            val tiles = board.tileGrid!!
            val allWordCells = board.placedWords.flatMap { it.cells() }.toSet()
            val powerCells = buildList {
                for (r in 0 until board.rows) {
                    for (c in 0 until board.cols) {
                        val kind = tiles[r][c].bonusKind
                        if (kind != TileBonusKind.NONE) {
                            add(GridCell(r, c) to kind)
                        }
                    }
                }
            }
            assertTrue("Expected at least 3 power tiles on initial board", powerCells.size >= 3)
            val kinds = powerCells.map { it.second }.toSet()
            assertTrue(TileBonusKind.GOLD_2X in kinds)
            assertTrue(TileBonusKind.TIME_PLUS in kinds)
            assertTrue(TileBonusKind.BLAST in kinds)
            assertTrue(powerCells.all { (cell, _) -> cell in allWordCells })
        }
    }

    @Test
    fun blastPowerTileExpandsTo3x3ExplosionInMegaAndLevelCollapse() {
        val engine = PuzzleEngine()
        val megaBoard = engine.generateMegaBoard(WordCategory.SCIENCE, gridSize = 9, targetWordCount = 12, seed = 88L)
        val megaWord = megaBoard.placedWords.first { word ->
            word.cells().any { it.row in 1 until 8 && it.col in 1 until 8 }
        }
        val megaCenter = megaWord.cells().first { it.row in 1 until 8 && it.col in 1 until 8 }
        val megaTilesWithBlast = megaBoard.tileGrid!!.mapIndexed { r, row ->
            row.mapIndexed { c, tile ->
                if (r == megaCenter.row && c == megaCenter.col) {
                    tile.copy(bonusKind = TileBonusKind.BLAST)
                } else {
                    tile
                }
            }
        }
        val boostedMegaBoard = megaBoard.copy(tileGrid = megaTilesWithBlast)
        val megaCollapse = engine.collapseMegaBoard(
            currentBoard = boostedMegaBoard,
            poppedCells = megaWord.cells().toSet(),
            alreadyFoundWords = setOf(megaWord.word),
            seed = 99L,
            expandBlastTiles = true,
            spawnPowerTile = TileBonusKind.GOLD_2X
        )

        assertTrue(TileBonusKind.BLAST in megaCollapse.triggeredPowerKinds)
        assertTrue(megaCollapse.poppedCells.size > megaWord.cells().size)
        for (dr in -1..1) {
            for (dc in -1..1) {
                assertTrue(GridCell(megaCenter.row + dr, megaCenter.col + dc) in megaCollapse.poppedCells)
            }
        }
        assertTrue(
            megaCollapse.board.tileGrid!!.flatten().any { it.bonusKind != TileBonusKind.NONE }
        )

        val levelBoard = engine.generateTimeKillerBoard(gridSize = 8, wordCount = 6, category = WordCategory.ANIMALS, seed = 77L)
        val levelWord = levelBoard.placedWords.first { word ->
            word.cells().any { it.row in 1 until 7 && it.col in 1 until 7 }
        }
        val levelCenter = levelWord.cells().first { it.row in 1 until 7 && it.col in 1 until 7 }
        val levelTilesWithBlast = levelBoard.tileGrid!!.mapIndexed { r, row ->
            row.mapIndexed { c, tile ->
                if (r == levelCenter.row && c == levelCenter.col) {
                    tile.copy(bonusKind = TileBonusKind.BLAST)
                } else {
                    tile
                }
            }
        }
        val boostedLevelBoard = levelBoard.copy(tileGrid = levelTilesWithBlast)
        val levelCollapse = engine.collapseLevelBoard(
            currentBoard = boostedLevelBoard,
            matchedWord = levelWord,
            alreadyFoundWords = listOf(levelWord),
            seed = 88L,
            expandBlastTiles = true,
            spawnPowerTile = TileBonusKind.TIME_PLUS
        )

        assertTrue(TileBonusKind.BLAST in levelCollapse.triggeredPowerKinds)
        assertTrue(levelCollapse.poppedCells.size > levelWord.cells().size)
        for (dr in -1..1) {
            for (dc in -1..1) {
                assertTrue(GridCell(levelCenter.row + dr, levelCenter.col + dc) in levelCollapse.poppedCells)
            }
        }
    }

    @Test
    fun remixBoardPreservesFoundWordsAndValidRemainingWordCoordinates() {
        val engine = PuzzleEngine()
        val initial = engine.generateTimeKillerBoard(
            gridSize = 9,
            wordCount = 7,
            category = WordCategory.GEOGRAPHY,
            seed = 404L
        )
        val found = initial.placedWords.take(2)
        val foundNames = found.map { it.word }.toSet()

        val remixed = engine.remixBoard(
            currentBoard = initial,
            alreadyFoundWords = found,
            isMegaMode = false,
            seed = 505L
        )

        assertEquals(initial.boardId, remixed.boardId)
        assertEquals(initial.collapseGeneration + 1L, remixed.collapseGeneration)
        assertEquals(initial.placedWords.size, remixed.placedWords.size)
        assertTrue(foundNames.all { name -> remixed.placedWords.any { it.word == name } })

        val remixedTiles = remixed.tileGrid!!
        assertEquals(remixed.rows * remixed.cols, remixedTiles.flatten().map { it.id }.toSet().size)
        assertTrue(remixedTiles.flatten().any { it.bonusKind != TileBonusKind.NONE })

        remixed.placedWords
            .filter { it.word !in foundNames }
            .forEach { unfound ->
                val spelled = unfound.cells().map { c -> remixed.grid[c.row][c.col] }.joinToString("")
                assertEquals(unfound.word, spelled)
            }
    }
}


