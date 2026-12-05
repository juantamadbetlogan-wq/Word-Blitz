package com.example

import com.example.model.GameMode
import com.example.model.GridCell
import com.example.model.PlacedWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleEngineTest {
    @Test
    fun gameModesIncludeUnderOneMinuteTwoMinFiveMinAndDaily() {
        assertTrue(GameMode.TIME_KILLER_45S.durationSeconds < 60)
        assertEquals(120, GameMode.TIME_KILLER_2M.durationSeconds)
        assertEquals(300, GameMode.TIME_KILLER_5M.durationSeconds)
        assertEquals("DAILY_CHALLENGE", GameMode.DAILY_CHALLENGE.id)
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
