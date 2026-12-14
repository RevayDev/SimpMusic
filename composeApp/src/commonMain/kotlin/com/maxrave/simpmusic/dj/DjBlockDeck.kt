package com.maxrave.simpmusic.dj

import com.maxrave.domain.data.model.blocked.BlockedContent

/** Recommendation candidates stay private. Only one selected block is handed to playback. */
internal class DjBlockDeck {
    private val candidates = linkedMapOf<String, DjEntry>()
    private val used = mutableSetOf<String>()
    val remaining: Int get() = candidates.size
    fun reset(entries: List<DjEntry>) { candidates.clear(); used.clear(); offer(entries) }
    fun offer(entries: List<DjEntry>) {
        entries.filter { it.track.videoId !in used }.forEach { candidates[it.track.videoId] = it }
    }
    fun take(count: Int, blocked: BlockedContent, allowExplicit: Boolean): List<DjEntry> {
        require(count == 5 || count == 7)
        val available = candidates.values.toList()
        val selected = selectDjTracks(available.filterNot { it.discovery }.map { it.track }.shuffled(),
            available.filter { it.discovery }.map { it.track }.shuffled(), blocked, allowExplicit, count)
        if (selected.size < count) return emptyList()
        selected.forEach { used += it.track.videoId; candidates.remove(it.track.videoId) }
        return selected
    }
}
