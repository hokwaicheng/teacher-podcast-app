package com.hokwaicheng.teacherpodcast.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hokwaicheng.teacherpodcast.AppState
import com.hokwaicheng.teacherpodcast.update.Changelog

/** New-version prompt: notes, download progress, then system installer. */
@Composable
fun UpdateDialog(state: AppState) {
    val info = state.updateInfo ?: return
    if (!state.showUpdatePrompt) return

    val downloading = state.updateProgress != null
    AlertDialog(
        onDismissRequest = { if (!downloading) state.dismissUpdatePrompt() },
        title = { Text("发现新版 v${info.versionName}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                val notes = info.notes.ifEmpty { Changelog.notesFor(info.versionName) }
                if (notes.isNotEmpty()) {
                    Text(notes, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                }
                Text(
                    text = "点「立即更新」会在应用内下载安装包" +
                        (if (info.apkSize > 0) "（约 ${info.apkSize / 1024 / 1024} MB）" else "") +
                        "，下载完自动打开系统安装界面。" +
                        "安卓规定最后一步必须您亲自点「安装」确认，没法全自动静默装。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val progress = state.updateProgress
                if (progress != null) {
                    Spacer(Modifier.height(16.dp))
                    if (progress >= 0f) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "正在下载 ${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text("正在下载…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                state.updateMessage?.let { msg ->
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { state.startUpdateDownload() },
                enabled = !downloading,
            ) {
                Text(
                    when {
                        downloading -> "下载中…"
                        state.pendingUpdateApk != null -> "继续安装"
                        else -> "立即更新"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = { state.dismissUpdatePrompt() },
                enabled = !downloading,
            ) {
                Text("稍后再说", style = MaterialTheme.typography.titleMedium)
            }
        },
    )
}
