package pro.dockhand.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
    val focusRequester = remember { FocusRequester() }
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    BackHandler(enabled = showSettings) {
        showSettings = false
    }
    BackHandler(enabled = !showSettings && selectedTab != AppTab.DASHBOARD) {
        selectedTab = AppTab.DASHBOARD
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val escape = event.key == Key.Escape
                val ctrl = event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed
                when (KeyboardShortcuts.actionFor(event.key, ctrl, escape)) {
                    ShortcutAction.DASHBOARD -> {
                        showSettings = false
                        selectedTab = AppTab.DASHBOARD
                        true
                    }
                    ShortcutAction.CONTAINERS -> {
                        showSettings = false
                        selectedTab = AppTab.CONTAINERS
                        true
                    }
                    ShortcutAction.STACKS -> {
                        showSettings = false
                        selectedTab = AppTab.STACKS
                        true
                    }
                    ShortcutAction.IMAGES -> {
                        showSettings = false
                        selectedTab = AppTab.IMAGES
                        true
                    }
                    ShortcutAction.REFRESH -> {
                        viewModel.refreshCurrentScreen()
                        viewModel.requestDashboardRefresh()
                        true
                    }
                    ShortcutAction.SETTINGS -> {
                        showSettings = true
                        true
                    }
                    ShortcutAction.CLOSE_OVERLAY -> when {
                        showSettings -> {
                            showSettings = false
                            true
                        }
                        backDispatcher?.hasEnabledCallbacks() == true -> {
                            backDispatcher.onBackPressed()
                            true
                        }
                        else -> false
                    }
                    null -> false
                }
            }
    ) {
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
                    val baseContentModifier = if (layoutMode == AppLayoutMode.LARGE) {
                        Modifier
                            .widthIn(max = AppLayoutMode.CONTENT_MAX_WIDTH)
                            .fillMaxSize()
                    } else {
                        Modifier.fillMaxSize()
                    }
                    val needsBottomInset =
                        !imeVisible && !(layoutMode == AppLayoutMode.COMPACT && showNavigation)
                    val contentModifier = if (needsBottomInset) {
                        baseContentModifier.navigationBarsPadding()
                    } else {
                        baseContentModifier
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
