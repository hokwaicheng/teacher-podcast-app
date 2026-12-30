package com.hokwaicheng.teacherpodcast

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hokwaicheng.teacherpodcast.ui.TeacherPodcastTheme

/**
 * Ticket 1 skeleton: dark theme, bottom navigation, placeholder pages,
 * and the teacherpod:// deep-link entry (full CLI/API in ticket 7).
 */
class MainActivity : ComponentActivity() {

    private val deepLink = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLink.value = intent?.data
        setContent {
            TeacherPodcastTheme {
                AppRoot(deepLink = deepLink.value)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLink.value = intent.data
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    Home("首页", Icons.Filled.Home),
    Shows("节目", Icons.Filled.List),
    Player("播放器", Icons.Filled.PlayArrow),
    Mine("我的", Icons.Filled.Person),
}

@Composable
private fun AppRoot(deepLink: Uri?) {
    var tabName by rememberSaveable { mutableStateOf(Tab.Home.name) }

    // Deep-link routing placeholder: land on the matching tab.
    // play -> 播放器, subscribe/search -> 节目 (ticket 7 wires real actions).
    val deepLinkTab = when (deepLink?.host) {
        "play" -> Tab.Player
        "subscribe", "search" -> Tab.Shows
        else -> null
    }
    if (deepLinkTab != null && tabName != deepLinkTab.name) {
        tabName = deepLinkTab.name
    }
    val tab = Tab.valueOf(tabName)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // Frosted-glass feel, restrained: translucent surface only here
            // and on the player, never inside scrolling lists.
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                tonalElevation = 0.dp,
            ) {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tabName = item.name },
                        icon = {
                            Icon(
                                imageVector = item.icon,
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
                    )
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
            when (tab) {
                Tab.Home -> HomePage(deepLink)
                Tab.Shows -> ShowsPage()
                Tab.Player -> PlayerPage(deepLink)
                Tab.Mine -> MinePage()
            }
        }
    }
}

@Composable
private fun PageColumn(content: @Composable () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { content() }
    }
}

@Composable
private fun PlaceholderCard(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HomePage(deepLink: Uri?) {
    PageColumn {
        Text(text = "老师播客", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "夜里听节目，息屏也能播。",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        PlaceholderCard(
            title = "继续收听",
            body = "票5 接入进度续播后，这里显示上次听到哪一期。",
        )
        Spacer(Modifier.height(16.dp))
        PlaceholderCard(
            title = "最新一期",
            body = "票2 数据层接入后，这里显示订阅节目的新期。",
        )
        if (deepLink != null) {
            Spacer(Modifier.height(16.dp))
            PlaceholderCard(
                title = "深链入口",
                body = "收到：$deepLink（票7 接入完整 CLI/API）",
            )
        }
    }
}

@Composable
private fun ShowsPage() {
    PageColumn {
        Text(text = "节目", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(20.dp))
        PlaceholderCard(
            title = "欸！我說到哪裡了？",
            body = "王伟忠主持 · 中广流行网。票2 预置全部 787 期，票3 做列表与搜索。",
        )
        Spacer(Modifier.height(16.dp))
        PlaceholderCard(
            title = "添加节目",
            body = "票6 接入搜节目名添加、粘 RSS 添加与 OPML 导入。",
        )
    }
}

@Composable
private fun PlayerPage(deepLink: Uri?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "播放器", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(24.dp))
        PlaceholderCard(
            title = "尚未播放",
            body = "票4 接入 Media3 前台服务：息屏继续播、锁屏控制、快进30秒、后退15秒、倍速。",
        )
        if (deepLink?.host == "play") {
            Spacer(Modifier.height(16.dp))
            PlaceholderCard(
                title = "深链播放",
                body = "收到：$deepLink（票7 接入真实播放）",
            )
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = { /* Ticket 4 wires real playback. */ },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = "播放",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "骨架占位，票4 换真播放",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.Unspecified,
        )
    }
}

@Composable
private fun MinePage() {
    PageColumn {
        Text(text = "我的", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(20.dp))
        PlaceholderCard(
            title = "收藏与已听",
            body = "票5 接入收藏、已听标记与进度管理。",
        )
        Spacer(Modifier.height(16.dp))
        PlaceholderCard(
            title = "下载管理",
            body = "票6 接入可选离线下载；默认在线听，不占空间。",
        )
        Spacer(Modifier.height(16.dp))
        PlaceholderCard(
            title = "检查更新",
            body = "票8 接入应用内更新（校验签名与哈希、断线续传）。当前版本 0.1.0（骨架）。",
        )
    }
}
