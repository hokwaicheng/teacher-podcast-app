package com.hokwaicheng.teacherpodcast.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
)

/**
 * In-app update via GitHub Releases (public repo, no token in the app).
 * Check -> prompt -> download with progress -> hand the APK to the system
 * installer. Android requires the user to confirm the final install tap;
 * silent self-update is not possible for a normally installed app.
 */
object Updater {

    private const val REPO = "https://github.com/hokwaicheng/teacher-podcast-app"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) TeacherPodcast-Android"

    private fun open(url: String, follow: Boolean = true): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = follow
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", "text/html,application/atom+xml,*/*")
        }

    /**
     * Blocking; call on a background dispatcher. Returns null when no
     * release yet. Deliberately avoids api.github.com: unauthenticated
     * API calls get 403 rate-limited on the teacher's network (seen on
     * device 2026-12-31). Instead: /releases/latest redirect gives the
     * tag, releases.atom gives the notes, expanded_assets lists the APK.
     */
    fun fetchLatest(): ReleaseInfo? {
        // 1) Latest tag from the redirect target.
        val tag: String
        val latest = open("$REPO/releases/latest", follow = false)
        try {
            val location = latest.getHeaderField("Location") ?: return null
            tag = location.substringAfterLast("/tag/").trim()
            if (tag.isEmpty() || tag == location) return null
        } finally {
            latest.disconnect()
        }
        // 2) APK asset link from the expanded-assets fragment.
        var apkUrl = ""
        val assets = open("$REPO/releases/expanded_assets/$tag")
        try {
            if (assets.responseCode == 200) {
                val html = assets.inputStream.bufferedReader().use { it.readText() }
                val match = Regex("""href="([^"]+\.apk)"""", RegexOption.IGNORE_CASE)
                    .find(html)
                if (match != null) {
                    apkUrl = URL(URL(REPO), match.groupValues[1]).toString()
                }
            }
        } finally {
            assets.disconnect()
        }
        if (apkUrl.isEmpty()) {
            throw IllegalStateException("新版 $tag 还没附安装包，请稍后再试")
        }
        // 3) Release notes from the Atom feed (best effort).
        var notes = ""
        runCatching {
            val atom = open("$REPO/releases.atom")
            try {
                if (atom.responseCode == 200) {
                    val xml = atom.inputStream.bufferedReader().use { it.readText() }
                    val entry = xml.substringAfter("<entry>", "")
                    val content = Regex(
                        "<content[^>]*>(.*?)</content>",
                        RegexOption.DOT_MATCHES_ALL,
                    ).find(entry)?.groupValues?.get(1) ?: ""
                    notes = content
                        .replace("&lt;", "<").replace("&gt;", ">")
                        .replace("&quot;", "\"").replace("&#39;", "'")
                        .replace("&amp;", "&")
                        .replace(Regex("<br\\s*/?>"), "\n")
                        .replace(Regex("</p>\\s*<p>"), "\n\n")
                        .replace(Regex("<[^>]+>"), "")
                        .trim()
                }
            } finally {
                atom.disconnect()
            }
        }
        return ReleaseInfo(
            versionName = tag.removePrefix("v"),
            notes = notes,
            apkUrl = apkUrl,
            apkSize = 0,
        )
    }

    /** True when [latest] is a higher dotted version than [current]. */
    fun isNewer(latest: String, current: String): Boolean {
        val a = latest.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val b = current.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /**
     * Blocking download to cacheDir/updates; [onProgress] gets 0f..1f
     * (or -1f when the server gives no length). Follows redirects manually
     * because GitHub asset URLs redirect to signed storage URLs.
     */
    fun downloadApk(
        context: Context,
        info: ReleaseInfo,
        onProgress: (Float) -> Unit,
    ): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, "teacher-podcast-${info.versionName}.apk")
        var url = info.apkUrl
        repeat(6) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", UA)
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    url = URL(URL(url), conn.getHeaderField("Location")
                        ?: throw IllegalStateException("下载重定向没给地址")).toString()
                    return@repeat
                }
                if (code != 200) throw IllegalStateException("下载失败，服务器返回 $code")
                val total = conn.contentLengthLong
                var done = 0L
                conn.inputStream.use { input ->
                    out.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            done += n
                            onProgress(if (total > 0) done.toFloat() / total else -1f)
                        }
                    }
                }
                return out
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("下载重定向次数太多")
    }

    /** Whether the system currently allows this app to install packages. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    /** Opens the system settings page for "install unknown apps" for this app. */
    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** Hands the downloaded APK to the system installer UI. */
    fun installApk(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
