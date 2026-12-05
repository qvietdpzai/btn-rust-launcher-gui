package dev.btn.rustlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.btn.rustlauncher.R
import dev.btn.rustlauncher.servers.SavedServer
import dev.btn.rustlauncher.servers.ServerPing
import dev.btn.rustlauncher.servers.ServerState
import dev.btn.rustlauncher.servers.ServersStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServersScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { ServersStore(context) }
    val scope = rememberCoroutineScope()

    var servers by remember { mutableStateOf(store.list()) }
    // One state map; null value = pinging in progress.
    val states = remember { mutableStateMapOf<String, ServerState?>() }

    var pingTrigger by remember { mutableIntStateOf(0) }
    var addDialogVisible by remember { mutableStateOf(false) }
    var serverToDelete by remember { mutableStateOf<SavedServer?>(null) }

    fun pingAll() {
        scope.launch {
            val snapshot = servers.toList()
            for (server in snapshot) states[server.id] = null
            for (server in snapshot) {
                launch {
                    val result = withContext(Dispatchers.IO) {
                        ServerPing.ping(server.host, server.port)
                    }
                    states[server.id] = result
                }
            }
        }
    }

    // Ping the list on first show...
    LaunchedEffect(Unit) { pingAll() }
    // ...and whenever an explicit refresh is requested.
    LaunchedEffect(pingTrigger) { if (pingTrigger > 0) pingAll() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_servers)) },
                actions = {
                    IconButton(onClick = { pingTrigger++ }) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.action_refresh)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { addDialogVisible = true }) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.action_add_server)
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (servers.isEmpty()) {
                Text(
                    text = stringResource(R.string.empty_servers),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(servers, key = { it.id }) { server ->
                        ServerCard(
                            server = server,
                            state = states[server.id],
                            onDelete = { serverToDelete = server }
                        )
                    }
                }
            }
        }
    }

    if (addDialogVisible) {
        AddServerDialog(
            onDismiss = { addDialogVisible = false },
            onAdd = { label, host, port ->
                store.add(label = label, host = host, port = port)
                servers = store.list()
                addDialogVisible = false
                pingAll()
            }
        )
    }

    serverToDelete?.let { server ->
        AlertDialog(
            onDismissRequest = { serverToDelete = null },
            title = { Text(stringResource(R.string.delete_server_title)) },
            text = { Text(stringResource(R.string.delete_server_message, server.label)) },
            confirmButton = {
                Button(onClick = {
                    store.remove(server.id)
                    servers = store.list()
                    states.remove(server.id)
                    serverToDelete = null
                }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { serverToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun ServerCard(
    server: SavedServer,
    state: ServerState?,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            // Label + host:port + delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = server.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${server.host}:${server.port}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.action_delete)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val accent = MaterialTheme.colorScheme.primary
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            when {
                state == null -> Text(
                    text = stringResource(R.string.status_pinging),
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted
                )
                state.online -> Text(
                    text = stringResource(
                        R.string.status_online,
                        state.players ?: 0,
                        state.max ?: 0,
                        state.pingMs
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = accent
                )
                else -> Text(
                    text = stringResource(R.string.status_offline, state.error ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted
                )
            }

            if (state?.online == true && state.motd.isNotBlank()) {
                Text(
                    text = state.motd,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun AddServerDialog(
    onDismiss: () -> Unit,
    onAdd: (label: String, host: String, port: Int) -> Unit
) {
    val defaultPort = stringResource(R.string.default_port)
    var labelText by remember { mutableStateOf("") }
    var hostText by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf(defaultPort) }

    val hostValid = hostText.isNotBlank()
    val port = portText.toIntOrNull()
    val portValid = port != null && port in 1..65535
    val canAdd = hostValid && portValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_add_server)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = labelText,
                    onValueChange = { labelText = it },
                    label = { Text(stringResource(R.string.field_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hostText,
                    onValueChange = { hostText = it },
                    label = { Text(stringResource(R.string.field_host)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it },
                    label = { Text(stringResource(R.string.field_port)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = canAdd,
                onClick = {
                    val validatedPort = port
                    if (canAdd && validatedPort != null) {
                        onAdd(labelText.trim(), hostText.trim(), validatedPort)
                    }
                }
            ) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
