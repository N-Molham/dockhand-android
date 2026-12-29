package pro.dockhand.mobile.screenshots

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pro.dockhand.mobile.api.ChangelogEntry
import pro.dockhand.mobile.api.Container
import pro.dockhand.mobile.api.ContainerActivitySnapshot
import pro.dockhand.mobile.api.ContainerBatchUpdateJobSnapshot
import pro.dockhand.mobile.api.ContainerBatchUpdateResponse
import pro.dockhand.mobile.api.ContainerBatchUpdateStartResult
import pro.dockhand.mobile.api.ContainerEventSnapshot
import pro.dockhand.mobile.api.ContainerInspect
import pro.dockhand.mobile.api.ContainerLogEvent
import pro.dockhand.mobile.api.ContainerLogsDocument
import pro.dockhand.mobile.api.ContainerPort
import pro.dockhand.mobile.api.ContainerShellDetectionResult
import pro.dockhand.mobile.api.ContainerUpdateCheckJobSnapshot
import pro.dockhand.mobile.api.ContainerUpdateCheckOperation
import pro.dockhand.mobile.api.DashboardEnvironmentSnapshot
import pro.dockhand.mobile.api.DashboardHostSnapshot
import pro.dockhand.mobile.api.DockhandApi
import pro.dockhand.mobile.api.Environment
import pro.dockhand.mobile.api.ImagePullJobSnapshot
import pro.dockhand.mobile.api.ImagePullStartResult
import pro.dockhand.mobile.api.ImageScanDocument
import pro.dockhand.mobile.api.ImageSummary
import pro.dockhand.mobile.api.NetworkInfo
import pro.dockhand.mobile.api.NetworkSnapshot
import pro.dockhand.mobile.api.PendingContainerUpdate
import pro.dockhand.mobile.api.StackAction
import pro.dockhand.mobile.api.StackComposeDocument
import pro.dockhand.mobile.api.StackContainerDetail
import pro.dockhand.mobile.api.StackDeployOptions
import pro.dockhand.mobile.api.StackNetwork
import pro.dockhand.mobile.api.StackPort
import pro.dockhand.mobile.api.StackRedeployJobSnapshot
import pro.dockhand.mobile.api.StackRedeployStartResult
import pro.dockhand.mobile.api.StackSummary
import pro.dockhand.mobile.api.VolumeSnapshot
import pro.dockhand.mobile.app.AppViewModel
import pro.dockhand.mobile.data.PreferencesRepository
import pro.dockhand.mobile.data.SecureStore
import pro.dockhand.mobile.data.ServerProfile
import pro.dockhand.mobile.ui.DockhandApp
import pro.dockhand.mobile.ui.theme.DockhandTheme
import okhttp3.Request

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val outputDir = File("../docs/screenshots").also { it.mkdirs() }

    @Test
    fun captureCoreScreens() {
        val viewModel = AppViewModel(
            preferences = ScreenshotPreferences(),
            secureStore = ScreenshotSecureStore(),
            scope = CoroutineScope(Dispatchers.Unconfined),
            serviceFactory = { ScreenshotApi() }
        )

        composeRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalRippleConfiguration provides null) {
                DockhandTheme {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        DockhandApp(viewModel)
                    }
                }
            }
        }

        capture("01-dashboard")

        composeRule.onNodeWithContentDescription("Containers", useUnmergedTree = true).performClick()
        capture("02-containers")

        composeRule.onNodeWithContentDescription("Stacks", useUnmergedTree = true).performClick()
        capture("03-stacks")

        composeRule.onNodeWithContentDescription("Images", useUnmergedTree = true).performClick()
        capture("04-images")
    }

    private fun capture(name: String) {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        File(outputDir, "$name.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}

private class ScreenshotPreferences : PreferencesRepository {
    private val profiles = MutableStateFlow(
        listOf(ServerProfile(id = "profile-1", name = "Home", baseUrl = "http://192.0.2.10:3230"))
    )
    private val selected = MutableStateFlow<String?>("profile-1")
    private val autoRefresh = MutableStateFlow(false)

    override val serverProfiles: Flow<List<ServerProfile>> = profiles
    override val selectedProfileId: Flow<String?> = selected
    override val dashboardAutoRefresh: Flow<Boolean> = autoRefresh
    override val showServerPickerInHeader: Flow<Boolean> = MutableStateFlow(true)
    override val useDynamicColor: Flow<Boolean> = MutableStateFlow(false)
    override suspend fun loadProfiles(): List<ServerProfile> = profiles.value
    override suspend fun saveProfiles(profiles: List<ServerProfile>) {
        this.profiles.value = profiles
    }
    override suspend fun loadSelectedProfileId(): String? = selected.value
    override suspend fun setSelectedProfileId(profileId: String?) {
        selected.value = profileId
    }
    override suspend fun loadSelectedEnvironmentId(profileId: String): Int? = 1
    override suspend fun setSelectedEnvironmentId(profileId: String, environmentId: Int?) = Unit
    override suspend fun removeSelectedEnvironmentId(profileId: String) = Unit
    override suspend fun loadDashboardSnapshot(profileId: String, environmentId: Int): String? = null
    override suspend fun saveDashboardSnapshot(profileId: String, environmentId: Int, json: String) = Unit
    override suspend fun loadDashboardHostSnapshot(profileId: String, environmentId: Int): String? = null
    override suspend fun saveDashboardHostSnapshot(profileId: String, environmentId: Int, json: String) = Unit
    override suspend fun loadDashboardSnapshotUpdatedAt(profileId: String, environmentId: Int): Long? = null
    override suspend fun saveDashboardSnapshotUpdatedAt(profileId: String, environmentId: Int, epochMillis: Long) = Unit
    override suspend fun removeDashboardSnapshots(profileId: String) = Unit
    override suspend fun loadDashboardAutoRefresh(): Boolean = autoRefresh.value
    override suspend fun setDashboardAutoRefresh(enabled: Boolean) {
        autoRefresh.value = enabled
    }
    override suspend fun loadShowServerPickerInHeader(): Boolean = true
    override suspend fun setShowServerPickerInHeader(enabled: Boolean) = Unit
    override suspend fun loadUseDynamicColor(): Boolean = false
    override suspend fun setUseDynamicColor(enabled: Boolean) = Unit
    override suspend fun loadShellPreference(key: String): String? = null
    override suspend fun setShellPreference(key: String, value: String) = Unit
    override suspend fun loadCustomShellUsers(): List<String> = emptyList()
    override suspend fun saveCustomShellUsers(users: List<String>) = Unit
}

private class ScreenshotSecureStore : SecureStore {
    override suspend fun readToken(profileId: String): String = ""
    override suspend fun writeToken(profileId: String, token: String) = Unit
    override suspend fun readCustomHeaders(profileId: String): Map<String, String> = emptyMap()
    override suspend fun writeCustomHeaders(profileId: String, headers: Map<String, String>) = Unit
    override suspend fun deleteProfileSecrets(profileId: String) = Unit
}

private class ScreenshotApi : DockhandApi {

    private val environments = listOf(
        Environment(
            id = 1,
            name = "TrueNAS",
            port = 2375,
            protocolName = "tcp",
            icon = "server",
            collectActivity = false,
            collectMetrics = true,
            highlightChanges = false,
            connectionType = "socket",
            socketPath = "/var/run/docker.sock",
            publicIp = "192.0.2.10",
            createdAt = "2026-07-05T00:00:00Z"
        )
    )

    override suspend fun fetchHealthStatus(): String = "ok"
    override suspend fun fetchEnvironments(): List<Environment> = environments

    override suspend fun fetchDashboardStats(environmentID: Int) = DashboardEnvironmentSnapshot(
        id = 1,
        name = "TrueNAS",
        port = 2375,
        icon = "server",
        socketPath = "/var/run/docker.sock",
        collectMetrics = true,
        connectionType = "socket",
        online = true,
        containers = DashboardEnvironmentSnapshot.Containers(
            total = 12, running = 9, stopped = 3, paused = 0, restarting = 0, unhealthy = 1, pendingUpdates = 2
        ),
        images = DashboardEnvironmentSnapshot.Images(total = 26, totalSize = 18_400_000_000),
        volumes = DashboardEnvironmentSnapshot.Volumes(total = 14, totalSize = 220_000_000_000),
        containersSize = 42_000_000_000,
        buildCacheSize = 3_200_000_000,
        networks = DashboardEnvironmentSnapshot.Networks(total = 6),
        stacks = DashboardEnvironmentSnapshot.Stacks(total = 5, running = 4, partial = 1, stopped = 0),
        metrics = DashboardEnvironmentSnapshot.Metrics(
            cpuPercent = 18.4,
            memoryPercent = 41.2,
            memoryUsed = 13_200_000_000,
            memoryTotal = 32_000_000_000
        ),
        events = DashboardEnvironmentSnapshot.Events(total = 184, today = 9)
    )

    override suspend fun fetchDashboardHost(environmentID: Int) = DashboardHostSnapshot(
        dockhand = DashboardHostSnapshot.Dockhand(version = "1.0.50", database = "sqlite"),
        docker = DashboardHostSnapshot.Docker(
            version = "27.1.0",
            apiVersion = "1.46",
            os = "linux",
            arch = "x86_64",
            kernelVersion = "6.6.32",
            serverVersion = "27.1.0",
            connectionType = "socket",
            socketPath = "/var/run/docker.sock"
        ),
        host = DashboardHostSnapshot.Host(
            name = "truenas",
            cpus = 8,
            memory = 32_000_000_000,
            storageDriver = "zfs"
        )
    )

    override suspend fun fetchServerVersion(environmentID: Int): String = "1.0.50"
    override suspend fun fetchChangelog(environmentID: Int): List<ChangelogEntry> = emptyList()
    override suspend fun fetchPendingContainerUpdates(environmentID: Int) = listOf(
        PendingContainerUpdate(
            containerID = "c1",
            containerName = "immich-server",
            currentImage = "ghcr.io/immich-app/immich-server:v1.118.0",
            checkedAt = "2026-12-07T00:00:00Z"
        ),
        PendingContainerUpdate(
            containerID = "c2",
            containerName = "immich-machine-learning",
            currentImage = "ghcr.io/immich-app/immich-machine-learning:v1.118.0",
            checkedAt = "2026-12-07T00:00:00Z"
        )
    )
    override suspend fun startContainerUpdateCheck(environmentID: Int) =
        ContainerUpdateCheckOperation.Completed(pro.dockhand.mobile.api.ContainerUpdateCheckResult(12, 2))
    override suspend fun fetchContainerUpdateCheckJob(id: String) =
        ContainerUpdateCheckJobSnapshot(status = "done")
    override suspend fun updateContainers(ids: List<String>, environmentID: Int) =
        ContainerBatchUpdateResponse(success = true)
    override suspend fun startContainerBatchUpdateStream(ids: List<String>, environmentID: Int) =
        ContainerBatchUpdateStartResult.Unsupported
    override suspend fun fetchContainerBatchUpdateJob(id: String) =
        ContainerBatchUpdateJobSnapshot(status = "done")
    override suspend fun fetchBackupConfigs(environmentID: Int) = null
    override suspend fun fetchBackupDestinations(environmentID: Int) = emptyList<pro.dockhand.mobile.api.BackupDestination>()
    override suspend fun testBackupDestination(id: Int, environmentID: Int): String? = null
    override suspend fun fetchBackupExecutions(configID: Int, environmentID: Int) = emptyList<pro.dockhand.mobile.api.BackupExecution>()
    override suspend fun fetchBackupSnapshots(configID: Int) = emptyList<pro.dockhand.mobile.api.BackupSnapshot>()
    override suspend fun startBackupRun(configID: Int): String = "job"
    override suspend fun fetchBackupRunJob(id: String) = pro.dockhand.mobile.api.BackupRunJob(status = "done")
    override suspend fun stopBackupRun(configID: Int, environmentID: Int) = Unit

    override suspend fun fetchContainers(environmentID: Int): List<Container> = listOf(
        container("c1", "immich-server", "ghcr.io/immich-app/immich-server:v1.117.0", "running", "Up 2 days", 2283, healthy = true),
        container("c2", "immich-machine-learning", "ghcr.io/immich-app/immich-machine-learning:v1.117.0", "running", "Up 2 days", 3003),
        container("c3", "jellyfin", "lscr.io/linuxserver/jellyfin:latest", "running", "Up 5 days", 8096),
        container("c4", "traefik", "traefik:v3.1", "running", "Up 12 days", 8080),
        container("c5", "postgres-immich", "pgvecto-rs:pg16-v0.3.0", "running", "Up 12 days", 5432),
        container("c6", "dozzle", "amir20/dozzle:latest", "exited", "Exited (0) 3 hours ago", 8081),
        container("c7", "scrutiny", "ghcr.io/analogj/scrutiny:nightly", "running", "Up 12 days", 8082, healthy = false)
    )

    private fun container(
        id: String,
        name: String,
        image: String,
        state: String,
        status: String,
        port: Int,
        healthy: Boolean? = null,
        health: String? = null
    ) = Container(
        id = id,
        name = name,
        image = image,
        state = state,
        status = status,
        created = 1_760_000_000L,
        health = health ?: if (healthy == true) "healthy" else null,
        ports = listOf(ContainerPort(ip = "0.0.0.0", privatePort = port, publicPort = port, type = "tcp")),
        networks = mapOf("proxy" to NetworkInfo(ipAddress = "172.16.8.12")),
        labels = mapOf("traefik.enable" to "true")
    )

    override suspend fun fetchStacks(environmentID: Int): List<StackSummary> = listOf(
        stack("immich", "running", listOf("immich-server", "immich-machine-learning", "postgres-immich", "redis")),
        stack("jellyfin", "running", listOf("jellyfin")),
        stack("traefik", "running", listOf("traefik")),
        stack("scrutiny", "partial", listOf("scrutiny", "influxdb")),
        stack("dozzle", "stopped", listOf("dozzle"))
    )

    private fun stack(name: String, status: String, containers: List<String>) = StackSummary(
        name = name,
        containers = containers,
        containerDetails = containers.mapIndexed { index, container ->
            StackContainerDetail(
                id = "$name-$index",
                name = container,
                service = container,
                state = if (status == "stopped") "exited" else "running",
                status = if (status == "stopped") "Exited (0)" else "Up 2 days",
                image = "image/$container:latest",
                ports = listOf(StackPort(publicPort = 8080 + index, privatePort = 80, type = "tcp", display = "8080:80")),
                networks = listOf(StackNetwork(name = "proxy", ipAddress = "172.16.8.1$index")),
                labels = emptyMap()
            )
        },
        status = if (status == "partial") "running" else status,
        sourceType = "compose"
    )

    override suspend fun fetchImages(environmentID: Int): List<ImageSummary> = listOf(
        image("sha256:aaa111", "ghcr.io/immich-app/immich-server:v1.118.0", 2_400_000_000, 2),
        image("sha256:bbb222", "ghcr.io/immich-app/immich-machine-learning:v1.118.0", 1_800_000_000, 1),
        image("sha256:ccc333", "lscr.io/linuxserver/jellyfin:latest", 1_200_000_000, 1),
        image("sha256:ddd444", "traefik:v3.1", 180_000_000, 1),
        image("sha256:eee555", "pgvecto-rs:pg16-v0.3.0", 640_000_000, 1),
        image("sha256:fff666", "amir20/dozzle:latest", 90_000_000, 0)
    )

    private fun image(id: String, tag: String, size: Long, containers: Int) = ImageSummary(
        id = id,
        repoTags = listOf(tag),
        size = size,
        virtualSize = size,
        created = 1_760_000_000L,
        containers = containers
    )

    override suspend fun fetchVolumes(environmentID: Int) = listOf(
        VolumeSnapshot(name = "immich-uploads", driver = "local", scope = "local")
    )
    override suspend fun fetchNetworks(environmentID: Int) = listOf(
        NetworkSnapshot(id = "n1", name = "proxy", driver = "bridge", scope = "local")
    )
    override suspend fun fetchContainerActivity(environmentID: Int, limit: Int) = ContainerActivitySnapshot(
        events = listOf(
            ContainerEventSnapshot(id = 1, containerID = "c1", containerName = "immich-server", action = "restart", timestamp = "2026-12-07T01:00:00Z")
        ),
        total = 1
    )
    override suspend fun clearPendingContainerUpdate(containerID: String, environmentID: Int) = Unit
    override suspend fun fetchStackEditorDocument(name: String, environmentID: Int) = pro.dockhand.mobile.api.StackEditorDocument(composeContent = "", envContent = "")
    override suspend fun fetchContainerLogs(containerID: String, environmentID: Int, tail: Int) = ContainerLogsDocument("")
    override suspend fun fetchContainerShells(containerID: String, environmentID: Int) =
        ContainerShellDetectionResult(listOf("/bin/sh"), "/bin/sh")
    override fun streamContainerLogs(containerID: String, environmentID: Int, tail: Int): Flow<ContainerLogEvent> =
        MutableStateFlow(ContainerLogEvent.Ended)
    override fun makeContainerShellRequest(containerID: String, environmentID: Int, shell: String, user: String): Request =
        Request.Builder().url("http://192.0.2.10:3230/").build()
    override suspend fun startImagePull(imageName: String, environmentID: Int, tag: String?) =
        ImagePullStartResult.Completed(pro.dockhand.mobile.api.ImagePullProgressEvent(status = "complete"))
    override suspend fun fetchImagePullJob(id: String) = ImagePullJobSnapshot(status = "done")
    override suspend fun pruneImages(environmentID: Int, danglingOnly: Boolean) = Unit
    override suspend fun tagImage(imageID: String, environmentID: Int, repo: String, tag: String) = Unit
    override suspend fun deleteImage(imageReference: String, environmentID: Int) = Unit
    override suspend fun deleteImageTag(imageTag: String, environmentID: Int) = Unit
    override suspend fun scanImage(imageName: String, environmentID: Int) = ImageScanDocument(stage = "done", message = "ok")
    override suspend fun startContainer(containerID: String, environmentID: Int) = Unit
    override suspend fun stopContainer(containerID: String, environmentID: Int) = Unit
    override suspend fun restartContainer(containerID: String, environmentID: Int) = Unit
    override suspend fun pauseContainer(containerID: String, environmentID: Int) = Unit
    override suspend fun unpauseContainer(containerID: String, environmentID: Int) = Unit
    override suspend fun createStack(name: String, compose: String, environmentID: Int, envContent: String) = Unit
    override suspend fun stackAction(action: StackAction, stackName: String, environmentID: Int) = Unit
    override suspend fun redeployStack(stackName: String, environmentID: Int, options: StackDeployOptions) = Unit
    override suspend fun startStackRedeploy(stackName: String, environmentID: Int, options: StackDeployOptions) =
        StackRedeployStartResult.Completed(pro.dockhand.mobile.api.StackRedeployResult(success = true))
    override suspend fun fetchStackRedeployJob(id: String) = StackRedeployJobSnapshot(status = "done")
    override suspend fun deleteStack(stackName: String, environmentID: Int, deleteVolumes: Boolean) = Unit
    override suspend fun updateStackCompose(name: String, environmentID: Int, request: pro.dockhand.mobile.api.UpdateStackComposeRequest) = Unit
    override suspend fun updateStackEnvFile(name: String, environmentID: Int, request: pro.dockhand.mobile.api.UpdateRawEnvRequest) = Unit
}
