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
import com.hokwaicheng.teacherpodcast.data.EpisodeEntity
import com.hokwaicheng.teacherpodcast.data.PodcastDb
import com.hokwaicheng.teacherpodcast.data.Repo
import com.hokwaicheng.teacherpodcast.data.ShowCount
import com.hokwaicheng.teacherpodcast.data.ShowEntity
import com.hokwaicheng.teacherpodcast.player.PlayerController
import com.hokwaicheng.teacherpodcast.ui.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val db = Room.databaseBuilder(context, PodcastDb::class.java, "podcast.db")
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    val repo = Repo(db.dao(), scope)
    val player = PlayerController(context, repo, scope)

    val shows: StateFlow<List<ShowEntity>> =
        repo.shows.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val episodeCounts: StateFlow<List<ShowCount>> =
        repo.episodeCounts.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val continueEpisode: StateFlow<EpisodeEntity?> =
        repo.continueListening.stateIn(scope, SharingStarted.Eagerly, null)
    val favorites: StateFlow<List<EpisodeEntity>> =
        repo.favorites.stateIn(scope, SharingStarted.Eagerly, emptyList())

    var themeMode by mutableStateOf(
        runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", null) ?: "") }
            .getOrDefault(ThemeMode.System),
    )
        private set

    var tab by mutableStateOf(Tab.Home)
    var selectedShowUrl by mutableStateOf<String?>(null)
    var showAddDialog by mutableStateOf(false)

    init {
        repo.start()
        player.connect()
    }

    fun setThemeMode(mode: ThemeMode) {
        themeMode = mode
        prefs.edit().putString("theme_mode", mode.name).apply()
    }

    fun openShow(rssUrl: String) {
        selectedShowUrl = rssUrl
        tab = Tab.Shows
    }

    fun playEpisode(episode: EpisodeEntity, showTitle: String) {
        player.playEpisode(episode, showTitle)
        tab = Tab.Player
    }

    fun toggleFavorite(episode: EpisodeEntity) {
        scope.launch { repo.setFavorite(episode.id, !episode.favorite) }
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
