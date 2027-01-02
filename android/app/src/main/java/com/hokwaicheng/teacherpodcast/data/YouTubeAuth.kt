package com.hokwaicheng.teacherpodcast.data

import android.content.Context
import java.security.MessageDigest

/**
 * YouTube login cookies captured from an in-app WebView login.
 * Anonymous InnerTube requests from the teacher's proxy exit IP are
 * blocked with LOGIN_REQUIRED even with a BotGuard poToken
 * (verified on device 2027-01-03); the official app works because
 * it is signed in. Cookies stay in app-private prefs.
 */
object YouTubeAuth {
    private const val PREFS = "youtube_auth"
    private const val KEY_COOKIE = "cookie"

    @Volatile
    var cookie: String? = null
        private set

    fun init(context: Context) {
        cookie = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_COOKIE, null)?.takeIf { it.contains("SAPISID=") }
    }

    fun save(context: Context, value: String) {
        cookie = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_COOKIE, value).apply()
    }

    fun clear(context: Context) {
        cookie = null
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_COOKIE).apply()
    }

    val isLoggedIn: Boolean get() = cookie != null

    /** Authorization header value for InnerTube, or null if logged out. */
    fun authorization(): String? {
        val c = cookie ?: return null
        val sapisid = c.split(";").map { it.trim() }
            .firstOrNull { it.startsWith("SAPISID=") }
            ?.substringAfter("=") ?: return null
        val ts = System.currentTimeMillis() / 1000
        val input = "$ts $sapisid https://www.youtube.com"
        val hash = MessageDigest.getInstance("SHA-1")
            .digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$hash"
    }
}
