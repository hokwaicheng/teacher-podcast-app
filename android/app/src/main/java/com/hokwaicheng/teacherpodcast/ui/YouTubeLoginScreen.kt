package com.hokwaicheng.teacherpodcast.ui

import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.hokwaicheng.teacherpodcast.data.YouTubeAuth

/**
 * One-time YouTube sign-in in a WebView. On success the youtube.com
 * cookies (incl. SAPISID) are saved app-private and attached to
 * InnerTube player requests; anonymous requests from the teacher's
 * proxy exit IP are blocked as bots.
 */
@Composable
fun YouTubeLoginScreen(onDone: (Boolean) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "登录 YouTube（只登一次，之后自动用）",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(16.dp),
        )
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxSize(),
            factory = { context ->
                CookieManager.getInstance().setAcceptCookie(true)
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            val cookie = CookieManager.getInstance()
                                .getCookie("https://www.youtube.com")
                            if (cookie != null && cookie.contains("SAPISID=") &&
                                url.contains("youtube.com")
                            ) {
                                YouTubeAuth.save(context, cookie)
                                onDone(true)
                            }
                        }
                    }
                    loadUrl(
                        "https://accounts.google.com/ServiceLogin" +
                            "?service=youtube&continue=https://www.youtube.com/",
                    )
                }
            },
        )
        Button(
            onClick = { onDone(YouTubeAuth.isLoggedIn) },
            modifier = Modifier.padding(16.dp),
        ) {
            Text("取消 / 已登录点这里")
        }
    }
}
