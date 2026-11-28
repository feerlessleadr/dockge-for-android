package com.feerlessleadr.dockge.ui.instances

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import com.feerlessleadr.dockge.ui.components.AppDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.feerlessleadr.dockge.R
import com.feerlessleadr.dockge.core.InstanceColors
import com.feerlessleadr.dockge.data.ConnectionState
import com.feerlessleadr.dockge.ui.components.AppTextField
import com.feerlessleadr.dockge.ui.components.ScreenHeader
import com.feerlessleadr.dockge.ui.components.StepBar

/**
 * Adds or edits an instance. Adding is two steps: the server (name, address, colour), then signing in to it. The
 * instance is saved at the end of step 1, so leaving during step 2 keeps it and the list offers the sign-in later.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun InstanceEditScreen(vm: InstancesViewModel, id: String?, onDone: () -> Unit) {
    val existing = remember(id) { id?.let(vm::get) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var address by remember { mutableStateOf(existing?.baseUrl ?: "") }
    var color by remember { mutableStateOf(existing?.color ?: InstanceColors.palette.first()) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    // Set when step 1 of a new instance is done.
    var createdId by remember { mutableStateOf<String?>(null) }

    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (createdId != null) {
                StepBar(2, 2)
                ScreenHeader("Sign in", subtitle = "$name, step 2 of 2", onBack = onDone, icon = rememberVectorPainter(Icons.Filled.Lock))
                SignInStep(vm, createdId!!, onDone)
            } else {
                if (existing == null) StepBar(1, 2)
                ScreenHeader(
                    if (existing == null) "Server" else "Edit instance",
                    subtitle = if (existing == null) "Step 1 of 2" else existing.name,
                    onBack = onDone,
                    icon = painterResource(R.drawable.ic_server),
                )
                AppTextField(name, { name = it }, "Name")
                AppTextField(
                    address, { address = it }, "Address (https)",
                    supportingText = "For example https://dockge.example.com",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                Text("Color", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    InstanceColors.palette.forEach { c ->
                        val selected = c == color
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Color(c))
                                .border(BorderStroke(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface), CircleShape)
                                .clickable { color = c },
                        )
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (existing != null) {
                    Text(
                        "Changing the address signs you out of this instance, so a saved sign-in is never sent to a different server.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Button(
                    onClick = {
                        if (existing == null) {
                            vm.add(name, address, color)
                                .onSuccess { createdId = it.id; error = null }
                                .onFailure { error = it.message }
                        } else {
                            vm.update(existing.id, name, address, color).onSuccess { onDone() }.onFailure { error = it.message }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (existing == null) "Next" else "Save") }
                if (existing != null) {
                    OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) { Text("Delete instance") }
                }
            }
        }
    }

    if (confirmDelete && existing != null) {
        AppDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${existing.name}?") },
            text = { Text("The instance and its saved sign-in are removed from this phone. The server is not changed.") },
            confirmButton = { TextButton(onClick = { vm.delete(existing.id); confirmDelete = false; onDone() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

/** Step 2: the sign-in form of the instance just added (username and password, then the 2FA code if the server asks). */
@Composable
private fun SignInStep(vm: InstancesViewModel, id: String, onDone: () -> Unit) {
    // Plain remember on purpose: secrets must never be written to saved instance state.
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    val rows by vm.rows.collectAsState()
    val state = rows.firstOrNull { it.instance.id == id }?.state ?: ConnectionState.Connecting

    LaunchedEffect(state) { if (state == ConnectionState.Connected) onDone() }

    when (state) {
        is ConnectionState.NeedsLogin -> {
            state.lastFailure?.let { Text(it.text(), color = MaterialTheme.colorScheme.error) }
            AppTextField(username, { username = it }, "Username")
            AppTextField(
                password, { password = it }, "Password",
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            Button(
                onClick = { vm.submitCredentials(id, username.trim(), password); password = "" },
                enabled = username.isNotBlank() && password.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Sign in") }
        }
        is ConnectionState.NeedsTwoFactor -> {
            state.lastFailure?.let { Text(it.text(), color = MaterialTheme.colorScheme.error) }
            AppTextField(
                code, { code = it.take(20) }, "6-digit code",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Button(
                onClick = { vm.submitCode(id, code.trim()); code = "" },
                enabled = code.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Verify") }
        }
        ConnectionState.LoggingIn -> Text("Signing in...", style = MaterialTheme.typography.bodyLarge)
        is ConnectionState.Failed -> {
            Text(state.label(), color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = { vm.reconnect(id) }, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
        }
        else -> Text("Connecting to the server...", style = MaterialTheme.typography.bodyLarge)
    }
    TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Sign in later") }
}
