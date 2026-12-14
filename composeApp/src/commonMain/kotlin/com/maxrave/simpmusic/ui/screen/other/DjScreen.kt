package com.maxrave.simpmusic.ui.screen.other

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.domain.data.model.browse.album.Track
import com.maxrave.domain.utils.toSongEntity
import com.maxrave.simpmusic.ui.component.SongFullWidthItems
import com.maxrave.simpmusic.ui.component.NowPlayingBottomSheet
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.maxrave.simpmusic.dj.*
import com.maxrave.simpmusic.ui.icon.Close
import com.maxrave.simpmusic.ui.icon.PlayArrow
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.navigation.destination.home.DjDestination
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import simpmusic.composeapp.generated.resources.*

private val DjPurple = Color(0xFF8C6CFF)

/** A playable collection, alongside the user's music rather than hidden in settings. */
@Composable
fun DjCard(navController: NavController, modifier: Modifier = Modifier, session: DjSession = koinInject()) {
    val state by session.state.collectAsStateWithLifecycle()
    val playback by koinInject<MediaPlayerHandler>().controlState.collectAsStateWithLifecycle()
    Card(
        onClick = { navController.navigate(DjDestination) { launchSingleTop = true } },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF242039)),
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            DjAvatar(Modifier.size(62.dp), state.mascot, playback.isPlaying && state.active, if (state.onAir && playback.isPlaying) state.speechLevel else 0f)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(stringResource(Res.string.dj_title), color = Color.White, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(if (state.active) Res.string.dj_active else Res.string.dj_subtitle),
                    color = Color(0xFFCDC5E1), style = MaterialTheme.typography.bodySmall, maxLines = 2)
            }
            Icon(SimpIcons.PlayArrow, contentDescription = stringResource(Res.string.dj_open), tint = Color(0xFFB5FFA7))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DjScreen(navController: NavController, innerPadding: PaddingValues, session: DjSession = koinInject()) {
    val state by session.state.collectAsStateWithLifecycle()
    val playback by koinInject<MediaPlayerHandler>().controlState.collectAsStateWithLifecycle()
    val scrollState = rememberLazyListState()
    var chosenTrack by remember { mutableStateOf<Track?>(null) }
    chosenTrack?.let { track ->
        NowPlayingBottomSheet(onDismiss = { chosenTrack = null }, navController = navController, song = track.toSongEntity())
    }
    LaunchedEffect(session) { if (state.entries.isEmpty()) session.prepare() }
    LaunchedEffect(state.active, state.blockNumber) {
        if (state.active) scrollState.animateScrollToItem(0)
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = { Text("DJ", fontWeight = FontWeight.Bold) },
            actions = { IconButton(onClick = { navController.navigateUp() }) {
                Icon(SimpIcons.Close, stringResource(Res.string.dj_close))
            } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )
        LazyColumn(
            state = scrollState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF3E2868), Color(0xFF142B32))))
                    .padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(Res.string.dj_title), color = Color(0xFFB5FFA7),
                            style = MaterialTheme.typography.labelMedium)
                        Text(stringResource(Res.string.dj_tagline), color = Color.White,
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 10.dp))
                        Text(stringResource(Res.string.dj_description), color = Color(0xFFDBD2EB),
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    DjAvatar(Modifier.size(100.dp), state.mascot, playback.isPlaying && state.active, if (state.onAir && playback.isPlaying) state.speechLevel else 0f)
                }
            }
            if (state.active && state.entries.isNotEmpty()) {
                item(key = "current_block_heading") {
                    Column(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(Res.string.dj_block_status, state.blockNumber, state.entries.size),
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f))
                            if (!state.onAir && state.blockPosition > 0) Text(
                                stringResource(Res.string.dj_song_progress, state.blockPosition, state.entries.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary)
                        }
                        Text(stringResource(Res.string.dj_block_choose), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (state.preparingNext) LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
                items(state.entries, key = { it.track.videoId }) { entry ->
                    SongFullWidthItems(track = entry.track,
                        isPlaying = !state.onAir && state.currentId == entry.track.videoId,
                        modifier = Modifier.fillMaxWidth(), onClickListener = session::playTrackInBlock,
                        onMoreClickListener = { chosenTrack = entry.track })
                }
            }
            item(key = "dj_mascot_picker") {
                Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(Res.string.dj_choose_mascot), style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(DjMascot.entries) { mascot ->
                            val selected = state.mascot == mascot
                            Card(onClick = { session.setMascot(mascot) }, enabled = !state.starting,
                                modifier = Modifier.width(128.dp).height(148.dp), shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(if (selected) 2.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = if (selected)
                                    MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)) {
                                Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
                                    DjAvatar(Modifier.size(88.dp), mascot, selected && playback.isPlaying && state.active,
                                        if (selected && state.onAir && playback.isPlaying) state.speechLevel else 0f)
                                    Text(stringResource(when (mascot) {
                                        DjMascot.GHOST -> Res.string.dj_mascot_ghost
                                        DjMascot.CAT -> Res.string.dj_mascot_cat
                                        DjMascot.ROBOT -> Res.string.dj_mascot_robot
                                        DjMascot.HOST -> Res.string.dj_mascot_host
                                    }), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
            item {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 16.dp)
                    .clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(24.dp)) {
                    val canConfigure = !state.active && !state.starting
                    val voiceControls: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(Res.string.dj_choose_voice), style = MaterialTheme.typography.titleMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DjVoice.entries.forEach { voice ->
                                    FilterChip(selected = state.voice == voice, enabled = canConfigure,
                                        onClick = { session.setVoice(voice) }, label = {
                                            Text(stringResource(when (voice) {
                                                DjVoice.DORA -> Res.string.dj_dora
                                                DjVoice.ALEX -> Res.string.dj_alex
                                                DjVoice.SILENT -> Res.string.dj_silent
                                            }))
                                        })
                                }
                            }
                            Text(stringResource(Res.string.dj_local_voice), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    val intervalControls: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(Res.string.dj_interval), style = MaterialTheme.typography.titleMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(5, 7).forEach { count ->
                                    FilterChip(selected = state.interval == count, enabled = canConfigure,
                                        onClick = { session.setInterval(count) },
                                        label = { Text(stringResource(Res.string.dj_every_songs, count)) })
                                }
                            }
                            Text(stringResource(Res.string.dj_player_hint), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (maxWidth >= 640.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                            Box(Modifier.weight(1f)) { voiceControls() }
                            Box(Modifier.weight(1f)) { intervalControls() }
                        }
                    } else Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        voiceControls(); intervalControls()
                    }
                }
            }
            state.problem?.let { problem -> item {
                Text(stringResource(when (problem) {
                    DjProblem.NO_FAVORITES -> Res.string.dj_no_favorites
                    DjProblem.RECOMMENDATIONS -> if (state.active) Res.string.dj_next_error else Res.string.dj_error
                    DjProblem.SHARED_PLAYBACK -> Res.string.dj_shared_playback
                    DjProblem.PLAYBACK -> Res.string.dj_playback_error
                    DjProblem.VOICE -> Res.string.dj_voice_error
                }), color = MaterialTheme.colorScheme.error)
            } }
            if (state.discoveryUnavailable) item {
                Text(stringResource(Res.string.dj_discovery_unavailable), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    val canStart = !state.loading && state.entries.size >= 5 && !state.active && !state.starting
                    val buttonInk = if (canStart) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = .45f)
                    Button(onClick = session::play, enabled = canStart,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary)) {
                        if (state.loading || state.starting) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        } else Icon(SimpIcons.PlayArrow, null, tint = buttonInk)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(if (state.loading) Res.string.dj_preparing else if (state.starting) Res.string.dj_starting else if (state.active) Res.string.dj_active else Res.string.dj_start),
                            color = buttonInk, fontWeight = FontWeight.SemiBold)
                    }
                    if (state.active || state.starting) TextButton(onClick = session::stop) { Text(stringResource(Res.string.dj_stop)) }
                    else TextButton(onClick = session::prepare, enabled = !state.loading) { Text(stringResource(Res.string.dj_refresh)) }
                    if (state.active && state.problem == DjProblem.RECOMMENDATIONS) {
                        TextButton(onClick = session::retryNextBlock) { Text(stringResource(Res.string.dj_retry_block)) }
                    }
                }
            }
            item { Text(stringResource(Res.string.dj_footer), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

