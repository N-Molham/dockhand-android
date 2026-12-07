package pro.dockhand.mobile.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ContainerBatchUpdateTrackerTest {

    private fun event(
        containerID: String?,
        step: String?,
        containerName: String? = null,
        error: String? = null,
        message: String? = null
    ) = ContainerBatchUpdateProgress(
        type = "progress",
        containerID = containerID,
        containerName = containerName,
        step = step,
        error = error,
        message = message
    )

    private fun snapshot(
        type: String? = "complete",
        total: Int = 0,
        success: Int = 0,
        failed: Int = 0,
        blocked: Int = 0,
        skipped: Int = 0,
        status: String = "done"
    ) = ContainerBatchUpdateJobSnapshot(
        status = status,
        result = ContainerBatchUpdateJobResult(
            type = type,
            summary = ContainerBatchUpdateSummary(
                total = total,
                success = success,
                failed = failed,
                blocked = blocked,
                skipped = skipped
            )
        )
    )

    @Test
    fun terminalEventsAreCountedAndPartialFailuresAreReported() {
        val tracker = ContainerBatchUpdateTracker(listOf("a", "b", "c"))
        tracker.ingest(event("a", "pulling", containerName = "alpha"))
        tracker.ingest(event("a", "done", containerName = "alpha"))
        tracker.ingest(event("b", "failed", containerName = "beta", error = "port already in use"))
        tracker.ingest(event("c", "blocked", containerName = "gamma", message = "permission denied"))

        assertEquals(3, tracker.completedCount)
        assertEquals(1, tracker.successCount)

        val response = tracker.resolve(snapshot(total = 3, success = 1, failed = 1, blocked = 1))

        assertFalse(response.success)
        assertEquals(3, response.results.size)
        assertEquals(2, response.summary.failed)
        assertEquals(1, response.summary.success)
        assertEquals(
            "port already in use",
            response.results.first { it.containerID == "b" }.error
        )
    }

    @Test
    fun skippedContainersCountAsFailures() {
        val tracker = ContainerBatchUpdateTracker(listOf("a", "b"))
        tracker.ingest(event("a", "done", containerName = "alpha"))
        tracker.ingest(event("b", "skipped", containerName = "beta"))

        val response = tracker.resolve(snapshot(total = 2, success = 1, skipped = 1))

        assertFalse(response.success)
        assertEquals(1, response.summary.failed)
    }

    @Test
    fun missingTerminalEventIsUnconfirmed() {
        val tracker = ContainerBatchUpdateTracker(listOf("a", "b"))
        tracker.ingest(event("a", "done", containerName = "alpha"))
        tracker.ingest(event("b", "pulling", containerName = "beta"))

        assertThrows(ContainerBatchUpdateUnconfirmedException::class.java) {
            tracker.resolve(snapshot(total = 2, success = 2))
        }
    }

    @Test
    fun nonCompleteResultIsUnconfirmed() {
        val tracker = ContainerBatchUpdateTracker(listOf("a"))
        tracker.ingest(event("a", "done", containerName = "alpha"))

        assertThrows(ContainerBatchUpdateUnconfirmedException::class.java) {
            tracker.resolve(snapshot(type = "failed", total = 1, success = 1))
        }
    }

    @Test
    fun erroredJobIsUnconfirmed() {
        val tracker = ContainerBatchUpdateTracker(listOf("a"))
        tracker.ingest(event("a", "done", containerName = "alpha"))

        assertThrows(ContainerBatchUpdateUnconfirmedException::class.java) {
            tracker.resolve(snapshot(total = 1, success = 1, status = "error"))
        }
    }

    @Test
    fun summaryMismatchIsUnconfirmed() {
        val tracker = ContainerBatchUpdateTracker(listOf("a", "b"))
        tracker.ingest(event("a", "done", containerName = "alpha"))
        tracker.ingest(event("b", "done", containerName = "beta"))

        assertThrows(ContainerBatchUpdateUnconfirmedException::class.java) {
            tracker.resolve(snapshot(total = 2, success = 1, failed = 0))
        }
    }

    @Test
    fun progressEventsOutsideSelectionAreIgnored() {
        val tracker = ContainerBatchUpdateTracker(listOf("a"))
        tracker.ingest(event("intruder", "done", containerName = "other"))
        tracker.ingest(event("a", "done", containerName = "alpha"))

        val response = tracker.resolve(snapshot(total = 1, success = 1))

        assertTrue(response.success)
        assertEquals(listOf("a"), response.results.map { it.containerID })
    }
}
