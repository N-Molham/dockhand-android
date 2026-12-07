package pro.dockhand.mobile.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import pro.dockhand.mobile.api.ContainerBatchUpdateEvent
import pro.dockhand.mobile.api.ContainerBatchUpdateJobSnapshot
import pro.dockhand.mobile.api.ContainerBatchUpdateResponse
import pro.dockhand.mobile.api.ContainerBatchUpdateStartResult
import pro.dockhand.mobile.api.ContainerBatchUpdateTracker
import pro.dockhand.mobile.api.ContainerBatchUpdateUnconfirmedException
import pro.dockhand.mobile.api.ContainerBatchUpdateResult
import pro.dockhand.mobile.api.ContainerUpdateCheckOperation
import pro.dockhand.mobile.api.ContainerUpdateCheckResult
import pro.dockhand.mobile.api.DockhandApi
import pro.dockhand.mobile.api.DockhandServiceError
import pro.dockhand.mobile.api.PendingContainerUpdate
import pro.dockhand.mobile.api.dockhandUserFacingMessage
import pro.dockhand.mobile.app.AppViewModel

private const val UPDATE_CHECK_TIMEOUT_MS = 30_000L
private const val UPDATE_CHECK_POLL_MS = 500L
private const val BATCH_UPDATE_POLL_MS = 500L
private const val BATCH_UPDATE_TIMEOUT_MS = 900_000L

internal class ContainerUpdatesStore {
    var pendingUpdates by mutableStateOf<List<PendingContainerUpdate>>(emptyList())
    var isCheckingUpdates by mutableStateOf(false)
    var isLoadingUpdates by mutableStateOf(false)
    var hasCompletedCheck by mutableStateOf(false)
    var updateCheckProgress by mutableStateOf<Float?>(null)
    var updateCheckChecked by mutableStateOf<Int?>(null)
    var updateCheckTotal by mutableStateOf<Int?>(null)
    var isUpdatingContainers by mutableStateOf(false)
    var updateResults by mutableStateOf<List<ContainerBatchUpdateResult>>(emptyList())
    var operationMessage by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)
    var batchTotal by mutableIntStateOf(0)
    var batchCompleted by mutableIntStateOf(0)
    var batchEvents by mutableStateOf<List<ContainerBatchUpdateEvent>>(emptyList())
    var batchMessage by mutableStateOf<String?>(null)
    var lastServerOutputLine by mutableStateOf<String?>(null)
    var usedLegacyFallback by mutableStateOf(false)
    var updateUnconfirmed by mutableStateOf(false)

    private var loadedEnvironmentId: Int? = null

    val batchProgress: Float
        get() = if (batchTotal == 0) 0f else batchCompleted.toFloat() / batchTotal.toFloat()

    suspend fun load(viewModel: AppViewModel, environmentId: Int?) {
        val service = viewModel.service()
        if (service == null || environmentId == null) {
            clear()
            return
        }
        if (loadedEnvironmentId != environmentId) {
            clear()
            loadedEnvironmentId = environmentId
        }
        isLoadingUpdates = true
        error = null
        try {
            pendingUpdates = service.fetchPendingContainerUpdates(environmentId)
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.containerName })
        } catch (loadError: Throwable) {
            if (loadError is CancellationException) throw loadError
            error = loadError.dockhandUserFacingMessage
        } finally {
            isLoadingUpdates = false
        }
    }

    suspend fun checkForUpdates(viewModel: AppViewModel, environmentId: Int?) {
        val service = viewModel.service() ?: return
        if (environmentId == null || isCheckingUpdates || isUpdatingContainers) return
        val scope = viewModel.connectionScope
        isCheckingUpdates = true
        updateCheckProgress = null
        updateCheckChecked = null
        updateCheckTotal = null
        updateResults = emptyList()
        operationMessage = null
        error = null
        try {
            val result = when (val operation = service.startContainerUpdateCheck(environmentId)) {
                is ContainerUpdateCheckOperation.Job -> watchUpdateCheckJob(service, operation.id, viewModel, scope)
                is ContainerUpdateCheckOperation.Completed -> operation.result
            }
            if (!viewModel.isCurrentScope(scope)) return
            updateCheckProgress = 1f
            updateCheckChecked = result.total
            updateCheckTotal = result.total
            hasCompletedCheck = true
            operationMessage = "${result.updatesFound} updates found after checking ${result.total} containers"
            load(viewModel, environmentId)
        } catch (checkError: Throwable) {
            if (checkError is CancellationException) throw checkError
            if (!viewModel.isCurrentScope(scope)) return
            error = checkError.dockhandUserFacingMessage
        } finally {
            isCheckingUpdates = false
        }
    }

    suspend fun updateContainers(
        updates: List<PendingContainerUpdate>,
        viewModel: AppViewModel,
        environmentId: Int?
    ) {
        val service = viewModel.service() ?: return
        if (environmentId == null || updates.isEmpty() || isUpdatingContainers) return
        val scope = viewModel.connectionScope
        val ids = updates.map { it.containerID }
        isUpdatingContainers = true
        updateResults = emptyList()
        operationMessage = null
        error = null
        updateUnconfirmed = false
        usedLegacyFallback = false
        resetBatchProgress(ids.size)
        batchMessage = "Updating containers…"
        var jobStarted = false
        try {
            when (val started = service.startContainerBatchUpdateStream(ids, environmentId)) {
                is ContainerBatchUpdateStartResult.Unsupported -> {
                    if (!viewModel.isCurrentScope(scope)) throw CancellationException()
                    usedLegacyFallback = true
                    batchMessage = "Pulling images and recreating containers…"
                    val response = service.updateContainers(ids, environmentId)
                    if (!viewModel.isCurrentScope(scope)) throw CancellationException()
                    applyResponse(response, updates)
                }
                is ContainerBatchUpdateStartResult.Job -> {
                    jobStarted = true
                    val response = watchBatchUpdateJob(service, started.id, ids, viewModel, scope)
                    if (!viewModel.isCurrentScope(scope)) throw CancellationException()
                    applyResponse(response, updates)
                }
            }
            if (viewModel.isCurrentScope(scope)) {
                load(viewModel, environmentId)
            }
        } catch (updateError: Throwable) {
            if (updateError is CancellationException) throw updateError
            if (!viewModel.isCurrentScope(scope)) return
            if (jobStarted) {
                updateUnconfirmed = true
                batchMessage = "Update progress unconfirmed"
                error = "Container update progress could not be confirmed. Refresh before trying again."
            } else {
                error = updateError.dockhandUserFacingMessage
            }
        } finally {
            isUpdatingContainers = false
        }
    }

    fun clear() {
        pendingUpdates = emptyList()
        isCheckingUpdates = false
        isLoadingUpdates = false
        hasCompletedCheck = false
        updateCheckProgress = null
        updateCheckChecked = null
        updateCheckTotal = null
        isUpdatingContainers = false
        updateResults = emptyList()
        operationMessage = null
        error = null
        batchTotal = 0
        batchCompleted = 0
        batchEvents = emptyList()
        batchMessage = null
        lastServerOutputLine = null
        usedLegacyFallback = false
        updateUnconfirmed = false
    }

    private suspend fun watchUpdateCheckJob(
        service: DockhandApi,
        jobId: String,
        viewModel: AppViewModel,
        scope: pro.dockhand.mobile.app.DockhandConnectionScope
    ): ContainerUpdateCheckResult {
        val deadline = System.currentTimeMillis() + UPDATE_CHECK_TIMEOUT_MS
        var cursor = 0
        while (true) {
            if (!viewModel.isCurrentScope(scope)) throw CancellationException()
            val jobSnapshot = service.fetchContainerUpdateCheckJob(jobId)
            if (!viewModel.isCurrentScope(scope)) throw CancellationException()
            if (cursor < jobSnapshot.lines.size) {
                jobSnapshot.lines.drop(cursor).forEach { line ->
                    val checked = line.data.checked
                    val total = line.data.total
                    if (checked != null && total != null && total > 0) {
                        updateCheckProgress = (checked.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        updateCheckChecked = checked
                        updateCheckTotal = total
                    }
                }
                cursor = jobSnapshot.lines.size
            }
            if (jobSnapshot.status != "running") {
                if (jobSnapshot.status == "error") {
                    throw DockhandServiceError.Message("Update check failed")
                }
                return jobSnapshot.result ?: throw DockhandServiceError.Message("Update check failed")
            }
            if (System.currentTimeMillis() >= deadline) {
                throw DockhandServiceError.Message("Update check timed out")
            }
            delay(UPDATE_CHECK_POLL_MS)
        }
    }

    private suspend fun watchBatchUpdateJob(
        service: DockhandApi,
        jobId: String,
        ids: List<String>,
        viewModel: AppViewModel,
        scope: pro.dockhand.mobile.app.DockhandConnectionScope
    ): ContainerBatchUpdateResponse {
        val tracker = ContainerBatchUpdateTracker(ids)
        val deadline = System.currentTimeMillis() + BATCH_UPDATE_TIMEOUT_MS
        var cursor = 0
        while (true) {
            if (!viewModel.isCurrentScope(scope)) throw CancellationException()
            val jobSnapshot: ContainerBatchUpdateJobSnapshot =
                service.fetchContainerBatchUpdateJob(jobId)
            if (!viewModel.isCurrentScope(scope)) throw CancellationException()
            if (cursor < jobSnapshot.lines.size) {
                jobSnapshot.lines.drop(cursor).forEach { line -> tracker.ingest(line.data) }
                cursor = jobSnapshot.lines.size
                batchCompleted = tracker.completedCount
                batchEvents = tracker.events
                tracker.statusMessage?.let { batchMessage = it }
                lastServerOutputLine = tracker.lastOutputLine
            }
            if (jobSnapshot.status != "running") {
                return tracker.resolve(jobSnapshot)
            }
            if (System.currentTimeMillis() >= deadline) {
                throw ContainerBatchUpdateUnconfirmedException(
                    "Container update progress could not be confirmed. Refresh before trying again."
                )
            }
            delay(BATCH_UPDATE_POLL_MS)
        }
    }

    private fun applyResponse(
        response: ContainerBatchUpdateResponse,
        updates: List<PendingContainerUpdate>
    ) {
        val updatedIds = updates.map { it.containerID }.toSet()
        pendingUpdates = pendingUpdates.filterNot { it.containerID in updatedIds }
        updateResults = response.results
        batchCompleted = response.summary.success + response.summary.failed
        operationMessage = when {
            response.summary.failed > 0 ->
                "${response.summary.success} updated, ${response.summary.failed} failed"
            response.summary.success > 0 -> "${response.summary.success} containers updated"
            else -> "No containers updated"
        }
    }

    private fun resetBatchProgress(total: Int) {
        batchTotal = total
        batchCompleted = 0
        batchEvents = emptyList()
        lastServerOutputLine = null
    }
}
