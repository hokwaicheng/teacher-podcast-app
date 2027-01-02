package com.hokwaicheng.teacherpodcast.data

import android.content.Context
import com.hokwaicheng.teacherpodcast.potoken.PoTokenProviderImpl
import java.net.HttpURLConnection
import java.net.URL
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.services.youtube.extractors.YoutubeStreamExtractor

/**
 * YouTube audio resolution via NewPipeExtractor (GPL-3.0) with a
 * BotGuard poToken minted in a hidden WebView, the same route
 * NewPipe itself uses. YouTube rejects token-less InnerTube player
 * requests with 400 FAILED_PRECONDITION since 2026-03.
 */
object NewPipeYouTube {

    fun init(context: Context) {
        PoTokenProviderImpl.appContext = context.applicationContext
        NewPipe.init(HttpDownloader)
        YoutubeStreamExtractor.setPoTokenProvider(PoTokenProviderImpl)
    }

    /** Best audio stream URL + duration seconds for a video id. */
    fun resolveAudio(videoId: String): Pair<String, Long> {
        try {
            val extractor = ServiceList.YouTube.getStreamExtractor(
                "https://www.youtube.com/watch?v=$videoId",
            )
            extractor.fetchPage()
            val best = extractor.audioStreams
                .filter { it.content.isNotEmpty() }
                .maxByOrNull { it.averageBitrate }
                ?: throw IllegalStateException("NewPipe 没给音频流")
            return best.content to extractor.length
        } catch (e: Exception) {
            // The extractor tries token-less clients first and gives up
            // on LOGIN_REQUIRED without ever asking for a poToken
            // (seen on device 2027-01-02, diag "未调用"). Force the WEB
            // client with a BotGuard token ourselves.
            return resolveWebWithPoToken(videoId, e)
        }
    }

    private fun resolveWebWithPoToken(videoId: String, cause: Exception): Pair<String, Long> {
        val token = PoTokenProviderImpl.getWebClientPoToken(videoId)
            ?: throw IllegalStateException("令牌生成不可用（${PoTokenProviderImpl.lastDiag}）", cause)
        val body = org.json.JSONObject()
            .put(
                "context", org.json.JSONObject().put(
                    "client", org.json.JSONObject()
                        .put("clientName", "WEB")
                        .put("clientVersion", "2.20260101.00.00")
                        .put("hl", "zh-TW")
                        .put("gl", "TW")
                        .put("visitorData", token.visitorData),
                ),
            )
            .put("videoId", videoId)
            .put(
                "serviceIntegrityDimensions", org.json.JSONObject()
                    .put("poToken", token.playerRequestPoToken),
            )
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
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36",
            )
            setRequestProperty("X-YouTube-Client-Name", "1")
            setRequestProperty("X-YouTube-Client-Version", "2.20260101.00.00")
            setRequestProperty("X-Goog-Visitor-Id", token.visitorData)
            YouTubeAuth.cookie?.let { setRequestProperty("Cookie", it) }
            YouTubeAuth.authorization()?.let {
                setRequestProperty("Authorization", it)
                setRequestProperty("X-Origin", "https://www.youtube.com")
            }
            setRequestProperty("Origin", "https://www.youtube.com")
            setRequestProperty("Referer", "https://www.youtube.com/watch?v=$videoId")
        }
        val text = try {
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val t = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("WEB+令牌 HTTP $code：${t.take(200)}", cause)
            }
            t
        } finally {
            conn.disconnect()
        }
        val root = org.json.JSONObject(text)
        val status = root.optJSONObject("playabilityStatus")
        if (status?.optString("status") != "OK") {
            throw IllegalStateException(
                "WEB+令牌 ${status?.optString("status")} ${status?.optString("reason")}",
                cause,
            )
        }
        val formats = root.getJSONObject("streamingData")
            .optJSONArray("adaptiveFormats")
            ?: throw IllegalStateException("WEB+令牌没给格式", cause)
        var bestUrl: String? = null
        var bestScore = -1
        for (i in 0 until formats.length()) {
            val f = formats.getJSONObject(i)
            val mime = f.optString("mimeType")
            val url = f.optString("url")
            if (!mime.startsWith("audio/") || url.isEmpty()) continue
            val score = f.optInt("bitrate") + if (mime.contains("mp4")) 1_000_000 else 0
            if (score > bestScore) {
                bestScore = score
                bestUrl = url
            }
        }
        val url = bestUrl ?: throw IllegalStateException("WEB+令牌没给音频流", cause)
        val withPot = url + (if (url.contains("?")) "&" else "?") +
            "pot=" + java.net.URLEncoder.encode(token.streamingDataPoToken, "UTF-8")
        val length = root.optJSONObject("videoDetails")
            ?.optString("lengthSeconds")?.toLongOrNull() ?: 0L
        return withPot to length
    }

    private object HttpDownloader : Downloader() {
        override fun execute(request: Request): Response {
            val conn = (URL(request.url()).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = request.httpMethod()
                instanceFollowRedirects = true
                request.headers().forEach { (name, values) ->
                    values.forEach { addRequestProperty(name, it) }
                }
                if (request.url().contains("youtube.com")) {
                    YouTubeAuth.cookie?.let { addRequestProperty("Cookie", it) }
                    YouTubeAuth.authorization()?.let {
                        addRequestProperty("Authorization", it)
                        addRequestProperty("X-Origin", "https://www.youtube.com")
                    }
                }
                if (request.dataToSend() != null) doOutput = true
            }
            try {
                request.dataToSend()?.let { data ->
                    conn.outputStream.use { it.write(data) }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val headers = conn.headerFields
                    .filterKeys { it != null }
                    .mapValues { it.value.toList() }
                return Response(
                    code,
                    conn.responseMessage ?: "",
                    headers,
                    body,
                    conn.url.toString(),
                )
            } finally {
                conn.disconnect()
            }
        }
    }
}
