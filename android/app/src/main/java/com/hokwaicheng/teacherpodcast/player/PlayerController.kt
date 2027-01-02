package com.hokwaicheng.teacherpodcast.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.hokwaicheng.teacherpodcast.data.Bilibili
import com.hokwaicheng.teacherpodcast.data.YouTube
import com.hokwaicheng.teacherpodcast.data.EpisodeEntity
import com.hokwaicheng.teacherpodcast.data.Repo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val episodeId: String? = null,
    val title: String = "",
    val showTitle: String = "",
    val imageUrl: String = "",
    val isPlaying: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val speed: Float = 1f,
    /** Epoch ms when the sleep timer fires; 0 = off. */
    val sleepAtMs: Long = 0,
    /** Next episode: up-next queue first, then same-show auto-continue. */
    val nextTitle: String = "",
    val hasNext: Boolean = false,
    /** How many episodes sit in the manual up-next queue. */
    val upNextCount: Int = 0,
    /** Sleep timer stops at the end of the current episode. */
    val sleepEndOfEpisode: Boolean = false,
    val skipSilence: Boolean = false,
    val voiceBoost: Boolean = false,
    /** Human-readable playback error; empty when fine. */
    val errorMessage: String = "",
    /** Diagnostic line: player state + buffered position. */
    val diag: String = "",
)

/**
 * UI-side handle on the playback service via MediaController.
 * Owns progress saving (every 5 s while playing, and on pause/end)
 * and the sleep timer, so killing the UI never loses the position.
 */
class PlayerController(
    private val context: Context,
    private val repo: Repo,
    private val scope: CoroutineScope,
) {
    private var controller: MediaController? = null
    private var connecting = false
    private var pendingPlay: PendingPlay? = null
    /** Last episode the teacher tapped; replayed after a reconnect. */
    private var lastRequested: PendingPlay? = null
    private var reconnects = 0

    private data class PendingPlay(
        val episode: EpisodeEntity,
        val showTitle: String,
        val autoTail: List<EpisodeEntity>,
        val upNext: List<Pair<EpisodeEntity, String>>,
    )
    private var lastSavedPositionMs = -1L
    private var ticksSinceSave = 0
    /** Saved resume positions for queued episodes, applied on transition. */
    private var queuePositions: Map<String, Long> = emptyMap()
    private var lastKnownId: String? = null
    private var lastKnownPositionMs = 0L
    private var lastKnownDurationMs = 0L
    private var queueEpisodes: List<EpisodeEntity> = emptyList()
    private var queueShowTitle: String = ""
    /** Manual up-next items currently in the playlist, in order. */
    private var upNextItems: List<Pair<EpisodeEntity, String>> = emptyList()
    /** Same-show auto-continue tail after the up-next items. */
    private var autoTail: List<Pair<EpisodeEntity, String>> = emptyList()
    private val showTitles = mutableMapOf<String, String>()
    private val resolvedStreams = mutableMapOf<String, String>()
    private var pausedAtMs = 0L
    private var outroHandledFor: String? = null
    /** Episode id already auto-retried once after a stream error. */
    private var streamRetriedFor: String? = null
    // 我播过计数: only after 30 s of actual playing, once per start,
    // so tap retries / failed starts never inflate the count.
    private var countCandidateId: String? = null
    private var countPlayedMs = 0L
    private var countDoneForStart = false
    private var shakeListener: android.hardware.SensorEventListener? = null

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state

    fun connect() {
        if (controller != null || connecting) return
        connecting = true
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token)
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(c: MediaController) {
                    // Service died / connection dropped: never leave
                    // the tapped episode silently unplayed.
                    controller = null
                    val last = lastRequested
                    if (last != null && reconnects < 3) {
                        reconnects++
                        pendingPlay = last
                        _state.value = _state.value.copy(
                            buffering = true,
                            errorMessage = "播放器连接断开，正在重连…",
                        )
                        connect()
                    } else {
                        _state.value = _state.value.copy(
                            buffering = false,
                            errorMessage = "播放器连接已断开，再点一次那期重试。",
                        )
                    }
                }
            })
            .buildAsync()
        future.addListener(
            {
                connecting = false
                val mediaController = try {
                    future.get()
                } catch (e: Exception) {
                    // Never swallow: surface it and keep pendingPlay so
                    // the next tap / retry can still start the episode.
                    _state.value = _state.value.copy(
                        buffering = false,
                        errorMessage = "播放器连接失败：${e.message ?: "未知错误"}，再点一次重试。",
                    )
                    null
                }
                if (mediaController != null) {
                    controller = mediaController
                    reconnects = 0
                    mediaController.addListener(listener)
                    val pending = pendingPlay
                    pendingPlay = null
                    if (pending != null) {
                        // Start the tapped episode first; syncing from
                        // an idle service first would clear episodeId
                        // and bounce the UI to the empty state.
                        playEpisode(
                            pending.episode, pending.showTitle,
                            pending.autoTail, pending.upNext,
                        )
                    } else {
                        syncFromPlayer()
                    }
                    startTicker()
                }
            },
            { it.run() },
        )
    }

    private val listener = object : Player.Listener {
        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            val msg = when (error.errorCode) {
                androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                    "播放失败：音频源拒绝了请求（可能防盗链或链接过期），点重试或换一期。"
                androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                    "播放失败：网络连不上音频源（${error.cause?.message ?: error.cause?.cause?.message ?: error.errorCodeName}），检查网络后重试。"
                androidx.media3.common.PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                    "播放失败：音频文件不存在，源可能已下架。"
                androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
                    "播放失败：这个音频格式手机解不了。"
                else -> "播放失败（${error.errorCodeName}），点重试或换一期。"
            }
            // Bilibili/YouTube stream URLs expire and are IP-bound;
            // a cached one fails as "network cannot connect".
            // Re-resolve and restart once automatically.
            val failedId = controller?.currentMediaItem?.mediaId
            val failedEp = queueEpisodes.firstOrNull { it.id == failedId }
            if (failedEp != null && streamRetriedFor != failedId &&
                (Bilibili.isBilibiliAudio(failedEp.audioUrl) ||
                    YouTube.isYouTubeAudio(failedEp.audioUrl))
            ) {
                streamRetriedFor = failedId
                resolvedStreams.remove(failedId)
                val last = lastRequested
                if (last != null && last.episode.id == failedId) {
                    playEpisode(last.episode, last.showTitle, last.autoTail, last.upNext)
                    return
                }
            }
            _state.value = _state.value.copy(errorMessage = msg, buffering = false)
            // Stay on the failed episode with the error shown instead
            // of silently rolling into the next queue item.
            controller?.pause()
            saveProgress()
        }
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromPlayer()
            if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
                if (!player.isPlaying) {
                    pausedAtMs = System.currentTimeMillis()
                    saveProgress()
                } else if (pausedAtMs > 0) {
                    // Pause rewind: longer pause, bigger step back.
                    val pausedFor = System.currentTimeMillis() - pausedAtMs
                    pausedAtMs = 0
                    val back = when {
                        pausedFor > 60 * 60_000 -> 30_000L
                        pausedFor > 5 * 60_000 -> 10_000L
                        pausedFor > 30_000 -> 5_000L
                        else -> 0L
                    }
                    if (back > 0 && player.currentPosition > back) {
                        player.seekTo(player.currentPosition - back)
                    }
                }
            }
            if (events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED) &&
                player.playbackState == Player.STATE_ENDED
            ) {
                val id = player.currentMediaItem?.mediaId
                if (id != null) {
                    scope.launch {
                        repo.saveProgress(id, player.duration.coerceAtLeast(0), played = true)
                    }
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // Queue auto-advance (or next button): close out the previous
            // episode, then resume the new one where it was left.
            val prevId = lastKnownId
            if (prevId != null && prevId != mediaItem?.mediaId) {
                val ended = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                val pos = if (ended) {
                    lastKnownDurationMs.coerceAtLeast(lastKnownPositionMs)
                } else {
                    lastKnownPositionMs
                }
                scope.launch { repo.saveProgress(prevId, pos, played = ended) }
            }
            lastKnownId = mediaItem?.mediaId
            val newId = mediaItem?.mediaId
            if (newId != null && upNextItems.any { it.first.id == newId }) {
                upNextItems = upNextItems.filter { it.first.id != newId }
                scope.launch { repo.removeFromQueue(newId) }
                if (upNextItems.isEmpty()) {
                    queueEpisodes.firstOrNull { it.id == newId }
                        ?.let { refreshAutoTail(it) }
                }
            }
            outroHandledFor = null
            if (newId != null) applyShowSettings(newId)
            if (_state.value.sleepEndOfEpisode &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            ) {
                controller?.pause()
                _state.value = _state.value.copy(sleepEndOfEpisode = false)
            }
            lastKnownPositionMs = 0
            lastKnownDurationMs = 0
            lastSavedPositionMs = -1L
            resolveUpcoming()
            val resume = mediaItem?.mediaId?.let { queuePositions[it] } ?: 0L
            val realDuration = controller?.duration ?: 0L
            if (resume > 5_000 &&
                controller?.currentMediaItem?.mediaId == mediaItem?.mediaId &&
                (realDuration <= 0 || resume < realDuration - 15_000)
            ) {
                controller?.seekTo(resume)
            }
            syncFromPlayer()
        }
    }

    private fun startTicker() {
        scope.launch {
            while (isActive) {
                delay(500)
                val player = controller ?: continue
                val sleepAt = _state.value.sleepAtMs
                if (sleepAt > 0) {
                    val remain = sleepAt - System.currentTimeMillis()
                    when {
                        remain <= 0 -> {
                            player.pause()
                            player.volume = 1f
                            _state.value = _state.value.copy(sleepAtMs = 0)
                            stopShakeWatch()
                        }
                        remain < 30_000 -> player.volume =
                            (remain / 30_000f).coerceIn(0.05f, 1f)
                        else -> player.volume = 1f
                    }
                }
                // Per-show skip outro: jump to next near the end.
                val curId = player.currentMediaItem?.mediaId
                if (player.isPlaying && curId != null &&
                    outroHandledFor != curId && player.duration > 0
                ) {
                    val ep = queueEpisodes.firstOrNull { it.id == curId }
                    if (ep != null) {
                        scope.launch {
                            val outro = repo.showOnce(ep.showUrl)?.skipOutroSec ?: 0
                            if (outro in 1..120 &&
                                controller?.currentMediaItem?.mediaId == curId &&
                                player.currentPosition > player.duration / 2 &&
                                player.duration - player.currentPosition in 1..outro * 1000L
                            ) {
                                outroHandledFor = curId
                                if (player.hasNextMediaItem()) {
                                    player.seekToNextMediaItem()
                                } else {
                                    player.pause()
                                }
                            }
                        }
                    }
                }
                // Play-count gate: 30 s of real playing, once per start.
                val playingId = player.currentMediaItem?.mediaId
                if (playingId != countCandidateId) {
                    countCandidateId = playingId
                    countPlayedMs = 0L
                    countDoneForStart = false
                } else if (player.isPlaying && playingId != null &&
                    !countDoneForStart
                ) {
                    countPlayedMs += 500L
                    if (countPlayedMs >= 30_000L) {
                        countDoneForStart = true
                        scope.launch { repo.incrementPlayCount(playingId) }
                    }
                }
                if (player.currentMediaItem != null) {
                    lastKnownId = player.currentMediaItem?.mediaId
                    lastKnownPositionMs = player.currentPosition.coerceAtLeast(0)
                    if (player.duration > 0) lastKnownDurationMs = player.duration
                    // Duration comes only from the actual stream, never
                    // the RSS-declared length (they differ by minutes
                    // when ads are trimmed, which made 剩余 jump).
                    _state.value = _state.value.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0),
                        durationMs = player.duration.takeIf { it > 0 } ?: 0L,
                        isPlaying = player.isPlaying,
                        buffering = player.playbackState == Player.STATE_BUFFERING,
                        diag = "状态" + when (player.playbackState) {
                            Player.STATE_IDLE -> "空闲"
                            Player.STATE_BUFFERING -> "缓冲中"
                            Player.STATE_READY -> "就绪"
                            Player.STATE_ENDED -> "播完"
                            else -> "未知"
                        } + " · 已缓冲 " +
                            (player.bufferedPosition.coerceAtLeast(0) / 1000) + "秒" +
                            if (player.playWhenReady) " · 已请求播放" else " · 未请求播放",
                    )
                    ticksSinceSave++
                    if (player.isPlaying && ticksSinceSave >= 10) {
                        ticksSinceSave = 0
                        saveProgress()
                    }
                }
            }
        }
    }

    private fun syncFromPlayer() {
        val player = controller ?: return
        val item = player.currentMediaItem
        // Never clear a tapped episode on a transient null item
        // (session state lags setMediaItems); that bounced the UI
        // back to the empty state and hid the real error.
        if (item == null) return
        val metadata = item?.mediaMetadata
        val nextItem = if (player.hasNextMediaItem()) {
            player.getMediaItemAt(player.currentMediaItemIndex + 1)
        } else {
            null
        }
        _state.value = _state.value.copy(
            episodeId = item?.mediaId,
            title = metadata?.title?.toString() ?: _state.value.title,
            showTitle = metadata?.artist?.toString() ?: _state.value.showTitle,
            imageUrl = metadata?.artworkUri?.toString() ?: _state.value.imageUrl,
            isPlaying = player.isPlaying,
            buffering = player.playbackState == Player.STATE_BUFFERING,
            positionMs = player.currentPosition.coerceAtLeast(0),
            durationMs = player.duration.takeIf { it > 0 }
                ?: if (item?.mediaId == _state.value.episodeId) {
                    _state.value.durationMs
                } else {
                    0L
                },
            speed = player.playbackParameters.speed,
            nextTitle = nextItem?.mediaMetadata?.title?.toString() ?: "",
            hasNext = nextItem != null,
            upNextCount = upNextItems.size,
        )
    }

    private fun saveProgress() {
        val player = controller ?: return
        val id = player.currentMediaItem?.mediaId ?: return
        val position = player.currentPosition.coerceAtLeast(0)
        if (position == lastSavedPositionMs) return
        lastSavedPositionMs = position
        val duration = player.duration
        val played = duration > 0 && position >= duration - 2_000
        scope.launch { repo.saveProgress(id, position, played) }
    }

    /**
     * Play [episode] and queue the following episodes of the same show
     * (list order, newest first) after it, so playback continues
     * automatically and lock-screen next works. Downloaded episodes
     * play from the local file, online ones stream.
     */
    fun playEpisode(
        episode: EpisodeEntity,
        showTitle: String,
        queue: List<EpisodeEntity> = emptyList(),
        upNext: List<Pair<EpisodeEntity, String>> = emptyList(),
    ) {
        lastRequested = PendingPlay(episode, showTitle, queue, upNext)
        // Watchdog: if the tapped episode never enters the player
        // (the v0.3.4-0.3.7 endless-buffering bug), say so and
        // reconnect + replay once instead of spinning forever.
        scope.launch {
            delay(4_000)
            if (_state.value.episodeId == episode.id &&
                controller?.currentMediaItem?.mediaId != episode.id &&
                _state.value.errorMessage.isEmpty()
            ) {
                _state.value = _state.value.copy(
                    buffering = true,
                    errorMessage = "播放器没接住这一期，正在重连重播…",
                    diag = "看门狗触发：当前期为空",
                )
                controller?.release()
                controller = null
                pendingPlay = lastRequested
                connect()
            }
        }
        val player = controller
        if (player == null) {
            pendingPlay = lastRequested
            connect()
            // Show the tapped episode immediately while connecting.
            _state.value = _state.value.copy(
                episodeId = episode.id,
                title = episode.title,
                showTitle = showTitle,
                imageUrl = episode.imageUrl,
                positionMs = episode.positionMs,
                durationMs = 0L,
                buffering = true,
            )
            return
        }
        if (player.currentMediaItem?.mediaId == episode.id &&
            player.playbackState != Player.STATE_IDLE &&
            player.playerError == null &&
            _state.value.errorMessage.isEmpty()
        ) {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(resumePositionMs(episode))
            }
            player.play()
            syncFromPlayer()
            return
        }
        saveProgress()
        _state.value = _state.value.copy(errorMessage = "")
        applyShowSettings(episode.id, episode)
        lastSavedPositionMs = -1L
        upNextItems = upNext.filter { it.first.id != episode.id }
        autoTail = queue.filter { it.id != episode.id }
            .map { it to showTitle }
        showTitles[episode.id] = showTitle
        upNextItems.forEach { showTitles[it.first.id] = it.second }
        val seen = mutableSetOf(episode.id)
        val items = (listOf(episode) +
            upNextItems.map { it.first } +
            autoTail.map { it.first })
            .filter { seen.add(it.id) }
            .take(MAX_QUEUE)
        queuePositions = items.associate {
            it.id to resumePositionMs(it)
        }
        _state.value = _state.value.copy(
            episodeId = episode.id,
            title = episode.title,
            showTitle = showTitle,
            imageUrl = episode.imageUrl,
            positionMs = episode.positionMs,
            durationMs = episode.durationSec * 1000,
            buffering = true,
            nextTitle = items.getOrNull(1)?.title ?: "",
            hasNext = items.size > 1,
            upNextCount = upNextItems.size,
        )
        queueEpisodes = items
        queueShowTitle = showTitle
        val needsResolve = items.take(3).filter {
            (Bilibili.isBilibiliAudio(it.audioUrl) ||
                YouTube.isYouTubeAudio(it.audioUrl)) &&
                (it.id == episode.id || it.id !in resolvedStreams) &&
                !(it.downloadPath.isNotEmpty() && java.io.File(it.downloadPath).exists())
        }
        if (needsResolve.isEmpty()) {
            startItems(player, items, episode, showTitle)
        } else {
            // Bilibili streams resolve at play time (URLs expire);
            // resolve the first few queue items, the rest on transition.
            scope.launch {
                var resolveError: String? = null
                withContext(Dispatchers.IO) {
                    needsResolve.forEach { ep ->
                        runCatching { resolveStream(ep.audioUrl) }
                            .onSuccess { (stream, _) -> resolvedStreams[ep.id] = stream }
                            .onFailure {
                                if (ep.id == episode.id) {
                                    resolveError = it.message ?: "解析失败"
                                }
                            }
                    }
                }
                if (_state.value.episodeId != episode.id) return@launch
                if (resolveError != null) {
                    _state.value = _state.value.copy(
                        buffering = false,
                        errorMessage = "这一期解析失败：$resolveError",
                    )
                } else {
                    startItems(player, items, episode, showTitle)
                }
            }
        }
    }

    /** Resume point: finished / near-end episodes restart from 0 so a
     *  tap never instantly auto-advances into a different episode. */
    private fun resumePositionMs(episode: EpisodeEntity): Long {
        val pos = episode.positionMs.coerceAtLeast(0)
        val dur = episode.durationSec * 1000
        // RSS durations can overstate the real stream by minutes.
        // Resuming past the real end makes ExoPlayer auto-advance
        // to the next episode — "tapped one, played another"
        // (teacher, 2027-01-01). Restart instead when the saved
        // position is in the last 10% or beyond the declared end.
        return if (episode.played || pos == 0L) {
            0L
        } else if (dur > 0 && pos >= dur * 9 / 10) {
            0L
        } else {
            pos
        }
    }

    /**
     * Start exactly [episode]. Root cause of the lag-by-three bug
     * (teacher, 2027-01-01: tap 1 plays -3, tap 2 plays -2, ...):
     * replacing the whole queue with setMediaItems while the old
     * queue's current episode is also in the new list lets the
     * player mask/keep the old current item, so playback walks the
     * old queue one step per tap. Fix: stop + clear, start the
     * tapped episode ALONE, then append the tail (append-only can
     * never move the current item).
     */
    private fun startItems(
        player: Player,
        items: List<EpisodeEntity>,
        episode: EpisodeEntity,
        showTitle: String,
    ) {
        if ((Bilibili.isBilibiliAudio(episode.audioUrl) ||
                YouTube.isYouTubeAudio(episode.audioUrl)) &&
            episode.id !in resolvedStreams &&
            !(episode.downloadPath.isNotEmpty() &&
                java.io.File(episode.downloadPath).exists())
        ) {
            // Never error out here: resolve now, then start.
            // (Guard alone left retry paths stuck, teacher 2027-01-02.)
            _state.value = _state.value.copy(buffering = true, errorMessage = "")
            scope.launch {
                val err = withContext(Dispatchers.IO) {
                    runCatching { resolveStream(episode.audioUrl) }
                        .onSuccess { (stream, _) -> resolvedStreams[episode.id] = stream }
                        .exceptionOrNull()?.message
                }
                if (_state.value.episodeId != episode.id) return@launch
                if (err != null) {
                    _state.value = _state.value.copy(
                        buffering = false,
                        errorMessage = "这一期解析失败：$err",
                    )
                } else {
                    startItems(player, items, episode, showTitle)
                }
            }
            return
        }
        player.shuffleModeEnabled = false
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.stop()
        player.clearMediaItems()
        player.setMediaItem(
            mediaItem(episode, showTitles[episode.id] ?: showTitle),
            resumePositionMs(episode),
        )
        try {
            player.prepare()
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                buffering = false,
                errorMessage = "播放启动失败：${e.message ?: "未知错误"}，点重试或换一期。",
            )
            return
        }
        player.play()
        val tail = items.drop(1)
        if (tail.isNotEmpty()) {
            scope.launch {
                delay(800)
                val p = controller ?: return@launch
                if (p.currentMediaItem?.mediaId != episode.id) return@launch
                val present = (0 until p.mediaItemCount)
                    .map { p.getMediaItemAt(it).mediaId }.toSet()
                // Never feed pseudo-URLs (youtube://, bilibili://)
                // to the player: OkHttp throws Malformed URL /
                // FAILED_RUNTIME_CHECK and kills current playback
                // (2027-01-02). Only resolved/http/local tail items.
                val toAdd = tail.filter {
                    it.id !in present &&
                        (it.id in resolvedStreams ||
                            it.audioUrl.startsWith("http") ||
                            (it.downloadPath.isNotEmpty() &&
                                java.io.File(it.downloadPath).exists()))
                }
                if (toAdd.isNotEmpty()) {
                    p.addMediaItems(
                        toAdd.map { mediaItem(it, showTitles[it.id] ?: showTitle) },
                    )
                }
                resolveUpcoming()
                syncFromPlayer()
            }
        }
    }

    private fun resolveStream(audioUrl: String): Pair<String, Long> =
        if (YouTube.isYouTubeAudio(audioUrl)) {
            YouTube.resolveAudio(audioUrl)
        } else {
            Bilibili.resolveAudio(audioUrl)
        }

    /** Resolve Bilibili/YouTube streams for the next two items and swap them in. */
    private fun resolveUpcoming() {
        val player = controller ?: return
        for (offset in 1..2) {
            val index = player.currentMediaItemIndex + offset
            if (index >= player.mediaItemCount) continue
            val epId = player.getMediaItemAt(index).mediaId
            val ep = queueEpisodes.firstOrNull { it.id == epId } ?: continue
            if ((!Bilibili.isBilibiliAudio(ep.audioUrl) &&
                    !YouTube.isYouTubeAudio(ep.audioUrl)) ||
                ep.id in resolvedStreams
            ) continue
            if (ep.downloadPath.isNotEmpty() &&
                java.io.File(ep.downloadPath).exists()
            ) continue
            scope.launch {
                val stream = withContext(Dispatchers.IO) {
                    runCatching { resolveStream(ep.audioUrl).first }.getOrNull()
                } ?: return@launch
                resolvedStreams[ep.id] = stream
                if (index < player.mediaItemCount &&
                    player.getMediaItemAt(index).mediaId == ep.id
                ) {
                    player.replaceMediaItem(
                        index, mediaItem(ep, showTitles[ep.id] ?: queueShowTitle),
                    )
                }
            }
        }
    }

    /**
     * Replace the manual up-next section of the live playlist
     * (add / play-next / remove / reorder / clear while playing).
     * No-op tail rebuild when nothing is loaded; the queue is still
     * remembered for the next playEpisode call.
     */
    fun syncUpNext(upNext: List<Pair<EpisodeEntity, String>>) {
        val currentId = controller?.currentMediaItem?.mediaId
            ?: _state.value.episodeId
        upNextItems = upNext.filter { it.first.id != currentId }
        upNextItems.forEach { showTitles[it.first.id] = it.second }
        _state.value = _state.value.copy(upNextCount = upNextItems.size)
        rebuildTail()
    }

    /**
     * Attach up-next + same-show tail behind the episode that was
     * started synchronously on tap. No-op if playback already moved
     * to a different episode (a newer tap won).
     */
    fun setQueueTail(
        forEpisodeId: String,
        tail: List<Pair<EpisodeEntity, String>>,
        upNext: List<Pair<EpisodeEntity, String>>,
    ) {
        if (controller?.currentMediaItem?.mediaId != forEpisodeId &&
            _state.value.episodeId != forEpisodeId
        ) {
            return
        }
        upNextItems = upNext.filter { it.first.id != forEpisodeId }
        autoTail = tail.filter { it.first.id != forEpisodeId }
        upNextItems.forEach { showTitles[it.first.id] = it.second }
        _state.value = _state.value.copy(upNextCount = upNextItems.size)
        rebuildTail()
    }

    private fun rebuildTail() {
        val player = controller ?: return
        if (player.currentMediaItem == null) return
        val currentId = player.currentMediaItem?.mediaId
        val seen = mutableSetOf(currentId)
        val tail = (upNextItems + autoTail)
            .filter { seen.add(it.first.id) }
            .take(MAX_QUEUE - 1)
        queueEpisodes = listOfNotNull(
            queueEpisodes.firstOrNull { it.id == currentId },
        ) + tail.map { it.first }
        queuePositions = queuePositions +
            tail.associate { it.first.id to it.first.positionMs }
        // Only ever touch items after the current one. If the index
        // is not settled yet, append without removing anything, so
        // the tapped episode can never be shifted out (off-by-one).
        val currentIndex = player.currentMediaItemIndex
        val from = currentIndex + 1
        if (currentIndex >= 0 && from < player.mediaItemCount) {
            player.removeMediaItems(from, player.mediaItemCount)
        }
        if (tail.isNotEmpty()) {
            player.addMediaItems(tail.map { mediaItem(it.first, it.second) })
        }
        // Queue edits must never move playback off the current episode.
        if (currentId != null && player.currentMediaItem?.mediaId != currentId) {
            for (i in 0 until player.mediaItemCount) {
                if (player.getMediaItemAt(i).mediaId == currentId) {
                    player.seekTo(i, player.currentPosition.coerceAtLeast(0))
                    break
                }
            }
        }
        resolveUpcoming()
        syncFromPlayer()
    }

    /** Queue emptied: auto-continue with the current show's following episodes. */
    private fun refreshAutoTail(current: EpisodeEntity) {
        scope.launch {
            val all = runCatching { repo.episodesOnce(current.showUrl) }
                .getOrDefault(emptyList())
            val index = all.indexOfFirst { it.id == current.id }
            if (index < 0) return@launch
            val title = showTitles[current.id] ?: queueShowTitle
            autoTail = all.drop(index + 1).map { it to title }
            if (controller?.currentMediaItem?.mediaId == current.id &&
                upNextItems.isEmpty()
            ) {
                rebuildTail()
            }
        }
    }

    private fun mediaItem(episode: EpisodeEntity, showTitle: String): MediaItem {
        val local = episode.downloadPath.takeIf {
            it.isNotEmpty() && java.io.File(it).exists()
        }
        return MediaItem.Builder()
            .setMediaId(episode.id)
            .setUri(
                local?.let { Uri.fromFile(java.io.File(it)) }
                    ?: Uri.parse(resolvedStreams[episode.id] ?: episode.audioUrl),
            )
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(episode.title)
                    .setArtist(showTitle)
                    .setArtworkUri(episode.imageUrl.takeIf { it.isNotEmpty() }?.let(Uri::parse))
                    .build(),
            )
            .build()
    }

    fun playNext() {
        val player = controller ?: return
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.play()
        }
    }

    fun playPrevious() {
        val player = controller ?: return
        if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
            player.play()
        }
    }

    /** Broadcast/CLI control entry (see docs/CLI-API.md). */
    fun control(action: String, value: String?) {
        when (action) {
            "play" -> controller?.play()
            "pause" -> controller?.pause()
            "toggle" -> togglePlayPause()
            "next" -> playNext()
            "prev" -> playPrevious()
            "seek" -> value?.toLongOrNull()?.let { seekTo(it) }
            "speed" -> value?.toFloatOrNull()?.let { setSpeed(it) }
            "sleep" -> value?.toIntOrNull()?.let { setSleepTimer(it) }
        }
    }

    fun retry() {
        _state.value = _state.value.copy(errorMessage = "", buffering = true)
        val player = controller
        if (player == null) {
            pendingPlay = lastRequested
            connect()
            return
        }
        val curEp = queueEpisodes.firstOrNull {
            it.id == player.currentMediaItem?.mediaId
        }
        if (curEp != null &&
            (Bilibili.isBilibiliAudio(curEp.audioUrl) ||
                YouTube.isYouTubeAudio(curEp.audioUrl)) &&
            lastRequested?.episode?.id == curEp.id
        ) {
            streamRetriedFor = null
            resolvedStreams.remove(curEp.id)
            val last = lastRequested!!
            playEpisode(last.episode, last.showTitle, last.autoTail, last.upNext)
            return
        }
        if (player.currentMediaItem == null && lastRequested != null) {
            val last = lastRequested!!
            playEpisode(last.episode, last.showTitle, last.autoTail, last.upNext)
            return
        }
        player.prepare()
        player.play()
    }

    fun togglePlayPause() {
        val player = controller ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0))
        _state.value = _state.value.copy(positionMs = positionMs.coerceAtLeast(0))
    }

    fun seekBy(deltaMs: Long) {
        val player = controller ?: return
        val target = (player.currentPosition + deltaMs).coerceAtLeast(0)
        player.seekTo(target)
        _state.value = _state.value.copy(positionMs = target)
    }

    fun setSpeed(speed: Float) {
        controller?.setPlaybackSpeed(speed)
        _state.value = _state.value.copy(speed = speed)
    }

    /** Per-show speed + skip intro, applied on play and on transition. */
    private fun applyShowSettings(episodeId: String, known: EpisodeEntity? = null) {
        scope.launch {
            val ep = known ?: repo.episode(episodeId) ?: return@launch
            val show = repo.showOnce(ep.showUrl) ?: return@launch
            val player = controller ?: return@launch
            if (player.currentMediaItem?.mediaId != episodeId) return@launch
            if (show.speed > 0) {
                player.setPlaybackSpeed(show.speed)
                _state.value = _state.value.copy(speed = show.speed)
            }
            if (show.skipIntroSec in 1..120 &&
                ep.positionMs == 0L &&
                player.currentPosition < show.skipIntroSec * 1000L
            ) {
                player.seekTo(show.skipIntroSec * 1000L)
            }
        }
    }

    fun setAudioEffects(skipSilence: Boolean, voiceBoost: Boolean) {
        _state.value = _state.value.copy(
            skipSilence = skipSilence, voiceBoost = voiceBoost,
        )
        val args = android.os.Bundle().apply {
            putBoolean("skipSilence", skipSilence)
            putBoolean("voiceBoost", voiceBoost)
        }
        controller?.sendCustomCommand(
            androidx.media3.session.SessionCommand(
                PlaybackService.ACTION_SET_AUDIO, android.os.Bundle.EMPTY,
            ),
            args,
        )
    }

    fun setSleepEndOfEpisode(on: Boolean) {
        _state.value = _state.value.copy(sleepEndOfEpisode = on, sleepAtMs = 0)
        if (on) startShakeWatch() else stopShakeWatch()
    }

    /** Shake while a sleep timer runs extends it by 10 minutes. */
    private fun startShakeWatch() {
        if (shakeListener != null) return
        val manager = context.getSystemService(Context.SENSOR_SERVICE)
            as? android.hardware.SensorManager ?: return
        val sensor = manager.getDefaultSensor(
            android.hardware.Sensor.TYPE_ACCELEROMETER,
        ) ?: return
        var lastShake = 0L
        val listener = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(event: android.hardware.SensorEvent) {
                val (x, y, z) = event.values
                val force = kotlin.math.sqrt(x * x + y * y + z * z)
                val now = System.currentTimeMillis()
                if (force > 25f && now - lastShake > 3_000) {
                    lastShake = now
                    val st = _state.value
                    if (st.sleepAtMs > now) {
                        _state.value = st.copy(sleepAtMs = st.sleepAtMs + 10 * 60_000L)
                        controller?.volume = 1f
                    } else if (st.sleepEndOfEpisode) {
                        _state.value = st.copy(
                            sleepEndOfEpisode = false,
                            sleepAtMs = now + 10 * 60_000L,
                        )
                    }
                }
            }

            override fun onAccuracyChanged(
                sensor: android.hardware.Sensor?,
                accuracy: Int,
            ) = Unit
        }
        shakeListener = listener
        manager.registerListener(
            listener, sensor, android.hardware.SensorManager.SENSOR_DELAY_UI,
        )
    }

    private fun stopShakeWatch() {
        val listener = shakeListener ?: return
        shakeListener = null
        val manager = context.getSystemService(Context.SENSOR_SERVICE)
            as? android.hardware.SensorManager
        manager?.unregisterListener(listener)
    }

    companion object {
        private const val MAX_QUEUE = 30
    }

    /** minutes <= 0 turns the sleep timer off. */
    fun setSleepTimer(minutes: Int) {
        val at = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        _state.value = _state.value.copy(sleepAtMs = at, sleepEndOfEpisode = false)
        controller?.volume = 1f
        if (minutes > 0) startShakeWatch() else stopShakeWatch()
    }
}
