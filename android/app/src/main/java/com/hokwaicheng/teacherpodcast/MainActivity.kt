package com.hokwaicheng.teacherpodcast

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.hokwaicheng.teacherpodcast.ui.AddShowDialog
import com.hokwaicheng.teacherpodcast.ui.AppIcons
import com.hokwaicheng.teacherpodcast.ui.CoverImage
import com.hokwaicheng.teacherpodcast.ui.HomeScreen
import com.hokwaicheng.teacherpodcast.ui.MineScreen
import com.hokwaicheng.teacherpodcast.ui.PlayerScreen
import com.hokwaicheng.teacherpodcast.ui.ShowsScreen
import com.hokwaicheng.teacherpodcast.ui.TeacherPodcastTheme
import com.hokwaicheng.teacherpodcast.ui.ThemeMode
import com.hokwaicheng.teacherpodcast.ui.UpdateDialog
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val appState: AppState
        get() = (application as PodcastApp).state

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermission()
        handleDeepLink(intent?.data)
        setContent {
            val state = appState
            TeacherPodcastTheme(mode = state.themeMode) {
                StatusBarAppearance(state.themeMode)
                AppRoot(state)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent.data)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    /**
     * teacherpod:// deep links (spec section 5; full CLI/API in ticket 7):
     * play?episode=<id>, subscribe?rss=<url>, search?q=<keyword>.
     */
    private fun handleDeepLink(uri: Uri?) {
        if (uri == null || uri.scheme != "teacherpod") return
        val state = appState
        when (uri.host) {
            "play" -> {
                val episodeId = uri.getQueryParameter("episode") ?: return
                state.scope.launch {
                    val episode = state.repo.episode(episodeId)
                    if (episode != null) {
                        state.playEpisode(episode, state.showTitleOf(episode.showUrl))
                    } else {
                        state.tab = Tab.Player
                    }
                }
            }
            "subscribe" -> {
                val rss = uri.getQueryParameter("rss") ?: return
                state.scope.launch {
                    state.repo.addShow(rss).onSuccess {
                        com.hokwaicheng.teacherpodcast.data.Repo
                            .normalizeInput(rss)?.let { state.openShow(it) }
                    }
                }
            }
            "search" -> {
                state.tab = Tab.Shows
                uri.getQueryParameter("q")?.takeIf { it.isNotBlank() }
                    ?.let { state.searchShows(it) }
            }
        }
    }
}

@Composable
private fun StatusBarAppearance(mode: ThemeMode) {
    val dark = when (mode) {
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        ThemeMode.System -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? ComponentActivity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }
}

private fun tabIcon(tab: Tab): ImageVector = when (tab) {
    Tab.Home -> AppIcons.Home
    Tab.Shows -> AppIcons.List
    Tab.Player -> AppIcons.Play
    Tab.Mine -> AppIcons.Person
}

@Composable
private fun AppRoot(state: AppState) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                MiniPlayer(state)
                // Solid bottom bar (partner consensus), never translucent.
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    Tab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = state.tab == item,
                            onClick = { state.tab = item },
                            icon = {
                                Icon(
                                    imageVector = tabIcon(item),
                                    contentDescription = item.label,
                                    modifier = Modifier.size(28.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            color = MaterialTheme.colorScheme.background,
        ) {
            when (state.tab) {
                Tab.Home -> HomeScreen(state)
                Tab.Shows -> ShowsScreen(state)
                Tab.Player -> PlayerScreen(state)
                Tab.Mine -> MineScreen(state)
            }
        }
    }

    if (state.showAddDialog) {
        AddShowDialog(state)
    }

    UpdateDialog(state)
}

/** Slim now-playing bar above the tab bar; tap opens the player. */
@Composable
private fun MiniPlayer(state: AppState) {
    val playerState by state.player.state.collectAsState()
    if (playerState.episodeId == null || state.tab == Tab.Player) return

    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clickable { state.tab = Tab.Player }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverImage(playerState.imageUrl, 48.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playerState.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (playerState.isPlaying) "正在播放" else "已暂停",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = { state.player.togglePlayPause() },
                modifier = Modifier.size(60.dp),
            ) {
                Icon(
                    imageVector = if (playerState.isPlaying) AppIcons.Pause else AppIcons.Play,
                    contentDescription = if (playerState.isPlaying) "暂停" else "播放",
                    modifier = Modifier.size(38.dp),
                )
            }
        }
    }
}
