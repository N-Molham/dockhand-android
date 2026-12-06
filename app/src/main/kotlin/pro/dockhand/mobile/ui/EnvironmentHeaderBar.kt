package pro.dockhand.mobile.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pro.dockhand.mobile.app.AppUiState
import pro.dockhand.mobile.api.Environment
import pro.dockhand.mobile.data.ServerProfile

@Composable
fun EnvironmentHeaderBar(
    state: AppUiState,
    onSelectProfile: (String) -> Unit,
    onSelectEnvironment: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var environmentMenuExpanded by remember { mutableStateOf(false) }
    var profileMenuExpanded by remember { mutableStateOf(false) }

    val profile = state.serverProfiles.firstOrNull { it.id == state.selectedProfileId }
        ?: state.serverProfiles.firstOrNull()
    val environment = state.environments.firstOrNull { it.id == state.selectedEnvironmentId }
        ?: state.environments.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ServerSelector(
                    profile = profile,
                    profiles = state.serverProfiles,
                    expanded = profileMenuExpanded,
                    onExpandedChange = { profileMenuExpanded = it },
                    onSelect = onSelectProfile
                )
                Text(
                    text = "›",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                EnvironmentSelector(
                    environment = environment,
                    environments = state.environments,
                    expanded = environmentMenuExpanded,
                    onExpandedChange = { environmentMenuExpanded = it },
                    onSelect = onSelectEnvironment
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings")
            }
        }
        state.environmentError?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun ServerSelector(
    profile: ServerProfile?,
    profiles: List<ServerProfile>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onExpandedChange(true) }) {
            Text(
                text = profile?.name ?: "No server",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            profiles.forEach { item ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = item.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = if (item.id == profile?.id) {
                        {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Active server",
                                tint = Color(0xFF2E7D32)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        onSelect(item.id)
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}

@Composable
private fun EnvironmentSelector(
    environment: Environment?,
    environments: List<Environment>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (Int) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onExpandedChange(true) }) {
            Text(
                text = environment?.name ?: "No environment",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            environments.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.name) },
                    trailingIcon = if (item.id == environment?.id) {
                        {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Active environment",
                                tint = Color(0xFF2E7D32)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        onSelect(item.id)
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}
