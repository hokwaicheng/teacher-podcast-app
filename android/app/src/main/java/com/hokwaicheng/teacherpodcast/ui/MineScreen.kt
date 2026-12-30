package com.hokwaicheng.teacherpodcast.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hokwaicheng.teacherpodcast.AppState

@Composable
fun MineScreen(state: AppState) {
    val favorites by state.favorites.collectAsState()
    val downloads by state.downloads.collectAsState()
    val downloadProgress by state.downloadsManager.progress.collectAsState()
    val playerState by state.player.state.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Text(text = "我的", style = MaterialTheme.typography.headlineMedium) }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(text = "外观", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "浅色是账本米纸，深色是深绿夜色；跟随系统则随手机走。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    ThemeMode.entries.forEach { mode ->
                        val selected = state.themeMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .clickable { state.updateThemeMode(mode) }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                },
                                modifier = Modifier.weight(1f),
                            )
                            if (selected) {
                                Icon(
                                    imageVector = AppIcons.Check,
                                    contentDescription = "已选",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "收藏 ${favorites.size} 期",
                style = MaterialTheme.typography.titleLarge,
            )
            if (favorites.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "在期数列表或播放器里点星标，就能把喜欢的期收进来。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(favorites, key = { it.id }) { episode ->
            EpisodeRow(
                episode = episode,
                isCurrent = episode.id == playerState.episodeId,
                isPlaying = episode.id == playerState.episodeId && playerState.isPlaying,
                onClick = { state.playEpisode(episode, state.showTitleOf(episode.showUrl)) },
                onToggleFavorite = { state.toggleFavorite(episode) },
            )
        }

        item {
            val done = downloads.filter { it.downloadState == 2 }
            val totalMb = done.sumOf { it.downloadBytes } / 1024 / 1024
            Text(
                text = "已下载 ${done.size} 期 · 共 ${totalMb}MB",
                style = MaterialTheme.typography.titleLarge,
            )
            if (downloads.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "在期数列表点下载图标，下载后断网也能听；在这里可删除下载。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(downloads, key = { "dl-" + it.id }) { episode ->
            EpisodeRow(
                episode = episode,
                isCurrent = episode.id == playerState.episodeId,
                isPlaying = episode.id == playerState.episodeId && playerState.isPlaying,
                onClick = { state.playEpisode(episode, state.showTitleOf(episode.showUrl)) },
                onToggleFavorite = { state.toggleFavorite(episode) },
                downloadProgress = downloadProgress[episode.id],
                onDownload = { state.downloadEpisode(episode) },
                onDeleteDownload = { state.deleteDownload(episode) },
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(text = "关于", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "老师播客 v${state.currentVersion}。已预置多个节目和 B站历史 UP主，" +
                            "可搜节目名订阅，也可粘 RSS / B站 / 喜马拉雅链接添加；" +
                            "进度存在手机本地，杀掉重开也能续播。B站源可能不稳定。" +
                            "打开应用会自动检查新版，也可在这里手动检查；" +
                            "下载在应用内完成，安装最后一步需您点确认。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clickable(enabled = !state.updateChecking) {
                                state.checkForUpdate(manual = true)
                            }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (state.updateChecking) "正在检查…" else "检查更新",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "当前 v${state.currentVersion}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    state.updateMessage?.let { msg ->
                        if (!state.showUpdatePrompt) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(0.dp))
        }
    }
}
