package com.maxrave.simpmusic.dj

import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.searchResult.songs.Album
import com.maxrave.domain.data.model.searchResult.songs.Artist
import kotlin.test.*

class DjPresentationTest {
    @Test fun speaksAfterFiveOrSevenTransitionsWithoutCountingStateRefreshes() {
        listOf(5, 7).forEach { interval ->
            val cadence = DjCadence()
            repeat(interval) { index ->
                assertFalse(cadence.transition("$index", interval))
                assertFalse(cadence.transition("$index", interval))
            }
            assertTrue(cadence.transition("next", interval))
            assertFalse(cadence.transition("next", interval))
            cadence.reset()
            assertFalse(cadence.transition("new-session", interval))
        }
    }

    @Test fun introducesTheActualTrackAndItsKnownMetadata() {
        val text = djPresentation(DjEntry(track().copy(album = Album("album", "Un álbum"), year = "2023"), true), "Mi favorita")
        assertTrue(text.contains("Mi favorita"))
        assertTrue(text.contains("Mi canción, de Mi artista"))
        assertTrue(text.contains("Un álbum"))
        assertTrue(text.contains("2023"))
        assertFalse(text.contains("disyéi"))
    }

    @Test fun omitsUnavailableFactsAndDoesNotClaimUnknownListeningHistory() {
        val text = djPresentation(DjEntry(track().copy(durationSeconds = null), true), null)
        assertFalse(text.contains("álbum"))
        assertFalse(text.contains("minutos"))
        assertFalse(text.contains("escuchado"))
    }

    @Test fun writesAValidPcmHeader() {
        val bytes = djWave(floatArrayOf(0f, 1f, -1f), 24000)
        assertEquals(50, bytes.size)
        assertEquals("RIFF", bytes.take(4).map { it.toInt().toChar() }.joinToString(""))
        assertEquals(6, bytes[40].toInt())
    }

    @Test fun pronouncesDjAndOnlyCallsKnownOlderYearsClassics() {
        val text = djPresentation(DjEntry(track().copy(year = "2007"), false), null, true)
        assertTrue(text.contains("disyéi"))
        assertTrue(text.contains("2007 con este clásico"))
        assertFalse(text.contains("DJ"))
        assertFalse(text.contains("siempre has escuchado"))
    }

    @Test fun mentionsTopsOnlyWhenListeningDataConfirmsIt() {
        val entry = DjEntry(track(), false)
        assertFalse(djPresentation(entry, null).contains("tus tops"))
        assertTrue(djPresentation(entry, null, topTrack = true).contains("tus tops"))
    }

    @Test fun voiceProcessingRaisesQuietSpeechAndLimitsPeaks() {
        val samples = FloatArray(24000) { if (it % 2 == 0) .02f else -.02f }
        val output = djVoiceSamples(samples, 24000)
        assertTrue(output[12000] > samples[12000])
        assertTrue(output.all { it in -.94f.. .94f })
        assertEquals(0f, output.first(), absoluteTolerance = .000001f)
        assertEquals(0f, output.last(), absoluteTolerance = .000001f)
    }

    private fun track() = Track(null, listOf(Artist("artist", "Mi artista")), "3:00", 180,
        false, false, null, null, "Mi canción", "id", null, null, null, null)
}
