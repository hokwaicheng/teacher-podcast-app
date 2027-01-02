package com.hokwaicheng.teacherpodcast

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.room.Room
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.hokwaicheng.teacherpodcast.data.Downloads
import com.hokwaicheng.teacherpodcast.data.EpisodeEntity
import com.hokwaicheng.teacherpodcast.data.PodcastSearch
import com.hokwaicheng.teacherpodcast.data.ParsedFeed
import com.hokwaicheng.teacherpodcast.data.Rss
import com.hokwaicheng.teacherpodcast.data.CatalogEntry
import com.hokwaicheng.teacherpodcast.data.SearchResult
import com.hokwaicheng.teacherpodcast.data.PodcastDb
import com.hokwaicheng.teacherpodcast.data.QueueRow
import com.hokwaicheng.teacherpodcast.data.Repo
import com.hokwaicheng.teacherpodcast.data.ShowCount
import com.hokwaicheng.teacherpodcast.data.ShowEntity
import com.hokwaicheng.teacherpodcast.player.PlayerController
import com.hokwaicheng.teacherpodcast.ui.ThemeMode
import com.hokwaicheng.teacherpodcast.update.ReleaseInfo
import com.hokwaicheng.teacherpodcast.update.Updater
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class EpisodeSort(val label: String) {
    PubDate("默认（发布时间）"),
    Hot("热门（YouTube观看）"),
    PlayCount("我播过次数"),
    RecentPlayed("最近播放"),
    Duration("时长"),
    Title("标题"),
}

enum class ShowSort(val label: String) {
    Added("默认（添加顺序）"),
    RecentUpdated("最近更新"),
    RecentPlayed("最近播放"),
}

enum class Tab(val label: String) {
    Home("首页"),
    Shows("节目"),
    Player("播放器"),
    Mine("我的"),
}

/**
 * Application-scoped state: survives rotation, dies with the process
 * (Room + the playback service restore everything that matters).
 */
class AppState(context: Context) {
    private val appContext = context.applicationContext
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val db = Room.databaseBuilder(context, PodcastDb::class.java, "podcast.db")
        .addMigrations(
            PodcastDb.MIGRATION_1_2, PodcastDb.MIGRATION_2_3,
            PodcastDb.MIGRATION_3_4, PodcastDb.MIGRATION_4_5,
        )
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    val repo = Repo(
        db.dao(), scope,
        hotViewsByGuid = loadHotViews(appContext),
        onNewEpisodes = { title, count -> notifyNewEpisodes(appContext, title, count) },
    )
    val player = PlayerController(context, repo, scope)
    val downloadsManager = Downloads(context, repo, scope)

    val shows: StateFlow<List<ShowEntity>> =
        repo.shows.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val episodeCounts: StateFlow<List<ShowCount>> =
        repo.episodeCounts.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val continueEpisode: StateFlow<EpisodeEntity?> =
        repo.continueListening.stateIn(scope, SharingStarted.Eagerly, null)
    val favorites: StateFlow<List<EpisodeEntity>> =
        repo.favorites.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val history: StateFlow<List<EpisodeEntity>> =
        repo.history.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val downloads: StateFlow<List<EpisodeEntity>> =
        repo.downloads.stateIn(scope, SharingStarted.Eagerly, emptyList())
    /** Manual up-next queue, cross-show, in play order. */
    val queue: StateFlow<List<QueueRow>> =
        repo.queue.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val showLastPlayed: StateFlow<List<ShowCount>> =
        repo.showLastPlayed.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val newCounts: StateFlow<List<ShowCount>> =
        repo.newCounts.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val allNotes: StateFlow<List<com.hokwaicheng.teacherpodcast.data.NoteEntity>> =
        repo.allNotes.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Listening effects, persisted; applied in the playback service. */
    var skipSilence by mutableStateOf(prefs.getBoolean("skip_silence", false))
        private set
    var voiceBoost by mutableStateOf(prefs.getBoolean("voice_boost", false))
        private set

    fun updateSkipSilence(on: Boolean) {
        skipSilence = on
        prefs.edit().putBoolean("skip_silence", on).apply()
        player.setAudioEffects(skipSilence, voiceBoost)
    }

    fun updateVoiceBoost(on: Boolean) {
        voiceBoost = on
        prefs.edit().putBoolean("voice_boost", on).apply()
        player.setAudioEffects(skipSilence, voiceBoost)
    }

    /** Global episode search across all subscribed shows. */
    var globalQuery by mutableStateOf("")
    var globalResults by mutableStateOf<List<EpisodeEntity>>(emptyList())
        private set
    private var globalJob: kotlinx.coroutines.Job? = null

    fun searchGlobal(query: String) {
        globalQuery = query
        globalJob?.cancel()
        val q = query.trim()
        if (q.isEmpty()) {
            globalResults = emptyList()
            return
        }
        globalJob = scope.launch {
            repo.searchEpisodes(q).collect { globalResults = it }
        }
    }

    var backupMessage by mutableStateOf<String?>(null)

    fun exportBackup(kind: String, write: (String) -> Unit) {
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                when (kind) {
                    "opml" -> com.hokwaicheng.teacherpodcast.data.Backup
                        .exportOpml(repo.daoRef)
                    else -> com.hokwaicheng.teacherpodcast.data.Backup
                        .exportJson(repo.daoRef)
                }
            }
            write(text)
            backupMessage = "已导出${if (kind == "opml") " OPML 订阅" else "完整备份"}。"
        }
    }

    fun importBackup(kind: String, text: String) {
        scope.launch {
            backupMessage = try {
                withContext(Dispatchers.IO) {
                    when (kind) {
                        "opml" -> com.hokwaicheng.teacherpodcast.data.Backup
                            .importOpml(repo.daoRef, text)
                        else -> com.hokwaicheng.teacherpodcast.data.Backup
                            .importJson(repo.daoRef, text)
                    }
                }
            } catch (e: Exception) {
                "导入失败：${e.message ?: "文件格式不对"}"
            }
        }
    }

    fun notesExportText(): String {
        val sb = StringBuilder("老师播客 · 时间戳笔记\n")
        allNotes.value.sortedBy { it.createdAt }.forEach { note ->
            sb.append("\n[${com.hokwaicheng.teacherpodcast.ui.fmtClock(note.positionMs)}] ")
                .append(note.text).append("\n")
        }
        return sb.toString()
    }

    /** Episode-list sort, persisted. */
    var episodeSort by mutableStateOf(
        runCatching { EpisodeSort.valueOf(prefs.getString("episode_sort", null) ?: "") }
            .getOrDefault(EpisodeSort.PubDate),
    )
        private set

    /** Show-list sort, persisted. */
    var showSort by mutableStateOf(
        runCatching { ShowSort.valueOf(prefs.getString("show_sort", null) ?: "") }
            .getOrDefault(ShowSort.Added),
    )
        private set

    fun updateEpisodeSort(sort: EpisodeSort) {
        episodeSort = sort
        prefs.edit().putString("episode_sort", sort.name).apply()
    }

    fun updateShowSort(sort: ShowSort) {
        showSort = sort
        prefs.edit().putString("show_sort", sort.name).apply()
    }

    // Appearance is the teacher's choice and is never force-migrated:
    // stored 深色/跟随系统 stays; only a fresh install defaults to
    // A 浅色. Changeable in Mine → 外观.
    var themeMode by mutableStateOf(
        runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", null) ?: "") }
            .getOrDefault(ThemeMode.Light),
    )
        private set

    var tab by mutableStateOf(Tab.Home)
    /** Mine → 播放历史 independent page (full history lives there). */
    var showHistoryPage by mutableStateOf(false)
    var showYouTubeLogin by mutableStateOf(false)
    var youTubeLoggedIn by mutableStateOf(
        com.hokwaicheng.teacherpodcast.data.YouTubeAuth.isLoggedIn,
    )
    var selectedShowUrl by mutableStateOf<String?>(null)
    var showAddDialog by mutableStateOf(false)

    // Search-by-name (Apple Podcasts + Ximalaya) on the Shows tab.
    var searchQuery by mutableStateOf("")
    var searchResults by mutableStateOf<List<SearchResult>>(emptyList())
    var searching by mutableStateOf(false)
        private set
    var searchMessage by mutableStateOf<String?>(null)
        private set
    var subscribingFeed by mutableStateOf<String?>(null)
        private set

    // Search-result preview: tap a result to read the show intro and
    // recent episodes before deciding to subscribe (teacher request
    // 2026-12-31). Fetches the feed without subscribing.
    var previewResult by mutableStateOf<SearchResult?>(null)
    var previewCatalog by mutableStateOf<CatalogEntry?>(null)
        private set
    var previewFeed by mutableStateOf<ParsedFeed?>(null)
        private set
    var previewLoading by mutableStateOf(false)
        private set
    var previewError by mutableStateOf<String?>(null)
        private set

    // In-app update (GitHub Releases). Checked once at startup and on
    // demand from the Mine tab; the system installer still needs the
    // teacher's final tap, Android does not allow silent self-update.
    val currentVersion: String =
        runCatching {
            appContext.packageManager
                .getPackageInfo(appContext.packageName, 0).versionName
        }.getOrNull() ?: "0.0.0"
    var updateInfo by mutableStateOf<ReleaseInfo?>(null)
        private set
    var showUpdatePrompt by mutableStateOf(false)
        private set
    var updateChecking by mutableStateOf(false)
        private set
    var updateProgress by mutableStateOf<Float?>(null)
        private set
    var updateMessage by mutableStateOf<String?>(null)
        private set
    var pendingUpdateApk by mutableStateOf<File?>(null)
        private set

    init {
        val seedPresets = !prefs.getBoolean("presets_v061_seeded", false)
        if (seedPresets) prefs.edit().putBoolean("presets_v061_seeded", true).apply()
        repo.start(seedPresets)
        player.connect()
        checkForUpdate(manual = false)
    }

    fun checkForUpdate(manual: Boolean) {
        if (updateChecking) return
        updateChecking = true
        if (manual) updateMessage = null
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { Updater.fetchLatest() }
            }
            updateChecking = false
            result.onSuccess { info ->
                when {
                    info == null ->
                        if (manual) updateMessage = "还没有发布过新版，当前 v$currentVersion 就是最新。"
                    Updater.isNewer(info.versionName, currentVersion) -> {
                        updateInfo = info
                        updateMessage = null
                        showUpdatePrompt = true
                    }
                    manual -> updateMessage = "已是最新版 v$currentVersion。"
                }
            }.onFailure {
                if (manual) updateMessage = "检查更新失败：${it.message ?: "网络不通"}"
            }
        }
    }

    fun dismissUpdatePrompt() {
        showUpdatePrompt = false
    }

    fun startUpdateDownload() {
        val info = updateInfo ?: return
        pendingUpdateApk?.let { apk ->
            if (Updater.canInstall(appContext)) {
                Updater.installApk(appContext, apk)
            } else {
                updateMessage = "请先在系统设置里允许「老师播客」安装应用，回来再点继续安装。"
                Updater.openInstallPermissionSettings(appContext)
            }
            return
        }
        if (updateProgress != null) return
        updateMessage = null
        updateProgress = 0f
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    Updater.downloadApk(appContext, info) { p ->
                        scope.launch { updateProgress = p }
                    }
                }
            }
            updateProgress = null
            result.onSuccess { apk ->
                pendingUpdateApk = apk
                if (Updater.canInstall(appContext)) {
                    Updater.installApk(appContext, apk)
                } else {
                    updateMessage = "安装包已下载好。请在系统设置里允许「老师播客」" +
                        "安装应用，回来点「继续安装」。"
                    Updater.openInstallPermissionSettings(appContext)
                }
            }.onFailure {
                updateMessage = "下载失败：${it.message ?: "网络不通"}，可再点立即更新重试。"
            }
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        themeMode = mode
        prefs.edit().putString("theme_mode", mode.name).apply()
    }

    /** Left-swipe back, every screen (teacher, 2026-12-31). */
    fun goBack() {
        when {
            previewResult != null -> closePreview()
            tab == Tab.Shows && selectedShowUrl != null -> selectedShowUrl = null
            showYouTubeLogin -> showYouTubeLogin = false
            tab == Tab.Mine && showHistoryPage -> showHistoryPage = false
            tab == Tab.Player -> tab = Tab.Shows
            tab != Tab.Home -> tab = Tab.Home
        }
    }

    fun openShow(rssUrl: String) {
        selectedShowUrl = rssUrl
        tab = Tab.Shows
        repo.markShowSeen(rssUrl)
    }

    // Monotonic tap token: only the latest tap may start playback, so a
    // slow queue build for an earlier tap can never override the episode
    // the teacher actually tapped last (点哪期播哪期, by episodeId).
    private var playRequestSeq = 0

    /**
     * [displayOrder] is the list exactly as shown when tapped (hot /
     * latest / recent / duration / search / history / favorites /
     * queue). The queue tail follows that order, located by
     * episodeId — never by an index from a different sort.
     */
    fun playEpisode(
        episode: EpisodeEntity,
        showTitle: String,
        displayOrder: List<EpisodeEntity> = emptyList(),
    ) {
        tab = Tab.Player
        ++playRequestSeq
        // Synchronous start with the full queue in one call (the
        // pre-v0.3.4 flow that played): tapped episode first, tail
        // = displayOrder after it, located by episodeId. The
        // single-start + async tail rebuild broke playback on the
        // teacher's phone (episode never entered the player).
        val index = displayOrder.indexOfFirst { it.id == episode.id }
        val tail = if (index >= 0) displayOrder.drop(index + 1) else emptyList()
        player.playEpisode(episode, showTitle, tail)
        scope.launch {
            // Playing an episode consumes it from the up-next queue.
            repo.removeFromQueue(episode.id)
        }
    }

    /** Add to up-next; front=true means play right after the current episode. */
    fun addToQueue(episode: EpisodeEntity, front: Boolean) {
        scope.launch {
            repo.addToQueue(episode.id, front)
            syncPlayerQueue()
        }
    }

    fun removeFromQueue(episodeId: String) {
        scope.launch {
            repo.removeFromQueue(episodeId)
            syncPlayerQueue()
        }
    }

    fun clearQueue() {
        scope.launch {
            repo.clearQueue()
            syncPlayerQueue()
        }
    }

    fun moveInQueue(episodeId: String, dir: Int) {
        scope.launch {
            repo.moveInQueue(episodeId, dir)
            syncPlayerQueue()
        }
    }

    private suspend fun syncPlayerQueue() {
        player.syncUpNext(
            repo.queueOnce().map {
                it.episode to (it.queueShowTitle ?: showTitleOf(it.episode.showUrl))
            },
        )
    }

    fun searchShows(query: String) {
        val q = query.trim()
        if (q.isEmpty() || searching) return
        searchQuery = q
        searching = true
        searchMessage = null
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    PodcastSearch.search(q) + PodcastSearch.searchXimalaya(q)
                }
            }
            searching = false
            result.onSuccess { list ->
                searchResults = list
                if (list.isEmpty()) searchMessage = "没搜到「$q」，换个名字试试，或粘 RSS 添加。"
            }.onFailure {
                searchMessage = "搜索失败：${it.message ?: "网络不通"}"
            }
        }
    }

    fun openPreview(result: SearchResult) {
        previewResult = result
        previewFeed = null
        previewError = null
        previewLoading = true
        scope.launch {
            val fetched = runCatching {
                withContext(Dispatchers.IO) {
                    Rss.fetchAndParse(
                        result.feedUrl.replaceFirst("http://", "https://"),
                    )
                }
            }
            if (previewResult?.feedUrl != result.feedUrl) return@launch
            previewLoading = false
            fetched.onSuccess { previewFeed = it }
                .onFailure { previewError = it.message ?: "抓取失败，请检查网络" }
        }
    }

    fun openCatalog(entry: CatalogEntry) {
        previewCatalog = entry
        openPreview(
            SearchResult(entry.name, "", entry.feedUrl, entry.artworkUrl, 0, entry.category),
        )
    }

    fun unsubscribe(feedUrl: String) {
        scope.launch {
            repo.unsubscribe(feedUrl)
            if (selectedShowUrl == feedUrl) selectedShowUrl = null
        }
    }

    fun closePreview() {
        previewCatalog = null
        previewResult = null
        previewFeed = null
        previewError = null
        previewLoading = false
    }

    fun subscribeSearchResult(result: SearchResult) {
        if (subscribingFeed != null) return
        subscribingFeed = result.feedUrl
        scope.launch {
            val added = repo.addShow(result.feedUrl)
            subscribingFeed = null
            added.onSuccess { closePreview(); openShow(result.feedUrl) }
                .onFailure { searchMessage = it.message ?: "订阅失败" }
        }
    }

    fun downloadEpisode(episode: EpisodeEntity) = downloadsManager.download(episode)

    fun deleteDownload(episode: EpisodeEntity) = downloadsManager.delete(episode)

    fun markPlayed(episode: EpisodeEntity) {
        scope.launch {
            repo.saveProgress(
                episode.id,
                episode.durationSec * 1000,
                played = true,
            )
        }
    }

    fun toggleFavorite(episode: EpisodeEntity) {
        scope.launch { repo.setFavorite(episode.id, !episode.favorite) }
    }

    fun deleteHistoryEntry(episode: EpisodeEntity) {
        scope.launch { repo.clearHistoryEntry(episode.id) }
    }

    fun clearHistory() {
        scope.launch { repo.clearHistory() }
    }

    fun showTitleOf(showUrl: String): String =
        shows.value.firstOrNull { it.rssUrl == showUrl }?.title ?: ""
}

class PodcastApp : Application() {
    lateinit var state: AppState
        private set

    override fun onCreate() {
        super.onCreate()
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components { add(OkHttpNetworkFetcherFactory()) }
                .build()
        }
        com.hokwaicheng.teacherpodcast.data.YouTubeAuth.init(this)
        com.hokwaicheng.teacherpodcast.data.NewPipeYouTube.init(this)
        state = AppState(this)
    }
}

/** Bundled YouTube view counts (assets/hot_views.json, see cli/update_hot.py). */
private fun loadHotViews(context: Context): Map<String, Long> = runCatching {
    val text = context.assets.open("hot_views.json").bufferedReader().readText()
    val obj = org.json.JSONObject(text).getJSONObject("viewsByGuid")
    buildMap {
        obj.keys().forEach { key -> put(key, obj.getLong(key)) }
    }
}.getOrDefault(emptyMap())

private fun notifyNewEpisodes(context: Context, showTitle: String, count: Int) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE)
        as android.app.NotificationManager
    val channelId = "new_episodes"
    manager.createNotificationChannel(
        android.app.NotificationChannel(
            channelId, "新期提醒", android.app.NotificationManager.IMPORTANCE_DEFAULT,
        ),
    )
    val intent = android.content.Intent(context, MainActivity::class.java)
    val pending = android.app.PendingIntent.getActivity(
        context, showTitle.hashCode(), intent,
        android.app.PendingIntent.FLAG_UPDATE_CURRENT or
            android.app.PendingIntent.FLAG_IMMUTABLE,
    )
    val notification = android.app.Notification.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_media_play)
        .setContentTitle("《$showTitle》更新了")
        .setContentText("有 $count 期新的，点开看看。")
        .setContentIntent(pending)
        .setAutoCancel(true)
        .build()
    runCatching { manager.notify(showTitle.hashCode(), notification) }
}
