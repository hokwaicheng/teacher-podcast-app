package com.hokwaicheng.teacherpodcast.data

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Offline downloads: one mp3 per episode under filesDir/downloads.
 * Plain HttpURLConnection streaming (ponytail: no download library);
 * partial files use a .part suffix and are renamed only when complete,
 * so playback never sees a truncated file. State lives in Room
 * (downloadState 0 none / 1 downloading / 2 done / 3 failed) plus a
 * live progress map for the UI.
 */
class Downloads(
    context: Context,
    private val repo: Repo,
    private val scope: CoroutineScope,
) {
    private val dir = File(context.filesDir, "downloads").apply { mkdirs() }

    /** episodeId -> 0f..1f while downloading. */
    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progress: StateFlow<Map<String, Float>> = _progress

    private fun fileFor(episodeId: String): File {
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(episodeId.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$hash.mp3")
    }

    fun download(episode: EpisodeEntity) {
        if (episode.id in _progress.value) return
        _progress.value += episode.id to 0f
        scope.launch {
            repo.setDownload(episode.id, "", 1, 0)
            val target = fileFor(episode.id)
            val part = File(dir, target.name + ".part")
            try {
                val bytes = withContext(Dispatchers.IO) {
                    val source = if (Bilibili.isBilibiliAudio(episode.audioUrl)) {
                        Bilibili.resolveAudio(episode.audioUrl).first
                    } else if (YouTube.isYouTubeAudio(episode.audioUrl)) {
                        YouTube.resolveAudio(episode.audioUrl).first
                    } else {
                        episode.audioUrl
                    }
                    fetch(source, part) { p ->
                        _progress.value += episode.id to p
                    }
                }
                if (!part.renameTo(target)) {
                    part.copyTo(target, overwrite = true)
                    part.delete()
                }
                repo.setDownload(episode.id, target.absolutePath, 2, bytes)
            } catch (e: Exception) {
                part.delete()
                repo.setDownload(episode.id, "", 3, 0)
            } finally {
                _progress.value -= episode.id
            }
        }
    }

    fun delete(episode: EpisodeEntity) {
        scope.launch {
            withContext(Dispatchers.IO) {
                if (episode.downloadPath.isNotEmpty()) File(episode.downloadPath).delete()
                fileFor(episode.id).delete()
            }
            repo.setDownload(episode.id, "", 0, 0)
        }
    }

    /** Blocking download with redirects; returns byte count. */
    private fun fetch(url: String, dest: File, onProgress: (Float) -> Unit): Long {
        var current = url
        repeat(6) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "TeacherPodcast/0.3 (Android)")
                if (current.contains("bilivideo.com")) {
                    setRequestProperty("Referer", "https://www.bilibili.com/")
                }
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                        ?: throw IllegalStateException("服务器重定向但没给地址")
                    current = URL(URL(current), location).toString()
                    return@repeat
                }
                if (code != 200) throw IllegalStateException("服务器返回 $code")
                val total = conn.contentLengthLong
                var done = 0L
                conn.inputStream.buffered().use { input ->
                    dest.outputStream().buffered().use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            done += n
                            if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
                if (done == 0L) throw IllegalStateException("下载到空文件")
                return done
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("重定向次数太多")
    }
}
