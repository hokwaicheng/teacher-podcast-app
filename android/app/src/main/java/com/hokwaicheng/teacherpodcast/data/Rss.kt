package com.hokwaicheng.teacherpodcast.data

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

data class ParsedFeed(
    val title: String,
    val author: String,
    val imageUrl: String,
    val description: String,
    val episodes: List<ParsedEpisode>,
)

data class ParsedEpisode(
    val guid: String,
    val title: String,
    val pubDate: Long,
    val durationSec: Long,
    val audioUrl: String,
    val imageUrl: String,
    val description: String,
    val transcriptUrl: String = "",
)

/**
 * Streaming RSS fetch + parse with the platform XmlPullParser.
 * The preset feed is ~2.6 MB / 787 items; streaming keeps memory flat
 * and it always runs on a background dispatcher (see Repo).
 */
object Rss {

    fun fetchAndParse(rssUrl: String): ParsedFeed {
        var url = rssUrl.trim()
        repeat(6) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "TeacherPodcast/0.2 (Android)")
                setRequestProperty("Accept", "application/rss+xml, application/xml, text/xml, */*")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                        ?: throw IllegalStateException("服务器重定向但没给地址")
                    url = URL(URL(url), location).toString()
                    return@repeat
                }
                if (code != 200) throw IllegalStateException("服务器返回 $code")
                conn.inputStream.buffered().use { return parse(it) }
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("重定向次数太多")
    }

    private fun parse(input: InputStream): ParsedFeed {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(input, null)

        var showTitle = ""
        var showAuthor = ""
        var showImage = ""
        var showDesc = ""
        val episodes = ArrayList<ParsedEpisode>()

        var inItem = false
        var inChannelImage = false
        // Current item fields.
        var title = ""
        var guid = ""
        var pubDate = 0L
        var durationSec = 0L
        var audioUrl = ""
        var imageUrl = ""
        var desc = ""
        var link = ""
        var transcriptUrl = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name ?: ""
                    val prefix = parser.prefix ?: ""
                    when {
                        name == "item" -> {
                            inItem = true
                            title = ""; guid = ""; pubDate = 0L; durationSec = 0L
                            audioUrl = ""; imageUrl = ""; desc = ""; link = ""; transcriptUrl = ""
                        }
                        name == "image" && !inItem && prefix.isEmpty() -> inChannelImage = true
                        name == "enclosure" && inItem -> {
                            val type = parser.getAttributeValue(null, "type") ?: ""
                            val url = parser.getAttributeValue(null, "url") ?: ""
                            if (url.isNotEmpty() &&
                                (type.startsWith("audio") || audioUrl.isEmpty())
                            ) {
                                audioUrl = url
                            }
                        }
                        name == "image" && prefix == "itunes" -> {
                            val href = parser.getAttributeValue(null, "href") ?: ""
                            if (inItem) {
                                if (imageUrl.isEmpty()) imageUrl = href
                            } else if (showImage.isEmpty()) {
                                showImage = href
                            }
                        }
                        name == "title" -> {
                            val text = parser.nextText().trim()
                            if (inItem) {
                                if (title.isEmpty()) title = text
                            } else if (!inChannelImage && showTitle.isEmpty()) {
                                showTitle = text
                            }
                        }
                        name == "author" || (name == "creator" && prefix == "dc") -> {
                            val text = parser.nextText().trim()
                            if (!inItem && showAuthor.isEmpty()) showAuthor = text
                        }
                        name == "description" ||
                            (name == "encoded" && prefix == "content") ||
                            (name == "summary" && prefix == "itunes") -> {
                            val raw = parser.nextText()
                            if (inItem && imageUrl.isEmpty()) {
                                Regex("""<img[^>]+src="([^"]+)"""")
                                    .find(raw)?.let { imageUrl = it.groupValues[1] }
                            }
                            val text = stripHtml(raw)
                            // Keep the longest variant: description /
                            // content:encoded / itunes:summary differ
                            // per platform (Ximalaya desc is the full
                            // show notes, Firstory repeats the same).
                            if (inItem) {
                                if (text.length > desc.length) desc = text
                            } else if (showDesc.isEmpty()) {
                                showDesc = text
                            }
                        }
                        name == "transcript" && prefix == "podcast" && inItem -> {
                            val url = parser.getAttributeValue(null, "url") ?: ""
                            if (url.isNotEmpty() && transcriptUrl.isEmpty()) {
                                transcriptUrl = url
                            }
                        }
                        name == "url" && inChannelImage -> {
                            val text = parser.nextText().trim()
                            if (showImage.isEmpty()) showImage = text
                        }
                        name == "guid" && inItem -> guid = parser.nextText().trim()
                        name == "pubDate" && inItem -> pubDate = parseDate(parser.nextText())
                        name == "duration" && prefix == "itunes" && inItem ->
                            durationSec = parseDuration(parser.nextText())
                        name == "link" && inItem -> {
                            val text = parser.nextText().trim()
                            if (link.isEmpty()) link = text
                            if (guid.isEmpty()) guid = text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "item" -> {
                            inItem = false
                            // Bilibili RSSHub items have no enclosure; the
                            // video link becomes a resolvable bilibili:// URI.
                            if (audioUrl.isEmpty()) {
                                Regex("""bilibili\.com/video/(BV[0-9A-Za-z]+)""")
                                    .find(link.ifEmpty { guid })
                                    ?.let { audioUrl = "bilibili://video/" + it.groupValues[1] }
                            }
                            if (audioUrl.isNotEmpty() && title.isNotEmpty()) {
                                episodes.add(
                                    ParsedEpisode(
                                        guid = guid.ifEmpty { link.ifEmpty { "$title|$pubDate" } },
                                        title = title,
                                        pubDate = pubDate,
                                        durationSec = durationSec,
                                        audioUrl = audioUrl,
                                        imageUrl = imageUrl,
                                        description = desc.take(20000),
                                        transcriptUrl = transcriptUrl,
                                    ),
                                )
                            }
                        }
                        "image" -> inChannelImage = false
                    }
                }
            }
            event = parser.next()
        }
        if (episodes.isEmpty()) {
            throw IllegalStateException("这个地址里没找到可播放的节目期数")
        }
        return ParsedFeed(
            title = showTitle.ifEmpty { "未命名节目" },
            author = showAuthor,
            imageUrl = showImage,
            description = showDesc.take(600),
            episodes = episodes,
        )
    }

    private val dateFormats = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, dd MMM yyyy HH:mm Z",
        "yyyy-MM-dd'T'HH:mm:ssZ",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )

    private fun parseDate(text: String): Long {
        val trimmed = text.trim()
        for (pattern in dateFormats) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                format.isLenient = false
                return format.parse(trimmed)?.time ?: continue
            } catch (_: Exception) {
                // Try the next pattern.
            }
        }
        return 0L
    }

    /** itunes:duration is seconds, or HH:MM:SS / MM:SS in some feeds. */
    private fun parseDuration(text: String): Long {
        val trimmed = text.trim()
        trimmed.toLongOrNull()?.let { return it }
        val parts = trimmed.split(":").map { it.trim().toLongOrNull() ?: return 0L }
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            else -> 0L
        }
    }

    /** HTML to plain text, keeping paragraph breaks and link URLs. */
    private fun stripHtml(text: String): String =
        text.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(
                Regex("<a[^>]+href=\"([^\"]+)\"[^>]*>(.*?)</a>",
                    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
            ) { m -> "${m.groupValues[2]} ${m.groupValues[1]}" }
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'")
            .lines().joinToString("\n") { it.replace(Regex("[ \\t]+"), " ").trim() }
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
}
