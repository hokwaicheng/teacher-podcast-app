package com.hokwaicheng.teacherpodcast.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Backup export/import: full JSON (subscriptions, progress, favorites,
 * notes) plus OPML (subscriptions only, interop with other apps).
 */
object Backup {

    suspend fun exportJson(dao: PodcastDao): String {
        val root = JSONObject()
        root.put("app", "teacher-podcast")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        val shows = JSONArray()
        dao.showsOnce().forEach { s ->
            shows.put(JSONObject().apply {
                put("rssUrl", s.rssUrl); put("title", s.title)
                put("author", s.author); put("imageUrl", s.imageUrl)
                put("description", s.description); put("addedAt", s.addedAt)
                put("speed", s.speed.toDouble())
                put("skipIntroSec", s.skipIntroSec); put("skipOutroSec", s.skipOutroSec)
            })
        }
        root.put("shows", shows)
        val episodes = JSONArray()
        dao.allEpisodesOnce()
            .filter { it.positionMs > 0 || it.played || it.favorite || it.playCount > 0 }
            .forEach { e ->
                episodes.put(JSONObject().apply {
                    put("id", e.id); put("showUrl", e.showUrl); put("title", e.title)
                    put("pubDate", e.pubDate); put("durationSec", e.durationSec)
                    put("audioUrl", e.audioUrl); put("imageUrl", e.imageUrl)
                    put("description", e.description); put("positionMs", e.positionMs)
                    put("played", e.played); put("favorite", e.favorite)
                    put("lastPlayedAt", e.lastPlayedAt); put("playCount", e.playCount)
                })
            }
        root.put("episodes", episodes)
        val notes = JSONArray()
        dao.notesOnce().forEach { n ->
            notes.put(JSONObject().apply {
                put("episodeId", n.episodeId); put("positionMs", n.positionMs)
                put("text", n.text); put("createdAt", n.createdAt)
            })
        }
        root.put("notes", notes)
        return root.toString(2)
    }

    /** Returns a human summary. Existing progress is kept when newer. */
    suspend fun importJson(dao: PodcastDao, text: String): String {
        val root = JSONObject(text)
        var showCount = 0
        val shows = root.optJSONArray("shows") ?: JSONArray()
        for (i in 0 until shows.length()) {
            val s = shows.getJSONObject(i)
            val url = s.optString("rssUrl")
            if (url.isEmpty()) continue
            val existing = dao.showOnce(url)
            dao.upsertShow(
                ShowEntity(
                    rssUrl = url,
                    title = s.optString("title").ifEmpty { existing?.title ?: url },
                    author = s.optString("author"),
                    imageUrl = s.optString("imageUrl"),
                    description = s.optString("description"),
                    addedAt = existing?.addedAt ?: s.optLong("addedAt", System.currentTimeMillis()),
                    lastRefresh = existing?.lastRefresh ?: 0,
                    speed = s.optDouble("speed", 0.0).toFloat(),
                    skipIntroSec = s.optInt("skipIntroSec"),
                    skipOutroSec = s.optInt("skipOutroSec"),
                    lastSeenAt = existing?.lastSeenAt ?: 0,
                ),
            )
            showCount++
        }
        var epCount = 0
        val episodes = root.optJSONArray("episodes") ?: JSONArray()
        val batch = mutableListOf<EpisodeEntity>()
        for (i in 0 until episodes.length()) {
            val e = episodes.getJSONObject(i)
            val id = e.optString("id")
            if (id.isEmpty()) continue
            val prev = dao.episode(id)
            batch += EpisodeEntity(
                id = id,
                showUrl = e.optString("showUrl"),
                title = e.optString("title"),
                pubDate = e.optLong("pubDate"),
                durationSec = e.optLong("durationSec"),
                audioUrl = e.optString("audioUrl"),
                imageUrl = e.optString("imageUrl"),
                description = e.optString("description"),
                positionMs = maxOf(prev?.positionMs ?: 0, e.optLong("positionMs")),
                played = (prev?.played ?: false) || e.optBoolean("played"),
                favorite = (prev?.favorite ?: false) || e.optBoolean("favorite"),
                lastPlayedAt = maxOf(prev?.lastPlayedAt ?: 0, e.optLong("lastPlayedAt")),
                downloadPath = prev?.downloadPath ?: "",
                downloadState = prev?.downloadState ?: 0,
                downloadBytes = prev?.downloadBytes ?: 0,
                playCount = maxOf(prev?.playCount ?: 0, e.optInt("playCount")),
                hotViews = prev?.hotViews ?: -1,
            )
            epCount++
        }
        batch.chunked(200).forEach { dao.upsertEpisodes(it) }
        var noteCount = 0
        val notes = root.optJSONArray("notes") ?: JSONArray()
        val existingNotes = dao.notesOnce()
            .map { Triple(it.episodeId, it.positionMs, it.text) }.toSet()
        val newNotes = mutableListOf<NoteEntity>()
        for (i in 0 until notes.length()) {
            val n = notes.getJSONObject(i)
            val note = NoteEntity(
                episodeId = n.optString("episodeId"),
                positionMs = n.optLong("positionMs"),
                text = n.optString("text"),
                createdAt = n.optLong("createdAt", System.currentTimeMillis()),
            )
            if (note.episodeId.isNotEmpty() &&
                Triple(note.episodeId, note.positionMs, note.text) !in existingNotes
            ) {
                newNotes += note
                noteCount++
            }
        }
        if (newNotes.isNotEmpty()) dao.upsertNotes(newNotes)
        return "导入完成：$showCount 个节目、$epCount 期进度/收藏、$noteCount 条笔记。" +
            "节目期数会在打开时自动抓取。"
    }

    suspend fun exportOpml(dao: PodcastDao): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<opml version=\"1.0\">\n")
        sb.append("<head><title>老师播客订阅</title></head>\n<body>\n")
        dao.showsOnce().forEach { s ->
            val title = xmlEscape(s.title)
            val url = xmlEscape(s.rssUrl)
            sb.append("<outline text=\"$title\" title=\"$title\" type=\"rss\" xmlUrl=\"$url\"/>\n")
        }
        sb.append("</body>\n</opml>\n")
        return sb.toString()
    }

    /** OPML import: subscribe to every xmlUrl not already present. */
    suspend fun importOpml(dao: PodcastDao, text: String): String {
        val urls = Regex("""xmlUrl\s*=\s*"([^"]+)"""").findAll(text)
            .map { it.groupValues[1].replace("&amp;", "&") }
            .distinct().toList()
        var added = 0
        val now = System.currentTimeMillis()
        urls.forEachIndexed { i, url ->
            if (dao.showOnce(url) == null) {
                dao.upsertShow(
                    ShowEntity(url, url, "", "", "", now + i, 0),
                )
                added++
            }
        }
        return "OPML 导入完成：新增 $added 个节目（共 ${urls.size} 个），打开节目会自动抓取期数。"
    }

    private fun xmlEscape(s: String): String = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;")
}
