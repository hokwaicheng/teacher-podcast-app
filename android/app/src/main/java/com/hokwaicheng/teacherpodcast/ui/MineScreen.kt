package com.hokwaicheng.teacherpodcast.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Switch
import androidx.compose.ui.platform.LocalContext
import com.hokwaicheng.teacherpodcast.AppState
import com.hokwaicheng.teacherpodcast.update.Changelog

@Composable
fun MineScreen(state: AppState) {
    if (state.showHistoryPage) {
        HistoryScreen(state)
        return
    }
    val favorites by state.favorites.collectAsState()
    val downloads by state.downloads.collectAsState()
    val downloadProgress by state.downloadsManager.progress.collectAsState()
    val playerState by state.player.state.collectAsState()
    var showChangelog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var pendingExportKind by remember { mutableStateOf("json") }
    var pendingImportKind by remember { mutableStateOf("json") }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri != null) {
            state.exportBackup(pendingExportKind) { text ->
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(text.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.readText() ?: ""
            }.getOrDefault("")
            if (text.isNotEmpty()) state.importBackup(pendingImportKind, text)
        }
    }

    val shows by state.shows.collectAsState()
    val notes by state.allNotes.collectAsState()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 26.dp),
    ) {
        item {
            Text(text = "我的", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "老师播客 · v${state.currentVersion}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            // A .stat: 2dp ink top rule, three numbers, hairline bottom.
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface, thickness = 2.dp)
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${shows.size}", style = MaterialTheme.typography.titleLarge)
                    Text("订阅节目", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("${favorites.size}", style = MaterialTheme.typography.titleLarge)
                    Text("收藏期数", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("${notes.size}", style = MaterialTheme.typography.titleLarge)
                    Text("时间戳笔记", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Hairline()
        }

        item {
            val historyCount by state.history.collectAsState()
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable { state.showHistoryPage = true }
                    .padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "播放历史",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${historyCount.size} 期 ›",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Hairline()
        }

        item {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                    Text(text = "外观", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "浅色是克制留白（默认），深色是同一版式的夜色版；跟随系统则随手机走。",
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
            Hairline()
        }

        item {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                    Text(text = "听感", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("跳过空白", style = MaterialTheme.typography.bodyLarge)
                            Text("自动剪掉停顿，节目听得更快",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.skipSilence,
                            onCheckedChange = { state.updateSkipSilence(it) },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("人声加强", style = MaterialTheme.typography.bodyLarge)
                            Text("嘉宾声音小自动拉平，开车听更清楚",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.voiceBoost,
                            onCheckedChange = { state.updateVoiceBoost(it) },
                        )
                    }
                    Text(
                        text = "每节目倍速、跳片头片尾在节目期数页设置；" +
                            "暂停久了恢复播放会自动退几秒。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
            }
            Hairline()
        }

        item {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                    Text(text = "备份与笔记", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "完整备份含订阅、进度、收藏、时间戳笔记；" +
                            "OPML 只含订阅，可导入其他播客应用。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            shape = RoundedCornerShape(99.dp),
                            onClick = {
                                pendingExportKind = "json"
                                exportLauncher.launch("老师播客备份.json")
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 60.dp),
                        ) { Text("导出备份", style = MaterialTheme.typography.titleMedium) }
                        OutlinedButton(
                            shape = RoundedCornerShape(99.dp),
                            onClick = {
                                pendingImportKind = "json"
                                importLauncher.launch(arrayOf("*/*"))
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 60.dp),
                        ) { Text("导入备份", style = MaterialTheme.typography.titleMedium) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            shape = RoundedCornerShape(99.dp),
                            onClick = {
                                pendingExportKind = "opml"
                                exportLauncher.launch("老师播客订阅.opml")
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 60.dp),
                        ) { Text("导出 OPML", style = MaterialTheme.typography.titleMedium) }
                        OutlinedButton(
                            shape = RoundedCornerShape(99.dp),
                            onClick = {
                                pendingImportKind = "opml"
                                importLauncher.launch(arrayOf("*/*"))
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 60.dp),
                        ) { Text("导入 OPML", style = MaterialTheme.typography.titleMedium) }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        shape = RoundedCornerShape(99.dp),
                        onClick = {
                            val send = android.content.Intent(
                                android.content.Intent.ACTION_SEND,
                            ).apply {
                                type = "text/plain"
                                putExtra(
                                    android.content.Intent.EXTRA_TEXT,
                                    state.notesExportText(),
                                )
                            }
                            context.startActivity(
                                android.content.Intent.createChooser(send, "导出时间戳笔记"),
                            )
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                    ) {
                        Text(
                            "导出时间戳笔记（${state.allNotes.collectAsState().value.size} 条）",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    state.backupMessage?.let { msg ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
            }
            Hairline()
        }

        item {
            SectionHeader("收藏", "${favorites.size} 期")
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
                showTitle = state.showTitleOf(episode.showUrl),
                isCurrent = episode.id == playerState.episodeId,
                isPlaying = episode.id == playerState.episodeId && playerState.isPlaying,
                onClick = { state.playEpisode(episode, state.showTitleOf(episode.showUrl), favorites) },
                onToggleFavorite = { state.toggleFavorite(episode) },
                onAddToQueue = { state.addToQueue(episode, front = false) },
                onPlayNext = { state.addToQueue(episode, front = true) },
            )
        }

        item {
            val done = downloads.filter { it.downloadState == 2 }
            val totalMb = done.sumOf { it.downloadBytes } / 1024 / 1024
            SectionHeader("离线下载", "已下 ${done.size} 期 · ${totalMb} MB")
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
                showTitle = state.showTitleOf(episode.showUrl),
                isCurrent = episode.id == playerState.episodeId,
                isPlaying = episode.id == playerState.episodeId && playerState.isPlaying,
                onClick = { state.playEpisode(episode, state.showTitleOf(episode.showUrl), downloads) },
                onToggleFavorite = { state.toggleFavorite(episode) },
                downloadProgress = downloadProgress[episode.id],
                onDownload = { state.downloadEpisode(episode) },
                onDeleteDownload = { state.deleteDownload(episode) },
                onAddToQueue = { state.addToQueue(episode, front = false) },
                onPlayNext = { state.addToQueue(episode, front = true) },
            )
        }

        item {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                    Text(text = "关于", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clickable { showChangelog = true }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "版本记录",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "历版更新内容",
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
            Hairline()
        }
    }

    if (showChangelog) {
        AlertDialog(
            onDismissRequest = { showChangelog = false },
            title = { Text("版本记录", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Changelog.entries.forEach { entry ->
                        Text(
                            text = "v${entry.version} · ${entry.date}" +
                                if (entry.version == state.currentVersion) "（当前）" else "",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = entry.notes,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showChangelog = false },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text("知道了", style = MaterialTheme.typography.titleMedium) }
            },
        )
    }
}
