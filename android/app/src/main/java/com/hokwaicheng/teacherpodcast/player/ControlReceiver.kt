package com.hokwaicheng.teacherpodcast.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hokwaicheng.teacherpodcast.PodcastApp
import com.hokwaicheng.teacherpodcast.Tab
import kotlinx.coroutines.launch

/**
 * CLI/API playback control via broadcast (docs/CLI-API.md):
 *   adb shell am broadcast -a com.hokwaicheng.teacherpodcast.PLAY
 * Actions: PLAY PAUSE TOGGLE NEXT PREV SEEK (extra ms) SPEED
 * (extra speed) SLEEP (extra minutes) SEARCH (extra q)
 * SUBSCRIBE (extra rss) PLAY_EPISODE (extra episode).
 */
class ControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val state = (context.applicationContext as? PodcastApp)?.state ?: return
        val prefix = "com.hokwaicheng.teacherpodcast."
        when (intent.action?.removePrefix(prefix)) {
            "PLAY" -> playOrResume(state)
            "PAUSE" -> state.player.control("pause", null)
            "TOGGLE" -> state.player.control("toggle", null)
            "NEXT" -> state.player.control("next", null)
            "PREV" -> state.player.control("prev", null)
            "SEEK" -> state.player.control(
                "seek",
                intent.getLongExtra("ms", -1).takeIf { it >= 0 }?.toString(),
            )
            "SPEED" -> state.player.control(
                "speed",
                intent.getFloatExtra("speed", -1f).takeIf { it > 0 }?.toString(),
            )
            "SLEEP" -> state.player.control(
                "sleep",
                intent.getIntExtra("minutes", -1).takeIf { it >= 0 }?.toString(),
            )
            "SEARCH" -> intent.getStringExtra("q")?.let { q ->
                state.tab = Tab.Shows
                state.searchShows(q)
            }
            "SUBSCRIBE" -> intent.getStringExtra("rss")?.let { rss ->
                state.scope.launch {
                    state.repo.addShow(rss).onSuccess {
                        com.hokwaicheng.teacherpodcast.data.Repo
                            .normalizeInput(rss)?.let { state.openShow(it) }
                    }
                }
            }
            "PLAY_EPISODE" -> intent.getStringExtra("episode")?.let { id ->
                state.scope.launch {
                    state.repo.episode(id)?.let { ep ->
                        state.playEpisode(ep, state.showTitleOf(ep.showUrl))
                    }
                }
            }
        }
    }

    private fun playOrResume(state: com.hokwaicheng.teacherpodcast.AppState) {
        if (state.player.state.value.episodeId != null) {
            state.player.control("play", null)
        } else {
            state.continueEpisode.value?.let { ep ->
                state.playEpisode(ep, state.showTitleOf(ep.showUrl))
            }
        }
    }
}
