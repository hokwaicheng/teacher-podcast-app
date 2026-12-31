package com.hokwaicheng.teacherpodcast.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Cache-first repository: the UI always reads Room flows (instant on open),
 * refreshes run in the background and merge without losing progress,
 * favorites or played marks.
 */
class Repo(
    private val dao: PodcastDao,
    private val scope: CoroutineScope,
    /** YouTube views by episode guid for the preset show (hot sort). */
    private val hotViewsByGuid: Map<String, Long> = emptyMap(),
    /** Called when a refresh finds genuinely new episodes. */
    private val onNewEpisodes: (showTitle: String, count: Int) -> Unit = { _, _ -> },
) {
    val daoRef: PodcastDao = dao
    val shows: Flow<List<ShowEntity>> = dao.shows()
    val episodeCounts: Flow<List<ShowCount>> = dao.episodeCounts()
    val continueListening: Flow<EpisodeEntity?> = dao.continueListening()
    val favorites: Flow<List<EpisodeEntity>> = dao.favorites()
    val history: Flow<List<EpisodeEntity>> = dao.history()
    val downloads: Flow<List<EpisodeEntity>> = dao.downloads()
    val queue: Flow<List<QueueRow>> = dao.queue()
    val showLastPlayed: Flow<List<ShowCount>> = dao.showLastPlayed()
    val newCounts: Flow<List<ShowCount>> = dao.newCounts()
    val allNotes: Flow<List<NoteEntity>> = dao.allNotes()

    fun searchEpisodes(q: String): Flow<List<EpisodeEntity>> = dao.searchEpisodes(q)
    fun notes(episodeId: String): Flow<List<NoteEntity>> = dao.notes(episodeId)
    suspend fun addNote(episodeId: String, positionMs: Long, text: String) =
        dao.insertNote(NoteEntity(episodeId = episodeId, positionMs = positionMs,
            text = text, createdAt = System.currentTimeMillis()))
    suspend fun deleteNote(id: Long) = dao.deleteNote(id)

    /** Unsubscribe: remove the show and its episodes (teacher, 2027-01-01). */
    suspend fun unsubscribe(rssUrl: String) {
        dao.deleteEpisodesOfShow(rssUrl)
        dao.deleteShow(rssUrl)
    }
    suspend fun showOnce(rssUrl: String): ShowEntity? = dao.showOnce(rssUrl)
    suspend fun updateShowSettings(rssUrl: String, speed: Float, intro: Int, outro: Int) =
        dao.updateShowSettings(rssUrl, speed, intro, outro)
    fun markShowSeen(rssUrl: String) {
        scope.launch { dao.markShowSeen(rssUrl, System.currentTimeMillis()) }
    }

    private val _refreshing = MutableStateFlow<Set<String>>(emptySet())
    val refreshing: StateFlow<Set<String>> = _refreshing

    /** Last refresh/add error per show URL, for inline retry UI. */
    private val _errors = MutableStateFlow<Map<String, String>>(emptyMap())
    val errors: StateFlow<Map<String, String>> = _errors

    fun episodes(showUrl: String): Flow<List<EpisodeEntity>> = dao.episodes(showUrl)

    suspend fun episode(id: String): EpisodeEntity? = dao.episode(id)

    /**
     * Seed preset subscriptions (entry only; episodes fetch on open,
     * never bundled in the APK), then refresh shows that already have
     * cached episodes and are stale. The original preset also
     * auto-refreshes so first launch shows its episodes.
     */
    fun start(seedPresets: Boolean) {
        scope.launch {
            if (seedPresets) {
                val existing = dao.shows().first().map { it.rssUrl }.toSet()
                val now = System.currentTimeMillis()
                PRESETS.filter { it.rssUrl !in existing }.forEachIndexed { i, preset ->
                    dao.upsertShow(preset.copy(addedAt = now + i))
                }
            }
            val counts = dao.episodeCounts().first().associate { it.showUrl to it.count }
            val now = System.currentTimeMillis()
            dao.shows().first()
                .filter {
                    ((counts[it.rssUrl] ?: 0L) > 0 && now - it.lastRefresh > STALE_MS) ||
                        (it.rssUrl == PRESET_RSS && (counts[it.rssUrl] ?: 0L) == 0L)
                }
                .forEach { refresh(it.rssUrl) }
        }
    }

    /** Fetch + merge one feed. Returns the show title on success. */
    suspend fun refresh(rssUrl: String): Result<String> {
        if (rssUrl in _refreshing.value) return Result.failure(IllegalStateException("正在刷新"))
        _refreshing.value += rssUrl
        return try {
            val feed = withContext(Dispatchers.IO) {
                if (Bilibili.isBilibiliShow(rssUrl)) {
                    Bilibili.fetchFeed(rssUrl.removePrefix("bilibili://user/"))
                } else if (YouTube.isYouTubeShow(rssUrl)) {
                    YouTube.fetchFeed(rssUrl.removePrefix("youtube://channel/"))
                } else {
                    Rss.fetchAndParse(rssUrl)
                }
            }
            val now = System.currentTimeMillis()
            val existingShow = dao.shows().first().firstOrNull { it.rssUrl == rssUrl }
            dao.upsertShow(
                ShowEntity(
                    rssUrl = rssUrl,
                    title = feed.title,
                    author = feed.author,
                    imageUrl = feed.imageUrl.ifEmpty { existingShow?.imageUrl ?: "" },
                    description = feed.description,
                    addedAt = existingShow?.addedAt ?: now,
                    lastRefresh = now,
                    speed = existingShow?.speed ?: 0f,
                    skipIntroSec = existingShow?.skipIntroSec ?: 0,
                    skipOutroSec = existingShow?.skipOutroSec ?: 0,
                    lastSeenAt = existingShow?.lastSeenAt ?: 0,
                ),
            )
            val oldRows = dao.episodesOnce(rssUrl)
            val old = oldRows.associateBy { it.id }
            // Identity is the RSS guid and never changes across
            // refreshes: if a feed rewrites guids, match the previous
            // row by title+pubDate and keep its id, so history /
            // favorites / queue / progress stay attached to the same
            // episode instead of pointing at a different one.
            val oldByTitleDate = oldRows.associateBy { "${it.title}|${it.pubDate}" }
            val merged = feed.episodes.map { ep ->
                val guidId = "$rssUrl|${ep.guid}"
                val prev = old[guidId] ?: oldByTitleDate["${ep.title}|${ep.pubDate}"]
                EpisodeEntity(
                    id = prev?.id ?: guidId,
                    showUrl = rssUrl,
                    title = ep.title,
                    pubDate = ep.pubDate,
                    durationSec = ep.durationSec,
                    audioUrl = ep.audioUrl,
                    imageUrl = ep.imageUrl.ifEmpty { feed.imageUrl },
                    description = ep.description,
                    positionMs = prev?.positionMs ?: 0,
                    played = prev?.played ?: false,
                    favorite = prev?.favorite ?: false,
                    lastPlayedAt = prev?.lastPlayedAt ?: 0,
                    downloadPath = prev?.downloadPath ?: "",
                    downloadState = prev?.downloadState ?: 0,
                    downloadBytes = prev?.downloadBytes ?: 0,
                    playCount = prev?.playCount ?: 0,
                    transcriptUrl = ep.transcriptUrl.ifEmpty { prev?.transcriptUrl ?: "" },
                    hotViews = if (rssUrl == PRESET_RSS) {
                        hotViewsByGuid[ep.guid] ?: prev?.hotViews ?: -1
                    } else {
                        prev?.hotViews ?: -1
                    },
                )
            }
            // Chunked upsert keeps each transaction small for 787 rows.
            merged.chunked(200).forEach { dao.upsertEpisodes(it) }
            // Migration repair: drop stale duplicate rows (same
            // title+pubDate, different id from an older guid scheme)
            // so history can never resolve to a duplicate row. Rows
            // whose episode left the feed entirely are kept.
            val mergedIds = merged.map { it.id }.toSet()
            val mergedKeys = merged.map { "${it.title}|${it.pubDate}" }.toSet()
            oldRows.filter {
                it.id !in mergedIds && "${it.title}|${it.pubDate}" in mergedKeys
            }.forEach { dao.deleteEpisode(it.id) }
            if (old.isNotEmpty()) {
                val fresh = merged.count { it.id !in old }
                if (fresh > 0) onNewEpisodes(feed.title, fresh)
            }
            _errors.value -= rssUrl
            Result.success(feed.title)
        } catch (e: Exception) {
            val message = e.message ?: "抓取失败，请检查网络"
            _errors.value += rssUrl to message
            Result.failure(IllegalStateException(message))
        } finally {
            _refreshing.value -= rssUrl
        }
    }

    /**
     * Add a subscription from pasted input: RSS URL, Bilibili space
     * link / UID, or Ximalaya album link. Validates by fetching it.
     */
    suspend fun addShow(rawUrl: String): Result<String> {
        val url = normalizeInput(rawUrl)
            ?: return Result.failure(
                IllegalStateException("没认出这个地址：可粘 RSS、B站 UP主主页、YouTube 频道、喜马拉雅专辑链接"),
            )
        if (dao.shows().first().any { it.rssUrl == url }) {
            return Result.failure(IllegalStateException("这个节目已经订阅了"))
        }
        return refresh(url)
    }

    fun refreshInBackground(rssUrl: String) {
        scope.launch { refresh(rssUrl) }
    }

    suspend fun saveProgress(id: String, positionMs: Long, played: Boolean) {
        dao.updateProgress(id, positionMs, played, System.currentTimeMillis())
    }

    suspend fun setFavorite(id: String, favorite: Boolean) = dao.setFavorite(id, favorite)

    suspend fun clearHistoryEntry(id: String) = dao.clearHistoryEntry(id)

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun setDownload(id: String, path: String, state: Int, bytes: Long) =
        dao.setDownload(id, path, state, bytes)

    /** Add to up-next queue; front=true inserts as the very next item. */
    suspend fun addToQueue(episodeId: String, front: Boolean) {
        val existing = dao.queueOnce()
        val order = when {
            existing.isEmpty() -> 1000L
            front -> existing.first().sortOrder - 1000L
            else -> existing.last().sortOrder + 1000L
        }
        dao.upsertQueue(QueueEntity(episodeId, order, System.currentTimeMillis()))
    }

    suspend fun removeFromQueue(episodeId: String) = dao.removeFromQueue(episodeId)

    suspend fun clearQueue() = dao.clearQueue()

    /** Move one queue entry up (dir=-1) or down (dir=1) by swapping orders. */
    suspend fun moveInQueue(episodeId: String, dir: Int) {
        val list = dao.queueOnce()
        val i = list.indexOfFirst { it.episodeId == episodeId }
        val j = i + dir
        if (i < 0 || j < 0 || j >= list.size) return
        dao.setQueueOrder(list[i].episodeId, list[j].sortOrder)
        dao.setQueueOrder(list[j].episodeId, list[i].sortOrder)
    }

    suspend fun queueOnce(): List<QueueRow> = dao.queue().first()

    suspend fun incrementPlayCount(id: String) = dao.incrementPlayCount(id)

    /** Episodes of one show in list order (newest first), for queue building. */
    suspend fun episodesOnce(showUrl: String): List<EpisodeEntity> =
        dao.episodesOnce(showUrl).sortedByDescending { it.pubDate }

    companion object {
        const val PRESET_RSS =
            "https://feed.firstory.me/rss/user/cl11qxv0101fe0h1jgg2zc2n2"
        private const val STALE_MS = 6 * 60 * 60 * 1000L

        /** Normalize pasted input to a stored show URL, or null. */
        fun normalizeInput(raw: String): String? {
            val text = raw.trim()
            Bilibili.parseUid(text)?.let { return Bilibili.showUrl(it) }
            YouTube.parseChannelId(text)?.let { return YouTube.showUrl(it) }
            Regex("""ximalaya\.com/album/(\d+)""").find(text)?.let {
                return "https://www.ximalaya.com/album/${it.groupValues[1]}.xml"
            }
            if (text.startsWith("https://") || text.startsWith("http://")) {
                // Android blocks cleartext; known feeds all serve https.
                return text.replaceFirst("http://", "https://")
            }
            return null
        }

        private fun preset(rssUrl: String, title: String, author: String) = ShowEntity(
            rssUrl = rssUrl,
            title = title,
            author = author,
            imageUrl = "",
            description = "",
            addedAt = 0,
            lastRefresh = 0,
        )

        /**
         * Preset subscriptions verified 2026-12-31 (RSS fetchable,
         * episode counts normal). 忽左忽右 uses the Ximalaya album
         * feed because its xyzfm feed redirects to an HTML page.
         */
        val PRESETS = listOf(
            preset(PRESET_RSS, "欸！我說到哪裡了？", "王偉忠｜中廣流行網"),
            preset(
                "https://feed.firstory.me/rss/user/cmjaz594i0000hdvpdpnd4fw8",
                "百靈果 News", "Bailingguo News",
            ),
            preset(
                "https://feed.firstory.me/rss/user/ckga7ibs77fgl0875bxwgl0y0",
                "唐陽雞酒屋", "唐綺陽",
            ),
            preset(
                "https://feeds.soundon.fm/podcasts/954689a5-3096-43a4-a80b-7810b219cef3.xml",
                "Gooaye 股癌", "謝孟恭",
            ),
            preset(
                "https://feeds.soundon.fm/podcasts/ecd31076-d12d-46dc-ba11-32d24b41cca5.xml",
                "呱吉", "呱吉",
            ),
            preset(
                "https://proxy.wavpub.com/caffebreve.xml",
                "半拿铁 | 商业沉浮录", "潇磊&刘飞",
            ),
            preset(
                "https://feeds.danlirencomedy.com/xxlth.xml",
                "谐星聊天会", "单立人喜剧",
            ),
            preset(
                "https://www.ximalaya.com/album/5574153.xml",
                "日谈公园", "日谈公园 · 喜马拉雅源",
            ),
            preset(
                "https://www.ximalaya.com/album/12817863.xml",
                "忽左忽右", "JustPod · 喜马拉雅源",
            ),
            preset(
                "https://feeds.fireside.fm/stovol/rss",
                "随机波动StochasticVolatility", "随机波动",
            ),
            preset(
                "https://feed.podbean.com/wangjupodcast/feed.xml",
                "王志安的播客", "王志安 · 王局拍案",
            ),
            // Math presets (teacher asked 2026-12-31).
            preset(
                "https://www.ximalaya.com/album/6310606.xml",
                "大老李聊数学", "大老李 · 喜马拉雅源",
            ),
            preset(
                "https://feed.firstory.me/rss/user/cmqozde52031601vq3nru4p4o",
                "翻轉數學", "东海大学应数系",
            ),
            preset(
                "https://feeds.soundon.fm/podcasts/27793b57-ff84-4a14-a28f-57f6b085c5a5.xml",
                "下班後的數學教室", "阿滾＆一純 · 高中数学老师",
            ),
            // YouTube channel preset (teacher asked 2026-12-31).
            preset(
                YouTube.showUrl("UC3iK2GeyB_9GbgK5UzNoDaw"),
                "Cheers Media | 有點意思", "沈玉琳《你不知道的事》· YouTube",
            ),
            // Bilibili history UP主 presets (source may be unstable).
            preset(Bilibili.showUrl("3690981981423967"), "每天一点历史学", "B站 UP主 · 源可能不稳定"),
            preset(Bilibili.showUrl("10698584"), "唠点历史", "B站 UP主 · 源可能不稳定"),
            preset(Bilibili.showUrl("7481602"), "安州牧", "B站 UP主 · 源可能不稳定"),
            preset(Bilibili.showUrl("23947287"), "小约翰可汗", "B站 UP主 · 源可能不稳定"),
        )
    }
}
