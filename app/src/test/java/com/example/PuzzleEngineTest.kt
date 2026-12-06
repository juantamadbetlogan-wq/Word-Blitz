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
    fun wordCategoriesIncludeAnimalsGeographyAndMore() {
        assertTrue(WordCategory.selectableTopics.contains(WordCategory.ANIMALS))
        assertTrue(WordCategory.selectableTopics.contains(WordCategory.GEOGRAPHY))
        assertTrue(WordCategory.selectableTopics.size >= 7)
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
