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
    /** Next episode in the queue (same show, list order), if any. */
    val nextTitle: String = "",
    val hasNext: Boolean = false,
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
    private var pendingPlay: Triple<EpisodeEntity, String, List<EpisodeEntity>>? = null
    private var lastSavedPositionMs = -1L
    private var ticksSinceSave = 0
    /** Saved resume positions for queued episodes, applied on transition. */
    private var queuePositions: Map<String, Long> = emptyMap()
    private var lastKnownId: String? = null
    private var lastKnownPositionMs = 0L
    private var lastKnownDurationMs = 0L
    private var queueEpisodes: List<EpisodeEntity> = emptyList()
    private var queueShowTitle: String = ""
    private val resolvedStreams = mutableMapOf<String, String>()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state

    fun connect() {
        if (controller != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                val mediaController = try {
                    future.get()
                } catch (_: Exception) {
                    null
                }
                if (mediaController != null) {
                    controller = mediaController
                    mediaController.addListener(listener)
                    syncFromPlayer()
                    pendingPlay?.let { (episode, showTitle, queue) ->
                        pendingPlay = null
                        playEpisode(episode, showTitle, queue)
                    }
                    startTicker()
                }
            },
            { it.run() },
        )
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromPlayer()
            if (events.contains(Player.EVENT_IS_PLAYING_CHANGED) && !player.isPlaying) {
                saveProgress()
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
            lastKnownPositionMs = 0
            lastKnownDurationMs = 0
            lastSavedPositionMs = -1L
            resolveUpcoming()
            val resume = mediaItem?.mediaId?.let { queuePositions[it] } ?: 0L
            if (resume > 5_000) {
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
                if (sleepAt > 0 && System.currentTimeMillis() >= sleepAt) {
                    player.pause()
                    _state.value = _state.value.copy(sleepAtMs = 0)
                }
                if (player.currentMediaItem != null) {
                    lastKnownId = player.currentMediaItem?.mediaId
                    lastKnownPositionMs = player.currentPosition.coerceAtLeast(0)
                    if (player.duration > 0) lastKnownDurationMs = player.duration
                    _state.value = _state.value.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0),
                        durationMs = player.duration.takeIf { it > 0 }
                            ?: _state.value.durationMs,
                        isPlaying = player.isPlaying,
                        buffering = player.playbackState == Player.STATE_BUFFERING,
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
            durationMs = player.duration.takeIf { it > 0 } ?: _state.value.durationMs,
            speed = player.playbackParameters.speed,
            nextTitle = nextItem?.mediaMetadata?.title?.toString() ?: "",
            hasNext = nextItem != null,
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
    ) {
        val player = controller
        if (player == null) {
            pendingPlay = Triple(episode, showTitle, queue)
            connect()
            // Show the tapped episode immediately while connecting.
            _state.value = _state.value.copy(
                episodeId = episode.id,
                title = episode.title,
                showTitle = showTitle,
                imageUrl = episode.imageUrl,
                positionMs = episode.positionMs,
                durationMs = episode.durationSec * 1000,
                buffering = true,
            )
            return
        }
        if (player.currentMediaItem?.mediaId == episode.id) {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(episode.positionMs.coerceAtLeast(0))
            }
            player.play()
            syncFromPlayer()
            return
        }
        saveProgress()
        lastSavedPositionMs = -1L
        val items = (listOf(episode) + queue.filter { it.id != episode.id })
            .take(MAX_QUEUE)
        queuePositions = items.associate { it.id to it.positionMs }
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
        )
        queueEpisodes = items
        queueShowTitle = showTitle
        val needsResolve = items.take(3).filter {
            Bilibili.isBilibiliAudio(it.audioUrl) &&
                it.id !in resolvedStreams &&
                !(it.downloadPath.isNotEmpty() && java.io.File(it.downloadPath).exists())
        }
        if (needsResolve.isEmpty()) {
            player.setMediaItems(
                items.map { mediaItem(it, showTitle) },
                0,
                episode.positionMs.coerceAtLeast(0),
            )
            player.prepare()
            player.play()
        } else {
            // Bilibili streams resolve at play time (URLs expire);
            // resolve the first few queue items, the rest on transition.
            scope.launch {
                withContext(Dispatchers.IO) {
                    needsResolve.forEach { ep ->
                        runCatching { Bilibili.resolveAudio(ep.audioUrl) }
                            .onSuccess { (stream, _) -> resolvedStreams[ep.id] = stream }
                    }
                }
                if (_state.value.episodeId == episode.id) {
                    player.setMediaItems(
                        items.map { mediaItem(it, showTitle) },
                        0,
                        episode.positionMs.coerceAtLeast(0),
                    )
                    player.prepare()
                    player.play()
                }
            }
        }
    }

    /** Resolve the Bilibili stream two items ahead and swap it in. */
    private fun resolveUpcoming() {
        val player = controller ?: return
        val index = player.currentMediaItemIndex + 2
        val ep = queueEpisodes.getOrNull(index) ?: return
        if (!Bilibili.isBilibiliAudio(ep.audioUrl) || ep.id in resolvedStreams) return
        if (ep.downloadPath.isNotEmpty() && java.io.File(ep.downloadPath).exists()) return
        scope.launch {
            val stream = withContext(Dispatchers.IO) {
                runCatching { Bilibili.resolveAudio(ep.audioUrl).first }.getOrNull()
            } ?: return@launch
            resolvedStreams[ep.id] = stream
            if (index < player.mediaItemCount &&
                player.getMediaItemAt(index).mediaId == ep.id
            ) {
                player.replaceMediaItem(index, mediaItem(ep, queueShowTitle))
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

    companion object {
        private const val MAX_QUEUE = 100
    }

    /** minutes <= 0 turns the sleep timer off. */
    fun setSleepTimer(minutes: Int) {
        val at = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        _state.value = _state.value.copy(sleepAtMs = at)
    }
}
