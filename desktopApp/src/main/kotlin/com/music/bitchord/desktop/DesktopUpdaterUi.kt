package com.music.bitchord.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The update dialog: what is new, the download as it comes in, and the one button that matters
 * at each step — Download, then Restart to update. Closing it does not stop anything; the
 * download carries on and the update installs when Sonara is quit.
 */
@Composable
internal fun DesktopUpdateDialog() {
    val prompt by DesktopUpdater.prompt.collectAsState()
    val state by DesktopUpdater.state.collectAsState()
    if (prompt == null) return
    val info = state.infoOrNull()
    if (info == null && state !is DesktopUpdater.State.Failed) return
    val close = DesktopUpdater::dismissPrompt
    AlertDialog(
        onDismissRequest = close,
        title = { Text(DesktopStrings["d_update_available", "Update available"]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (info != null) {
                    Text(
                        DesktopStrings.format(
                            "d_update_intro",
                            info.version,
                            DesktopUpdateChecker.currentVersion,
                            fallback = "Sonara %1\$s is out — you have %2\$s.",
                        ),
                    )
                }
                UpdateProgress(state)
                info?.notes?.takeIf { it.isNotBlank() }?.let {
                    Text(it.take(600), color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { UpdatePrimaryButton(state) },
        dismissButton = {
            TextButton(onClick = close) {
                val busy = state is DesktopUpdater.State.Downloading || state is DesktopUpdater.State.Verifying
                Text(if (busy) DesktopStrings["d_update_hide", "Hide"] else DesktopStrings["d_later", "Later"])
            }
        },
    )
}

/** Settings › More: whether updates come by themselves, where this one is, and a check button. */
@Composable
internal fun DesktopUpdateStatus() {
    val state by DesktopUpdater.state.collectAsState()
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            when (val s = state) {
                DesktopUpdater.State.Idle, DesktopUpdater.State.UpToDate -> DesktopStrings.format(
                    "d_update_up_to_date",
                    DesktopUpdateChecker.currentVersion,
                    fallback = "Sonara %1\$s is the latest version",
                )
                DesktopUpdater.State.Checking -> DesktopStrings["d_update_checking", "Checking for updates…"]
                else -> s.infoOrNull()?.let {
                    DesktopStrings.format(
                        "d_update_intro",
                        it.version,
                        DesktopUpdateChecker.currentVersion,
                        fallback = "Sonara %1\$s is out — you have %2\$s.",
                    )
                } ?: ""
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        UpdateProgress(state)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (state) {
                DesktopUpdater.State.Idle, DesktopUpdater.State.UpToDate, DesktopUpdater.State.Checking ->
                    TextButton(
                        onClick = DesktopUpdater::checkNow,
                        enabled = state != DesktopUpdater.State.Checking,
                    ) { Text(DesktopStrings["d_update_check", "Check for updates"]) }
                else -> UpdatePrimaryButton(state)
            }
        }
    }
}

@Composable
private fun UpdateProgress(state: DesktopUpdater.State) {
    when (state) {
        is DesktopUpdater.State.Downloading -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val fraction = state.fraction
            val bar = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
            if (fraction != null) {
                LinearProgressIndicator(progress = { fraction }, modifier = bar, color = DesktopAccent, trackColor = Color.White.copy(alpha = 0.12f))
            } else {
                LinearProgressIndicator(modifier = bar, color = DesktopAccent, trackColor = Color.White.copy(alpha = 0.12f))
            }
            Text(
                DesktopStrings["d_update_downloading", "Downloading"] + "  " +
                    (fraction?.let { "${(it * 100).toInt()}%  ·  " } ?: "") +
                    DesktopUpdater.progressLabel(state.bytes, state.total, state.bytesPerSecond),
                color = DesktopSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        is DesktopUpdater.State.Verifying -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = DesktopAccent,
                trackColor = Color.White.copy(alpha = 0.12f),
            )
            Text(DesktopStrings["d_update_verifying", "Checking the download…"], color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
        }
        is DesktopUpdater.State.Ready -> Text(
            if (DesktopUpdater.autoUpdate.collectAsState().value && !DesktopUpdater.showsInstallerUi(state.info.version)) {
                DesktopStrings["d_update_ready", "Downloaded and verified. It installs by itself when you quit Sonara, or right now — no installer windows, and Sonara opens again when it is done."]
            } else {
                DesktopStrings["d_update_ready_manual", "Downloaded and verified. Sonara closes, installs it and opens again."]
            },
            color = DesktopSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
        is DesktopUpdater.State.Installing -> Text(DesktopStrings["d_update_installing", "Installing…"], color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
        is DesktopUpdater.State.Failed -> Text(
            DesktopStrings["d_update_failed", "The update could not be installed"] + ": " + state.message,
            color = Color(0xFFFF6B6B),
            style = MaterialTheme.typography.bodySmall,
        )
        else -> if (DesktopUpdater.lastInstallLog != null && state is DesktopUpdater.State.Available) {
            Text(
                DesktopStrings["d_update_last_failed", "Last time the update did not install. Sonara will try again."],
                color = DesktopSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun UpdatePrimaryButton(state: DesktopUpdater.State) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        when (state) {
            is DesktopUpdater.State.Available -> TextButton(onClick = { DesktopUpdater.download(state.info) }) {
                Text(DesktopStrings["d_download", "Download"])
            }
            is DesktopUpdater.State.Downloading -> TextButton(onClick = DesktopUpdater::cancelDownload) {
                Text(DesktopStrings["d_update_cancel", "Cancel"])
            }
            is DesktopUpdater.State.Ready -> TextButton(onClick = { DesktopUpdater.restartToUpdate() }) {
                Text(DesktopStrings["d_update_restart", "Restart to update"])
            }
            is DesktopUpdater.State.Failed -> {
                DesktopUpdater.lastInstallLog?.let { log ->
                    TextButton(onClick = { runCatching { java.awt.Desktop.getDesktop().open(log) } }) {
                        Text(DesktopStrings["d_update_open_log", "Open log"])
                    }
                }
                state.info?.let { info ->
                    TextButton(onClick = { DesktopUpdater.download(info) }) {
                        Text(DesktopStrings["d_update_retry", "Try again"])
                    }
                }
            }
            else -> Spacer(Modifier.height(0.dp))
        }
    }
}

private fun DesktopUpdater.State.infoOrNull(): DesktopUpdateChecker.UpdateInfo? = when (this) {
    is DesktopUpdater.State.Available -> info
    is DesktopUpdater.State.Downloading -> info
    is DesktopUpdater.State.Verifying -> info
    is DesktopUpdater.State.Ready -> info
    is DesktopUpdater.State.Installing -> info
    is DesktopUpdater.State.Failed -> info
    else -> null
}
