package com.hokwaicheng.teacherpodcast.player

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Foreground playback service. MediaSessionService supplies the media
 * notification, lock-screen controls and headset-button handling;
 * audio focus + becoming-noisy (headphones unplugged) pause are built in.
 *
 * Listening effects: silence skipping (Media3 processor) and voice
 * boost (LoudnessEnhancer on the player audio session), toggled via
 * the SET_AUDIO custom session command and persisted in prefs.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private val silenceProcessor = SilenceSkippingAudioProcessor()
    private var loudness: LoudnessEnhancer? = null
    private var playerRef: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        silenceProcessor.setEnabled(prefs.getBoolean("skip_silence", false))
        // Bilibili streams check Referer; harmless for podcast CDNs.
        // NOTE: a browser UA gets HTTP 403 from Ximalaya/wavpub CDNs
        // (verified 2026-12-31: 忽左忽右/日谈公园/半拿铁 all 403 with
        // Chrome UA, 206 with an app UA). Keep an app UA; Referer is
        // added per-host below only for Bilibili streams.
        // IPv4-only DNS: home IPv6 DNS times out (WB measured
        // 2027-01-01) and phone playback stalled on googlevideo/
        // bilivideo while PC curl (IPv4) returned 206.
        val okClient = okhttp3.OkHttpClient.Builder()
            .dns(object : okhttp3.Dns {
                override fun lookup(hostname: String): List<java.net.InetAddress> {
                    val all = java.net.InetAddress.getAllByName(hostname).toList()
                    return all.filter { it is java.net.Inet4Address }.ifEmpty { all }
                }
            })
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        val httpFactory = androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(okClient)
            .setUserAgent("TeacherPodcast/0.3.2 (Android; ExoPlayer)")
        val resolvingFactory = androidx.media3.datasource.ResolvingDataSource.Factory(
            httpFactory,
        ) { dataSpec ->
            val host = dataSpec.uri.host ?: ""
            if (host.contains("bilivideo") || host.contains("bilibili")) {
                dataSpec.withRequestHeaders(
                    mapOf("Referer" to "https://www.bilibili.com/"),
                )
            } else if (host.contains("googlevideo")) {
                dataSpec.withRequestHeaders(
                    mapOf(
                        "User-Agent" to
                            "com.google.android.youtube/20.10.38 (Linux; U; Android 15) gzip",
                    ),
                )
            } else {
                dataSpec
            }
        }
        // Stock renderers on purpose (2026-12-31): the custom audio
        // sink with SilenceSkippingAudioProcessor is a suspect in
        // the endless-buffering bug; basic playback first, effects
        // re-added only after proven on the teacher's phone.
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(resolvingFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(15_000)
            .setSeekForwardIncrementMs(30_000)
            .build()
        playerRef = player
        applyVoiceBoost(prefs.getBoolean("voice_boost", false))
        mediaSession = MediaSession.Builder(this, player)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult =
                    MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(
                            MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                                .buildUpon()
                                .add(SessionCommand(ACTION_SET_AUDIO, Bundle.EMPTY))
                                .build(),
                        )
                        .build()

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle,
                ): ListenableFuture<SessionResult> {
                    if (customCommand.customAction == ACTION_SET_AUDIO) {
                        silenceProcessor.setEnabled(args.getBoolean("skipSilence"))
                        applyVoiceBoost(args.getBoolean("voiceBoost"))
                    }
                    return Futures.immediateFuture(
                        SessionResult(SessionResult.RESULT_SUCCESS),
                    )
                }
            })
            .build()
    }

    private fun applyVoiceBoost(on: Boolean) {
        runCatching {
            if (on) {
                val sessionId = playerRef?.audioSessionId ?: return
                if (sessionId == C.AUDIO_SESSION_ID_UNSET) return
                if (loudness == null) {
                    loudness = LoudnessEnhancer(sessionId).apply {
                        // ~+6dB target gain evens out quiet guests.
                        setTargetGain(600)
                    }
                }
                loudness?.enabled = true
            } else {
                loudness?.enabled = false
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        runCatching { loudness?.release() }
        loudness = null
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_SET_AUDIO =
            "com.hokwaicheng.teacherpodcast.SET_AUDIO"
    }
}
