package com.hokwaicheng.teacherpodcast.data

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/**
 * Bilibili UP主 subscription source. Shows are stored with rssUrl
 * "bilibili://user/<uid>", episodes with audioUrl
 * "bilibili://video/<bvid>", resolved to a stream URL at play time.
 *
 * Route chosen after live testing (2026-12-31): the official
 * space arc/search API returns 风控 -352 / HTTP 412 unauthenticated,
 * so the video list comes from public RSSHub instances (rotated,
 * first success wins; ~30 latest videos). Audio resolves through
 * the public pagelist + playurl APIs, which answered unauthenticated:
 * qn=16 mp4 stream (ExoPlayer plays its audio track screen-off).
 * DASH pure-audio was empty without login, so traffic is heavier
 * than a podcast mp3. This source can break when Bilibili tightens
 * risk control; the UI says so.
 */
object Bilibili {

    private val RSSHUB_INSTANCES = listOf(
        "https://rsshub.rssforever.com",
        "https://rsshub.app",
        "https://rsshub.pseudoyu.com",
        "https://hub.slarker.me",
    )

    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"

    /** Extract a UID from a space link, a bare UID, or null. */
    fun parseUid(input: String): String? {
        val text = input.trim()
        Regex("""space\.bilibili\.com/(\d+)""").find(text)?.let { return it.groupValues[1] }
        Regex("""bilibili://user/(\d+)""").find(text)?.let { return it.groupValues[1] }
        if (text.matches(Regex("""\d{4,}"""))) return text
        return null
    }

    fun showUrl(uid: String) = "bilibili://user/$uid"

    fun isBilibiliShow(rssUrl: String) = rssUrl.startsWith("bilibili://user/")

    fun isBilibiliAudio(audioUrl: String) = audioUrl.startsWith("bilibili://video/")

    /** Fetch the UP主 video list as a ParsedFeed via RSSHub rotation. */
    fun fetchFeed(uid: String): ParsedFeed {
        var lastError: Exception? = null
        for (instance in RSSHUB_INSTANCES) {
            try {
                val feed = Rss.fetchAndParse("$instance/bilibili/user/video/$uid")
                if (feed.episodes.isNotEmpty()) {
                    return feed.copy(
                        title = feed.title.removeSuffix(" 的 bilibili 空间"),
                        author = "B站 UP主 · 源可能不稳定",
                    )
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw IllegalStateException(
            "B站列表抓取失败（风控或 RSSHub 实例不可用）：${lastError?.message ?: "无数据"}",
        )
    }

    /**
     * Resolve bilibili://video/<bvid> to a playable stream URL.
     * Also returns duration seconds from pagelist when available.
     */
    fun resolveAudio(audioUrl: String): Pair<String, Long> {
        val bvid = audioUrl.removePrefix("bilibili://video/")
        val pages = getJson(
            "https://api.bilibili.com/x/player/pagelist?bvid=$bvid",
            "https://www.bilibili.com/video/$bvid",
        )
        if (pages.optInt("code") != 0) {
            throw IllegalStateException("B站解析失败：${pages.optString("message")}")
        }
        val page = pages.optJSONArray("data")?.optJSONObject(0)
            ?: throw IllegalStateException("B站解析失败：没有分P信息")
        val cid = page.optLong("cid")
        val durationSec = page.optLong("duration")
        val play = getJson(
            "https://api.bilibili.com/x/player/playurl?bvid=$bvid&cid=$cid" +
                "&fnval=1&qn=16&platform=html5",
            "https://www.bilibili.com/video/$bvid",
        )
        if (play.optInt("code") != 0) {
            throw IllegalStateException("B站取流失败：${play.optString("message")}")
        }
        val durl = play.optJSONObject("data")?.optJSONArray("durl")?.optJSONObject(0)
        val stream = durl?.optString("url").orEmpty()
        if (stream.isEmpty()) throw IllegalStateException("B站取流失败：没有播放地址")
        return stream to durationSec
    }

    private fun getJson(url: String, referer: String): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Referer", referer)
        }
        try {
            if (conn.responseCode != 200) {
                throw IllegalStateException("B站接口返回 ${conn.responseCode}（可能风控）")
            }
            return JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }
}
