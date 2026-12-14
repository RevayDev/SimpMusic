package com.maxrave.simpmusic.dj

import com.maxrave.domain.data.model.blocked.BlockedContent
import com.maxrave.domain.data.model.blocked.BlockedSong
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.searchResult.songs.Artist
import kotlin.test.*

class DjBlockDeckTest {
    @Test fun selectsOnlyOneBlockAndKeepsOtherCandidatesPrivateUntilRequested() {
        val deck = DjBlockDeck().apply { reset((1..20).map(::entry)) }
        val first = deck.take(5, BlockedContent(), true)
        assertEquals(5, first.size)
        assertEquals(15, deck.remaining)
        val next = deck.take(5, BlockedContent(), true)
        assertEquals(5, next.size)
        assertTrue(first.map { it.track.videoId }.intersect(next.map { it.track.videoId }.toSet()).isEmpty())
        assertEquals(10, deck.remaining)
    }
    @Test fun refreshingRecommendationsDoesNotReintroducePreviouslySelectedSongs() {
        val deck = DjBlockDeck().apply { reset((1..5).map(::entry)) }
        deck.take(5, BlockedContent(), true)
        deck.offer((1..12).map(::entry))
        val next = deck.take(7, BlockedContent(), true)
        assertEquals((6..12).map { "$it" }.toSet(), next.map { it.track.videoId }.toSet())
    }
    @Test fun partialCandidateSetsAreNotConsumedAsIfTheyWereCompleteBlocks() {
        val deck = DjBlockDeck().apply { reset((1..4).map(::entry)) }
        assertTrue(deck.take(5, BlockedContent(), true).isEmpty())
        assertEquals(4, deck.remaining)
        deck.offer(listOf(entry(5)))
        assertEquals(5, deck.take(5, BlockedContent(), true).size)
    }
    @Test fun rechecksCurrentRestrictionsAtEachBlockBoundary() {
        val deck = DjBlockDeck().apply { reset((1..8).map(::entry) + entry(9).let { it.copy(track = it.track.copy(isExplicit = true)) }) }
        val exclusions = BlockedContent(songs = listOf(BlockedSong("1", "one")))
        val block = deck.take(7, exclusions, false)
        assertEquals((2..8).map { "$it" }.toSet(), block.map { it.track.videoId }.toSet())
    }
    @Test fun resetStartsANewSessionWithoutKeepingOldReservations() {
        val entries = (1..5).map(::entry)
        val deck = DjBlockDeck().apply { reset(entries) }
        deck.take(5, BlockedContent(), true)
        deck.reset(entries)
        assertEquals(5, deck.take(5, BlockedContent(), true).size)
    }
    private fun entry(id: Int) = DjEntry(Track(null, listOf(Artist("artist-$id", "Artist $id")), "3:00", 180,
        false, false, null, null, "Song $id", "$id", null, null, null, null), id % 3 != 0)
}
