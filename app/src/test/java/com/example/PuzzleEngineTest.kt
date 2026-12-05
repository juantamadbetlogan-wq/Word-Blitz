package com.example

import com.example.model.GameMode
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
}
