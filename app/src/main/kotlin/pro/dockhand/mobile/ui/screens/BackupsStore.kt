package pro.dockhand.mobile.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import pro.dockhand.mobile.api.BackupConfig
import pro.dockhand.mobile.api.BackupDestination
import pro.dockhand.mobile.api.BackupExecution
import pro.dockhand.mobile.api.BackupRunJob
import pro.dockhand.mobile.api.BackupSnapshot
import pro.dockhand.mobile.api.DockhandApi
import pro.dockhand.mobile.api.dockhandUserFacingMessage
import pro.dockhand.mobile.app.AppViewModel

internal enum class BackupRunState {
    SUCCESS,
    WARNING,
    SKIPPED,
    FAILED,
    NEVER;

    val title: String
        get() = when (this) {
            SUCCESS -> "Succeeded"
            WARNING -> "Warning"
            SKIPPED -> "Skipped"
            FAILED -> "Failed"
            NEVER -> "Never run"
        }

    companion object {
        fun from(rawStatus: String?): BackupRunState = when (rawStatus?.trim()?.lowercase()) {
            null, "" -> NEVER
            "success", "completed" -> SUCCESS
            "warning" -> WARNING
            "skipped" -> SKIPPED
            else -> FAILED
        }
    }
}

internal data class DestinationTestResult(
    val message: String,
    val isError: Boolean
)

internal class BackupsStore {
    /** `null` until the first load; `false` when the server has backups disabled. */
    var isAvailable by mutableStateOf<Boolean?>(null)
    var configs by mutableStateOf<List<BackupConfig>>(emptyList())
    var destinations by mutableStateOf<List<BackupDestination>>(emptyList())
    var testingDestinationID by mutableStateOf<Int?>(null)
    var destinationResults by mutableStateOf<Map<Int, DestinationTestResult>>(emptyMap())
    var isLoading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var actionMessage by mutableStateOf<String?>(null)
    var runningConfigID by mutableStateOf<Int?>(null)
    var runSteps by mutableStateOf<List<String>>(emptyList())

    var detailConfigID by mutableStateOf<Int?>(null)
    var executions by mutableStateOf<List<BackupExecution>>(emptyList())
    var snapshots by mutableStateOf<List<BackupSnapshot>>(emptyList())
    var isLoadingExecutions by mutableStateOf(false)
    var isLoadingSnapshots by mutableStateOf(false)
    var executionsError by mutableStateOf<String?>(null)
    var snapshotsError by mutableStateOf<String?>(null)

    private var loadedEnvironmentID: Int? = null

    fun destination(id: Int): BackupDestination? = destinations.firstOrNull { it.id == id }

    suspend fun load(viewModel: AppViewModel, environmentId: Int?) {
        val service = viewModel.service()
        if (service == null || environmentId == null) {
            reset()
            return
        }
        if (loadedEnvironmentID != environmentId) {
            reset()
            loadedEnvironmentID = environmentId
        }
        val scope = viewModel.connectionScope
        isLoading = true
        error = null
        try {
            val loaded = service.fetchBackupConfigs(environmentId)
            if (!viewModel.isCurrentScope(scope)) return
            if (loaded == null) {
                isAvailable = false
                configs = emptyList()
                return
            }
            // Destinations only label rows; a failure here must not hide schedules.
            val loadedDestinations = try {
                service.fetchBackupDestinations(environmentId)
            } catch (loadError: Throwable) {
                if (loadError is CancellationException) throw loadError
                destinations
            }
            if (!viewModel.isCurrentScope(scope)) return
            isAvailable = true
            destinations = loadedDestinations.sortedWith(
                compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            )
            configs = loaded.sortedWith(
                compareBy(String.CASE_INSENSITIVE_ORDER) { it.targetName }
            )
        } catch (loadError: Throwable) {
            if (loadError is CancellationException) throw loadError
            if (!viewModel.isCurrentScope(scope)) return
            error = loadError.dockhandUserFacingMessage
        } finally {
            isLoading = false
        }
    }

    suspend fun run(config: BackupConfig, viewModel: AppViewModel, environmentId: Int?) {
        val service = viewModel.service() ?: return
        if (environmentId == null || runningConfigID != null) return
        val scope = viewModel.connectionScope
        runningConfigID = config.id
        runSteps = listOf("Starting backup…")
        actionMessage = null
        error = null
        try {
            val jobID = service.startBackupRun(config.id)
            var job = service.fetchBackupRunJob(jobID)
            while (job.status == "running") {
                if (!viewModel.isCurrentScope(scope)) return
                if (job.messages.isNotEmpty() && job.messages != runSteps) {
                    runSteps = job.messages
                }
                delay(500)
                job = service.fetchBackupRunJob(jobID)
            }
            if (!viewModel.isCurrentScope(scope)) return
            applyResult(job, config.targetName)
            load(viewModel, environmentId)
            if (detailConfigID == config.id) {
                loadDetail(config.id, viewModel, environmentId)
            }
            // load() clears the error; restore the run outcome on top of the refreshed list.
            if (BackupRunState.from(job.resultStatus ?: job.status) == BackupRunState.FAILED) {
                applyResult(job, config.targetName)
            }
        } catch (runError: Throwable) {
            if (runError is CancellationException) throw runError
            if (!viewModel.isCurrentScope(scope)) return
            error = runError.dockhandUserFacingMessage
        } finally {
            runningConfigID = null
            runSteps = emptyList()
        }
    }

    suspend fun stop(config: BackupConfig, viewModel: AppViewModel, environmentId: Int?) {
        val service = viewModel.service() ?: return
        if (environmentId == null) return
        try {
            service.stopBackupRun(config.id, environmentId)
        } catch (stopError: Throwable) {
            if (stopError is CancellationException) throw stopError
            error = stopError.dockhandUserFacingMessage
        }
    }

    suspend fun testDestination(
        destination: BackupDestination,
        viewModel: AppViewModel,
        environmentId: Int?
    ) {
        val service = viewModel.service() ?: return
        if (environmentId == null || testingDestinationID != null) return
        val scope = viewModel.connectionScope
        testingDestinationID = destination.id
        try {
            val failure = service.testBackupDestination(destination.id, environmentId)
            if (!viewModel.isCurrentScope(scope)) return
            destinationResults = destinationResults + (
                destination.id to if (failure == null) {
                    DestinationTestResult("${destination.name} is reachable", isError = false)
                } else {
                    DestinationTestResult(
                        "${destination.name} is not reachable: $failure",
                        isError = true
                    )
                }
                )
            load(viewModel, environmentId)
        } catch (testError: Throwable) {
            if (testError is CancellationException) throw testError
            if (!viewModel.isCurrentScope(scope)) return
            destinationResults = destinationResults + (
                destination.id to DestinationTestResult(
                    "${destination.name} is not reachable: ${testError.dockhandUserFacingMessage}",
                    isError = true
                )
                )
        } finally {
            testingDestinationID = null
        }
    }

    suspend fun loadDetail(configID: Int, viewModel: AppViewModel, environmentId: Int?) {
        val service = viewModel.service() ?: return
        val scope = viewModel.connectionScope
        if (detailConfigID != configID) {
            detailConfigID = configID
            executions = emptyList()
            snapshots = emptyList()
            executionsError = null
            snapshotsError = null
        }
        coroutineScope {
            val executionsLoad = async {
                loadExecutions(service, configID, environmentId, viewModel, scope)
            }
            val snapshotsLoad = async {
                loadSnapshots(service, configID, viewModel, scope)
            }
            executionsLoad.await()
            snapshotsLoad.await()
        }
    }

    fun clearDetail() {
        detailConfigID = null
        executions = emptyList()
        snapshots = emptyList()
        isLoadingExecutions = false
        isLoadingSnapshots = false
        executionsError = null
        snapshotsError = null
    }

    private suspend fun loadExecutions(
        service: DockhandApi,
        configID: Int,
        environmentId: Int?,
        viewModel: AppViewModel,
        scope: pro.dockhand.mobile.app.DockhandConnectionScope
    ) {
        if (environmentId == null) return
        isLoadingExecutions = true
        try {
            val loaded = service.fetchBackupExecutions(configID, environmentId)
            if (!viewModel.isCurrentScope(scope) || detailConfigID != configID) return
            executions = loaded
            executionsError = null
        } catch (loadError: Throwable) {
            if (loadError is CancellationException) throw loadError
            if (!viewModel.isCurrentScope(scope) || detailConfigID != configID) return
            executionsError = loadError.dockhandUserFacingMessage
        } finally {
            isLoadingExecutions = false
        }
    }

    private suspend fun loadSnapshots(
        service: DockhandApi,
        configID: Int,
        viewModel: AppViewModel,
        scope: pro.dockhand.mobile.app.DockhandConnectionScope
    ) {
        isLoadingSnapshots = true
        try {
            val loaded = service.fetchBackupSnapshots(configID)
            if (!viewModel.isCurrentScope(scope) || detailConfigID != configID) return
            snapshots = loaded
            snapshotsError = null
        } catch (loadError: Throwable) {
            if (loadError is CancellationException) throw loadError
            if (!viewModel.isCurrentScope(scope) || detailConfigID != configID) return
            snapshotsError = loadError.dockhandUserFacingMessage
        } finally {
            isLoadingSnapshots = false
        }
    }

    private fun applyResult(job: BackupRunJob, targetName: String) {
        val detail = job.resultDetail ?: "See Dockhand for details"
        when (BackupRunState.from(job.resultStatus ?: job.status)) {
            BackupRunState.SUCCESS -> actionMessage = "$targetName backed up"
            BackupRunState.WARNING -> actionMessage = "$targetName backed up with a warning: $detail"
            BackupRunState.SKIPPED -> actionMessage = "$targetName backup skipped: $detail"
            BackupRunState.FAILED, BackupRunState.NEVER -> error = "$targetName backup failed: $detail"
        }
    }

    private fun reset() {
        isAvailable = null
        configs = emptyList()
        destinations = emptyList()
        destinationResults = emptyMap()
        error = null
        actionMessage = null
        runningConfigID = null
        runSteps = emptyList()
        testingDestinationID = null
        clearDetail()
    }
}
