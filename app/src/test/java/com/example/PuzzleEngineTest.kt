package com.example

import com.example.model.GameMode
import com.example.model.GridCell
import com.example.model.PlacedWord
import com.example.model.WordCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleEngineTest {
    @Test
    fun gameModesIncludeUnderOneMinuteTwoMinFiveMinSoloAndDaily() {
        assertTrue(GameMode.TIME_KILLER_45S.durationSeconds < 60)
        assertEquals(120, GameMode.TIME_KILLER_2M.durationSeconds)
        assertEquals(300, GameMode.TIME_KILLER_5M.durationSeconds)
        assertEquals(0, GameMode.SOLO_CATEGORY.durationSeconds)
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
}
