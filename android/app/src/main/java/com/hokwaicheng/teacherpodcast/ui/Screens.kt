package com.hokwaicheng.teacherpodcast.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hokwaicheng.teacherpodcast.AppState
import com.hokwaicheng.teacherpodcast.Tab
import com.hokwaicheng.teacherpodcast.EpisodeSort
import com.hokwaicheng.teacherpodcast.ShowSort
import com.hokwaicheng.teacherpodcast.data.EpisodeEntity
import com.hokwaicheng.teacherpodcast.data.Catalog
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

/** Grid cover: real artwork, else a text cover in a muted palette. */
@Composable
fun ShowCover(show: ShowEntity) {
    val palette = listOf(
        Color(0xFF2F5D50) to Color(0xFFF5F1E8),
        Color(0xFFDCE9F5) to Color(0xFF24507A),
        Color(0xFF3A2E28) to Color(0xFFE8D9C4),
        Color(0xFFEFE6D8) to Color(0xFF7A5A2E),
        Color(0xFFF3E3D8) to Color(0xFF9A4A24),
        Color(0xFF2A2A2A) to Color(0xFFF5F1E8),
    )
    val (bg, fg) = palette[Math.floorMod(show.title.hashCode(), palette.size)]
    Box(
        modifier = Modifier.fillMaxWidth().aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        if (show.imageUrl.isNotEmpty()) {
            AsyncImage(
                model = show.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = show.title.replace(Regex("[「」『』]"), ""),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = fg,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(6.dp),
            )
        }
    }
}

/** A 克制留白: hairline instead of cards (design-demos/A .row border). */
@Composable
fun Hairline() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
}

/** A .sec: 16sp bold title, vermilion action text on the right. */
@Composable
fun SectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clickable(enabled = onAction != null) { onAction?.invoke() }
                    .padding(horizontal = 4.dp, vertical = 10.dp),
            )
        }
    }
}

/** A .mini/.pbtn: the only right-side control — one circular play key. */
@Composable
fun PlayCircle(isPlaying: Boolean, filled: Boolean = false, size: Int = 46, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(
                if (filled) MaterialTheme.colorScheme.primary else Color.Transparent,
            )
            .border(
                width = 1.5.dp,
                color = if (filled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isPlaying) AppIcons.Pause else AppIcons.Play,
            contentDescription = if (isPlaying) "暂停" else "播放",
            tint = if (filled) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size((size * 0.45f).dp),
        )
    }
}

/** A .search: filled #F1F0E8 rounded field, no outline box. */
@Composable
fun ASearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = {
            Text(
                placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        leadingIcon = {
            Icon(AppIcons.Search, contentDescription = null, Modifier.size(24.dp))
        },
        trailingIcon = if (onClear != null && value.isNotEmpty()) {
            {
                IconButton(onClick = onClear) {
                    Icon(AppIcons.Close, contentDescription = "清空搜索", Modifier.size(22.dp))
                }
            }
        } else {
            null
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
    )
}


@Composable
fun HomeScreen(state: AppState) {
    val shows by state.shows.collectAsState()
    val counts by state.episodeCounts.collectAsState()
    val continueEpisode by state.continueEpisode.collectAsState()
    val history by state.history.collectAsState()
    val refreshing by state.repo.refreshing.collectAsState()
    val newCounts by state.newCounts.collectAsState()
    val playerState by state.player.state.collectAsState()
    val countByUrl = counts.associate { it.showUrl to it.count }
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 26.dp),
    ) {
        // A home: small greeting, 27sp two-line headline, no card anywhere.
        item {
            Text(
                text = greeting(hour),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (continueEpisode != null) "接着昨晚\n没听完的。" else "挑一期，\n慢慢听。",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(22.dp))
        }

        item {
            val episode = continueEpisode
            // A .cont: 2dp ink top rule, show/date small, title 21sp,
            // 3dp vermilion progress, black circle play + resume text.
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface, thickness = 2.dp)
            Spacer(Modifier.height(16.dp))
            if (episode != null) {
                val remainingMs = (episode.durationSec * 1000 - episode.positionMs)
                    .coerceAtLeast(0)
                Text(
                    text = "${state.showTitleOf(episode.showUrl)} · ${fmtDate(episode.pubDate)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = displayTitle(episode.title, state.showTitleOf(episode.showUrl)),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "听到 ${fmtClock(episode.positionMs)} · 还剩 ${fmtClock(remainingMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                val fraction = if (episode.durationSec > 0) {
                    (episode.positionMs.toFloat() / (episode.durationSec * 1000))
                        .coerceIn(0f, 1f)
                } else {
                    0f
                }
                Box(
                    modifier = Modifier.fillMaxWidth().height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(fraction).height(3.dp)
                            .background(MaterialTheme.colorScheme.secondary),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlayCircle(
                        isPlaying = playerState.episodeId == episode.id &&
                            playerState.isPlaying,
                        filled = true,
                        size = 56,
                    ) {
                        if (playerState.episodeId == episode.id) {
                            state.player.togglePlayPause()
                        } else {
                            state.playEpisode(
                                episode, state.showTitleOf(episode.showUrl), history,
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "继续播放",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${playerState.speed}x" +
                                if (state.skipSilence) " · 跳过空白开" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Text(
                    text = "还没有听到一半的节目。到「节目」里挑一期，点开就播。",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        if (history.isNotEmpty()) {
            item {
                SectionHeader("最近", "全部历史 ›") {
                    state.showHistoryPage = true
                    state.tab = Tab.Mine
                }
            }
            items(history.take(2), key = { "history-" + it.id }) { episode ->
                HistoryRow(
                    state = state,
                    episode = episode,
                    isPlaying = playerState.episodeId == episode.id && playerState.isPlaying,
                    onClick = {
                        if (playerState.episodeId == episode.id) {
                            state.player.togglePlayPause()
                        } else {
                            state.playEpisode(
                                episode, state.showTitleOf(episode.showUrl), history,
                            )
                        }
                    },
                    onDelete = { state.deleteHistoryEntry(episode) },
                )
            }
        }

        // 今日更新 only when there is something new (polish item 2:
        // empty block collapsed so home fits one screen).
        val updated = shows.filter { show ->
            (newCounts.firstOrNull { it.showUrl == show.rssUrl }?.count ?: 0L) > 0
        }
        if (updated.isNotEmpty()) {
            item {
                SectionHeader("今日更新 · 已并入最近", "${updated.size} 个节目")
            }
            items(updated, key = { it.rssUrl }) { show ->
                ShowRow(
                    show = show,
                    newCount = (newCounts.firstOrNull { it.showUrl == show.rssUrl }
                        ?.count ?: 0L).toInt(),
                    episodeCount = (countByUrl[show.rssUrl] ?: 0L).toInt(),
                    refreshing = show.rssUrl in refreshing,
                    onClick = { state.openShow(show.rssUrl) },
                )
            }
        }

        item {
            var expanded by remember { mutableStateOf(false) }
            SectionHeader(
                "订阅节目",
                if (expanded) "收起 ›" else "展开全部 ${shows.size} 个 ›",
            ) { expanded = !expanded }
            Spacer(Modifier.height(10.dp))
            // Four-column cover grid, collapsed to two rows so home
            // fits one screen (teacher, 2026-12-31).
            val visible = if (expanded) shows else shows.take(4)
            visible.chunked(4).forEach { rowShows ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowShows.forEach { show ->
                        Column(
                            modifier = Modifier.weight(1f)
                                .clickable { state.openShow(show.rssUrl) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ShowCover(show)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = show.title,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            val epCount = (countByUrl[show.rssUrl] ?: 0L).toInt()
                            Text(
                                text = if (epCount > 0) {
                                    "$epCount 期" +
                                        if (show.rssUrl.startsWith("bilibili://")) {
                                            " · B站"
                                        } else if (show.rssUrl.startsWith("youtube://")) {
                                            " · YouTube"
                                        } else {
                                            ""
                                        }
                                } else {
                                    "—"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    repeat(4 - rowShows.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // 按类发现 (teacher list 2027-01-01 + group consensus):
        // region is a filter, content categories are the sections;
        // tap a cover for the intro preview, subscribe there.
        item {
            var region by remember { mutableStateOf("全部") }
            var expandedCat by remember { mutableStateOf<String?>(null) }
            SectionHeader("按类发现", "${Catalog.entries.size} 个节目")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("全部", "大陆", "台湾").forEach { r ->
                    FilterChip(
                        selected = region == r,
                        onClick = { region = r },
                        label = { Text(r) },
                    )
                }
            }
            val subscribedUrls = shows.map { it.rssUrl }.toSet()
            Catalog.categories.forEach { cat ->
                val entries = Catalog.entries.filter {
                    it.category == cat && (region == "全部" || it.region == region)
                }
                if (entries.isEmpty()) return@forEach
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = cat,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (expandedCat == cat) "收起 ›" else "全部 ${entries.size} 个 ›",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.clickable {
                            expandedCat = if (expandedCat == cat) null else cat
                        }.padding(6.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                val visible = if (expandedCat == cat) entries else emptyList()
                visible.chunked(4).forEach { rowEntries ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowEntries.forEach { entry ->
                            Column(
                                modifier = Modifier.weight(1f)
                                    .clickable { state.openCatalog(entry) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                CoverImage(entry.artworkUrl, 72.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    text = entry.region +
                                        if (entry.feedUrl in subscribedUrls) " · 已订阅" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                        repeat(4 - rowEntries.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** A .row history: date column, title+meta, one play key; long-press deletes. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryRow(
    state: AppState,
    episode: EpisodeEntity,
    isPlaying: Boolean = false,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onDelete)
                .padding(vertical = 15.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = fmtDate(episode.pubDate).takeLast(5),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(46.dp).padding(top = 3.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle(episode.title, state.showTitleOf(episode.showUrl)),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                val remainingMs =
                    (episode.durationSec * 1000 - episode.positionMs).coerceAtLeast(0)
                val progressText = when {
                    episode.played || remainingMs == 0L && episode.durationSec > 0 -> "已听完"
                    episode.positionMs > 0 ->
                        "听到 ${fmtClock(episode.positionMs)} · 剩余 ${fmtClock(remainingMs)}"
                    else -> "未开始"
                }
                Text(
                    text = "${state.showTitleOf(episode.showUrl)} · $progressText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            Spacer(Modifier.width(12.dp))
            PlayCircle(isPlaying = isPlaying, onClick = onClick)
        }
        Hairline()
    }
}


/** A hairline show row: small cover, title+meta, new-count in vermilion. */
@Composable
private fun ShowRow(
    show: ShowEntity,
    episodeCount: Int,
    newCount: Int = 0,
    refreshing: Boolean,
    onClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverImage(show.imageUrl, 52.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = show.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = buildAnnotatedString {
                        when {
                            refreshing && episodeCount == 0 -> append("正在抓取期数…")
                            episodeCount > 0 -> {
                                append("$episodeCount 期")
                                if (newCount > 0) {
                                    append(" · ")
                                    withStyle(
                                        SpanStyle(
                                            color = Color(0xFFB4552D),
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    ) { append("新 $newCount 期未听") }
                                } else if (show.author.isNotEmpty()) {
                                    append(" · ${show.author}")
                                }
                            }
                            else -> append("暂无期数，点开重试")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            if (refreshing) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp)
            } else {
                Text(
                    text = "›",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Hairline()
    }
}

@Composable
fun ShowsScreen(state: AppState) {
    val selected = state.selectedShowUrl
    when {
        state.previewResult != null -> SearchPreviewScreen(state)
        selected == null -> ShowListScreen(state)
        else -> EpisodeListScreen(state, selected)
    }
}

/** Preview a search result before subscribing: intro + recent episodes. */
@Composable
fun SearchPreviewScreen(state: AppState) {
    val result = state.previewResult ?: return
    val feed = state.previewFeed
    val shows by state.shows.collectAsState()
    val subscribed = shows.any { it.rssUrl == result.feedUrl }
    val subscribing = state.subscribingFeed == result.feedUrl
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 26.dp),
    ) {
        item {
            Text(
                text = "‹ 返回",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.heightIn(min = 48.dp)
                    .clickable { state.closePreview() }
                    .padding(vertical = 12.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoverImage(
                    feed?.imageUrl?.ifEmpty { result.artworkUrl } ?: result.artworkUrl,
                    84.dp,
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = feed?.title?.ifEmpty { result.title } ?: result.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = listOf(
                            feed?.author?.ifEmpty { result.author } ?: result.author,
                            result.source,
                            feed?.let { "${it.episodes.size} 期" }
                                ?: "${result.episodeCount} 期",
                        ).filter { it.isNotEmpty() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            val cat = state.previewCatalog
            if (cat != null) {
                val lines = listOf(
                    cat.intro,
                    listOf(cat.category, cat.region).joinToString(" · "),
                    if (cat.duration.isNotEmpty()) "单集时长：${cat.duration}" else "",
                    if (cat.frequency.isNotEmpty()) "更新频率：${cat.frequency}" else "",
                    if (cat.transcript.isNotEmpty()) "文字稿：${cat.transcript}" else "",
                ).filter { it.isNotEmpty() }
                lines.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Spacer(Modifier.height(8.dp))
            }
            if (subscribed) {
                OutlinedButton(
                    onClick = { state.unsubscribe(result.feedUrl) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(99.dp),
                ) {
                    Text("取消订阅", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                Button(
                    onClick = { state.subscribeSearchResult(result) },
                    enabled = !subscribing,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(99.dp),
                ) {
                    Text(
                        text = if (subscribing) "订阅中…" else "订阅这个节目",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            when {
                state.previewLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("正在抓节目简介…", style = MaterialTheme.typography.bodyMedium)
                }
                state.previewError != null -> Text(
                    text = "简介抓取失败：${state.previewError}。仍可直接订阅。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                feed != null && feed.description.isNotBlank() -> {
                    SectionHeader("节目简介")
                    Text(
                        text = feed.description,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        if (feed != null && feed.episodes.isNotEmpty()) {
            item {
                Spacer(Modifier.height(18.dp))
                SectionHeader("最近 ${minOf(10, feed.episodes.size)} 期")
            }
            items(feed.episodes.take(10)) { ep ->
                Column(modifier = Modifier.padding(vertical = 10.dp)) {
                    Text(
                        text = displayTitle(ep.title, feed.title),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = listOf(
                            if (ep.pubDate > 0) fmtDate(ep.pubDate) else "",
                            if (ep.durationSec > 0) fmtDuration(ep.durationSec) else "",
                        ).filter { it.isNotEmpty() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Hairline()
            }
        }
    }
}

@Composable
private fun ShowListScreen(state: AppState) {
    val allShows by state.shows.collectAsState()
    val showLastPlayed by state.showLastPlayed.collectAsState()
    val shows = remember(allShows, state.showSort, showLastPlayed) {
        when (state.showSort) {
            ShowSort.Added -> allShows
            ShowSort.RecentUpdated ->
                allShows.sortedByDescending { it.lastRefresh }
            ShowSort.RecentPlayed -> {
                val last = showLastPlayed.associate { it.showUrl to it.count }
                allShows.sortedByDescending { last[it.rssUrl] ?: 0L }
            }
        }
    }
    val counts by state.episodeCounts.collectAsState()
    val refreshing by state.repo.refreshing.collectAsState()
    val countByUrl = counts.associate { it.showUrl to it.count }
    var query by remember { mutableStateOf(state.searchQuery) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 26.dp),
    ) {
        item {
            Text(text = "节目", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(18.dp))
        }

        // Search-by-name entry, right at the top of the Shows tab.
        item {
            Column {
                ASearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "搜节目名，如：半拿铁",
                    onSearch = { state.searchShows(query) },
                    onClear = { query = "" },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (state.searching) "搜索中…" else "搜索订阅",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (query.isNotBlank() && !state.searching) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                            .clickable(enabled = !state.searching && query.isNotBlank()) {
                                state.searchShows(query)
                            }
                            .padding(horizontal = 4.dp, vertical = 12.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "搜播客和喜马拉雅专辑，点节目先看简介，点订阅直接加；B站 UP主请点下方添加节目粘链接。",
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

        // Global search across subscribed shows (guest / title).
        item {
            Spacer(Modifier.height(4.dp))
            ASearchField(
                value = state.globalQuery,
                onValueChange = { state.searchGlobal(it) },
                placeholder = "跨节目搜嘉宾，如：朱延平",
                onClear = { state.searchGlobal("") },
            )
            Spacer(Modifier.height(8.dp))
        }
        if (state.globalQuery.isNotBlank()) {
            item {
                SectionHeader("跨节目找到 ${state.globalResults.size} 期")
            }
            items(state.globalResults, key = { "g-" + it.id }) { episode ->
                EpisodeRow(
                    episode = episode,
                    showTitle = state.showTitleOf(episode.showUrl),
                    isCurrent = false,
                    isPlaying = false,
                    onClick = {
                        state.playEpisode(
                            episode, state.showTitleOf(episode.showUrl),
                            state.globalResults,
                        )
                    },
                    onToggleFavorite = { state.toggleFavorite(episode) },
                    onAddToQueue = { state.addToQueue(episode, front = false) },
                    onPlayNext = { state.addToQueue(episode, front = true) },
                            onMarkPlayed = { state.markPlayed(episode) },
                )
            }
        }

        if (state.searchResults.isNotEmpty()) {
            item {
                SectionHeader("搜索结果 ${state.searchResults.size} 个")
            }
            items(state.searchResults, key = { it.feedUrl }) { result ->
                SearchResultRow(
                    result = result,
                    subscribed = shows.any { it.rssUrl == result.feedUrl },
                    subscribing = state.subscribingFeed == result.feedUrl,
                    onSubscribe = { state.subscribeSearchResult(result) },
                    onPreview = { state.openPreview(result) },
                )
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "已订阅 ${shows.size} 个",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                SortMenu(
                    label = state.showSort.label,
                    options = ShowSort.entries.map { it.label },
                    onPick = { state.updateShowSort(ShowSort.entries[it]) },
                )
            }
        }
        items(shows, key = { it.rssUrl }) { show ->
            ShowRow(
                show = show,
                episodeCount = (countByUrl[show.rssUrl] ?: 0L).toInt(),
                refreshing = show.rssUrl in refreshing,
                onClick = { state.openShow(show.rssUrl) },
            )
        }
        item {
            Spacer(Modifier.height(18.dp))
            OutlinedButton(
                onClick = { state.showAddDialog = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(99.dp),
            ) {
                Icon(AppIcons.Add, contentDescription = null, Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(text = "添加节目（RSS / B站 / YouTube / 喜马拉雅）", style = MaterialTheme.typography.titleMedium)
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
    onPreview: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth()
                .clickable { onPreview() }
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverImage(result.artworkUrl, 52.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = listOf(result.author, result.source, "${result.episodeCount} 期")
                        .filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = onSubscribe,
                enabled = !subscribed && !subscribing,
                modifier = Modifier.heightIn(min = 52.dp),
                shape = RoundedCornerShape(99.dp),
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
        Hairline()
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

    val filtered = remember(episodes, query, state.episodeSort) {
        val q = query.trim()
        // Search matches the full original title.
        val base = if (q.isEmpty()) {
            episodes
        } else {
            episodes.filter { it.title.contains(q, ignoreCase = true) }
        }
        when (state.episodeSort) {
            EpisodeSort.PubDate -> base.sortedByDescending { it.pubDate }
            EpisodeSort.Hot ->
                base.sortedWith(
                    compareByDescending<com.hokwaicheng.teacherpodcast.data.EpisodeEntity> {
                        it.hotViews
                    }.thenByDescending { it.pubDate },
                )
            EpisodeSort.PlayCount ->
                base.sortedWith(
                    compareByDescending<com.hokwaicheng.teacherpodcast.data.EpisodeEntity> {
                        it.playCount
                    }.thenByDescending { it.pubDate },
                )
            EpisodeSort.RecentPlayed ->
                base.sortedByDescending { it.lastPlayedAt }
            EpisodeSort.Duration -> base.sortedByDescending { it.durationSec }
            EpisodeSort.Title -> base.sortedBy { it.title }
        }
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

    Column(
        modifier = Modifier.fillMaxSize()
            .pointerInput(showUrl) {
                var startX = 0f
                var totalX = 0f
                detectHorizontalDragGestures(
                    onDragStart = { offset -> startX = offset.x; totalX = 0f },
                    onHorizontalDrag = { _, dragAmount -> totalX += dragAmount },
                    onDragEnd = {
                        // Left-edge swipe right = back (system gesture zone).
                        if (startX < 216.toFloat() && totalX > 330.toFloat()) {
                            state.selectedShowUrl = null
                        }
                    },
                )
            },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { state.selectedShowUrl = null },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(AppIcons.Back, contentDescription = "返回节目列表", Modifier.size(26.dp))
            }
            Spacer(Modifier.weight(1f))
            if (isRefreshing) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
            } else {
                IconButton(
                    onClick = { state.repo.refreshInBackground(showUrl) },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(AppIcons.Refresh, contentDescription = "刷新", Modifier.size(24.dp))
                }
            }
        }
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Text(
                text = show?.title ?: "节目",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = if (episodes.isEmpty()) {
                    if (isRefreshing) "正在抓取…" else "暂无期数"
                } else {
                    "共 ${episodes.size} 期" +
                        if (show?.author?.isNotEmpty() == true) " · ${show.author}" else ""
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        ) {
            ASearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "搜这一节目",
                onClear = { query = "" },
            )
            Spacer(Modifier.height(14.dp))
            SortChips(state, show)
            if (showUrl == com.hokwaicheng.teacherpodcast.data.Repo.PRESET_RSS &&
                state.episodeSort == EpisodeSort.Hot
            ) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "热门按 YouTube 观看数排",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Spacer(Modifier.height(6.dp))
        }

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
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 4.dp),
                ) {
                    items(filtered, key = { it.id }) { episode ->
                        EpisodeRow(
                            rank = if (state.episodeSort == EpisodeSort.Hot &&
                                query.isBlank()
                            ) {
                                filtered.indexOf(episode) + 1
                            } else {
                                null
                            },
                            episode = episode,
                            showTitle = show?.title ?: "",
                            isCurrent = episode.id == playerState.episodeId,
                            isPlaying = episode.id == playerState.episodeId &&
                                playerState.isPlaying,
                            onClick = {
                                state.playEpisode(episode, show?.title ?: "", filtered)
                            },
                            onToggleFavorite = { state.toggleFavorite(episode) },
                            downloadProgress = downloadProgress[episode.id],
                            onDownload = { state.downloadEpisode(episode) },
                            onDeleteDownload = { state.deleteDownload(episode) },
                            onAddToQueue = { state.addToQueue(episode, front = false) },
                            onPlayNext = { state.addToQueue(episode, front = true) },
                            onMarkPlayed = { state.markPlayed(episode) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun EpisodeRow(
    rank: Int? = null,
    episode: EpisodeEntity,
    showTitle: String = "",
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    downloadProgress: Float? = null,
    onDownload: (() -> Unit)? = null,
    onDeleteDownload: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onMarkPlayed: (() -> Unit)? = null,
) {
    var showActions by remember(episode.id) { mutableStateOf(false) }
    val dismissState = androidx.compose.material3.rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> {
                    showActions = true
                }
                androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> {
                    onMarkPlayed?.invoke()
                }
                else -> Unit
            }
            false // spring back; actions are not destructive
        },
        positionalThreshold = { it * 0.22f },
    )
    androidx.compose.material3.SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = onMarkPlayed != null,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val dir = dismissState.dismissDirection
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(
                        if (dir == androidx.compose.material3
                                .SwipeToDismissBoxValue.StartToEnd
                        ) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = if (dir == androidx.compose.material3
                        .SwipeToDismissBoxValue.StartToEnd
                ) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                },
            ) {
                Text(
                    text = if (dir == androidx.compose.material3
                            .SwipeToDismissBoxValue.StartToEnd
                    ) {
                        "标记已听"
                    } else {
                        "待播 / 下载 / 收藏"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
    ) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = { showActions = true })
                .padding(vertical = 15.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (rank != null) {
                Text(
                    text = "$rank",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.width(30.dp).padding(top = 2.dp),
                )
            } else {
                Text(
                    text = fmtDate(episode.pubDate).takeLast(5),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(46.dp).padding(top = 3.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle(episode.title, showTitle),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    color = when {
                        isCurrent -> MaterialTheme.colorScheme.secondary
                        episode.played -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                val status = when {
                    isPlaying -> "正在播放"
                    downloadProgress != null -> "下载中…"
                    episode.downloadState == 2 -> "已下载"
                    episode.played -> "已听完"
                    episode.positionMs > 5000 && episode.durationSec > 0 -> {
                        val pct = (episode.positionMs * 100 / (episode.durationSec * 1000))
                            .coerceIn(1, 99)
                        "听到 $pct%"
                    }
                    else -> "未听"
                }
                Text(
                    text = buildAnnotatedString {
                        if (episode.hotViews >= 0) {
                            withStyle(
                                SpanStyle(
                                    color = Color(0xFFB4552D),
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            ) { append(fmtViews(episode.hotViews)) }
                            append(" · ")
                        }
                        append(
                            "${fmtDate(episode.pubDate)} · " +
                                "${fmtDuration(episode.durationSec)} · $status" +
                                "" +
                                if (episode.favorite) " · 已收藏" else "",
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            // A: right side keeps exactly one big play key. Download /
            // queue / favorite live in swipe-left actions and long-press.
            PlayCircle(isPlaying = isPlaying, filled = isCurrent, onClick = onClick)
        }
        Hairline()
    }
    }
    if (showActions) {
        AlertDialog(
            onDismissRequest = { showActions = false },
            title = {
                Text(displayTitle(episode.title, showTitle),
                    style = MaterialTheme.typography.titleLarge, maxLines = 3)
            },
            text = {
                Column {
                    if (onAddToQueue != null) {
                        TextButton(
                            onClick = { showActions = false; onAddToQueue() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                        ) {
                            Text("加入待播", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    if (onPlayNext != null) {
                        TextButton(
                            onClick = { showActions = false; onPlayNext() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                        ) {
                            Text("下一首播放", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    if (onDownload != null && episode.downloadState != 2) {
                        TextButton(
                            onClick = { showActions = false; onDownload() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                        ) {
                            Text("下载这一期", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    if (onDeleteDownload != null && episode.downloadState == 2) {
                        TextButton(
                            onClick = { showActions = false; onDeleteDownload() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                        ) {
                            Text("删除下载", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    if (onMarkPlayed != null) {
                        TextButton(
                            onClick = { showActions = false; onMarkPlayed() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                        ) {
                            Text("标记已听", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    TextButton(
                        onClick = { showActions = false; onToggleFavorite() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                    ) {
                        Text(
                            if (episode.favorite) "取消收藏" else "收藏",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showActions = false },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text("取消", style = MaterialTheme.typography.titleMedium) }
            },
        )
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
                        "添加后出现在节目列表里。B站/YouTube 源可能不稳定；" +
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
                    placeholder = { Text("RSS / B站UP主 / YouTube频道 / 喜马拉雅专辑链接") },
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

/** Sort picker: current choice as a button, options in a dropdown. */
@Composable
private fun SortMenu(label: String, options: List<String>, onPick: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { expanded = true },
            modifier = Modifier.heightIn(min = 56.dp),
        ) {
            Text(
                text = "排序：$label",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (option == label) "✓ $option" else option,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    onClick = {
                        expanded = false
                        onPick(index)
                    },
                    modifier = Modifier.heightIn(min = 60.dp),
                )
            }
        }
    }
}

/** Per-show speed / skip intro / skip outro, tap to cycle. Minimal row. */
@Composable
private fun ShowSettingsRow(state: AppState, show: ShowEntity?) {
    if (show == null) return
    val scope = rememberCoroutineScope()
    fun cycleSpeed() {
        val next = when (show.speed) {
            0f -> 1f; 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; else -> 0f
        }
        scope.launch {
            state.repo.updateShowSettings(
                show.rssUrl, next, show.skipIntroSec, show.skipOutroSec,
            )
        }
    }
    fun cycleIntro() {
        val next = when (show.skipIntroSec) {
            0 -> 15; 15 -> 30; 30 -> 60; else -> 0
        }
        scope.launch {
            state.repo.updateShowSettings(show.rssUrl, show.speed, next, show.skipOutroSec)
        }
    }
    fun cycleOutro() {
        val next = when (show.skipOutroSec) {
            0 -> 15; 15 -> 30; 30 -> 60; else -> 0
        }
        scope.launch {
            state.repo.updateShowSettings(show.rssUrl, show.speed, show.skipIntroSec, next)
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = "本节目倍速 " + if (show.speed == 0f) "跟随" else "${show.speed}x",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.heightIn(min = 44.dp).clickable { cycleSpeed() }
                .padding(vertical = 10.dp),
        )
        Text(
            text = "跳片头 " + if (show.skipIntroSec == 0) "关" else "${show.skipIntroSec}秒",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.heightIn(min = 44.dp).clickable { cycleIntro() }
                .padding(vertical = 10.dp),
        )
        Text(
            text = "跳片尾 " + if (show.skipOutroSec == 0) "关" else "${show.skipOutroSec}秒",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.heightIn(min = 44.dp).clickable { cycleOutro() }
                .padding(vertical = 10.dp),
        )
    }
}

/** A .chips: 最新/热门/最近播放/时长 pills; 更多 holds extra sorts
 *  and per-show speed/skip settings so the default row matches A. */
@Composable
private fun SortChips(state: AppState, show: ShowEntity?) {
    var moreOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            EpisodeSort.PubDate to "最新",
            EpisodeSort.Hot to "热门",
            EpisodeSort.RecentPlayed to "最近播放",
            EpisodeSort.Duration to "时长",
        ).forEach { (sort, label) ->
            val selected = state.episodeSort == sort
            Box(
                modifier = Modifier.heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else Color.Transparent,
                    )
                    .border(
                        width = 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(99.dp),
                    )
                    .clickable { state.updateEpisodeSort(sort) }
                    .padding(horizontal = 13.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Box {
            Box(
                modifier = Modifier.heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(99.dp))
                    .clickable { moreOpen = true }
                    .padding(horizontal = 13.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("更多", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, softWrap = false)
            }
            DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                DropdownMenuItem(
                    text = { Text("按我播过次数", style = MaterialTheme.typography.bodyLarge) },
                    onClick = { moreOpen = false; state.updateEpisodeSort(EpisodeSort.PlayCount) },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
                DropdownMenuItem(
                    text = { Text("按标题", style = MaterialTheme.typography.bodyLarge) },
                    onClick = { moreOpen = false; state.updateEpisodeSort(EpisodeSort.Title) },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
                if (show != null) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                "本节目倍速 " +
                                    if (show.speed == 0f) "跟随" else "${show.speed}x",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        },
                        onClick = {
                            val next = when (show.speed) {
                                0f -> 1f; 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; else -> 0f
                            }
                            scope.launch {
                                state.repo.updateShowSettings(
                                    show.rssUrl, next, show.skipIntroSec, show.skipOutroSec,
                                )
                            }
                        },
                        modifier = Modifier.heightIn(min = 56.dp),
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                "跳片头 " +
                                    if (show.skipIntroSec == 0) "关" else "${show.skipIntroSec}秒",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        },
                        onClick = {
                            val next = when (show.skipIntroSec) {
                                0 -> 15; 15 -> 30; 30 -> 60; else -> 0
                            }
                            scope.launch {
                                state.repo.updateShowSettings(
                                    show.rssUrl, show.speed, next, show.skipOutroSec,
                                )
                            }
                        },
                        modifier = Modifier.heightIn(min = 56.dp),
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                "跳片尾 " +
                                    if (show.skipOutroSec == 0) "关" else "${show.skipOutroSec}秒",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        },
                        onClick = {
                            val next = when (show.skipOutroSec) {
                                0 -> 15; 15 -> 30; 30 -> 60; else -> 0
                            }
                            scope.launch {
                                state.repo.updateShowSettings(
                                    show.rssUrl, show.speed, show.skipIntroSec, next,
                                )
                            }
                        },
                        modifier = Modifier.heightIn(min = 56.dp),
                    )
                }
            }
        }
    }
}

/** Mine → 播放历史: full history with search / delete / clear (A layout). */
@Composable
fun HistoryScreen(state: AppState) {
    val history by state.history.collectAsState()
    val playerState by state.player.state.collectAsState()
    var query by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    val filtered = remember(history, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            history
        } else {
            history.filter {
                it.title.contains(q, ignoreCase = true) ||
                    state.showTitleOf(it.showUrl).contains(q, ignoreCase = true)
            }
        }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 12.dp, end = 24.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { state.showHistoryPage = false },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(AppIcons.Back, contentDescription = "返回我的", Modifier.size(26.dp))
            }
            Text(
                text = "播放历史",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            if (history.isNotEmpty()) {
                Text(
                    text = "清空",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .clickable { confirmClear = true }
                        .padding(12.dp),
                )
            }
        }
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            ASearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "搜历史，如：朱延平",
                onClear = { query = "" },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "共 ${filtered.size} 期 · 长按删除一条",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (filtered.isEmpty()) {
            Text(
                text = if (history.isEmpty()) {
                    "还没有播放历史。"
                } else {
                    "没有找到含「${query.trim()}」的历史。"
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 4.dp),
            ) {
                items(filtered, key = { "full-history-" + it.id }) { episode ->
                    HistoryRow(
                        state = state,
                        episode = episode,
                        isPlaying = playerState.episodeId == episode.id &&
                            playerState.isPlaying,
                        onClick = {
                            if (playerState.episodeId == episode.id) {
                                state.player.togglePlayPause()
                            } else {
                                state.playEpisode(
                                    episode,
                                    state.showTitleOf(episode.showUrl),
                                    filtered,
                                )
                            }
                        },
                        onDelete = { state.deleteHistoryEntry(episode) },
                    )
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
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
                    confirmClear = false
                }) { Text("清空", style = MaterialTheme.typography.titleMedium) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("取消", style = MaterialTheme.typography.titleMedium)
                }
            },
        )
    }
}
