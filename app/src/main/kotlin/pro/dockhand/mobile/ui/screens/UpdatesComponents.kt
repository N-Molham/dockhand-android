package pro.dockhand.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pro.dockhand.mobile.api.ContainerBatchUpdateEvent
import pro.dockhand.mobile.api.ContainerBatchUpdateResult

@Composable
internal fun ContainerUpdateProgressBlock(store: ContainerUpdatesStore) {
    if (!store.isUpdatingContainers) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CircularProgressIndicator(Modifier.size(18.dp))
        UpdateBodyText(store.batchMessage ?: "Updating containers")
    }
    if (store.usedLegacyFallback) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        UpdateSecondaryText(
            "This server does not support streamed update progress. The legacy batch endpoint is running without detailed stages."
        )
    } else if (store.batchTotal > 0) {
        LinearProgressIndicator(
            progress = { store.batchProgress },
            modifier = Modifier.fillMaxWidth()
        )
        UpdateSecondaryText("${store.batchCompleted} of ${store.batchTotal} containers processed")
    } else {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    store.lastServerOutputLine?.let { line ->
        Text(
            text = line,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
    store.batchEvents.forEach { event -> ContainerUpdateStageRow(event) }
}

@Composable
internal fun ContainerUpdateStatusBlock(store: ContainerUpdatesStore) {
    if (store.isUpdatingContainers) return

    if (store.usedLegacyFallback) {
        UpdateSecondaryText(
            "This server does not support streamed update progress. The legacy batch endpoint ran without detailed stages."
        )
    }
    if (store.updateUnconfirmed) {
        Text(
            text = "Update progress could not be confirmed. Refresh the update list before trying again.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    } else {
        store.error?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
    store.operationMessage?.let { message -> UpdateSecondaryText(message) }
    ContainerUpdateResultsList(store.updateResults)
}

@Composable
internal fun ContainerUpdateResultsList(results: List<ContainerBatchUpdateResult>) {
    if (results.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        results.forEach { result ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (result.success) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = if (result.success) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = result.containerName,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!result.success) {
                    Text(
                        text = result.error ?: "Update failed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ContainerUpdateStageRow(event: ContainerBatchUpdateEvent) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (event.terminal) {
            Icon(
                imageVector = if (event.success) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (event.success) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
                modifier = Modifier.size(14.dp)
            )
        } else {
            CircularProgressIndicator(Modifier.size(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = event.containerName,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            event.error?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = containerUpdateStageLabel(event.stage),
            style = MaterialTheme.typography.bodySmall,
            color = if (event.terminal && !event.success) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

internal fun containerUpdateStageLabel(stage: String): String = when (stage) {
    "pulling" -> "Pulling image…"
    "scanning" -> "Scanning image…"
    "stopping" -> "Stopping container…"
    "removing" -> "Removing old container…"
    "creating" -> "Recreating container…"
    "starting" -> "Starting container…"
    "done" -> "Updated"
    "failed" -> "Failed"
    "blocked" -> "Blocked"
    "skipped" -> "Skipped"
    else -> stage.replace('_', ' ').replaceFirstChar { it.titlecase() }
}

@Composable
private fun UpdateBodyText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun UpdateSecondaryText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis
    )
}
