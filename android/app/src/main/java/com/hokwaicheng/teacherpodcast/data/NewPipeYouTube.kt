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
        val extractor = ServiceList.YouTube.getStreamExtractor(
            "https://www.youtube.com/watch?v=$videoId",
        )
        extractor.fetchPage()
        val best = extractor.audioStreams
            .filter { it.content.isNotEmpty() }
            .maxByOrNull { it.averageBitrate }
            ?: throw IllegalStateException("NewPipe 没给音频流")
        return best.content to extractor.length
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
