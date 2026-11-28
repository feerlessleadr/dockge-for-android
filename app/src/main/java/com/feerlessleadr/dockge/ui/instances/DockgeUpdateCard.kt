package com.feerlessleadr.dockge.ui.instances

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import com.feerlessleadr.dockge.ui.components.AppDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.feerlessleadr.dockge.R
import com.feerlessleadr.dockge.api.ImageLinks
import com.feerlessleadr.dockge.api.SelfUpdateOperation
import com.feerlessleadr.dockge.api.SelfUpdatePolicy
import com.feerlessleadr.dockge.core.Uptime
import com.feerlessleadr.dockge.data.SelfUpdateState
import com.feerlessleadr.dockge.ui.components.ListCard
import com.feerlessleadr.dockge.ui.components.StatusTile
import com.feerlessleadr.dockge.ui.components.Tone
import com.feerlessleadr.dockge.ui.components.container
import com.feerlessleadr.dockge.ui.components.content
import java.time.Instant

/** Whether the Dockge update card has something to say (an update, a run in progress or its result). */
fun dockgeUpdateNeedsAttention(state: SelfUpdateState?): Boolean {
    if (state == null) return false
    val status = state.status ?: return state.watching
    return state.watching || SelfUpdatePolicy.isActive(status.operation) || status.updateAvailable
}

/**
 * The safe Dockge self-update, the same one the web runs: offer, confirm, and then show the server's stages while
 * Dockge restarts. The plain stack update is never run on Dockge's own stack (that would stop Dockge mid-update), so
 * this card replaces it. An update that is available always comes first: the result of an earlier run (kept by the
 * server until the next one) is only a note under it.
 */
@Composable
fun DockgeUpdateCard(state: SelfUpdateState?, onUpdate: () -> Unit, onCheck: () -> Unit) {
    val backupSentence = SelfUpdatePolicy.backupSentence(state?.status?.backupProvider)
    val status = state?.status
    val operation = status?.operation
    val active = state?.watching == true || SelfUpdatePolicy.isActive(operation)
    val available = status?.updateAvailable == true
    val target = status?.let { SelfUpdatePolicy.targetImage(it) }
    val finished = operation?.takeIf { SelfUpdatePolicy.isFinished(it) }
    var confirming by remember { mutableStateOf(false) }

    val tone = when {
        active -> Tone.Info
        available -> Tone.Warn
        finished?.state == "rollback-failed" || finished?.state == "failed" -> Tone.Error
        finished?.state == "rolled-back" -> Tone.Warn
        else -> Tone.Ok
    }
    ListCard(container = tone.container()) {
        StatusTile(R.drawable.ic_update, tone, Modifier.align(Alignment.Top))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val content = tone.content()
            val small = MaterialTheme.typography.bodySmall
            when {
                active -> ProgressBody(state, content)
                available && status != null -> {
                    Text("Dockge update available", style = MaterialTheme.typography.titleMedium, color = content)
                    Text(
                        "${ImageLinks.shortDigest(status.localDigest)} → ${ImageLinks.shortDigest(status.remoteDigest)}",
                        fontFamily = FontFamily.Monospace, style = small, color = content,
                    )
                    Text(
                        SelfUpdatePolicy.backupSentence(status.backupProvider) + " Then Dockge restarts; the app is disconnected for a short time and reconnects by itself.",
                        style = small, color = content,
                    )
                    if (state?.reachable != true) Text("Dockge is not reachable right now.", style = small, color = content)
                    if (target == null) {
                        Text("The server did not report a usable image for this update. Update Dockge from its web page.", style = small, color = content)
                    }
                    Button(enabled = state?.reachable == true && target != null, onClick = { confirming = true }) { Text("Update Dockge") }
                }
                finished != null -> FinishedBody(finished.state, finished.message, content)
                status != null -> Text("Dockge is up to date.", style = MaterialTheme.typography.titleMedium, color = content)
                else -> Text(state?.error ?: "Dockge's update status is not known yet.", style = small, color = content)
            }
            if (!active) {
                // Under an offer, the earlier run is only a note.
                if (available && finished != null) {
                    Text("Last update: ${lastResult(finished)}", style = small, color = content)
                }
                status?.error?.let { Text("The server could not check for an update: $it", style = small, color = MaterialTheme.colorScheme.error) }
                val error = state?.error
                if (error != null && status != null) Text(error, style = small, color = MaterialTheme.colorScheme.error)
                state?.notice?.let { Text(it, style = small, color = MaterialTheme.colorScheme.error) }
                status?.checkedAt?.let { Text("Checked ${Uptime.format(it, Instant.now())} ago.", style = small, color = content) }
                TextButton(onClick = onCheck, contentPadding = PaddingValues(horizontal = 0.dp)) { Text("Check now") }
            }
        }
    }

    if (confirming) {
        AppDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Update Dockge?") },
            text = {
                Text(
                    "$backupSentence\n\nThen Dockge replaces its own container with the new version. Dockge is offline for a short time, " +
                        "so the app disconnects and reconnects by itself. If the new version does not start healthy, the server tries to restore the previous version.",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirming = false; onUpdate() }) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } },
        )
    }
}

private fun lastResult(operation: SelfUpdateOperation): String = when (operation.state) {
    "succeeded" -> "succeeded."
    "rolled-back" -> "failed, and the previous version was restored."
    "rollback-failed" -> "failed, and the rollback did not finish."
    else -> "did not complete."
}

@Composable
private fun ProgressBody(state: SelfUpdateState?, color: Color) {
    val operation = state?.status?.operation
    Text(
        if (state?.watching == true && operation?.stage == null) "Starting the Dockge update" else "Updating Dockge",
        style = MaterialTheme.typography.titleMedium, color = color,
    )
    Text(
        SelfUpdatePolicy.stageLabel(operation?.stage ?: "preparing"),
        style = MaterialTheme.typography.bodyMedium, color = color,
    )
    operation?.stageHistory?.filter { !it.skipped }?.forEach { stage ->
        val done = stage.finishedAt != null
        Text(
            (if (done) "✓ " else "… ") + SelfUpdatePolicy.stageLabel(stage.stage),
            style = MaterialTheme.typography.bodySmall, color = color,
        )
    }
    if (operation?.message?.isNotBlank() == true) {
        Text(operation.message, style = MaterialTheme.typography.bodySmall, color = color)
    }
    Text(
        "Dockge may restart during this step. The app reconnects by itself; nothing to do.",
        style = MaterialTheme.typography.bodySmall, color = color,
    )
    if (state?.reachable != true) {
        Text("Waiting for Dockge to answer...", style = MaterialTheme.typography.bodySmall, color = color)
    }
}

@Composable
private fun FinishedBody(state: String, message: String, color: Color) {
    val headline = when (state) {
        "succeeded" -> "Dockge was updated."
        "rolled-back" -> "The update failed. The previous Dockge version was restored."
        "rollback-failed" -> "The update failed and the rollback did not finish. Check Dockge and its Docker host now."
        else -> "The Dockge update did not complete."
    }
    Text(headline, style = MaterialTheme.typography.titleMedium, color = color)
    if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall, color = color)
}
