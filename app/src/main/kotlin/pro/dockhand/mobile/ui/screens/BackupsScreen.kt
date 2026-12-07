package pro.dockhand.mobile.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import pro.dockhand.mobile.api.BackupConfig
import pro.dockhand.mobile.api.BackupDestination
import pro.dockhand.mobile.api.BackupExecution
import pro.dockhand.mobile.api.BackupSnapshot
import pro.dockhand.mobile.app.AppViewModel
import pro.dockhand.mobile.ui.dockhandByteCount

private val HealthyGreen = Color(0xFF2E7D32)
private val WaitingAmber = Color(0xFFB26A00)

@Composable
fun BackupsScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsState()
    val store = remember { BackupsStore() }
    val coroutineScope = rememberCoroutineScope()
    val environment = state.environments.firstOrNull { it.id == state.selectedEnvironmentId }
        ?: state.environments.firstOrNull()
    var openConfigID by remember { mutableStateOf<Int?>(null) }
    var pendingRunID by remember { mutableStateOf<Int?>(null) }
    var reloadToken by remember { mutableIntStateOf(0) }

    val openConfig = openConfigID?.let { id -> store.configs.firstOrNull { it.id == id } }
    val pendingRun = pendingRunID?.let { id -> store.configs.firstOrNull { it.id == id } }

    LaunchedEffect(state.selectedProfileId, state.selectedEnvironmentId, reloadToken) {
        store.load(viewModel, environment?.id)
    }

    LaunchedEffect(openConfigID, state.selectedProfileId, state.selectedEnvironmentId) {
        val configID = openConfigID ?: return@LaunchedEffect
        store.loadDetail(configID, viewModel, environment?.id)
    }

    BackHandler {
        if (openConfigID != null) {
            openConfigID = null
            store.clearDetail()
        } else {
            onBack()
        }
    }

    if (openConfigID != null) {
        BackupsDetailContent(
            viewModel = viewModel,
            store = store,
            config = openConfig,
            environmentName = environment?.name,
            onBack = {
                openConfigID = null
                store.clearDetail()
            },
            onRun = { pendingRunID = it.id },
            onRetry = { reloadToken += 1 },
            modifier = modifier
        )
    } else {
        BackupsOverviewContent(
            store = store,
            environmentName = environment?.name,
            onBack = onBack,
            onOpenConfig = { openConfigID = it.id },
            onRetry = { reloadToken += 1 },
            modifier = modifier
        )
    }

    if (pendingRun != null) {
        AlertDialog(
            onDismissRequest = { pendingRunID = null },
            title = { Text("Run backup now?") },
            text = {
                Text(
                    if (pendingRun.stopBeforeBackup) {
                        "${pendingRun.targetName} will be stopped while the backup runs."
                    } else {
                        "Dockhand backs up ${pendingRun.targetName} to its configured destination."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val config = pendingRun
                        pendingRunID = null
                        coroutineScope.launch {
                            store.run(config, viewModel, environment?.id)
                        }
                    }
                ) {
                    Text("Run backup")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRunID = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun BackupsOverviewContent(
    store: BackupsStore,
    environmentName: String?,
    onBack: () -> Unit,
    onOpenConfig: (BackupConfig) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { BackupsHeader(title = "Backups", environmentName = environmentName, onBack = onBack) }

        store.error?.let { message ->
            item { BackupsMessageCard(message = message, isError = true, onRetry = onRetry) }
        }
        store.actionMessage?.let { message ->
            item { BackupsMessageCard(message = message, isError = false, onRetry = null) }
        }

        if (environmentName == null) {
            item {
                BackupsMessageCard(
                    message = "No environment selected. Choose an environment from the header.",
                    isError = false,
                    onRetry = null
                )
            }
        } else if (store.isAvailable == false) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Backups are not enabled on this Dockhand server.",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Set FEAT_BACKUPS_ENABLED=true on the Dockhand container to turn backups on.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onRetry) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Refresh")
                        }
                    }
                }
            }
        } else {
            if (store.destinations.isNotEmpty()) {
                item { BackupsDestinationsSummary(store.destinations) }
            }

            item {
                Text(
                    "Schedules",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (store.isLoading && store.configs.isEmpty()) {
                item { BackupsLoadingCard("Loading backup schedules") }
            } else if (store.configs.isEmpty()) {
                item {
                    BackupsMessageCard(
                        message = "No backup schedules in this environment. Create them in the Dockhand web UI.",
                        isError = false,
                        onRetry = null
                    )
                }
            } else {
                items(store.configs, key = { it.id }) { config ->
                    BackupConfigRow(
                        config = config,
                        destinationName = store.destination(config.destinationID)?.name,
                        onClick = { onOpenConfig(config) }
                    )
                }
            }

            item {
                Text(
                    "Creating configs, destinations and restores is done in the Dockhand web UI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BackupsDetailContent(
    viewModel: AppViewModel,
    store: BackupsStore,
    config: BackupConfig?,
    environmentName: String?,
    onBack: () -> Unit,
    onRun: (BackupConfig) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BackupsHeader(
                title = config?.targetName ?: "Backup",
                environmentName = environmentName,
                onBack = onBack
            )
        }

        store.error?.let { message ->
            item { BackupsMessageCard(message = message, isError = true, onRetry = onRetry) }
        }
        store.actionMessage?.let { message ->
            item { BackupsMessageCard(message = message, isError = false, onRetry = null) }
        }

        if (config != null) {
            item {
                BackupRunCard(
                    config = config,
                    isRunning = store.runningConfigID == config.id,
                    anotherRunIsActive = store.runningConfigID != null &&
                        store.runningConfigID != config.id,
                    runSteps = store.runSteps,
                    onRun = { onRun(config) },
                    onStop = {
                        coroutineScope.launch {
                            store.stop(config, viewModel, viewModel.selectedEnvironment?.id)
                        }
                    }
                )
            }

            item {
                BackupConfigurationCard(config = config, destinationName = store.destination(config.destinationID)?.name)
            }
        }

        item {
            Text(
                "Destinations",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (store.destinations.isEmpty()) {
            item {
                BackupsMessageCard(
                    message = "No destinations configured.",
                    isError = false,
                    onRetry = null
                )
            }
        } else {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth()) {
                        store.destinations.forEachIndexed { index, destination ->
                            if (index > 0) HorizontalDivider()
                            BackupDestinationRow(
                                destination = destination,
                                isTesting = store.testingDestinationID == destination.id,
                                canTest = store.testingDestinationID == null,
                                result = store.destinationResults[destination.id],
                                onTest = {
                                    coroutineScope.launch {
                                        store.testDestination(
                                            destination,
                                            viewModel,
                                            viewModel.selectedEnvironment?.id
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Recent runs",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        store.executionsError != null -> Text(
                            store.executionsError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        store.executions.isEmpty() && store.isLoadingExecutions -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Loading runs…", style = MaterialTheme.typography.bodySmall)
                        }
                        store.executions.isEmpty() -> Text(
                            "No runs yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> store.executions.forEachIndexed { index, execution ->
                            if (index > 0) HorizontalDivider()
                            BackupExecutionRow(execution)
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Snapshots",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        store.snapshotsError != null -> Text(
                            store.snapshotsError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        store.isLoadingSnapshots -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                "Loading snapshots…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        store.snapshots.isEmpty() -> Text(
                            "No snapshots",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> store.snapshots.forEachIndexed { index, snapshot ->
                            if (index > 0) HorizontalDivider()
                            BackupSnapshotRow(snapshot)
                        }
                    }
                    Text(
                        "Restores are done from the Dockhand web UI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text(
                "Creating configs, destinations and restores is done in the Dockhand web UI.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BackupsHeader(
    title: String,
    environmentName: String?,
    onBack: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = environmentName?.let { "Environment: $it" } ?: "No environment selected",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BackupsMessageCard(message: String, isError: Boolean, onRetry: (() -> Unit)?) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Rounded.Error else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text("Retry")
                }
            }
        }
    }
}

@Composable
private fun BackupsLoadingCard(label: String) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun BackupsDestinationsSummary(destinations: List<BackupDestination>) {
    val unreachable = destinations.count { destination ->
        val status = destination.lastTestStatus?.lowercase().orEmpty()
        status.isNotEmpty() && status != "success"
    }
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.Storage, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Destinations", style = MaterialTheme.typography.titleSmall)
                Text(
                    if (unreachable > 0) {
                        "$unreachable unreachable · ${destinations.size} configured"
                    } else {
                        "${destinations.size} configured"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (unreachable > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BackupConfigRow(
    config: BackupConfig,
    destinationName: String?,
    onClick: () -> Unit
) {
    val state = BackupRunState.from(config.lastBackupStatus)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (config.type == "stack") Icons.Rounded.Layers else Icons.Rounded.Inventory2,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = config.targetName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!config.enabled) {
                    BackupPill("Paused", WaitingAmber)
                    Spacer(Modifier.width(6.dp))
                }
                BackupPill(state.title, state.color())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = backupScheduleSummary(config, destinationName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                backupDateText(config.lastBackupAt)?.let { date ->
                    Text("· $date", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun BackupPill(label: String, color: Color) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun BackupRunCard(
    config: BackupConfig,
    isRunning: Boolean,
    anotherRunIsActive: Boolean,
    runSteps: List<String>,
    onRun: () -> Unit,
    onStop: () -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Manual run", style = MaterialTheme.typography.titleMedium)
            if (isRunning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(
                        text = runSteps.lastOrNull() ?: "Running…",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (runSteps.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        runSteps.takeLast(4).forEach { step ->
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Button(
                    onClick = onStop,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Stop backup")
                }
            } else {
                Button(
                    onClick = onRun,
                    enabled = !anotherRunIsActive,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Run backup now")
                }
                Text(
                    if (config.stopBeforeBackup) {
                        "${config.targetName} is stopped while the backup runs."
                    } else {
                        "Runs in the background and reports progress here."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BackupConfigurationCard(config: BackupConfig, destinationName: String?) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Configuration", style = MaterialTheme.typography.titleMedium)
            BackupInfoRow("Type", if (config.type == "stack") "Stack" else "Container")
            BackupInfoRow("Destination", destinationName ?: "Unknown destination")
            BackupInfoRow("Schedule", config.schedule ?: "Manual only")
            BackupInfoRow("Status", if (config.enabled) "Active" else "Paused")
            BackupInfoRow("Stops during backup", if (config.stopBeforeBackup) "Yes" else "No")
            BackupInfoRow(
                "Volumes",
                if (config.allVolumes) "All volumes" else config.selectedVolumes.joinToString(", ")
            )
            BackupInfoRow("Retention", retentionSummary(config))
            if (config.tags.isNotEmpty()) {
                BackupInfoRow("Tags", config.tags.joinToString(", "))
            }
        }
    }
}

@Composable
private fun BackupInfoRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BackupDestinationRow(
    destination: BackupDestination,
    isTesting: Boolean,
    canTest: Boolean,
    result: DestinationTestResult?,
    onTest: () -> Unit
) {
    val healthy = when (destination.lastTestStatus?.lowercase()) {
        "success" -> true
        null, "" -> null
        else -> false
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.Storage,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(8.dp))
            Text(
                destination.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isTesting) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                TextButton(onClick = onTest, enabled = canTest) {
                    Text("Test")
                }
            }
        }
        Text(
            destination.repository,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = when (healthy) {
                    true -> "Reachable"
                    false -> "Unreachable"
                    null -> "Not tested"
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = when (healthy) {
                    true -> HealthyGreen
                    false -> MaterialTheme.colorScheme.error
                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            backupDateText(destination.lastTestAt)?.let { date ->
                Text(
                    "· $date",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (healthy == false && !destination.lastTestError.isNullOrEmpty()) {
            Text(
                destination.lastTestError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        result?.let {
            Text(
                it.message,
                style = MaterialTheme.typography.bodySmall,
                color = if (it.isError) MaterialTheme.colorScheme.error else HealthyGreen
            )
        }
    }
}

@Composable
private fun BackupExecutionRow(execution: BackupExecution) {
    val state = BackupRunState.from(execution.status)
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = state.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = state.color()
            )
            backupDateText(execution.startedAt)?.let { date ->
                Spacer(Modifier.width(6.dp))
                Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = if (execution.triggeredBy == "manual") "Manual" else "Scheduled",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!execution.errorMessage.isNullOrEmpty()) {
            Text(
                execution.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        val details = buildList {
            execution.durationMilliseconds?.let { add(durationText(it)) }
            execution.size?.let { add(it.dockhandByteCount) }
            execution.dataAdded?.let { add("${it.dockhandByteCount} added") }
            execution.snapshotShortID?.takeIf { it.isNotEmpty() }?.let { add(it) }
        }
        if (details.isNotEmpty()) {
            Text(
                details.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BackupSnapshotRow(snapshot: BackupSnapshot) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = snapshot.shortID,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f)
        )
        Column(horizontalAlignment = Alignment.End) {
            backupDateText(snapshot.time)?.let { date ->
                Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            snapshot.size?.takeIf { it > 0 }?.let { size ->
                Text(
                    size.dockhandByteCount,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun BackupRunState.color(): Color = when (this) {
    BackupRunState.SUCCESS -> HealthyGreen
    BackupRunState.WARNING, BackupRunState.SKIPPED -> WaitingAmber
    BackupRunState.FAILED -> Color(0xFFB3261E)
    BackupRunState.NEVER -> Color(0xFF6B6B6B)
}

private fun backupScheduleSummary(config: BackupConfig, destinationName: String?): String {
    val destination = destinationName ?: "Unknown destination"
    return config.schedule?.let { "$destination · $it" } ?: "$destination · Manual only"
}

private fun retentionSummary(config: BackupConfig): String {
    if (config.retention.isEmpty()) return "Keep all snapshots"
    return config.retention.joinToString(" · ") { rule ->
        when (rule.key) {
            "keepLast" -> "last ${rule.value}"
            "keepHourly" -> "${rule.value} hourly"
            "keepDaily" -> "${rule.value} daily"
            "keepWeekly" -> "${rule.value} weekly"
            "keepMonthly" -> "${rule.value} monthly"
            else -> "${rule.value} yearly"
        }
    }
}

private fun durationText(milliseconds: Int): String {
    if (milliseconds < 60_000) {
        return String.format(Locale.US, "%.1fs", milliseconds / 1000.0)
    }
    val totalSeconds = milliseconds / 1000
    return "${totalSeconds / 60}m ${totalSeconds % 60}s"
}

/** Dockhand writes ISO 8601 timestamps; older rows may use SQLite's `YYYY-MM-DD HH:MM:SS` in UTC. */
private fun backupDateText(raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    val instant = runCatching { Instant.parse(value) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
        ?: runCatching {
            LocalDateTime.parse(value.replace(' ', 'T')).toInstant(ZoneOffset.UTC)
        }.getOrNull()
        ?: return value
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date.from(instant))
}
