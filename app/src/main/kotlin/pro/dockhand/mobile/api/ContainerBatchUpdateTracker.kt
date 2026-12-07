package pro.dockhand.mobile.api

class ContainerBatchUpdateTracker(selectedIds: List<String>) {

    private val selected = selectedIds.distinct()
    private val byContainer = LinkedHashMap<String, ContainerBatchUpdateEvent>()

    var statusMessage: String? = null
        private set

    var lastOutputLine: String? = null
        private set

    val events: List<ContainerBatchUpdateEvent>
        get() = selected.mapNotNull { byContainer[it] }

    val completedCount: Int
        get() = byContainer.values.count { it.terminal }

    val successCount: Int
        get() = byContainer.values.count { it.terminal && it.success }

    val totalCount: Int
        get() = selected.size

    fun ingest(progress: ContainerBatchUpdateProgress) {
        if (!progress.isLogEvent) {
            progress.displayMessage?.let { message ->
                if (message.isNotEmpty()) statusMessage = message
            }
        }

        val line = progress.message
            ?: progress.error
            ?: listOfNotNull(progress.pullStatus, progress.pullProgress)
                .filter { it.isNotEmpty() }
                .joinToString(" ")
        if (line.isNotEmpty() && line != lastOutputLine) {
            lastOutputLine = line
        }

        val containerID = progress.containerID ?: return
        if (containerID !in selected) return
        val existing = byContainer[containerID]
        if (existing?.terminal == true) return

        val step = progress.step
        val terminal = progress.isTerminalStep
        byContainer[containerID] = ContainerBatchUpdateEvent(
            containerId = containerID,
            containerName = progress.containerName ?: existing?.containerName ?: containerID,
            stage = step ?: progress.type ?: "updating",
            terminal = terminal,
            success = terminal && step == "done",
            error = if (terminal && step != "done") progress.error ?: progress.message else null
        )
    }

    fun resolve(snapshot: ContainerBatchUpdateJobSnapshot): ContainerBatchUpdateResponse {
        val result = snapshot.result
        val summary = result?.summary
        if (snapshot.status == "error" || result == null || summary == null) {
            throw unconfirmed(result?.error)
        }
        if (result.type != "complete") throw unconfirmed(result.error)

        val terminalEvents = byContainer.values.filter { it.terminal }
        val successes = terminalEvents.count { it.success }
        val failures = summary.failed + summary.blocked + summary.skipped
        if (
            summary.total != selected.size ||
            terminalEvents.size != selected.size ||
            summary.success != successes ||
            summary.success + failures != summary.total
        ) {
            throw unconfirmed(result.error)
        }

        return ContainerBatchUpdateResponse(
            success = failures == 0,
            results = selected.mapNotNull { containerID ->
                val event = byContainer[containerID] ?: return@mapNotNull null
                if (!event.terminal) return@mapNotNull null
                ContainerBatchUpdateResult(
                    containerID = containerID,
                    containerName = event.containerName,
                    success = event.success,
                    error = event.error
                )
            },
            summary = ContainerBatchUpdateSummary(
                total = summary.total,
                success = summary.success,
                failed = failures
            )
        )
    }

    private fun unconfirmed(detail: String?): ContainerBatchUpdateUnconfirmedException {
        val message = detail?.trim().orEmpty().ifEmpty {
            "Container update progress could not be confirmed. Refresh before trying again."
        }
        return ContainerBatchUpdateUnconfirmedException(message)
    }
}
