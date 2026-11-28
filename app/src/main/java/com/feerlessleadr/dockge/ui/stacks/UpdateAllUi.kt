package com.feerlessleadr.dockge.ui.stacks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.feerlessleadr.dockge.ui.components.AppDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.feerlessleadr.dockge.data.ActionOutcome
import com.feerlessleadr.dockge.data.ActionState
import com.feerlessleadr.dockge.data.StackAction
import com.feerlessleadr.dockge.data.UpdateAllState
import com.feerlessleadr.dockge.data.UpdateTarget
import com.feerlessleadr.dockge.ui.instances.ActionKey
import com.feerlessleadr.dockge.ui.instances.ActionUi

/** The "Update all" button of a server's stack list. Shown only when the server has stacks to update. */
@Composable
fun UpdateAllButton(count: Int, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text("Update all ($count)")
    }
}

/** Asks before a run. Says what is left out, so the owner is never surprised by Dockge itself. */
@Composable
fun UpdateAllConfirm(serverName: String, targets: List<UpdateTarget>, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update ${targets.size} stack${if (targets.size == 1) "" else "s"}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("On $serverName, each stack is pulled and recreated, one after another. Each stack is briefly down.")
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    targets.forEach { Text("• ${it.title}", style = MaterialTheme.typography.bodyMedium) }
                }
                Text(
                    "Dockge itself is not included. Its update is the safe Dockge update, offered on its own card.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Update all") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * Progress of a run: the same progress screen as a single update (bar, phase, checklist of the stack's containers) for
 * the stack being updated now, with the stacks already finished listed below it. [onHide] only hides the sheet; the run
 * goes on. [onClose] is for a finished run.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateAllSheet(state: UpdateAllState, onHide: () -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = if (state.running) onHide else onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when {
                    state.running -> "Updating stack ${state.done + 1} of ${state.total}"
                    state.failed == 0 && state.stoppedBecause == null -> "Update all finished"
                    else -> "Update all finished with problems"
                },
                Modifier.padding(horizontal = 24.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            val current = state.current
            if (current != null) {
                // A new stack starts a fresh screen: nothing (like "show full output") carries over from the last one.
                key(current.endpoint, current.stackName) {
                    ActionProgressContent(
                        ui = ActionUi(
                            ActionKey("", current.endpoint, current.stackName), StackAction.Update, current.title,
                            ActionState(output = state.output),
                        ),
                        title = current.title,
                        expected = null,
                        onClose = onHide,
                    )
                }
            }
            if (state.results.isNotEmpty() || state.stoppedBecause != null) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp).heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    state.results.forEach { r ->
                        val failed = r.outcome as? ActionOutcome.Failed
                        Text("${if (failed != null) "✗" else "✓"} ${r.target.title}", style = MaterialTheme.typography.bodyMedium)
                        failed?.let { Text(it.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    }
                    state.stoppedBecause?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            }
            if (!state.running) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onClose) { Text("Close") }
                }
            }
        }
    }
}
