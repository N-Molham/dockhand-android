package pro.dockhand.mobile.api

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BackupTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun service(): DockhandService = DockhandService(
        baseUrl = server.url("/").toString(),
        token = "",
        allowCleartext = true
    )

    private fun enqueue(code: Int, body: String) {
        server.enqueue(MockResponse.Builder().code(code).body(body).build())
    }

    // --- decoding ---------------------------------------------------------

    @Test
    fun configsDecodeCapturedDockhandRowsAndSkipIncompleteRows() {
        val payload = """
            [
              {"id":1,"type":"container","targetName":"mosquitto","environmentId":1,"destinationId":1,
               "enabled":true,"allVolumes":true,"selectedVolumes":null,"stopBeforeBackup":false,
               "schedule":null,"retention":null,"options":null,"tags":"[\"dockhand-ios-test\"]",
               "lastBackupAt":"2026-10-18T16:00:27.892Z","lastBackupStatus":"success",
               "createdAt":"2026-10-18 16:00:15","updatedAt":"2026-10-18T16:00:27.892Z"},
              {"id":4,"targetName":"web","destinationId":2,"schedule":""},
              {"id":5,"targetName":"missing-destination"}
            ]
        """.trimIndent()

        val configs = DockhandDecoding.decodeBackupConfigs(payload)

        assertEquals(listOf(1, 4), configs.map { it.id })
        val first = configs.first()
        assertEquals("container", first.type)
        assertEquals("mosquitto", first.targetName)
        assertEquals(1, first.environmentID)
        assertEquals(1, first.destinationID)
        assertTrue(first.enabled)
        assertNull(first.schedule)
        assertEquals("success", first.lastBackupStatus)
        assertEquals(listOf("dockhand-ios-test"), first.tags)
        assertEquals("container", configs.last().type)
        assertNull(configs.last().schedule)
        assertTrue(configs.last().retention.isEmpty())
    }

    @Test
    fun configsDecodeEmbeddedSelectedVolumesRetentionAndTags() {
        val payload = """
            [{"id":1,"targetName":"app","destinationId":1,"allVolumes":false,
              "selectedVolumes":"[\"data\",\"config\"]",
              "retention":"{\"keepDaily\":7,\"keepLast\":3,\"keepWeekly\":0}",
              "tags":"[\"dockhand-ios-test\"]"}]
        """.trimIndent()

        val config = DockhandDecoding.decodeBackupConfigs(payload).single()

        assertEquals(listOf("data", "config"), config.selectedVolumes)
        assertEquals(
            listOf(
                BackupRetentionRule("keepLast", 3),
                BackupRetentionRule("keepDaily", 7)
            ),
            config.retention
        )
        assertEquals(listOf("dockhand-ios-test"), config.tags)
    }

    @Test
    fun destinationsDecodeCapturedFieldsAndSkipRowsWithoutName() {
        val payload = """
            [
              {"id":2,"name":"NAS","repository":"/backups","hostPath":"/mnt/nas",
               "type":"s3",
               "lastTestAt":"2026-10-18T16:00:25.85Z","lastTestStatus":"error",
               "lastTestError":"permission denied"},
              {"name":"x"}
            ]
        """.trimIndent()

        val destinations = DockhandDecoding.decodeBackupDestinations(payload)

        assertEquals(1, destinations.size)
        val destination = destinations.single()
        assertEquals(2, destination.id)
        assertEquals("NAS", destination.name)
        assertEquals("/backups", destination.repository)
        assertEquals("/mnt/nas", destination.hostPath)
        assertEquals("error", destination.lastTestStatus)
        assertEquals("permission denied", destination.lastTestError)
        assertEquals("s3", destination.type)
        assertEquals(false, destination.healthy)
    }

    @Test
    fun executionsDecodeFinishedTimeAndSizeWhenPresent() {
        val payload = """
            {"executions":[{"id":13049,"startedAt":"2026-10-18T16:06:10.833Z",
              "finishedAt":"2026-10-18T16:06:13.730Z","duration":2897,
              "size":2048,"status":"success",
              "details":{"snapshotId":"009d03d080f01a01","dataAdded":11637}}]}
        """.trimIndent()

        val execution = DockhandDecoding.decodeBackupExecutions(payload).single()

        assertEquals("2026-10-18T16:06:13.730Z", execution.finishedAt)
        assertEquals(2048L, execution.size)
        assertEquals(11637, execution.dataAdded)
    }

    @Test
    fun executionsDecodeStartedAtFallbackAndDetails() {
        val payload = """
            {"executions":[
              {"id":13049,"triggeredBy":"manual","startedAt":"2026-10-18T16:06:10.833Z","duration":2897,
               "status":"success","errorMessage":null,
               "details":{"snapshotId":"009d03d080f01a01","dataAdded":11637}},
              {"id":13048,"triggeredBy":"schedule","triggeredAt":"2026-10-18T16:00:41.882Z","duration":2881,
               "status":"failed","errorMessage":"Backup cancelled","details":{}},
              {"triggeredAt":"2026-10-18T15:00:00Z"}
            ],"total":2}
        """.trimIndent()

        val executions = DockhandDecoding.decodeBackupExecutions(payload)

        assertEquals(listOf(13049, 13048), executions.map { it.id })
        assertEquals("009d03d0", executions.first().snapshotShortID)
        assertEquals(11637, executions.first().dataAdded)
        assertNull(executions.first().errorMessage)
        assertEquals("2026-10-18T16:00:41.882Z", executions.last().startedAt)
        assertEquals("Backup cancelled", executions.last().errorMessage)
        assertEquals("schedule", executions.last().triggeredBy)
    }

    @Test
    fun snapshotsDecodeOptionalDetailsAndSortNewestFirst() {
        val payload = """
            [
              {"id":"447cf73b1e65","shortId":"447cf73b","time":"2026-10-18T16:00:25.85Z",
               "paths":["/data"],"hostname":"home","tags":["test"],
               "summary":{"totalBytesProcessed":16732}},
              {"id":"009d03d080f0","time":"2026-10-18T16:06:11.68Z"}
            ]
        """.trimIndent()

        val snapshots = DockhandDecoding.decodeBackupSnapshots(dockhandJson.parseToJsonElement(payload))

        assertEquals(listOf("009d03d080f0", "447cf73b1e65"), snapshots.map { it.id })
        assertEquals("009d03d0", snapshots.first().shortID)
        val newest = snapshots.last()
        assertEquals("447cf73b", newest.shortID)
        assertEquals(16732L, newest.size)
        assertEquals("home", newest.host)
        assertEquals(listOf("/data"), newest.paths)
        assertEquals(listOf("test"), newest.tags)
    }

    @Test
    fun runJobDecodesProgressLinesAndFallsBackToResultLine() {
        val payload = """
            {"status":"error","lines":[
              {"event":"progress","data":{"status":"running","message":"Snapshotting volumes"}},
              {"event":"progress","data":{"status":"running","message":" "}},
              {"event":"result","data":{"status":"error","error":"repository locked"}}
            ],"result":null}
        """.trimIndent()

        val job = DockhandDecoding.decodeBackupRunJob(payload)

        assertEquals("error", job.status)
        assertEquals(listOf("Snapshotting volumes"), job.messages)
        assertEquals("error", job.resultStatus)
        assertEquals("repository locked", job.resultDetail)
    }

    @Test
    fun runJobReadsTopLevelResultDetails() {
        val payload = """
            {"status":"done","lines":[
              {"event":"progress","data":{"status":"backing-up","message":"Backing up 3 volumes:"}},
              {"event":"result","data":{"status":"success","snapshotId":"447cf73b"}}
            ],"result":{"status":"warning","warning":"retention skipped"}}
        """.trimIndent()

        val job = DockhandDecoding.decodeBackupRunJob(payload)

        assertEquals("done", job.status)
        assertEquals(listOf("Backing up 3 volumes:"), job.messages)
        assertEquals("warning", job.resultStatus)
        assertEquals("retention skipped", job.resultDetail)
    }

    // --- HTTP behaviour ---------------------------------------------------

    @Test
    fun configs404MeansBackupsDisabled() = runTest {
        enqueue(404, """{"error":"Not found"}""")

        assertNull(service().fetchBackupConfigs(3))

        val recorded = server.takeRequest()
        assertEquals("GET", recorded.method)
        assertEquals("/api/backup/configs", recorded.url.encodedPath)
        assertEquals("3", recorded.url.queryParameter("env"))
    }

    @Test
    fun configsOtherStatusesAreErrors() = runTest {
        enqueue(500, """{"error":"Server exploded"}""")

        try {
            service().fetchBackupConfigs(1)
            error("Expected DockhandServiceError")
        } catch (expected: DockhandServiceError.Message) {
            assertEquals("Server exploded", expected.text)
        }
    }

    @Test
    fun destinationsRequestUsesEnvironmentQueryAndDecodesRows() = runTest {
        enqueue(200, """[{"id":2,"name":"NAS","repository":"/backups"}]""")

        val destinations = service().fetchBackupDestinations(7)

        assertEquals("NAS", destinations.single().name)
        val recorded = server.takeRequest()
        assertEquals("GET", recorded.method)
        assertEquals("/api/backup/destinations", recorded.url.encodedPath)
        assertEquals("7", recorded.url.queryParameter("env"))
    }

    @Test
    fun executionsRequestUsesScheduleFilters() = runTest {
        enqueue(
            200,
            """{"executions":[{"id":13049,"startedAt":"2026-10-18T16:06:10.833Z","status":"success"}]}"""
        )

        val executions = service().fetchBackupExecutions(configID = 3, environmentID = 7)

        assertEquals(listOf(13049), executions.map { it.id })
        val recorded = server.takeRequest()
        assertEquals("/api/schedules/executions", recorded.url.encodedPath)
        assertEquals("7", recorded.url.queryParameter("env"))
        assertEquals("backup", recorded.url.queryParameter("scheduleType"))
        assertEquals("3", recorded.url.queryParameter("scheduleId"))
        assertEquals("20", recorded.url.queryParameter("limit"))
    }

    @Test
    fun startRunReturnsJobIdAndAsksForAnyContentType() = runTest {
        enqueue(200, """{"jobId":"job-1"}""")

        assertEquals("job-1", service().startBackupRun(5))

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/backup/configs/5/run", recorded.url.encodedPath)
        assertEquals("*/*", recorded.headers["Accept"])
    }

    @Test
    fun runJobDecodesStatusEventsAndResult() = runTest {
        enqueue(
            200,
            """{"status":"done","lines":[{"event":"progress","data":{"status":"backing-up","message":"Backing up"}}],
               "result":{"status":"success"}}"""
        )

        val job = service().fetchBackupRunJob("job-1")

        assertEquals("done", job.status)
        assertEquals(listOf("Backing up"), job.messages)
        assertEquals("success", job.resultStatus)
        assertEquals("/api/jobs/job-1", server.takeRequest().url.encodedPath)
    }

    @Test
    fun snapshotsPollJobUntilDoneAndDecodeResult() = runTest {
        enqueue(200, """{"jobId":"job-9"}""")
        enqueue(200, """{"status":"running","lines":[]}""")
        enqueue(
            200,
            """{"status":"done","result":[
                 {"id":"447cf73b1e65","shortId":"447cf73b","time":"2026-10-18T16:00:25.85Z"},
                 {"id":"009d03d080f0","time":"2026-10-18T16:06:11.68Z"}
               ]}"""
        )

        val snapshots = service().fetchBackupSnapshots(4)

        assertEquals(listOf("009d03d080f0", "447cf73b1e65"), snapshots.map { it.id })
        val snapshotsRequest = server.takeRequest()
        assertEquals("/api/backup/snapshots", snapshotsRequest.url.encodedPath)
        assertEquals("4", snapshotsRequest.url.queryParameter("configId"))
        assertEquals("*/*", snapshotsRequest.headers["Accept"])
        assertEquals("/api/jobs/job-9", server.takeRequest().url.encodedPath)
        assertEquals("/api/jobs/job-9", server.takeRequest().url.encodedPath)
    }

    @Test
    fun snapshotsErrorJobSurfacesResultError() = runTest {
        enqueue(200, """{"jobId":"job-9"}""")
        enqueue(200, """{"status":"error","result":{"error":"repository locked"}}""")

        try {
            service().fetchBackupSnapshots(4)
            error("Expected DockhandServiceError.Message")
        } catch (expected: DockhandServiceError.Message) {
            assertEquals("repository locked", expected.text)
        }
    }

    @Test
    fun stopPostsToConfigStopEndpointWithEnvironment() = runTest {
        enqueue(200, """{"success":true}""")

        service().stopBackupRun(configID = 5, environmentID = 7)

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/backup/configs/5/stop", recorded.url.encodedPath)
        assertEquals("7", recorded.url.queryParameter("env"))
    }

    @Test
    fun destinationTestSuccessMapsToNull() = runTest {
        enqueue(200, """{"success":true}""")

        assertNull(service().testBackupDestination(id = 2, environmentID = 7))

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/backup/destinations/2/test", recorded.url.encodedPath)
        assertEquals("7", recorded.url.queryParameter("env"))
    }

    @Test
    fun destinationTestFailureMapsToServerErrorText() = runTest {
        enqueue(200, """{"success":false,"error":"permission denied"}""")

        assertEquals(
            "permission denied",
            service().testBackupDestination(id = 2, environmentID = 7)
        )
    }

    @Test
    fun destinationTestFailureWithoutErrorMapsToGenericMessage() = runTest {
        enqueue(200, """{"success":false}""")

        assertEquals(
            "Connection test failed",
            service().testBackupDestination(id = 2, environmentID = 7)
        )
    }
}
