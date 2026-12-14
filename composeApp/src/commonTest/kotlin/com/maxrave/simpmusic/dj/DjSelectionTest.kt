package com.maxrave.simpmusic.dj

import com.maxrave.domain.data.model.blocked.BlockedArtist
import com.maxrave.domain.data.model.blocked.BlockedContent
import com.maxrave.domain.data.model.blocked.BlockedSong
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.searchResult.songs.Artist
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DjSelectionTest {
    @Test
    fun buildsALongMixEvenWithOnlyOneFavorite() {
        val selected = selectDjTracks(listOf(track("favorite", "A")),
            (1..99).map { track("radio-$it", "artist-$it") }, BlockedContent(), true)
        assertEquals(80, selected.size)
        assertEquals(79, selected.count { it.discovery })
        assertEquals(80, selected.map { it.track.videoId }.toSet().size)
    }

    @Test
    fun mixesRelatedTracksWithFavoritesWithoutCountingTheSeedAsDiscovery() {
        val seed = track("favorite", "A")
        val selected = selectDjTracks(listOf(seed), listOf(seed, track("related-1", "B"), track("related-2", "C")), BlockedContent(), true)
        assertEquals(listOf("favorite", "related-1", "related-2"), selected.map { it.track.videoId })
        assertEquals(listOf(false, true, true), selected.map { it.discovery })
    }

    @Test
    fun excludesBlockedDislikedMissingIdsAndDisallowedExplicitTracks() {
        val exclusions = BlockedContent(songs = listOf(BlockedSong("blocked", "blocked")),
            artists = listOf(BlockedArtist("artist-X", "X")))
        val input = listOf(track("good", "A"), track("blocked", "B"), track("artist", "X"),
            track("disliked", "C").copy(likeStatus = "DISLIKE"),
            track("", "D"), track("explicit", "E").copy(isExplicit = true))
        assertEquals(listOf("good"), selectDjTracks(input, emptyList(), exclusions, false).map { it.track.videoId })
    }

    @Test
    fun deduplicatesAndCapsTheSessionWhileAvoidingConsecutiveArtistsWhenPossible() {
        val known = listOf(track("one", "A"), track("two", "A"), track("three", "B"))
        val selected = selectDjTracks(known + known, emptyList(), BlockedContent(), true, limit = 3)
        assertEquals(listOf("one", "three", "two"), selected.map { it.track.videoId })
        assertTrue(selected.none { it.discovery })
        assertEquals(2, selectDjTracks(known, emptyList(), BlockedContent(), true, limit = 2).size)
    }

    @Test
    fun emptyAndInvalidRecommendationsStillPermitKnownTracks() {
        assertTrue(selectDjTracks(emptyList(), emptyList(), BlockedContent(), true).isEmpty())
        val selected = selectDjTracks(listOf(track("one", "A")), listOf(track("", "B")), BlockedContent(), true)
        assertEquals(1, selected.size)
        assertFalse(selected.single().discovery)
    }

    @Test
    fun includesRadioRowsWhoseStreamsHaveNotBeenResolvedYet() {
        val selected = selectDjTracks(listOf(track("one", "A")),
            listOf(track("radio", "B").copy(isAvailable = false)), BlockedContent(), true)
        assertEquals(listOf("one", "radio"), selected.map { it.track.videoId })
        assertTrue(selected.last().discovery)
    }

    private fun track(id: String, artist: String) = Track(album = null,
        artists = listOf(Artist("artist-$artist", artist)), duration = "3:00", durationSeconds = 180,
        isAvailable = true, isExplicit = false, likeStatus = null, thumbnails = null,
        title = id, videoId = id, videoType = null, category = null, feedbackTokens = null, resultType = null)
}
