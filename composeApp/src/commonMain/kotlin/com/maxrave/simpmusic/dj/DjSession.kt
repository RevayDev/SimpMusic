package com.maxrave.simpmusic.dj

import com.maxrave.common.Config
import com.maxrave.domain.mediaservice.handler.*
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.repository.*
import com.maxrave.domain.utils.toTrack
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.data.model.searchResult.songs.Artist
import com.maxrave.domain.data.model.searchResult.songs.Thumbnail
import com.maxrave.domain.data.player.LocalDjAudio
import com.maxrave.simpmusic.viewModel.loadReplayMixSongs
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.jetbrains.compose.resources.ExperimentalResourceApi
import simpmusic.composeapp.generated.resources.Res
import kotlin.random.Random

enum class DjVoice(val file: String) { DORA("dora"), ALEX("alex"), SILENT("") }
enum class DjMascot(val column: Int) { GHOST(0), CAT(1), ROBOT(2), HOST(3) }
enum class DjProblem { NO_FAVORITES, RECOMMENDATIONS, SHARED_PLAYBACK, PLAYBACK, VOICE }
data class DjState(
    val loading: Boolean = false,
    val entries: List<DjEntry> = emptyList(),
    val voice: DjVoice = DjVoice.DORA,
    val mascot: DjMascot = DjMascot.GHOST,
    val active: Boolean = false,
    val starting: Boolean = false,
    val speaking: Boolean = false,
    val currentId: String? = null,
    val problem: DjProblem? = null,
    val discoveryUnavailable: Boolean = false,
    val interval: Int = 5,
    val presentation: String? = null,
    val onAir: Boolean = false,
    val speechLevel: Float = 0f,
    val blockNumber: Int = 0,
    val blockPosition: Int = 0,
    val preparingNext: Boolean = false,
    val currentTitle: String = "",
    val currentArtist: String = "",
)

/** Spoken WAVs and music share the real player, timeline, queue and transport controls. */
class DjSession(
    private val songs: SongRepository,
    private val analytics: AnalyticsRepository,
    private val blocked: BlockedContentRepository,
    private val settings: DataStoreManager,
    private val media: MediaPlayerHandler,
    private val rooms: ListenTogetherRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(DjState())
    val state = mutableState.asStateFlow()
    private var preparation: Job? = null
    private var playback: Job? = null
    private val deck = DjBlockDeck()
    private data class Block(val number: Int, val entries: List<DjEntry>, val tracks: List<Track>)
    private val blocks = mutableMapOf<Int, Block>()
    private val pending = mutableMapOf<Int, Deferred<Block?>>()
    private val appendJobs = mutableMapOf<Int, Job>()
    private var refill: Job? = null
    private val origins = mutableMapOf<String, String>()
    private var seedName: String? = null
    private var topIds = emptySet<String>()
    private var sessionKey = ""
    private var clipNumber = 0
    private var queueTracks = emptyList<Track>()
    private data class Clip(val name: String, val text: String, val track: Track, val voice: DjVoice)
    private val clips = linkedMapOf<String, Clip>()
    private val generations = mutableMapOf<String, Deferred<Unit>>()
    private val speechActivity = mutableMapOf<String, DjSpeechActivity>()
    private fun presentation(entry: DjEntry, introduction: Boolean = false) =
        djPresentation(entry, origins[entry.track.videoId] ?: seedName, introduction, entry.track.videoId in topIds)

    init {
        scope.launch {
            combine(media.nowPlaying.map { it?.mediaId }.distinctUntilChanged(),
                media.controlState.map { it.isPlaying }.distinctUntilChanged(),
                state.map { it.active }.distinctUntilChanged()) { id, playing, active ->
                id.takeIf { playing && active && LocalDjAudio.isClip(id) }
            }.distinctUntilChanged().collectLatest { id ->
                mutableState.update { it.copy(speechLevel = 0f) }
                if (id != null) while (currentCoroutineContext().isActive) {
                    val level = speechActivity[id]?.at(media.player.currentPosition) ?: 0f
                    mutableState.update { it.copy(speechLevel = level) }
                    delay(20)
                }
            }
        }
        scope.launch {
            val saved = settings.getString("dj_mascot").first()
            DjMascot.entries.firstOrNull { it.name == saved }?.let { mascot ->
                mutableState.update { it.copy(mascot = mascot) }
            }
        }
        scope.launch {
            combine(media.nowPlaying, media.queueData) { track, queue -> track?.mediaId to queue?.data?.playlistId }
                .distinctUntilChanged().collect { (id, queueId) ->
                    if (!state.value.active) return@collect
                    if (queueId != QUEUE_ID) { stop(); return@collect }
                    val block = blocks.values.firstOrNull { b -> b.tracks.any { it.videoId == id } }
                        ?: return@collect
                    val index = block.entries.indexOfFirst { it.track.videoId == id }
                    val item = media.nowPlaying.value
                    mutableState.update { it.copy(currentId = id, onAir = LocalDjAudio.isClip(id),
                        speaking = LocalDjAudio.isClip(id), presentation = clips[id]?.text,
                        blockNumber = block.number, blockPosition = index + 1, entries = block.entries,
                        currentTitle = item?.metadata?.title.orEmpty(), currentArtist = item?.metadata?.artist.orEmpty()) }
                    // Choose the next block while the current one plays; reveal it to the player only at the last song.
                    if (index >= block.entries.size - 3) prepareFollowing(block)
                    if (index == block.entries.lastIndex) appendFollowing(block)
                }
        }
        scope.launch {
            media.simpleMediaState.collect { if (it is SimpleMediaState.Ended && state.value.active) {
                if (media.sleepTimerState.value.isDone) stop()
                else blocks[state.value.blockNumber]?.let { block -> appendFollowing(block) }
            } }
        }
        scope.launch {
            combine(rooms.room, media.castState) { room, cast -> room.inRoom || cast.isRemote }
                .distinctUntilChanged().collect { if (it && (state.value.active || state.value.starting)) stop() }
        }
    }

    private fun warm(id: String): Deferred<Unit>? {
        generations[id]?.let { return it }
        val clip = clips[id] ?: return null
        return scope.async {
            try {
                val bytes = synthesizeDjSpeech(clip.text, clip.voice)
                speechActivity[id] = withContext(Dispatchers.Default) { DjSpeechActivity.fromWave(bytes) }
                storeDjFile(clip.name, bytes)
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { mutableState.update { it.copy(problem = DjProblem.VOICE) } }
            Unit
        }.also { generations[id] = it }
    }

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun buildQueue(entries: List<DjEntry>, offset: Int = 0): List<Track> {
        val output = mutableListOf<Track>()
        val voice = state.value.voice
        val mascot = state.value.mascot
        val cover = if (voice != DjVoice.SILENT) storeDjFile("dj-mascot-${mascot.name}.png",
            djMascotCover(Res.readBytes("files/dj/mascots-sprites.png"), mascot.column)) else ""
        val order = djQueueOrder(entries.size, state.value.interval, offset, voice != DjVoice.SILENT)
        order.forEachIndexed { slot, musicIndex ->
            val index = musicIndex ?: requireNotNull(order[slot + 1])
            val entry = entries[index]
            if (musicIndex == null) {
                val name = "dj-$sessionKey-${clipNumber++}.wav"
                // A silent local fallback guarantees a failed or skipped-ahead generation never goes online.
                val uri = storeDjFile(name, djWave(FloatArray(1200), 24000))
                val track = entry.track.copy(videoId = LocalDjAudio.PREFIX + uri,
                    title = "DJ · ${if (voice == DjVoice.DORA) "Dora" else "Alex"}",
                    artists = listOf(Artist("", if (offset + index == 0) "Tu mix empieza aquí" else "Antes de ${entry.track.title}")),
                    album = null, year = null, duration = "0:15", durationSeconds = 15,
                    thumbnails = listOf(Thumbnail(256, cover, 256)), isAvailable = true,
                    isExplicit = false, likeStatus = null, videoType = null)
                clips[track.videoId] = Clip(name, presentation(entry, offset + index == 0), track, voice)
                output += track
            } else output += entry.track
        }
        return output
    }

    fun prepare() {
        if (state.value.loading || state.value.active || state.value.starting) return
        preparation = scope.launch {
            mutableState.update { it.copy(loading = true, problem = null, discoveryUnavailable = false) }
            try {
                val favorites = songs.getLikedSongs().first()
                val topSongs = songs.getMostPlayedSongs().first().filter { it.totalPlayTime > 0 }.take(15)
                topIds = topSongs.mapTo(HashSet()) { it.videoId }
                val replay = if (settings.localTrackingEnabled.first() == DataStoreManager.TRUE) {
                    loadReplayMixSongs(analytics, songs)
                } else emptyList()
                val exclusions = blocked.blocked.first()
                val explicit = settings.explicitContentEnabled.first() == DataStoreManager.TRUE
                val familiar = selectDjTracks((replay.take(25) + favorites + topSongs).map { it.toTrack() }, emptyList(), exclusions, explicit)
                    .map { it.track }.shuffled()
                if (familiar.isEmpty()) {
                    mutableState.update { it.copy(loading = false, entries = emptyList(), problem = DjProblem.NO_FAVORITES) }
                    return@launch
                }
                origins.clear()
                seedName = familiar.first().title
                val recommendations = coroutineScope { familiar.take(3).map { seed -> async { related(seed, seed.title) } }.awaitAll().flatten().toMutableList() }
                // With a single favorite, fan out through its radio so a mix still has variety.
                if (recommendations.distinctBy { it.videoId }.size < 60) {
                    recommendations += coroutineScope { recommendations.shuffled().take(2).map { seed ->
                        async { related(seed, origins[seed.videoId] ?: seedName.orEmpty()) }
                    }.awaitAll().flatten() }
                }
                val entries = selectDjTracks(familiar, recommendations.shuffled(), exclusions, explicit)
                val unavailable = entries.size < state.value.interval || entries.none { it.discovery }
                deck.reset(entries)
                mutableState.update { it.copy(loading = false, entries = if (unavailable) emptyList() else entries.take(state.value.interval),
                    discoveryUnavailable = unavailable, problem = if (unavailable) DjProblem.RECOMMENDATIONS else null) }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { mutableState.update { it.copy(loading = false, problem = DjProblem.RECOMMENDATIONS) } }
        }
    }

    private suspend fun related(seed: Track, origin: String): List<Track> {
        repeat(2) { attempt ->
            try {
                val tracks = withTimeout(25_000) { songs.getRelatedData(seed.videoId).first().data?.first.orEmpty() }
                if (tracks.isNotEmpty()) {
                    tracks.forEach { origins.getOrPut(it.videoId) { origin } }
                    return tracks
                }
            } catch (cancel: CancellationException) {
                if (cancel !is kotlinx.coroutines.TimeoutCancellationException) throw cancel
            } catch (_: Exception) { }
            if (attempt == 0) delay(750)
        }
        return emptyList()
    }

    private fun prepareFollowing(block: Block): Deferred<Block?> {
        val number = block.number + 1
        pending[number]?.let { return it }
        return scope.async {
            blocks[number]?.let { return@async it }
            mutableState.update { it.copy(preparingNext = true) }
            try {
                // Refresh candidates from the music just selected, without delaying a block already available locally.
                if (refill?.isActive != true) refill = scope.launch {
                    val seed = block.entries.last().track
                    val related = related(seed, origins[seed.videoId] ?: seedName.orEmpty())
                    deck.offer(related.map { DjEntry(it, it.videoId !in topIds) })
                }
                val exclusions = blocked.blocked.first()
                val explicit = settings.explicitContentEnabled.first() == DataStoreManager.TRUE
                var entries = deck.take(state.value.interval, exclusions, explicit)
                if (entries.isEmpty()) {
                    refill?.join()
                    entries = deck.take(state.value.interval, blocked.blocked.first(),
                        settings.explicitContentEnabled.first() == DataStoreManager.TRUE)
                }
                if (entries.isEmpty()) {
                    mutableState.update { it.copy(problem = DjProblem.RECOMMENDATIONS) }
                    return@async null
                }
                val tracks = buildQueue(entries, (number - 1) * state.value.interval)
                tracks.firstOrNull { LocalDjAudio.isClip(it.videoId) }?.let { warm(it.videoId)?.await() }
                Block(number, entries, tracks)
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) {
                mutableState.update { it.copy(problem = DjProblem.RECOMMENDATIONS) }; null
            } finally { mutableState.update { it.copy(preparingNext = false) } }
        }.also { pending[number] = it }
    }

    private fun appendFollowing(block: Block) {
        if (media.sleepTimerState.value.atQueueEnd) return
        val number = block.number + 1
        if (blocks.containsKey(number) || appendJobs[number]?.isActive == true) return
        val prepared = prepareFollowing(block)
        appendJobs[number] = scope.launch {
            try {
                val next = prepared.await() ?: return@launch
                if (!state.value.active || media.queueData.value?.data?.playlistId != QUEUE_ID) return@launch
                val startIndex = media.queueData.value?.data?.listTracks?.size ?: return@launch
                blocks[number] = next
                queueTracks += next.tracks
                media.loadMoreCatalog(ArrayList(next.tracks), isAddToQueue = true)
                if (media.simpleMediaState.value is SimpleMediaState.Ended && !media.sleepTimerState.value.isDone) {
                    media.playMediaItemInMediaSource(startIndex)
                }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { mutableState.update { it.copy(problem = DjProblem.RECOMMENDATIONS) } }
        }
    }

    fun retryNextBlock() {
        val block = blocks[state.value.blockNumber] ?: return
        val number = block.number + 1
        if (appendJobs[number]?.isActive == true) return
        pending.remove(number)?.cancel()
        mutableState.update { it.copy(problem = null) }
        prepareFollowing(block)
        if (state.value.blockPosition == block.entries.size) appendFollowing(block)
    }

    fun setInterval(interval: Int) {
        require(interval == 5 || interval == 7)
        if (!state.value.active && !state.value.starting) mutableState.update { it.copy(interval = interval) }
    }

    fun setVoice(voice: DjVoice) {
        if (!state.value.active && !state.value.starting) mutableState.update { it.copy(voice = voice) }
    }

    fun setMascot(mascot: DjMascot) {
        mutableState.update { it.copy(mascot = mascot) }
        scope.launch { settings.putString("dj_mascot", mascot.name) }
    }

    /** A row selects an existing song in the current block without replacing the DJ session. */
    fun playTrackInBlock(id: String) {
        if (!state.value.active || state.value.entries.none { it.track.videoId == id }) return
        val index = media.queueData.value?.data?.listTracks?.indexOfFirst { it.videoId == id } ?: -1
        if (index >= 0) media.playMediaItemInMediaSource(index)
    }

    fun play() {
        if (state.value.loading || state.value.starting || state.value.active || state.value.entries.size < 5) return
        if (rooms.room.value.inRoom || media.castState.value.isRemote) {
            mutableState.update { it.copy(problem = DjProblem.SHARED_PLAYBACK) }; return
        }
        playback = scope.launch {
            mutableState.update { it.copy(starting = true, problem = null) }
            try {
                val exclusions = blocked.blocked.first()
                val explicit = settings.explicitContentEnabled.first() == DataStoreManager.TRUE
                val entries = deck.take(state.value.interval, exclusions, explicit)
                if (entries.isEmpty()) {
                    mutableState.update { it.copy(starting = false, problem = DjProblem.RECOMMENDATIONS) }; return@launch
                }
                generations.values.forEach { it.cancel() }
                generations.clear(); clips.clear(); speechActivity.clear(); clipNumber = 0
                pending.values.forEach { it.cancel() }; pending.clear()
                appendJobs.values.forEach { it.cancel() }; appendJobs.clear(); blocks.clear()
                refill?.cancel()
                sessionKey = Random.nextLong().toString().replace("-", "n")
                queueTracks = buildQueue(entries)
                queueTracks.filter { LocalDjAudio.isClip(it.videoId) }.take(1).mapNotNull { warm(it.videoId) }.awaitAll()
                if (rooms.room.value.inRoom || media.castState.value.isRemote) {
                    mutableState.update { it.copy(starting = false, problem = DjProblem.SHARED_PLAYBACK) }; return@launch
                }
                blocks[1] = Block(1, entries, queueTracks)
                media.player.shuffleModeEnabled = false
                media.player.repeatMode = com.maxrave.domain.data.player.PlayerConstants.REPEAT_MODE_OFF
                media.reset()
                media.setQueueData(QueueData.Data(listTracks = queueTracks, firstPlayedTrack = queueTracks.first(),
                    playlistId = QUEUE_ID, playlistName = "DJ · Tu próxima favorita", playlistType = PlaylistType.RADIO))
                mutableState.update { it.copy(entries = entries, active = true, starting = false, blockNumber = 1, blockPosition = 0) }
                media.loadMediaItem(queueTracks.first(), Config.PLAYLIST_CLICK, 0)
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { mutableState.update { it.copy(active = false, starting = false, problem = DjProblem.PLAYBACK) } }
        }
    }

    /** The ordinary Next button skips a spoken track; disabling DJ removes future spoken rows. */
    fun stop() {
        playback?.cancel(); refill?.cancel()
        pending.values.forEach { it.cancel() }
        appendJobs.values.forEach { it.cancel() }
        generations.values.forEach { it.cancel() }
        mutableState.update { it.copy(active = false, starting = false, speaking = false, onAir = false, speechLevel = 0f, preparingNext = false) }
        if (media.queueData.value?.data?.playlistId == QUEUE_ID) {
            media.queueData.value?.data?.listTracks.orEmpty().withIndex().toList().asReversed()
                .filter { LocalDjAudio.isClip(it.value.videoId) }.forEach { media.removeMediaItem(it.index) }
        }
    }

    companion object { const val QUEUE_ID = "LOCAL_DJ_SESSION" }
}
