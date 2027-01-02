package com.hokwaicheng.teacherpodcast

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import com.hokwaicheng.teacherpodcast.ui.SearchPreviewScreen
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
                // A .nav: text only, hairline top, no indicator pill.
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .navigationBarsPadding()
                        .padding(vertical = 6.dp),
                ) {
                    Tab.entries.forEach { item ->
                        val selected = state.tab == item
                        Box(
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                                .clickable { state.tab = item },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                },
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // Whole-app left-swipe back (teacher, 2026-12-31).
                // Initial-pass passive observer: never consumes, so
                // scrolls/sliders/chips keep working; fires mid-swipe.
                .pointerInput(Unit) {
                    // Left-swipe back, slow or fast (teacher,
                    // 2027-01-01: slow swipes were stolen by the
                    // vertical scroll). Watch in the Initial pass
                    // and fire as soon as the swipe is clearly
                    // leftward, before scroll can lock on.
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitPointerEvent(PointerEventPass.Initial)
                            if (down.type != PointerEventType.Press) continue
                            val start = down.changes.first().position
                            var fired = false
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                val change = ev.changes.first()
                                val dx = change.position.x - start.x
                                val dy = change.position.y - start.y
                                if (!fired && dx < -110f &&
                                    kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.2f
                                ) {
                                    fired = true
                                    change.consume()
                                    state.goBack()
                                }
                                if (ev.type == PointerEventType.Release ||
                                    ev.type == PointerEventType.Exit ||
                                    !change.pressed
                                ) break
                            }
                        }
                    }
                },
            color = MaterialTheme.colorScheme.background,
        ) {
            if (state.previewResult != null) {
                SearchPreviewScreen(state)
            } else when (state.tab) {
                Tab.Home -> HomeScreen(state)
                Tab.Shows -> ShowsScreen(state)
                Tab.Player -> PlayerScreen(state)
                Tab.Mine -> if (state.showYouTubeLogin) {
                    com.hokwaicheng.teacherpodcast.ui.YouTubeLoginScreen { ok ->
                        state.youTubeLoggedIn = ok
                        state.showYouTubeLogin = false
                    }
                } else {
                    MineScreen(state)
                }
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
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surfaceVariant,
                    androidx.compose.foundation.shape.RoundedCornerShape(99.dp),
                )
                .heightIn(min = 64.dp)
                .clickable { state.tab = Tab.Player }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = com.hokwaicheng.teacherpodcast.ui.displayTitle(playerState.title, playerState.showTitle),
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
            com.hokwaicheng.teacherpodcast.ui.PlayCircle(
                isPlaying = playerState.isPlaying,
                filled = true,
                size = 48,
            ) { state.player.togglePlayPause() }
        }
    }
}
