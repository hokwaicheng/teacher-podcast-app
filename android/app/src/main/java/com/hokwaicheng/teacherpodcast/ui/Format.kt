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
