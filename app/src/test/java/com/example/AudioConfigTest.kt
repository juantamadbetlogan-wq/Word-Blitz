package com.example

import com.example.model.GameMode
import com.example.util.MusicTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AudioConfigTest {
    @Test
    fun everyGameModeHasDistinctBackgroundMusicTrackFromHomeAndEachOther() {
        val mappedTracks = GameMode.entries.map { mode -> MusicTrack.forGameMode(mode) }

        // Every game mode should map to a unique track distinct from the home menu chill track
        assertEquals(GameMode.entries.size, mappedTracks.toSet().size)
        mappedTracks.forEach { track ->
            assertNotEquals(MusicTrack.HOME_CHILL, track)
        }
    }
}
