package com.hokwaicheng.teacherpodcast.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

/** One Apple Podcasts search hit; feedUrl is the subscribable RSS. */
data class SearchResult(
    val title: String,
    val author: String,
    val feedUrl: String,
    val artworkUrl: String,
    val episodeCount: Int,
    val genre: String,
    /** 播客 / 喜马拉雅·免费 / 喜马拉雅·付费（仅免费集） */
    val source: String = "播客",
)

/**
 * Search shows by name via the public iTunes Search API (no key needed).
 * country=TW because the teacher listens to Taiwan/Chinese shows first;
 * the same endpoint finds English shows too. Runs on IO dispatcher.
 */
object PodcastSearch {

    fun search(term: String): List<SearchResult> {
        val q = URLEncoder.encode(term.trim(), "UTF-8")
        val url = "https://itunes.apple.com/search?term=$q" +
            "&media=podcast&entity=podcast&limit=30&country=TW"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "TeacherPodcast/0.3 (Android)")
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode != 200) {
                throw IllegalStateException("搜索服务返回 ${conn.responseCode}")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val results = JSONObject(body).optJSONArray("results")
                ?: return emptyList()
            val out = ArrayList<SearchResult>()
            for (i in 0 until results.length()) {
                val r = results.optJSONObject(i) ?: continue
                val feed = r.optString("feedUrl")
                if (feed.isEmpty()) continue
                out += SearchResult(
                    title = r.optString("collectionName").ifEmpty { r.optString("trackName") },
                    author = r.optString("artistName"),
                    feedUrl = feed.replaceFirst("http://", "https://"),
                    artworkUrl = r.optString("artworkUrl600")
                        .ifEmpty { r.optString("artworkUrl100") },
                    episodeCount = r.optInt("trackCount"),
                    genre = r.optString("primaryGenreName"),
                )
            }
            return out
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Search Ximalaya albums. Subscribing uses the album RSS
     * (ximalaya.com/album/<id>.xml), whose enclosures are the free
     * publicly playable episodes; paid/VIP content is not bypassed —
     * a paid album only yields whatever free episodes the feed lists.
     */
    fun searchXimalaya(term: String): List<SearchResult> {
        val q = URLEncoder.encode(term.trim(), "UTF-8")
        val url = "https://search.ximalaya.com/front/v1?core=album&kw=$q&page=1&rows=20"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36",
            )
            setRequestProperty("Referer", "https://www.ximalaya.com/")
        }
        try {
            if (conn.responseCode != 200) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val docs = JSONObject(body).optJSONObject("response")
                ?.optJSONArray("docs") ?: return emptyList()
            val out = ArrayList<SearchResult>()
            for (i in 0 until docs.length()) {
                val d = docs.optJSONObject(i) ?: continue
                val id = d.optLong("id")
                if (id <= 0) continue
                val paid = d.optBoolean("is_paid")
                out += SearchResult(
                    title = d.optString("title"),
                    author = d.optString("nickname"),
                    feedUrl = "https://www.ximalaya.com/album/$id.xml",
                    artworkUrl = d.optString("cover_path")
                        .replaceFirst("http://", "https://"),
                    episodeCount = d.optInt("tracks"),
                    genre = "",
                    source = if (paid) "喜马拉雅·付费（仅免费集）" else "喜马拉雅·免费",
                )
            }
            return out
        } catch (_: Exception) {
            return emptyList()
        } finally {
            conn.disconnect()
        }
    }
}
