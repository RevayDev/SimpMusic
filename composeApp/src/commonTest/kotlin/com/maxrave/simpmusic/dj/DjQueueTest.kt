package com.maxrave.simpmusic.dj

import com.maxrave.domain.data.player.LocalDjAudio
import kotlin.test.*

class DjQueueTest {
    @Test fun insertsAnIntroAndAClipAfterEachFiveSongsWithoutLosingMusic() {
        val order = djQueueOrder(12, 5)
        assertEquals(listOf(0, 6, 12), order.indices.filter { order[it] == null })
        assertEquals((0..11).toList(), order.filterNotNull())
        // Next after any announcement always selects its following song.
        assertEquals(listOf(0, 5, 10), order.indices.filter { order[it] == null }.map { order[it + 1] })
    }
    @Test fun sevenSongIntervalsContinueAcrossAppendedBatches() {
        assertEquals(listOf(null, 0, 1, 2, 3, 4, 5, 6, null, 7), djQueueOrder(8, 7))
        assertEquals(listOf(0, 1, null, 2, 3), djQueueOrder(4, 7, offset = 12))
    }
    @Test fun silentModeHasOnlySongsAndInvalidIntervalsAreRejected() {
        assertEquals((0..9).toList(), djQueueOrder(10, 5, spoken = false))
        assertFailsWith<IllegalArgumentException> { djQueueOrder(10, 0) }
    }
    @Test fun localNarrationNeverResolvesAsAnOnlineSong() {
        val uri = "file:/C:/Users/test/.simpmusic/dj-audio/intro.wav"
        assertEquals(uri, LocalDjAudio.uri(LocalDjAudio.PREFIX + uri))
        assertFalse(LocalDjAudio.isClip("video-id"))
        assertNull(LocalDjAudio.uri(LocalDjAudio.PREFIX + "https://example.com/track.wav"))
    }
}
