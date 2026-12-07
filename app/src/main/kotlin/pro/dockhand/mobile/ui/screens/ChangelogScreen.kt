package pro.dockhand.mobile.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import pro.dockhand.mobile.api.ChangelogAccess
import pro.dockhand.mobile.api.ChangelogChange
import pro.dockhand.mobile.api.ChangelogEntry
import pro.dockhand.mobile.api.DockhandChangelogSupport
import pro.dockhand.mobile.api.DockhandServiceError
import pro.dockhand.mobile.api.dockhandUserFacingMessage
import pro.dockhand.mobile.app.AppViewModel

private sealed interface ChangelogLoadState {
    data object Loading : ChangelogLoadState
    data class Loaded(val releases: List<ChangelogEntry>) : ChangelogLoadState
    data class Failed(val message: String) : ChangelogLoadState
    data object Unavailable : ChangelogLoadState
}

@Composable
fun ChangelogScreen(
    viewModel: AppViewModel,
    serverName: String,
    serverVersion: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialEntries: List<ChangelogEntry>? = null
) {
    val state by viewModel.state.collectAsState()
    val environmentId = state.environments.firstOrNull { it.id == state.selectedEnvironmentId }?.id
        ?: state.environments.firstOrNull()?.id
    var reloadToken by remember { mutableIntStateOf(0) }
    var loadState by remember(initialEntries, reloadToken) {
        mutableStateOf<ChangelogLoadState>(
            if (initialEntries != null && reloadToken == 0) {
                ChangelogLoadState.Loaded(initialEntries)
            } else {
                ChangelogLoadState.Loading
            }
        )
    }

    LaunchedEffect(environmentId, serverVersion, reloadToken) {
        if (initialEntries != null && reloadToken == 0) return@LaunchedEffect
        if (environmentId == null) {
            loadState = ChangelogLoadState.Failed("No environment selected.")
            return@LaunchedEffect
        }
        if (DockhandChangelogSupport.access(serverVersion) == ChangelogAccess.UNSUPPORTED) {
            loadState = ChangelogLoadState.Unavailable
            return@LaunchedEffect
        }
        val service = viewModel.service()
        if (service == null) {
            loadState = ChangelogLoadState.Failed("No server configured.")
            return@LaunchedEffect
        }
        loadState = ChangelogLoadState.Loading
        loadState = try {
            ChangelogLoadState.Loaded(service.fetchChangelog(environmentId))
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            if (error is DockhandServiceError.UnexpectedStatus && error.code == 404) {
                ChangelogLoadState.Unavailable
            } else {
                ChangelogLoadState.Failed(error.dockhandUserFacingMessage)
            }
        }
    }

    BackHandler(onBack = onBack)

    val effectiveVersion = DockhandChangelogSupport.installedVersion(
        serverVersion,
        (loadState as? ChangelogLoadState.Loaded)?.releases
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                    text = "Dockhand changelog",
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = serverName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ChangelogInfoRow("Server", serverName)
                ChangelogInfoRow("Installed version", effectiveVersion ?: "Unavailable")
                Text(
                    text = "Release history provided by this Dockhand server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when (val current = loadState) {
            ChangelogLoadState.Loading -> Card(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(22.dp))
                    Text("Loading release notes", style = MaterialTheme.typography.bodyMedium)
                }
            }

            is ChangelogLoadState.Failed -> ChangelogMessageCard(
                title = "Could not load changelog",
                message = current.message,
                onRetry = { reloadToken += 1 }
            )

            ChangelogLoadState.Unavailable -> ChangelogMessageCard(
                title = "Changelog unavailable",
                message = "This server does not provide a changelog.",
                onRetry = null
            )

            is ChangelogLoadState.Loaded -> {
                if (current.releases.isEmpty()) {
                    ChangelogMessageCard(
                        title = "No release notes",
                        message = "This server returned no release notes.",
                        onRetry = null
                    )
                } else {
                    current.releases.forEach { release ->
                        ChangelogReleaseCard(release, effectiveVersion)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangelogInfoRow(label: String, value: String) {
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
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChangelogReleaseCard(release: ChangelogEntry, serverVersion: String?) {
    val isInstalled = serverVersion != null && normalizedVersion(release.version) == normalizedVersion(serverVersion)
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = release.version,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (isInstalled) {
                    Text(
                        text = "Installed",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                }
                release.date?.takeIf { it.isNotBlank() }?.let { date ->
                    Text(
                        text = date,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (release.changes.isEmpty()) {
                Text(
                    text = "No changes listed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                release.changes.forEachIndexed { index, change ->
                    if (index > 0) HorizontalDivider()
                    ChangelogChangeRow(change)
                }
            }
        }
    }
}

@Composable
private fun ChangelogChangeRow(change: ChangelogChange) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = changeIcon(change.type),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = change.text,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun ChangelogMessageCard(title: String, message: String, onRetry: (() -> Unit)?) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (onRetry != null) {
                Button(onClick = onRetry) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry")
                }
            }
        }
    }
}

private fun changeIcon(type: String?): ImageVector = when (type?.lowercase()) {
    "feature" -> Icons.Default.CheckCircle
    "fix" -> Icons.Default.Build
    else -> Icons.Default.Info
}

private fun normalizedVersion(version: String): String =
    version.trim().trimStart('v', 'V')
