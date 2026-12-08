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
import com.example.model.WordCategory
import com.example.model.formatMegaDurationShort
import com.example.model.formatMegaDurationWords
import com.example.model.megaGridSpecForDuration
import org.junit.Assert.assertEquals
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
}


