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
import com.hokwaicheng.teacherpodcast.data.SearchResult
import com.hokwaicheng.teacherpodcast.data.PodcastDb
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
        .addMigrations(PodcastDb.MIGRATION_1_2)
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    val repo = Repo(db.dao(), scope)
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

    var themeMode by mutableStateOf(
        runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", null) ?: "") }
            .getOrDefault(ThemeMode.System),
    )
        private set

    var tab by mutableStateOf(Tab.Home)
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
        val seedPresets = !prefs.getBoolean("presets_v030_seeded", false)
        if (seedPresets) prefs.edit().putBoolean("presets_v030_seeded", true).apply()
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

    fun openShow(rssUrl: String) {
        selectedShowUrl = rssUrl
        tab = Tab.Shows
    }

    fun playEpisode(episode: EpisodeEntity, showTitle: String) {
        tab = Tab.Player
        scope.launch {
            // Queue: following episodes of the same show in list order,
            // so playback continues automatically (ticket 5).
            val all = runCatching { repo.episodesOnce(episode.showUrl) }
                .getOrDefault(emptyList())
            val index = all.indexOfFirst { it.id == episode.id }
            val queue = if (index >= 0) all.drop(index + 1) else emptyList()
            player.playEpisode(episode, showTitle, queue)
        }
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

    fun subscribeSearchResult(result: SearchResult) {
        if (subscribingFeed != null) return
        subscribingFeed = result.feedUrl
        scope.launch {
            val added = repo.addShow(result.feedUrl)
            subscribingFeed = null
            added.onSuccess { openShow(result.feedUrl) }
                .onFailure { searchMessage = it.message ?: "订阅失败" }
        }
    }

    fun downloadEpisode(episode: EpisodeEntity) = downloadsManager.download(episode)

    fun deleteDownload(episode: EpisodeEntity) = downloadsManager.delete(episode)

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
        state = AppState(this)
    }
}
