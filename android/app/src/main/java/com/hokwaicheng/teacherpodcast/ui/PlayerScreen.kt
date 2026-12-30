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
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
    val continueEpisode by state.continueEpisode.collectAsState()
    val favorites by state.favorites.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
        // Frosted-glass backdrop: blurred cover art under a scrim,
        // used only here (bottom bar stays solid).
        if (playerState.imageUrl.isNotEmpty()) {
            AsyncImage(
                model = playerState.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(64.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.78f)),
            )
        }

        if (playerState.episodeId == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(text = "播放器", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(16.dp))
                val episode = continueEpisode
                if (episode != null) {
                    Text(
                        text = "上次听到：${episode.title}",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = {
                            state.playEpisode(episode, state.showTitleOf(episode.showUrl))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 72.dp),
                    ) {
                        Icon(AppIcons.Play, contentDescription = null, Modifier.size(32.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "继续播放",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Text(
                        text = "还没有在播的节目。到「节目」里挑一期点开。",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = { state.tab = Tab.Shows },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 72.dp),
                    ) {
                        Text(
                            text = "去挑一期",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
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
            val remainingMs = (durationMs - shownPositionMs).coerceAtLeast(0)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CoverImage(playerState.imageUrl, 240.dp)
                Spacer(Modifier.height(24.dp))
                Text(
                    text = playerState.title,
                    style = MaterialTheme.typography.titleLarge,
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
                        text = "已播 ${fmtClock(shownPositionMs)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "剩余 ${fmtClock(remainingMs)}",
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
                        modifier = Modifier.size(96.dp),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            // Dimmed a notch so the big button is not glaring at night.
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                            contentColor = MaterialTheme.colorScheme.onPrimary,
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

                // Speed gets its own full-width row of large segments.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(1f, 1.25f, 1.5f, 2f).forEach { speed ->
                        val selected = playerState.speed == speed
                        Button(
                            onClick = { state.player.setSpeed(speed) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 60.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = if (selected) {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            } else {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        ) {
                            Text(
                                text = if (speed == 1f) "1x" else "${speed}x",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))

                // Sleep timer + favorite: two large buttons, not a squeezed row.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SleepTimerButton(
                        sleepAtMs = playerState.sleepAtMs,
                        onPick = { state.player.setSleepTimer(it) },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            val id = playerState.episodeId ?: return@OutlinedButton
                            state.scope.launchFavoriteToggle(state, id, isFavorite)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 64.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Star,
                            contentDescription = null,
                            tint = if (isFavorite) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isFavorite) "已收藏" else "收藏",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                if (playerState.hasNext) {
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = { state.player.playNext() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(AppIcons.Next, contentDescription = null, Modifier.size(28.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "下一期：${playerState.nextTitle}",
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
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "息屏、锁屏、通知栏和耳机线控都能控制播放。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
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
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(76.dp),
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, modifier = Modifier.size(40.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun SleepTimerButton(
    sleepAtMs: Long,
    onPick: (Int) -> Unit,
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
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(AppIcons.Timer, contentDescription = null, Modifier.size(28.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (remainingMin > 0) "定时 ${remainingMin}分钟后停" else "定时关闭",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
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
