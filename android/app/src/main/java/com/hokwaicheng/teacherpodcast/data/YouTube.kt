package com.hokwaicheng.teacherpodcast.data

import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import android.util.Xml

/**
 * YouTube channel subscription, mirroring the Bilibili route:
 * listing from the channel's public Atom feed (latest 15 videos),
 * audio resolved at play time via the InnerTube player API with the
 * Android client (verified 2026-12-31: direct audio/mp4 URLs, no
 * signature cipher, range requests OK). Stream URLs expire, so
 * episodes store youtube://video/<id> and resolve on play/download.
 * No login, no paid content.
 */
object YouTube {

    private const val UA =
        "com.google.android.youtube/20.10.38 (Linux; U; Android 15) gzip"

    fun showUrl(channelId: String) = "youtube://channel/$channelId"

    fun isYouTubeShow(rssUrl: String) = rssUrl.startsWith("youtube://")

    fun isYouTubeAudio(audioUrl: String) = audioUrl.startsWith("youtube://video/")

    /** Channel id from a pasted channel URL / feed URL, or null. */
    fun parseChannelId(input: String): String? {
        val text = input.trim()
        Regex("""youtube\.com/channel/(UC[0-9A-Za-z_-]{20,})""").find(text)
            ?.let { return it.groupValues[1] }
        Regex("""channel_id=(UC[0-9A-Za-z_-]{20,})""").find(text)
            ?.let { return it.groupValues[1] }
        // @handle links resolve to a channel id at fetch time.
        Regex("""youtube\.com/(@[0-9A-Za-z_.-]+)""").find(text)
            ?.let { return it.groupValues[1] }
        return null
    }

    fun fetchFeed(channelRef: String): ParsedFeed {
        val channelId = if (channelRef.startsWith("@")) {
            resolveHandle(channelRef)
        } else {
            channelRef
        }
        val url = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", UA)
        }
        try {
            if (conn.responseCode != 200) {
                throw IllegalStateException("YouTube 频道抓取失败 ${conn.responseCode}")
            }
            return conn.inputStream.use { parseAtom(it) }
        } finally {
            conn.disconnect()
        }
    }

    private fun resolveHandle(handle: String): String {
        val conn = (URL("https://www.youtube.com/$handle")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36",
            )
        }
        try {
            val html = conn.inputStream.bufferedReader().use { it.readText() }
            return Regex(""""channelId":"(UC[0-9A-Za-z_-]{20,})"""").find(html)
                ?.groupValues?.get(1)
                ?: throw IllegalStateException("没找到这个 YouTube 频道")
        } finally {
            conn.disconnect()
        }
    }

    private fun parseAtom(input: java.io.InputStream): ParsedFeed {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)
        var feedTitle = ""
        var author = ""
        val episodes = ArrayList<ParsedEpisode>()
        var inEntry = false
        var videoId = ""
        var title = ""
        var published = 0L
        var description = ""
        var thumb = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "entry" -> {
                        inEntry = true
                        videoId = ""; title = ""; published = 0L
                        description = ""; thumb = ""
                    }
                    "title" -> {
                        val text = parser.nextText().trim()
                        if (inEntry) title = text else if (feedTitle.isEmpty()) feedTitle = text
                    }
                    "name" -> if (!inEntry) author = parser.nextText().trim()
                    "yt:videoId" -> videoId = parser.nextText().trim()
                    "published" -> published = parseDate(parser.nextText().trim())
                    "media:description" -> description = parser.nextText().trim()
                    "media:thumbnail" -> thumb = parser.getAttributeValue(null, "url") ?: ""
                }
                XmlPullParser.END_TAG -> if (parser.name == "entry") {
                    inEntry = false
                    if (videoId.isNotEmpty()) {
                        episodes += ParsedEpisode(
                            guid = videoId,
                            title = title,
                            pubDate = published,
                            durationSec = 0,
                            audioUrl = "youtube://video/$videoId",
                            imageUrl = thumb,
                            description = description,
                        )
                    }
                }
            }
            event = parser.next()
        }
        if (episodes.isEmpty()) throw IllegalStateException("这个 YouTube 频道没有可抓的视频")
        return ParsedFeed(
            title = feedTitle,
            author = author.ifEmpty { "YouTube 频道" },
            imageUrl = episodes.first().imageUrl,
            description = "YouTube 频道，只播声音；列表为最近 ${episodes.size} 条。",
            episodes = episodes,
        )
    }

    private fun parseDate(text: String): Long = runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).parse(text)?.time ?: 0L
    }.getOrDefault(0L)

    /** Resolve a playable audio stream URL + duration seconds. */
    fun resolveAudio(audioUrl: String): Pair<String, Long> {
        val videoId = audioUrl.removePrefix("youtube://video/")
        var newPipeError: Exception? = null
        try {
            return NewPipeYouTube.resolveAudio(videoId)
        } catch (e: Exception) {
            // fall through to the plain InnerTube clients below
            newPipeError = e
            android.util.Log.w("YouTube", "NewPipe resolve failed", e)
        }
        var lastError: Exception? = null
        for (client in CLIENTS) {
            try {
                return resolveWithClient(videoId, client)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw IllegalStateException(
            "YouTube 连不上（NewPipe：${newPipeError?.javaClass?.simpleName} ${newPipeError?.message}（${com.hokwaicheng.teacherpodcast.potoken.PoTokenProviderImpl.lastDiag}）；直连：${lastError?.message ?: "未知"}）。" +
                "YouTube 需要能直连的网络，检查代理/VPN 是否覆盖本 App。",
        )
    }

    private data class Client(
        val name: String,
        val version: String,
        val sdk: Int,
        val ua: String,
        val clientId: Int,
    )

    private val CLIENTS = listOf(
        // TV client is known to answer on flagged IPs without a token
        // (2026-07 reports); try it first.
        Client(
            "TVHTML5", "7.20260120.13.00", 0,
            "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
            7,
        ),
        Client(
            "ANDROID_MUSIC", "7.27.52", 35,
            "com.google.android.apps.youtube.music/7.27.52 (Linux; U; Android 15) gzip",
            21,
        ),
        Client("ANDROID", "20.10.38", 35, UA, 3),
        Client(
            "ANDROID_VR", "1.65.10", 32,
            "com.google.android.apps.youtube.vr.oculus/1.65.10 " +
                "(Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            28,
        ),
        Client(
            "IOS", "20.10.4", 0,
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
            5,
        ),
        Client("ANDROID", "19.47.53", 34, UA, 3),
    )

    @Volatile
    private var visitorData: String? = null

    private fun fetchVisitorData(): String? {
        visitorData?.let { return it }
        return runCatching {
            val body = JSONObject().put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "ANDROID")
                        .put("clientVersion", "20.10.38")
                        .put("androidSdkVersion", 35),
                ),
            ).toString()
            val conn = (URL("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false")
                .openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", UA)
            }
            try {
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode != 200) return@runCatching null
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                json.optJSONObject("responseContext")?.optString("visitorData")
                    ?.takeIf { it.isNotEmpty() }
                    .also { visitorData = it }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun resolveWithClient(
        videoId: String,
        client: Client,
    ): Pair<String, Long> {
        val clientJson = JSONObject()
            .put("clientName", client.name)
            .put("clientVersion", client.version)
            .put("hl", "zh-TW")
            .put("gl", "TW")
        if (client.sdk > 0) clientJson.put("androidSdkVersion", client.sdk)
        fetchVisitorData()?.let { clientJson.put("visitorData", it) }
        val body = JSONObject()
            .put("context", JSONObject().put("client", clientJson))
            .put("videoId", videoId)
            .put("contentCheckOk", true)
            .put("racyCheckOk", true)
            .toString()
        val conn = (URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", client.ua)
            setRequestProperty("X-YouTube-Client-Name", client.clientId.toString())
            setRequestProperty("X-YouTube-Client-Version", client.version)
            setRequestProperty("Origin", "https://www.youtube.com")
            setRequestProperty("Referer", "https://www.youtube.com/")
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode != 200) {
                val err = runCatching {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }
                }.getOrNull().orEmpty()
                val detail = runCatching {
                    JSONObject(err).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotEmpty() } ?: err.take(120)
                throw IllegalStateException(
                    "YouTube 解析失败 ${conn.responseCode} ${client.name}：$detail",
                )
            }
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val status = json.optJSONObject("playabilityStatus")?.optString("status")
            if (status != "OK") {
                val reason = json.optJSONObject("playabilityStatus")?.optString("reason")
                throw IllegalStateException("YouTube 播不了：${reason?.ifEmpty { status } ?: status}")
            }
            val formats = json.optJSONObject("streamingData")
                ?.optJSONArray("adaptiveFormats")
                ?: throw IllegalStateException("YouTube 没给音频流")
            var bestUrl = ""
            var bestBitrate = -1
            for (i in 0 until formats.length()) {
                val f = formats.optJSONObject(i) ?: continue
                val mime = f.optString("mimeType")
                if (!mime.startsWith("audio/")) continue
                val streamUrl = f.optString("url")
                if (streamUrl.isEmpty()) continue
                val bitrate = f.optInt("bitrate") +
                    if (mime.startsWith("audio/mp4")) 1_000_000 else 0
                if (bitrate > bestBitrate) {
                    bestBitrate = bitrate
                    bestUrl = streamUrl
                }
            }
            if (bestUrl.isEmpty()) throw IllegalStateException("YouTube 没给可播的音频流")
            val duration = json.optJSONObject("videoDetails")
                ?.optString("lengthSeconds")?.toLongOrNull() ?: 0L
            return bestUrl to duration
        } finally {
            conn.disconnect()
        }
    }
}
