package pro.dockhand.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import pro.dockhand.mobile.app.AppViewModel
import pro.dockhand.mobile.ui.screens.ContainersScreen
import pro.dockhand.mobile.ui.screens.DashboardScreen
import pro.dockhand.mobile.ui.screens.ImagesScreen
import pro.dockhand.mobile.ui.screens.SettingsScreen
import pro.dockhand.mobile.ui.screens.StacksScreen

private enum class AppTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Rounded.Home),
    CONTAINERS("Containers", Icons.AutoMirrored.Rounded.List),
    STACKS("Stacks", Icons.Rounded.Layers),
    IMAGES("Images", Icons.Rounded.Star)
}

@Composable
fun DockhandApp(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsState()
    var selectedTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showSettings by remember { mutableStateOf(false) }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    BackHandler(enabled = showSettings) {
        showSettings = false
    }
    BackHandler(enabled = !showSettings && selectedTab != AppTab.DASHBOARD) {
        selectedTab = AppTab.DASHBOARD
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val layoutMode = AppLayoutMode.forWidth(maxWidth)
        val headerMode = HeaderLayoutMode.forWidth(maxWidth)
        val showNavigation = !showSettings && !imeVisible

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                EnvironmentHeaderBar(
                    state = state,
                    layoutMode = headerMode,
                    onSelectProfile = { profileId ->
                        viewModel.selectServerProfileInScope(profileId, forceEnvironmentReset = true)
                    },
                    onSelectEnvironment = { environmentId ->
                        viewModel.selectEnvironmentInScope(environmentId)
                    },
                    onRefresh = {
                        viewModel.refreshCurrentScreen()
                        viewModel.requestDashboardRefresh()
                    },
                    onOpenSettings = { showSettings = true }
                )
            },
            bottomBar = {
                if (layoutMode == AppLayoutMode.COMPACT && showNavigation) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (layoutMode == AppLayoutMode.LARGE && showNavigation) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        AppTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                alwaysShowLabel = true
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = if (layoutMode == AppLayoutMode.LARGE) {
                        Modifier
                            .widthIn(max = AppLayoutMode.CONTENT_MAX_WIDTH)
                            .fillMaxSize()
                    } else {
                        Modifier.fillMaxSize()
                    }

                    if (showSettings) {
                        SettingsScreen(
                            viewModel = viewModel,
                            onClose = { showSettings = false },
                            modifier = contentModifier
                        )
                    } else {
                        when (selectedTab) {
                            AppTab.DASHBOARD -> DashboardScreen(viewModel, contentModifier)
                            AppTab.CONTAINERS -> ContainersScreen(viewModel, contentModifier)
                            AppTab.STACKS -> StacksScreen(viewModel, contentModifier)
                            AppTab.IMAGES -> ImagesScreen(viewModel, contentModifier)
                        }
                    }
                }
            }
        }
    }
}
