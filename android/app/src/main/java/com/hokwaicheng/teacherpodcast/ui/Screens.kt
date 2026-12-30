package com.hokwaicheng.teacherpodcast.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hokwaicheng.teacherpodcast.AppState
import com.hokwaicheng.teacherpodcast.data.EpisodeEntity
import com.hokwaicheng.teacherpodcast.data.SearchResult
import com.hokwaicheng.teacherpodcast.data.ShowEntity
import java.util.Calendar
import kotlinx.coroutines.launch

@Composable
fun CoverImage(url: String, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (url.isNotEmpty()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = AppIcons.Play,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(size / 2),
            )
        }
    }
}

@Composable
fun HomeScreen(state: AppState) {
    val shows by state.shows.collectAsState()
    val counts by state.episodeCounts.collectAsState()
    val continueEpisode by state.continueEpisode.collectAsState()
    val history by state.history.collectAsState()
    var confirmClearHistory by remember { mutableStateOf(false) }
    val refreshing by state.repo.refreshing.collectAsState()
    val countByUrl = counts.associate { it.showUrl to it.count }
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text(text = greeting(hour), style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "夜里听节目，息屏也能播。",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            val episode = continueEpisode
            if (episode != null) {
                // Whole card is the tap target: one tap resumes playback.
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            state.playEpisode(episode, state.showTitleOf(episode.showUrl))
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "继续收听",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoverImage(episode.imageUrl, 72.dp)
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = episode.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))
                                val remainingMs =
                                    (episode.durationSec * 1000 - episode.positionMs)
                                        .coerceAtLeast(0)
                                Text(
                                    text = "${state.showTitleOf(episode.showUrl)} · " +
                                        "剩余 ${fmtClock(remainingMs)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        val fraction = if (episode.durationSec > 0) {
                            (episode.positionMs.toFloat() / (episode.durationSec * 1000))
                                .coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                state.playEpisode(episode, state.showTitleOf(episode.showUrl))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp),
                        ) {
                            Icon(AppIcons.Play, contentDescription = null, Modifier.size(30.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "继续播放",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(text = "继续收听", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "还没有听到一半的节目。到「节目」里挑一期，点开就播。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "最近播放",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { confirmClearHistory = true }) {
                        Text("清空", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            items(history, key = { "history-" + it.id }) { episode ->
                HistoryRow(
                    state = state,
                    episode = episode,
                    onClick = {
                        state.playEpisode(episode, state.showTitleOf(episode.showUrl))
                    },
                    onDelete = { state.deleteHistoryEntry(episode) },
                )
            }
        }

        item {
            Text(text = "我的节目", style = MaterialTheme.typography.titleLarge)
        }

        items(shows, key = { it.rssUrl }) { show ->
            ShowRow(
                show = show,
                episodeCount = countByUrl[show.rssUrl] ?: 0,
                refreshing = show.rssUrl in refreshing,
                onClick = { state.openShow(show.rssUrl) },
            )
        }

        item {
            OutlinedButton(
                onClick = { state.showAddDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp),
            ) {
                Icon(AppIcons.Add, contentDescription = null, Modifier.size(28.dp))
                Spacer(Modifier.width(8.dp))
                Text(text = "添加节目", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "可搜节目名订阅，也可粘 RSS / B站 UP主链接 / 喜马拉雅专辑链接。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("清空播放历史？") },
            text = {
                Text(
                    "最近播放记录会全部删掉，各期的续播进度也会清零；" +
                        "收藏和节目订阅不受影响。",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    state.clearHistory()
                    confirmClearHistory = false
                }) { Text("清空", style = MaterialTheme.typography.titleMedium) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text("取消", style = MaterialTheme.typography.titleMedium)
                }
            },
        )
    }
}

/** One playback-history row: tap resumes, X removes the entry. */
@Composable
private fun HistoryRow(
    state: AppState,
    episode: EpisodeEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverImage(episode.imageUrl, 56.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                val remainingMs =
                    (episode.durationSec * 1000 - episode.positionMs).coerceAtLeast(0)
                val progressText = when {
                    episode.played || remainingMs == 0L && episode.durationSec > 0 ->
                        "已听完"
                    episode.positionMs > 0 ->
                        "听到 ${fmtClock(episode.positionMs)} · 剩余 ${fmtClock(remainingMs)}"
                    else -> "未开始"
                }
                Text(
                    text = "${state.showTitleOf(episode.showUrl)} · " +
                        "${fmtPlayedAt(episode.lastPlayedAt)} · $progressText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(56.dp)) {
                Icon(
                    imageVector = AppIcons.Close,
                    contentDescription = "删除这条历史",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

@Composable
private fun ShowRow(
    show: ShowEntity,
    episodeCount: Int,
    refreshing: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverImage(show.imageUrl, 64.dp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = show.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        refreshing && episodeCount == 0 -> "正在抓取期数…"
                        episodeCount > 0 -> "$episodeCount 期 · 点开搜嘉宾、翻期数"
                        else -> "暂无期数，点开重试"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (show.author.isNotEmpty()) {
                    Text(
                        text = show.author,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (refreshing) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
            }
        }
    }
}

@Composable
fun ShowsScreen(state: AppState) {
    val selected = state.selectedShowUrl
    if (selected == null) {
        ShowListScreen(state)
    } else {
        EpisodeListScreen(state, selected)
    }
}

@Composable
private fun ShowListScreen(state: AppState) {
    val shows by state.shows.collectAsState()
    val counts by state.episodeCounts.collectAsState()
    val refreshing by state.repo.refreshing.collectAsState()
    val countByUrl = counts.associate { it.showUrl to it.count }
    var query by remember { mutableStateOf(state.searchQuery) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Text(text = "节目", style = MaterialTheme.typography.headlineMedium) }

        // Search-by-name entry, right at the top of the Shows tab.
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text("搜节目名，如：半拿铁", style = MaterialTheme.typography.bodyLarge)
                        },
                        leadingIcon = {
                            Icon(AppIcons.Search, contentDescription = null, Modifier.size(28.dp))
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { state.searchShows(query) },
                        ),
                    )
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { state.searchShows(query) },
                        enabled = !state.searching && query.isNotBlank(),
                        modifier = Modifier.heightIn(min = 64.dp),
                    ) {
                        Text("搜索", style = MaterialTheme.typography.titleMedium)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "搜播客和喜马拉雅专辑，点订阅即可；B站 UP主请点下方添加节目粘链接。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.searching) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("正在搜索…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                state.searchMessage?.let { msg ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        if (state.searchResults.isNotEmpty()) {
            item {
                Text(
                    text = "搜索结果 ${state.searchResults.size} 个",
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(state.searchResults, key = { it.feedUrl }) { result ->
                SearchResultRow(
                    result = result,
                    subscribed = shows.any { it.rssUrl == result.feedUrl },
                    subscribing = state.subscribingFeed == result.feedUrl,
                    onSubscribe = { state.subscribeSearchResult(result) },
                )
            }
        }

        item { Text(text = "已订阅 ${shows.size} 个", style = MaterialTheme.typography.titleLarge) }
        items(shows, key = { it.rssUrl }) { show ->
            ShowRow(
                show = show,
                episodeCount = countByUrl[show.rssUrl] ?: 0,
                refreshing = show.rssUrl in refreshing,
                onClick = { state.openShow(show.rssUrl) },
            )
        }
        item {
            OutlinedButton(
                onClick = { state.showAddDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp),
            ) {
                Icon(AppIcons.Add, contentDescription = null, Modifier.size(28.dp))
                Spacer(Modifier.width(8.dp))
                Text(text = "添加节目（RSS / B站 / 喜马拉雅链接）", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    result: SearchResult,
    subscribed: Boolean,
    subscribing: Boolean,
    onSubscribe: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverImage(result.artworkUrl, 64.dp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = listOf(result.author, result.source, "${result.episodeCount} 期")
                        .filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = onSubscribe,
                enabled = !subscribed && !subscribing,
                modifier = Modifier.heightIn(min = 60.dp),
            ) {
                Text(
                    text = when {
                        subscribed -> "已订阅"
                        subscribing -> "订阅中…"
                        else -> "订阅"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun EpisodeListScreen(state: AppState, showUrl: String) {
    val shows by state.shows.collectAsState()
    val show = shows.firstOrNull { it.rssUrl == showUrl }
    val episodesFlow = remember(showUrl) { state.repo.episodes(showUrl) }
    val episodes by episodesFlow.collectAsState(initial = emptyList())
    val refreshing by state.repo.refreshing.collectAsState()
    val errors by state.repo.errors.collectAsState()
    val playerState by state.player.state.collectAsState()
    var query by remember(showUrl) { mutableStateOf("") }

    val filtered = remember(episodes, query) {
        val q = query.trim()
        if (q.isEmpty()) episodes else episodes.filter { it.title.contains(q, ignoreCase = true) }
    }
    val isRefreshing = showUrl in refreshing
    val error = errors[showUrl]
    val downloadProgress by state.downloadsManager.progress.collectAsState()

    // Presets are subscription entries only: fetch episodes on first open.
    LaunchedEffect(showUrl) {
        if (episodes.isEmpty() && !isRefreshing) {
            state.repo.refreshInBackground(showUrl)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 12.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { state.selectedShowUrl = null },
                modifier = Modifier.size(56.dp),
            ) {
                Icon(AppIcons.Back, contentDescription = "返回节目列表", Modifier.size(30.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = show?.title ?: "节目",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (episodes.isEmpty()) {
                        if (isRefreshing) "正在抓取…" else "暂无期数"
                    } else {
                        "共 ${episodes.size} 期"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isRefreshing) {
                CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 3.dp)
            } else {
                IconButton(
                    onClick = { state.repo.refreshInBackground(showUrl) },
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(AppIcons.Refresh, contentDescription = "刷新", Modifier.size(28.dp))
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            placeholder = { Text("搜嘉宾，如：朱延平", style = MaterialTheme.typography.bodyLarge) },
            leadingIcon = { Icon(AppIcons.Search, contentDescription = null, Modifier.size(28.dp)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(AppIcons.Close, contentDescription = "清空搜索", Modifier.size(26.dp))
                    }
                }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
        )

        when {
            episodes.isEmpty() && isRefreshing -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(Modifier.size(48.dp), strokeWidth = 4.dp)
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "第一次打开，正在抓取全部期数…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            episodes.isEmpty() && error != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "抓取失败：$error",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = { state.repo.refreshInBackground(showUrl) },
                        modifier = Modifier.heightIn(min = 60.dp),
                    ) {
                        Text("重试", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            filtered.isEmpty() -> {
                Text(
                    text = "没有找到含「${query.trim()}」的期数。",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
            else -> {
                if (query.isNotBlank()) {
                    Text(
                        text = "找到 ${filtered.size} 期",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { episode ->
                        EpisodeRow(
                            episode = episode,
                            isCurrent = episode.id == playerState.episodeId,
                            isPlaying = episode.id == playerState.episodeId &&
                                playerState.isPlaying,
                            onClick = {
                                state.playEpisode(episode, show?.title ?: "")
                            },
                            onToggleFavorite = { state.toggleFavorite(episode) },
                            downloadProgress = downloadProgress[episode.id],
                            onDownload = { state.downloadEpisode(episode) },
                            onDeleteDownload = { state.deleteDownload(episode) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EpisodeRow(
    episode: EpisodeEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    downloadProgress: Float? = null,
    onDownload: (() -> Unit)? = null,
    onDeleteDownload: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                val status = when {
                    isPlaying -> "正在播放"
                    episode.downloadState == 2 -> "已下载 · 离线可播"
                    episode.played -> "已听 ✓"
                    episode.positionMs > 5000 && episode.durationSec > 0 -> {
                        val pct = (episode.positionMs * 100 / (episode.durationSec * 1000))
                            .coerceIn(1, 99)
                        "听到 $pct%"
                    }
                    else -> "未听"
                }
                Text(
                    text = "${fmtDate(episode.pubDate)} · ${fmtDuration(episode.durationSec)} · $status",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onDownload != null) {
                when {
                    downloadProgress != null -> {
                        Box(
                            modifier = Modifier.size(52.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                progress = { downloadProgress },
                                modifier = Modifier.size(30.dp),
                                strokeWidth = 3.dp,
                            )
                        }
                    }
                    episode.downloadState == 2 -> {
                        IconButton(
                            onClick = { onDeleteDownload?.invoke() },
                            modifier = Modifier.size(52.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Check,
                                contentDescription = "已下载，点按删除下载",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    else -> {
                        IconButton(onClick = onDownload, modifier = Modifier.size(52.dp)) {
                            Icon(
                                imageVector = AppIcons.Download,
                                contentDescription = if (episode.downloadState == 3) {
                                    "下载失败，点按重试"
                                } else {
                                    "下载这一期"
                                },
                                tint = if (episode.downloadState == 3) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(52.dp)) {
                Icon(
                    imageVector = AppIcons.Star,
                    contentDescription = if (episode.favorite) "取消收藏" else "收藏",
                    tint = if (episode.favorite) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

@Composable
fun AddShowDialog(state: AppState) {
    var url by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!busy) state.showAddDialog = false },
        title = { Text("添加节目", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(
                    text = "粘 RSS 地址、B站 UP主主页链接或 UID、喜马拉雅专辑链接，" +
                        "添加后出现在节目列表里。B站源可能不稳定；" +
                        "喜马拉雅付费专辑只播免费集。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        error = null
                    },
                    placeholder = { Text("RSS / space.bilibili.com/… / ximalaya.com/album/…") },
                    singleLine = false,
                    maxLines = 3,
                    enabled = !busy,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (busy) {
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("正在抓取这个节目…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                error?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && url.isNotBlank(),
                modifier = Modifier.heightIn(min = 56.dp),
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        val result = state.repo.addShow(url)
                        busy = false
                        result.onSuccess {
                            state.showAddDialog = false
                            val normalized =
                                com.hokwaicheng.teacherpodcast.data.Repo
                                    .normalizeInput(url) ?: url.trim()
                            state.openShow(normalized)
                        }.onFailure {
                            error = it.message ?: "添加失败"
                        }
                    }
                },
            ) {
                Text("添加", style = MaterialTheme.typography.titleMedium)
            }
        },
        dismissButton = {
            TextButton(
                enabled = !busy,
                modifier = Modifier.heightIn(min = 56.dp),
                onClick = { state.showAddDialog = false },
            ) {
                Text("取消", style = MaterialTheme.typography.titleMedium)
            }
        },
    )
}
