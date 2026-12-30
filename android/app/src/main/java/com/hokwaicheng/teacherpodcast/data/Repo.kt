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
) {
    val shows: Flow<List<ShowEntity>> = dao.shows()
    val episodeCounts: Flow<List<ShowCount>> = dao.episodeCounts()
    val continueListening: Flow<EpisodeEntity?> = dao.continueListening()
    val favorites: Flow<List<EpisodeEntity>> = dao.favorites()

    private val _refreshing = MutableStateFlow<Set<String>>(emptySet())
    val refreshing: StateFlow<Set<String>> = _refreshing

    /** Last refresh/add error per show URL, for inline retry UI. */
    private val _errors = MutableStateFlow<Map<String, String>>(emptyMap())
    val errors: StateFlow<Map<String, String>> = _errors

    fun episodes(showUrl: String): Flow<List<EpisodeEntity>> = dao.episodes(showUrl)

    suspend fun episode(id: String): EpisodeEntity? = dao.episode(id)

    /** First launch: seed the preset show, then refresh everything stale. */
    fun start() {
        scope.launch {
            val existing = dao.shows().first()
            if (existing.isEmpty()) {
                dao.upsertShow(
                    ShowEntity(
                        rssUrl = PRESET_RSS,
                        title = "欸！我說到哪裡了？",
                        author = "王偉忠｜中廣流行網",
                        imageUrl = "",
                        description = "",
                        addedAt = System.currentTimeMillis(),
                        lastRefresh = 0,
                    ),
                )
            }
            val counts = dao.episodeCounts().first().associate { it.showUrl to it.count }
            val now = System.currentTimeMillis()
            dao.shows().first()
                .filter { (counts[it.rssUrl] ?: 0) == 0 || now - it.lastRefresh > STALE_MS }
                .forEach { refresh(it.rssUrl) }
        }
    }

    /** Fetch + merge one feed. Returns the show title on success. */
    suspend fun refresh(rssUrl: String): Result<String> {
        if (rssUrl in _refreshing.value) return Result.failure(IllegalStateException("正在刷新"))
        _refreshing.value += rssUrl
        return try {
            val feed = withContext(Dispatchers.IO) { Rss.fetchAndParse(rssUrl) }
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
                ),
            )
            val old = dao.episodesOnce(rssUrl).associateBy { it.id }
            val merged = feed.episodes.map { ep ->
                val id = "$rssUrl|${ep.guid}"
                val prev = old[id]
                EpisodeEntity(
                    id = id,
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
                )
            }
            // Chunked upsert keeps each transaction small for 787 rows.
            merged.chunked(200).forEach { dao.upsertEpisodes(it) }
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

    /** Add a subscription by pasted RSS URL; validates by fetching it. */
    suspend fun addShow(rawUrl: String): Result<String> {
        val url = rawUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return Result.failure(IllegalStateException("地址要以 http:// 或 https:// 开头"))
        }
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

    companion object {
        const val PRESET_RSS =
            "https://feed.firstory.me/rss/user/cl11qxv0101fe0h1jgg2zc2n2"
        private const val STALE_MS = 6 * 60 * 60 * 1000L
    }
}
