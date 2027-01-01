package com.hokwaicheng.teacherpodcast.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import org.json.JSONObject

/**
 * Bilibili UP主 subscription source. Shows are stored with rssUrl
 * "bilibili://user/<uid>", episodes with audioUrl
 * "bilibili://video/<bvid>", resolved to a stream URL at play time.
 *
 * Route chosen after live testing (2026-12-31, route 3 per teacher):
 * the video list comes straight from the official space arc/search
 * API with WBI signing + buvid cookie + dm fingerprint params;
 * HTTP 412 风控 is intermittent and a retry passes (all four preset
 * UP主 verified, 30 videos each). Public RSSHub instances remain
 * only as fallback. Audio resolves through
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

    /**
     * Fetch the UP主 video list: WBI-signed official API first
     * (412 风控 is intermittent, retry), RSSHub rotation as fallback.
     */
    fun fetchFeed(uid: String): ParsedFeed {
        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                return fetchFeedWbi(uid)
            } catch (e: Exception) {
                lastError = e
                if (attempt < 2) Thread.sleep(1500)
            }
        }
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

    // WBI signing (algorithm as documented by bilibili-API-collect).
    private val MIXIN_TAB = intArrayOf(
        46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
        27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
        37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
        22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52,
    )

    private fun md5(text: String): String =
        MessageDigest.getInstance("MD5").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun fetchFeedWbi(uid: String): ParsedFeed {
        val spi = getJson("https://api.bilibili.com/x/frontend/finger/spi", "https://www.bilibili.com/")
        val cookie = "buvid3=${spi.getJSONObject("data").getString("b_3")};" +
            " buvid4=${spi.getJSONObject("data").getString("b_4")}"
        val nav = getJson("https://api.bilibili.com/x/web-interface/nav", "https://www.bilibili.com/", cookie)
        val wbi = nav.getJSONObject("data").getJSONObject("wbi_img")
        val imgKey = wbi.getString("img_url").substringAfterLast("/").substringBefore(".")
        val subKey = wbi.getString("sub_url").substringAfterLast("/").substringBefore(".")
        val mixin = MIXIN_TAB.map { (imgKey + subKey)[it] }.joinToString("").take(32)

        val params = sortedMapOf(
            "mid" to uid, "pn" to "1", "ps" to "30", "order" to "pubdate",
            "platform" to "web", "web_location" to "1550101",
            "dm_img_list" to "[]",
            "dm_img_str" to "V2ViR0wgMS4wIChPcGVuR0wgRVMgMi4wIENocm9taXVtKQ",
            "dm_cover_img_str" to
                "QU5HTEUgKEludGVsLCBJbnRlbChSKSBIRCBHcmFwaGljcyBEaXJlY3QzRDExIHZzXzVfMCBwc181XzAsIEQzRDExKQ",
            "dm_img_inter" to """{"ds":[],"wh":[0,0,0],"of":[0,0,0]}""",
            "wts" to (System.currentTimeMillis() / 1000).toString(),
        )
        val query = params.entries.joinToString("&") {
            "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}"
        }
        val signed = "$query&w_rid=${md5(query + mixin)}"
        val resp = getJson(
            "https://api.bilibili.com/x/space/wbi/arc/search?$signed",
            "https://space.bilibili.com/$uid", cookie,
        )
        if (resp.optInt("code") != 0) {
            throw IllegalStateException("B站列表接口 ${resp.optInt("code")}：${resp.optString("message")}")
        }
        val vlist = resp.getJSONObject("data").getJSONObject("list").getJSONArray("vlist")
        if (vlist.length() == 0) throw IllegalStateException("B站列表为空")
        val episodes = (0 until vlist.length()).map { i ->
            val v = vlist.getJSONObject(i)
            val parts = v.optString("length").split(":").map { it.toLongOrNull() ?: 0 }
            val duration = parts.fold(0L) { acc, p -> acc * 60 + p }
            ParsedEpisode(
                guid = v.getString("bvid"),
                title = v.optString("title"),
                pubDate = v.optLong("created") * 1000,
                durationSec = duration,
                audioUrl = "bilibili://video/" + v.getString("bvid"),
                imageUrl = v.optString("pic").let { if (it.startsWith("//")) "https:$it" else it },
                description = v.optString("description"),
            )
        }
        val author = vlist.getJSONObject(0).optString("author")
        return ParsedFeed(
            title = author.ifEmpty { "B站 UP主" },
            author = "B站 UP主",
            imageUrl = episodes.firstOrNull()?.imageUrl ?: "",
            description = "",
            episodes = episodes,
        )
    }

    /**
     * Resolve bilibili://video/<bvid> to a playable stream URL.
     * Also returns duration seconds from pagelist when available.
     */
    fun resolveAudio(audioUrl: String): Pair<String, Long> {
        var last: Exception? = null
        repeat(3) { attempt ->
            try {
                return resolveAudioOnce(audioUrl)
            } catch (e: Exception) {
                last = e
                if (attempt < 2) Thread.sleep(1200)
            }
        }
        throw last ?: IllegalStateException("B站解析失败")
    }

    private fun resolveAudioOnce(audioUrl: String): Pair<String, Long> {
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

    private fun getJson(url: String, referer: String, cookie: String = ""): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Referer", referer)
            if (cookie.isNotEmpty()) setRequestProperty("Cookie", cookie)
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
