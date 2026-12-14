package com.maxrave.simpmusic.dj

import com.maxrave.domain.data.model.blocked.BlockedContent
import com.maxrave.domain.data.model.browse.album.Track

data class DjEntry(val track: Track, val discovery: Boolean)

/** Alternate familiar tracks and related radio picks, without duplicates or blocked content. */
internal fun selectDjTracks(
    familiar: List<Track>,
    related: List<Track>,
    blocked: BlockedContent,
    allowExplicit: Boolean,
    limit: Int = 80,
): List<DjEntry> {
    // Radio mappers use isAvailable=false for unresolved streams; playback resolves them later.
    fun allowed(track: Track) = track.videoId.isNotBlank() &&
        !blocked.blocks(track) && track.likeStatus != "DISLIKE" && (allowExplicit || !track.isExplicit)
    val knownIds = familiar.mapTo(HashSet()) { it.videoId }
    val known = familiar.filter(::allowed).distinctBy { it.videoId }.toMutableList()
    val discoveries = related.filter { allowed(it) && it.videoId !in knownIds }
        .distinctBy { it.videoId }.toMutableList()
    val result = mutableListOf<DjEntry>()
    while (result.size < limit && (known.isNotEmpty() || discoveries.isNotEmpty())) {
        val discovery = result.size % 3 != 0
        val source = if (discovery && discoveries.isNotEmpty() || known.isEmpty()) discoveries else known
        val previousArtist = result.lastOrNull()?.track?.artists?.firstOrNull()?.name
        val at = source.indexOfFirst { it.artists?.firstOrNull()?.name != previousArtist }.coerceAtLeast(0)
        val track = source.removeAt(at)
        result += DjEntry(track, track.videoId !in knownIds)
    }
    return result
}
