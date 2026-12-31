package com.hokwaicheng.teacherpodcast.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 42分33秒 / 42分钟 / 1小时5分 */
fun fmtDuration(durationSec: Long): String {
    if (durationSec <= 0) return "时长未知"
    val h = durationSec / 3600
    val m = (durationSec % 3600) / 60
    val s = durationSec % 60
    return when {
        h > 0 -> "${h}小时${m}分"
        s == 0L -> "${m}分钟"
        else -> "${m}分${s}秒"
    }
}

/** mm:ss, or h:mm:ss past an hour. Never negative. */
fun fmtClock(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0) / 1000)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

private val dateFormat = SimpleDateFormat("yyyy.MM.dd", Locale.US)

fun fmtDate(epochMs: Long): String =
    if (epochMs <= 0) "" else dateFormat.format(Date(epochMs))

fun greeting(hour: Int): String = when (hour) {
    in 5..10 -> "上午好，老师"
    in 11..13 -> "中午好，老师"
    in 14..17 -> "下午好，老师"
    else -> "晚上好，老师"
}

/** Played-at label: 今天 21:30 / 昨天 21:30 / 12月30日 21:30. */
fun fmtPlayedAt(epochMs: Long): String {
    if (epochMs <= 0) return ""
    val cal = java.util.Calendar.getInstance()
    val today = cal.get(java.util.Calendar.DAY_OF_YEAR) to cal.get(java.util.Calendar.YEAR)
    cal.timeInMillis = epochMs
    val day = cal.get(java.util.Calendar.DAY_OF_YEAR) to cal.get(java.util.Calendar.YEAR)
    val time = SimpleDateFormat("HH:mm", Locale.US).format(Date(epochMs))
    return when {
        day == today -> "今天 $time"
        day.first == today.first - 1 && day.second == today.second -> "昨天 $time"
        else -> SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(epochMs))
    }
}

/**
 * Display title with redundant prefixes stripped so the topic/guest
 * (usually at the end) is not truncated away: leading date
 * (2026.11.30 / 2026-11-30 / EP123), the show name itself, and
 * separators. Search still matches the full original title.
 * e.g. "2026.11.30 欸！我說到哪裡了？專訪【告別九合一】王偉忠"
 *   -> "專訪【告別九合一】王偉忠"
 */
fun displayTitle(title: String, showTitle: String = ""): String {
    var t = title.trim()
    // Leading date / episode-number prefixes, possibly repeated.
    repeat(3) {
        val stripped = t
            .replace(Regex("""^\d{4}[.\-/]\d{1,2}[.\-/]\d{1,2}\s*"""), "")
            .replace(Regex("""^(EP|Ep|ep|第)\s*\d+\s*(期|集)?\s*[·:：\-—|｜]?\s*"""), "")
            .trim()
        if (stripped == t) return@repeat
        t = stripped
    }
    // Bracketed date anywhere near the head: 王局拍案（20220511）｜…
    t = t.replace(Regex("""[（(]\d{8}[）)]"""), "").trim()
    // Show-name prefix (exact or its head before separators).
    val bareShow = showTitle.replace(Regex("[「」『』]"), "")
    val showHeads = listOf(showTitle, bareShow,
        bareShow.substringBefore("搬自").trim(),
        showTitle.substringBefore("|").trim(),
        showTitle.substringBefore("·").trim())
        .filter { it.length >= 2 }.distinct().sortedByDescending { it.length }
    for (head in showHeads) {
        if (t.startsWith(head)) {
            t = t.removePrefix(head).trim()
                .trimStart('·', ':', '：', '-', '—', '|', '｜', ' ', '【')
                .let { if (it.startsWith("】")) it.drop(1).trim() else it }
            break
        }
    }
    t = t.trim().trimStart('·', ':', '：', '-', '—', '|', '｜', ' ')
    return t.ifEmpty { title.trim() }
}

/** 观看18万 / 观看490万 / 观看4300 */
fun fmtViews(views: Long): String = when {
    views < 0 -> "观看—"
    views >= 10_000 -> {
        val wan = views / 10_000.0
        if (wan >= 100) "观看${wan.toInt()}万"
        else "观看${String.format(Locale.US, "%.1f", wan).removeSuffix(".0")}万"
    }
    else -> "观看$views"
}
