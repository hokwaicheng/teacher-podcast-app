package com.hokwaicheng.teacherpodcast.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.hokwaicheng.teacherpodcast.data.EpisodeEntity
import com.hokwaicheng.teacherpodcast.data.Repo
import kotlinx.coroutines.CoroutineScope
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
    private var pendingPlay: Pair<EpisodeEntity, String>? = null
    private var lastSavedPositionMs = -1L
    private var ticksSinceSave = 0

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
                    pendingPlay?.let { (episode, showTitle) ->
                        pendingPlay = null
                        playEpisode(episode, showTitle)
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

    fun playEpisode(episode: EpisodeEntity, showTitle: String) {
        val player = controller
        if (player == null) {
            pendingPlay = episode to showTitle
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
        val item = MediaItem.Builder()
            .setMediaId(episode.id)
            .setUri(episode.audioUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(episode.title)
                    .setArtist(showTitle)
                    .setArtworkUri(episode.imageUrl.takeIf { it.isNotEmpty() }?.let(Uri::parse))
                    .build(),
            )
            .build()
        _state.value = _state.value.copy(
            episodeId = episode.id,
            title = episode.title,
            showTitle = showTitle,
            imageUrl = episode.imageUrl,
            positionMs = episode.positionMs,
            durationMs = episode.durationSec * 1000,
            buffering = true,
        )
        player.setMediaItem(item, episode.positionMs.coerceAtLeast(0))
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

    /** minutes <= 0 turns the sleep timer off. */
    fun setSleepTimer(minutes: Int) {
        val at = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        _state.value = _state.value.copy(sleepAtMs = at)
    }
}
