package pro.dockhand.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pro.dockhand.mobile.api.PendingContainerUpdate
import pro.dockhand.mobile.app.AppViewModel

@Composable
fun AvailableUpdatesScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appState by viewModel.state.collectAsState()
    val environment = appState.environments.firstOrNull { it.id == appState.selectedEnvironmentId }
        ?: appState.environments.firstOrNull()
    val environmentId = environment?.id
    val store = remember { ContainerUpdatesStore() }
    val coroutineScope = rememberCoroutineScope()
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingConfirmation by remember { mutableStateOf<List<PendingContainerUpdate>>(emptyList()) }

    LaunchedEffect(appState.selectedProfileId, environmentId, appState.dashboardRefreshRevision) {
        store.load(viewModel, environmentId)
    }

    LaunchedEffect(store.pendingUpdates) {
        val available = store.pendingUpdates.map { it.containerID }.toSet()
        selectedIds = selectedIds.intersect(available)
    }

    val busy = store.isCheckingUpdates || store.isUpdatingContainers
    val selectedUpdates = store.pendingUpdates.filter { it.containerID in selectedIds }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text("Available Updates", style = MaterialTheme.typography.titleLarge)
                SecondaryUpdateText(environment?.name ?: "No environment selected")
            }
            IconButton(
                onClick = { coroutineScope.launch { store.load(viewModel, environmentId) } },
                enabled = !busy
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh pending updates")
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Update activity", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            coroutineScope.launch { store.checkForUpdates(viewModel, environmentId) }
                        },
                        enabled = !busy
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Check for updates")
                    }
                    OutlinedButton(
                        onClick = { pendingConfirmation = store.pendingUpdates },
                        enabled = !busy && store.pendingUpdates.isNotEmpty()
                    ) {
                        Text("Update all")
                    }
                }
                if (store.isCheckingUpdates) {
                    val progress = store.updateCheckProgress
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    val checked = store.updateCheckChecked
                    val total = store.updateCheckTotal
                    Text(
                        text = if (checked != null && total != null) {
                            "$checked / $total containers checked"
                        } else {
                            "Checking for updates…"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ContainerUpdateProgressBlock(store)
                ContainerUpdateStatusBlock(store)
                if (store.pendingUpdates.isEmpty() && !store.isCheckingUpdates && !store.isLoadingUpdates) {
                    SecondaryUpdateText(
                        if (store.hasCompletedCheck) {
                            "No updates found in the last check"
                        } else {
                            "Pending updates not loaded yet. Use Check for updates."
                        }
                    )
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Pending updates", style = MaterialTheme.typography.titleMedium)
                        SecondaryUpdateText(
                            if (store.pendingUpdates.isEmpty()) {
                                "Nothing to select"
                            } else {
                                "${store.pendingUpdates.size} pending · ${selectedIds.size} selected"
                            }
                        )
                    }
                    TextButton(
                        onClick = {
                            selectedIds = if (selectedIds.size == store.pendingUpdates.size) {
                                emptySet()
                            } else {
                                store.pendingUpdates.map { it.containerID }.toSet()
                            }
                        },
                        enabled = !busy && store.pendingUpdates.isNotEmpty()
                    ) {
                        Text(if (selectedIds.size == store.pendingUpdates.size) "Clear" else "Select all")
                    }
                }
                Button(
                    onClick = { pendingConfirmation = selectedUpdates },
                    enabled = !busy && selectedUpdates.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Update selected (${selectedUpdates.size})")
                }
                if (store.isLoadingUpdates && store.pendingUpdates.isEmpty()) {
                    SecondaryUpdateText("Loading pending updates…")
                }
                store.pendingUpdates.forEach { update ->
                    val stage = store.batchEvents.firstOrNull { it.containerId == update.containerID }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = update.containerID in selectedIds,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) {
                                    selectedIds + update.containerID
                                } else {
                                    selectedIds - update.containerID
                                }
                            },
                            enabled = !busy
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = update.containerName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = update.currentImage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (store.isUpdatingContainers) {
                                SecondaryUpdateText(
                                    stage?.let { containerUpdateStageLabel(it.stage) } ?: "Updating…"
                                )
                            }
                        }
                        if (update.containerID in selectedIds) {
                            TextButton(
                                onClick = { pendingConfirmation = listOf(update) },
                                enabled = !busy
                            ) {
                                Text("Update")
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    if (pendingConfirmation.isNotEmpty()) {
        val count = pendingConfirmation.size
        AlertDialog(
            onDismissRequest = { pendingConfirmation = emptyList() },
            title = { Text("Update containers?") },
            text = {
                Text("Dockhand will pull the latest images and recreate the selected containers while preserving their configuration.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = pendingConfirmation
                        pendingConfirmation = emptyList()
                        coroutineScope.launch {
                            store.updateContainers(selected, viewModel, environmentId)
                        }
                    }
                ) {
                    Text("Update $count containers")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmation = emptyList() }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SecondaryUpdateText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}
