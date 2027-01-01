package com.hokwaicheng.teacherpodcast.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hokwaicheng.teacherpodcast.AppState
import com.hokwaicheng.teacherpodcast.Tab
import kotlinx.coroutines.launch

@Composable
fun PlayerScreen(state: AppState) {
    val playerState by state.player.state.collectAsState()
    var showPicker by remember { mutableStateOf(false) }
    val continueEpisode by state.continueEpisode.collectAsState()
    val favorites by state.favorites.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
        if (playerState.episodeId == null) {
            // A-style empty state: left-aligned, hairlines, one red
            // play circle — no full-width capsule button.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
            ) {
                Text(
                    text = "播放器",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                if (playerState.errorMessage.isNotEmpty()) {
                    Text(
                        text = playerState.errorMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(Modifier.height(16.dp))
                }
                val episode = continueEpisode
                if (episode != null) {
                    Text(
                        text = "接着上次听",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(20.dp))
                    HorizontalDivider(
                        thickness = 2.dp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = state.showTitleOf(episode.showUrl),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = displayTitle(
                            episode.title, state.showTitleOf(episode.showUrl),
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            state.playEpisode(
                                episode, state.showTitleOf(episode.showUrl),
                            )
                        },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                AppIcons.Play,
                                contentDescription = "继续播放",
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = "继续播放",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Text(
                        text = "还没有在播的节目",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "到「节目」里挑一期点开。",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "去挑一期 ›",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.clickable { state.tab = Tab.Shows },
                    )
                }
                Spacer(Modifier.height(28.dp))
                UpNextSection(state)
            }
        } else {
            val isFavorite = favorites.any { it.id == playerState.episodeId }
            var dragging by remember(playerState.episodeId) { mutableStateOf(false) }
            var dragFraction by remember(playerState.episodeId) { mutableFloatStateOf(0f) }
            val durationMs = playerState.durationMs
            val positionMs = playerState.positionMs
            val fraction = when {
                dragging -> dragFraction
                durationMs > 0 -> (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                else -> 0f
            }
            val shownPositionMs = if (dragging && durationMs > 0) {
                (dragFraction * durationMs).toLong()
            } else {
                positionMs
            }
            // Remaining wall-clock time at the current speed; skip-
            // silence shortens it further by an unknown amount, so
            // label it 约 whenever either effect is on. durationMs is
            // the stream's real duration (0 until the player reports
            // it), never the RSS-declared length.
            val speed = playerState.speed.takeIf { it > 0f } ?: 1f
            val remainingMs = if (durationMs > 0) {
                ((durationMs - shownPositionMs).coerceAtLeast(0) / speed).toLong()
            } else {
                -1L
            }
            val remainingLabel = when {
                remainingMs < 0 -> "剩余 --:--"
                speed != 1f || playerState.skipSilence ->
                    "剩余约 ${fmtClock(remainingMs)}"
                else -> "剩余 ${fmtClock(remainingMs)}"
            }
            var noteRequest by remember(playerState.episodeId) { mutableStateOf(0) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // Whole-page left swipe back to show selection
                    // (teacher, 2026-12-31). Passive observer: never
                    // consumes, so scroll/slider keep working.
                    .pointerInput(Unit) {
                        // Initial pass: see the gesture before the
                        // scrollable column consumes it; trigger
                        // mid-swipe, not on release (release position
                        // is unreliable once scroll takes over).
                        awaitPointerEventScope {
                            while (true) {
                                val down = awaitPointerEvent(PointerEventPass.Initial)
                                if (down.type != PointerEventType.Press) continue
                                val start = down.changes.first().position
                                var fired = false
                                while (true) {
                                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                                    val pos = ev.changes.first().position
                                    val dx = pos.x - start.x
                                    val dy = pos.y - start.y
                                    if (!fired && dx < -150f &&
                                        kotlin.math.abs(dx) > kotlin.math.abs(dy)
                                    ) {
                                        fired = true
                                        state.tab = Tab.Shows
                                    }
                                    if (ev.type == PointerEventType.Release ||
                                        ev.type == PointerEventType.Exit
                                    ) break
                                }
                            }
                        }
                    }
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .pointerInput(
                            playerState.episodeId,
                        ) {
                            var totalX = 0f
                            var totalY = 0f
                            detectDragGestures(
                                    onDragStart = { totalX = 0f; totalY = 0f },
                                    onDrag = { _, drag ->
                                        totalX += drag.x
                                        totalY += drag.y
                                    },
                                    onDragEnd = {
                                        when {
                                            // 左滑回节目选择界面 (teacher,
                                            // 2026-12-31); 下滑同样返回,
                                            // 右滑上一期.
                                            totalX < -180.toFloat() ->
                                                state.tab = Tab.Shows
                                            totalY > 420.toFloat() ->
                                                state.tab = Tab.Shows
                                            totalX > 330.toFloat() ->
                                                state.player.playPrevious()
                                        }
                                    },
                                )
                        },
                ) {
                    VinylDisc(
                        showTitle = playerState.showTitle,
                        isPlaying = playerState.isPlaying,
                    )
                }
                Spacer(Modifier.height(14.dp))
                FmDial(fraction = if (durationMs > 0) {
                    (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                } else {
                    0f
                })
                Spacer(Modifier.height(24.dp))
                Text(
                    text = displayTitle(playerState.title, playerState.showTitle),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.Serif,
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = playerState.showTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (playerState.buffering && playerState.diag.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = playerState.diag,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                if (playerState.errorMessage.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.error,
                                RoundedCornerShape(8.dp)),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = playerState.errorMessage,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { state.player.retry() },
                                modifier = Modifier.heightIn(min = 56.dp),
                            ) {
                                Text("重试播放", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))

                Slider(
                    value = fraction,
                    onValueChange = {
                        dragging = true
                        dragFraction = it
                    },
                    onValueChangeFinished = {
                        if (durationMs > 0) {
                            state.player.seekTo((dragFraction * durationMs).toLong())
                        }
                        dragging = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (dragging) "拖到 " + fmtClock(shownPositionMs)
                        else fmtClock(shownPositionMs),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = remainingLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(24.dp))

                // Main transport: big targets, generous spacing, thumb zone.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    SeekButton(label = "15", icon = AppIcons.Replay, desc = "后退15秒") {
                        state.player.seekBy(-15_000)
                    }
                    FilledIconButton(
                        onClick = { state.player.togglePlayPause() },
                        modifier = Modifier.size(84.dp),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            // Dimmed a notch so the big button is not glaring at night.
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                        ),
                    ) {
                        if (playerState.buffering && !playerState.isPlaying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(44.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 4.dp,
                            )
                        } else {
                            Icon(
                                imageVector = if (playerState.isPlaying) {
                                    AppIcons.Pause
                                } else {
                                    AppIcons.Play
                                },
                                contentDescription = if (playerState.isPlaying) "暂停" else "播放",
                                modifier = Modifier.size(52.dp),
                            )
                        }
                    }
                    SeekButton(label = "30", icon = AppIcons.Forward, desc = "快进30秒") {
                        state.player.seekBy(30_000)
                    }
                }
                Spacer(Modifier.height(32.dp))

                // A/C .tools: 倍速 / 打点 / 睡眠定时 / 待播, text columns.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    Column(
                        modifier = Modifier.weight(1f).heightIn(min = 64.dp)
                            .clickable {
                                val next = when (playerState.speed) {
                                    1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; else -> 1f
                                }
                                state.player.setSpeed(next)
                            }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "${playerState.speed}x",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text("倍速", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(
                        modifier = Modifier.weight(1f).heightIn(min = 64.dp)
                            .clickable { noteRequest++ }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("✎ 打点", style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold)
                        Text("时间戳笔记", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        SleepTimerButton(
                            sleepAtMs = playerState.sleepAtMs,
                            sleepEndOfEpisode = playerState.sleepEndOfEpisode,
                            onPick = { state.player.setSleepTimer(it) },
                            onPickEndOfEpisode = {
                                state.player.setSleepEndOfEpisode(true)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f).heightIn(min = 64.dp)
                            .clickable(enabled = playerState.hasNext) {
                                state.player.playNext()
                            }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "☰ 待播",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (playerState.upNextCount > 0) {
                                "${playerState.upNextCount} 期"
                            } else {
                                "连播下一期"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                // Favorite stays reachable without breaking the mockup row:
                // tap the star line under tools.
                Row(horizontalArrangement = Arrangement.Center) {
                Text(
                    text = "☰ 选期",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.heightIn(min = 48.dp)
                        .clickable { showPicker = true }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                )
                Text(
                    text = if (isFavorite) "★ 已收藏" else "☆ 收藏这一期",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isFavorite) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.heightIn(min = 48.dp)
                        .clickable {
                            val id = playerState.episodeId ?: return@clickable
                            state.scope.launchFavoriteToggle(state, id, isFavorite)
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                )
                }
                if (showPicker) {
                    EpisodePickerDialog(state, playerState.episodeId,
                        playerState.showTitle) { showPicker = false }
                }
                if (playerState.hasNext) {
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = { state.player.playNext() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp),
                        shape = RoundedCornerShape(99.dp),
                    ) {
                        Icon(AppIcons.Next, contentDescription = null, Modifier.size(28.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "下一期：${displayTitle(playerState.nextTitle)}",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "播完会自动连播下一期。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                NotesSection(state, playerState.episodeId, playerState.positionMs,
                    playerState.durationMs, noteRequest)
                DescriptionSection(state, playerState.episodeId)
                TranscriptSection(state, playerState.episodeId, playerState.positionMs)
                UpNextSection(state)
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private fun kotlinx.coroutines.CoroutineScope.launchFavoriteToggle(
    state: AppState,
    episodeId: String,
    isFavorite: Boolean,
) {
    launch {
        state.repo.setFavorite(episodeId, !isFavorite)
    }
}

@Composable
private fun SeekButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.size(76.dp).clip(CircleShape).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = desc, modifier = Modifier.size(34.dp))
        Text(
            text = "$label 秒",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SleepTimerButton(
    sleepAtMs: Long,
    sleepEndOfEpisode: Boolean = false,
    onPick: (Int) -> Unit,
    onPickEndOfEpisode: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sleepAtMs) {
        while (sleepAtMs > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(15_000)
        }
        nowMs = System.currentTimeMillis()
    }
    val remainingMin = if (sleepAtMs > nowMs) {
        ((sleepAtMs - nowMs + 59_999) / 60_000).toInt()
    } else {
        0
    }

    Box(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .clickable { expanded = true }
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = when {
                    sleepEndOfEpisode -> "☾ 本集停"
                    remainingMin > 0 -> "☾ ${remainingMin} 分"
                    else -> "☾ 定时"
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
            )
            Text("睡眠定时", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = {
                    Text("播完本集停（摇一摇延长10分钟）",
                        style = MaterialTheme.typography.bodyLarge)
                },
                onClick = {
                    onPickEndOfEpisode()
                    expanded = false
                },
                modifier = Modifier.heightIn(min = 60.dp),
            )
            listOf(0, 15, 30, 45, 60).forEach { minutes ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (minutes == 0) "关闭定时" else "$minutes 分钟后停",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    onClick = {
                        onPick(minutes)
                        expanded = false
                    },
                    modifier = Modifier.heightIn(min = 60.dp),
                )
            }
        }
    }
}

/** Manual up-next queue: order, tap to play, move, remove, clear. */
@Composable
private fun UpNextSection(state: AppState) {
    val queue by state.queue.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.List, contentDescription = null, Modifier.size(28.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = "待播列表（${queue.size}）",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.weight(1f))
        if (queue.isNotEmpty()) {
            TextButton(
                onClick = { confirmClear = true },
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text("清空", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    if (queue.isEmpty()) {
        Text(
            text = "期数行左滑加入待播。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
        return
    }
    queue.forEachIndexed { index, row ->
        val episode = row.episode
        Column {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable {
                        state.playEpisode(
                            episode,
                            row.queueShowTitle ?: state.showTitleOf(episode.showUrl),
                            queue.map { it.episode },
                        )
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle(episode.title, row.queueShowTitle ?: ""),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = (row.queueShowTitle ?: "") +
                            " · ${fmtDuration(episode.durationSec)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { state.moveInQueue(episode.id, -1) },
                    enabled = index > 0,
                    modifier = Modifier.size(52.dp),
                ) {
                    Icon(AppIcons.Up, contentDescription = "上移", Modifier.size(28.dp))
                }
                IconButton(
                    onClick = { state.moveInQueue(episode.id, 1) },
                    enabled = index < queue.lastIndex,
                    modifier = Modifier.size(52.dp),
                ) {
                    Icon(AppIcons.Down, contentDescription = "下移", Modifier.size(28.dp))
                }
                IconButton(
                    onClick = { state.removeFromQueue(episode.id) },
                    modifier = Modifier.size(52.dp),
                ) {
                    Icon(
                        AppIcons.Close,
                        contentDescription = "移出待播",
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Hairline()
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空待播列表？", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "共 ${queue.size} 期将移出待播，进度和收藏不受影响。",
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        state.clearQueue()
                        confirmClear = false
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text("清空", style = MaterialTheme.typography.titleMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmClear = false },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text("取消", style = MaterialTheme.typography.titleMedium) }
            },
        )
    }
}

/** Timestamp notes: pin a moment, one line of text, tap to jump back. */
@Composable
private fun NotesSection(
    state: AppState,
    episodeId: String?,
    positionMs: Long,
    durationMs: Long,
    openRequest: Int = 0,
) {
    if (episodeId == null) return
    val notesFlow = remember(episodeId) { state.repo.notes(episodeId) }
    val notes by notesFlow.collectAsState(initial = emptyList())
    var showDialog by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    LaunchedEffect(openRequest) {
        if (openRequest > 0) { draft = ""; showDialog = true }
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Spacer(Modifier.height(16.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "时间戳笔记（${notes.size}）",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = { draft = ""; showDialog = true },
            modifier = Modifier.heightIn(min = 56.dp),
        ) {
            Text(
                "在 ${fmtClock(positionMs)} 打点 ›",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
    if (notes.isNotEmpty() && durationMs > 0) {
        // Marker strip proportional to episode length.
        Box(
            modifier = Modifier.fillMaxWidth().height(28.dp),
        ) {
            notes.forEach { note ->
                val frac = (note.positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = (frac * 300).dp)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary),
                )
            }
        }
    }
    notes.forEach { note ->
        Column {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable { state.player.seekTo(note.positionMs) }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = fmtClock(note.positionMs),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = note.text,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        scope.launch { state.repo.deleteNote(note.id) }
                    },
                    modifier = Modifier.size(52.dp),
                ) {
                    Icon(AppIcons.Close, contentDescription = "删除笔记",
                        Modifier.size(26.dp))
                }
            }
            Hairline()
        }
    }
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = {
                Text("笔记 · ${fmtClock(positionMs)}",
                    style = MaterialTheme.typography.titleLarge)
            },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("一句话记下这个点") },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            state.repo.addNote(
                                episodeId, positionMs,
                                draft.trim().ifEmpty { "打点" },
                            )
                        }
                        showDialog = false
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text("保存", style = MaterialTheme.typography.titleMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDialog = false },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text("取消", style = MaterialTheme.typography.titleMedium) }
            },
        )
    }
}

/** Show notes: timestamp lines become a tappable chapter list; links tappable. */
@Composable
private fun DescriptionSection(state: AppState, episodeId: String?) {
    if (episodeId == null) return
    var description by remember(episodeId) { mutableStateOf("") }
    LaunchedEffect(episodeId) {
        description = state.repo.episode(episodeId)?.description ?: ""
    }
    if (description.isBlank()) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = "本期介绍",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "本期暂无介绍",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
        return
    }
    val clean = remember(description) {
        description
            .replace(Regex("<br\\s*/?>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ").replace("&amp;", "&")
            .trim()
    }
    val chapters = remember(clean) {
        Regex("""(?m)^\s*(?:\[)?(\d{1,2}):(\d{2})(?::(\d{2}))?(?:\])?\s*[-—:：]?\s*(.+)$""")
            .findAll(clean).map { m ->
                val a = m.groupValues[1].toLong()
                val b = m.groupValues[2].toLong()
                val c = m.groupValues[3].toLongOrNull()
                val ms = if (c != null) {
                    ((a * 60 + b) * 60 + c) * 1000
                } else {
                    (a * 60 + b) * 1000
                }
                ms to m.groupValues[4].trim()
            }.filter { it.second.isNotEmpty() }.toList()
    }
    val links = remember(clean) {
        Regex("""https?://[^\s）)】]+""").findAll(clean)
            .map { it.value }.distinct().take(10).toList()
    }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    Spacer(Modifier.height(16.dp))
    Text(
        text = "本期介绍",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth(),
    )
    if (chapters.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        chapters.forEach { (ms, label) ->
            OutlinedButton(
                onClick = { state.player.seekTo(ms) },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    .heightIn(min = 56.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = "${fmtClock(ms)}  $label",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        text = clean.replace(Regex("https?://[^\\s）)】]+"), "")
            .replace(Regex("\\n{3,}"), "\n\n").trim().take(2000),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    )
    if (links.isNotEmpty()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            links.forEach { link ->
                val label = when {
                    "youtube" in link -> "原视频 ›"
                    "comments" in link -> "留言 ›"
                    "firstory" in link -> "Firstory ›"
                    "bilibili" in link -> "B站 ›"
                    else -> link.substringAfter("://").substringBefore("/") + " ›"
                }
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(link) } },
                    modifier = Modifier.heightIn(min = 52.dp),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** C 复古电台 black-vinyl disc, label in A vermilion; spins while playing. */
@Composable
private fun VinylDisc(showTitle: String, isPlaying: Boolean) {
    val rotation = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (true) {
                rotation.animateTo(
                    rotation.value + 360f,
                    androidx.compose.animation.core.tween(
                        12_000,
                        easing = androidx.compose.animation.core.LinearEasing,
                    ),
                )
            }
        }
    }
    Box(
        modifier = Modifier.size(224.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(
            modifier = Modifier.fillMaxSize()
                .graphicsLayer {
                    rotationZ = rotation.value
                },
        ) {
            val r = size.minDimension / 2f
            drawCircle(color = Color(0xFF17130E), radius = r)
            var groove = r * 0.96f
            while (groove > r * 0.46f) {
                drawCircle(
                    color = Color(0xFF2A2118),
                    radius = groove,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f),
                )
                groove -= r * 0.055f
            }
            drawCircle(color = Color(0xFFB4552D), radius = r * 0.42f)
            drawCircle(color = Color(0xFFFCFCF9), radius = r * 0.045f)
        }
        // Label: short name only, source as small sub-line (polish item 1).
        val labelMain = showTitle
            .replace(Regex("[「」『』《》]"), "")
            .substringBefore("搬自").substringBefore(" ").trim()
            .ifEmpty { showTitle }
        val labelSub = if (showTitle.contains("搬自")) {
            "搬自 " + showTitle.substringAfter("搬自").trim()
        } else {
            ""
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 78.dp),
        ) {
            Text(
                text = labelMain,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFF3DC),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (labelSub.isNotEmpty()) {
                Text(
                    text = labelSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFFF3DC).copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

/** C FM line only; tick scale removed in polish item 1. */
@Composable
private fun FmDial(fraction: Float) {
    Text(
        text = "FM 103.3 · 老师电台",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
    )
}

/**
 * Transcript from podcast:transcript when the feed provides one
 * (SRT/VTT/JSON). Presets verified 2026-12-31 carry none, so this
 * shows 本期暂无文稿; never fabricates a transcript by ASR.
 */
@Composable
private fun TranscriptSection(state: AppState, episodeId: String?, positionMs: Long) {
    if (episodeId == null) return
    var transcriptUrl by remember(episodeId) { mutableStateOf("") }
    var segments by remember(episodeId) {
        mutableStateOf<List<Pair<Long, String>>>(emptyList())
    }
    var loadError by remember(episodeId) { mutableStateOf("") }
    var query by remember(episodeId) { mutableStateOf("") }
    LaunchedEffect(episodeId) {
        transcriptUrl = state.repo.episode(episodeId)?.transcriptUrl ?: ""
        if (transcriptUrl.isNotEmpty()) {
            segments = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO,
            ) {
                runCatching { fetchTranscript(transcriptUrl) }
                    .onFailure { loadError = it.message ?: "文稿抓取失败" }
                    .getOrDefault(emptyList())
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Text(
        text = "本期文稿",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(6.dp))
    when {
        transcriptUrl.isEmpty() -> Text(
            text = "本期暂无文稿",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
        loadError.isNotEmpty() -> Text(
            text = "文稿抓取失败：$loadError",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.fillMaxWidth(),
        )
        segments.isEmpty() -> Text(
            text = "正在抓取文稿…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
        else -> {
            androidx.compose.material3.OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("在文稿里搜关键词") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(8.dp))
            val shown = if (query.isBlank()) {
                segments
            } else {
                segments.filter { it.second.contains(query.trim(), ignoreCase = true) }
            }
            if (shown.isEmpty()) {
                Text(
                    text = "文稿里没有「${query.trim()}」。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            shown.take(300).forEach { (ms, text) ->
                val current = positionMs in ms until ms + 30_000
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable { state.player.seekTo(ms) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = fmtClock(ms),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

private fun fetchTranscript(url: String): List<Pair<Long, String>> {
    val conn = (java.net.URL(url).openConnection()
        as java.net.HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", "TeacherPodcast/0.3.2 (Android)")
    }
    val text = conn.inputStream.bufferedReader().use { it.readText() }
    conn.disconnect()
    // JSON segments: {"segments":[{"start":1.2,"body":"..."}]}
    if (text.trimStart().startsWith("{")) {
        val arr = org.json.JSONObject(text).optJSONArray("segments")
            ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val seg = arr.getJSONObject(i)
                val start = (seg.optDouble("startTime", seg.optDouble("start", 0.0))
                    * 1000).toLong()
                val body = seg.optString("body", seg.optString("text"))
                if (body.isNotEmpty()) add(start to body)
            }
        }
    }
    // SRT / VTT cue blocks.
    val timeRe = Regex(
        """(?:(\d+):)?(\d{1,2}):(\d{2})[.,](\d{1,3})\s*-->""",
    )
    val out = mutableListOf<Pair<Long, String>>()
    var currentMs: Long? = null
    val buf = StringBuilder()
    fun flush() {
        val ms = currentMs
        val body = buf.toString().trim()
        if (ms != null && body.isNotEmpty()) out += ms to body
        buf.clear()
    }
    text.lines().forEach { line ->
        val m = timeRe.find(line)
        when {
            m != null -> {
                flush()
                val h = m.groupValues[1].toLongOrNull() ?: 0
                val min = m.groupValues[2].toLong()
                val sec = m.groupValues[3].toLong()
                currentMs = ((h * 60 + min) * 60 + sec) * 1000
            }
            line.isBlank() -> flush()
            line.startsWith("WEBVTT") || line.all { it.isDigit() } -> Unit
            else -> buf.append(line.trim()).append(" ")
        }
    }
    flush()
    return out
}

@Composable
private fun EpisodePickerDialog(
    state: AppState,
    currentId: String?,
    showTitle: String,
    onClose: () -> Unit,
) {
    val showUrl = currentId?.substringBeforeLast("|") ?: ""
    val episodes by state.repo.episodes(showUrl)
        .collectAsState(initial = emptyList())
    val sorted = remember(episodes) { episodes.sortedByDescending { it.pubDate } }
    val listState = rememberLazyListState()
    LaunchedEffect(sorted) {
        val i = sorted.indexOfFirst { it.id == currentId }
        if (i > 0) listState.scrollToItem(i)
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("选期 · $showTitle（${sorted.size}）") },
        text = {
            LazyColumn(state = listState, modifier = Modifier.heightIn(max = 520.dp)) {
                items(sorted, key = { it.id }) { ep ->
                    val current = ep.id == currentId
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .clickable {
                                state.playEpisode(ep, showTitle, sorted)
                                onClose()
                            }
                            .padding(vertical = 10.dp),
                    ) {
                        Text(
                            text = (if (current) "▶ " else "") + ep.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                            color = if (current) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = fmtDate(ep.pubDate) +
                                if (ep.played) " · 已听" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("关闭") }
        },
    )
}
