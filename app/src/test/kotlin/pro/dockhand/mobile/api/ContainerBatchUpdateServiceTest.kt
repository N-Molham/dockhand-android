package pro.dockhand.mobile.api

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class ContainerBatchUpdateServiceTest {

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
        token = "secret",
        allowCleartext = true,
        customHeaders = mapOf("X-Client" to "android")
    )

    private fun enqueue(code: Int, body: String) {
        server.enqueue(MockResponse.Builder().code(code).body(body).build())
    }

    @Test
    fun streamRouteSendsBatchRequestWithScopeAndHeaders() = runTest {
        enqueue(200, """{"jobId":"job-42"}""")

        val result = service().startContainerBatchUpdateStream(listOf("a", "b"), 7)

        assertEquals("job-42", (result as ContainerBatchUpdateStartResult.Job).id)
        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/containers/batch-update-stream", recorded.url.encodedPath)
        assertEquals("7", recorded.url.queryParameter("env"))
        assertEquals("Bearer secret", recorded.headers["Authorization"])
        assertEquals("android", recorded.headers["X-Client"])
        assertEquals(
            """{"containerIds":["a","b"]}""",
            recorded.body?.utf8()
        )
    }

    @Test
    fun unsupportedRouteFallsBackOn404And405Only() = runTest {
        enqueue(404, """{"error":"not found"}""")
        assertEquals(
            ContainerBatchUpdateStartResult.Unsupported,
            service().startContainerBatchUpdateStream(listOf("a"), 1)
        )
        assertEquals(1, server.requestCount)

        enqueue(405, """{"error":"method not allowed"}""")
        assertEquals(
            ContainerBatchUpdateStartResult.Unsupported,
            service().startContainerBatchUpdateStream(listOf("a"), 1)
        )
        assertEquals(2, server.requestCount)
    }

    @Test
    fun unauthorizedStreamRequestDoesNotFallBack() = runTest {
        enqueue(401, "")

        try {
            service().startContainerBatchUpdateStream(listOf("a"), 1)
            fail("Expected an unexpected status error")
        } catch (expected: DockhandServiceError.UnexpectedStatus) {
            assertEquals(401, expected.code)
        }

        assertEquals(1, server.requestCount)
    }

    @Test
    fun serverErrorStreamRequestDoesNotFallBack() = runTest {
        enqueue(500, "boom")

        try {
            service().startContainerBatchUpdateStream(listOf("a"), 1)
            fail("Expected an unexpected status error")
        } catch (expected: DockhandServiceError.UnexpectedStatus) {
            assertEquals(500, expected.code)
        }

        assertEquals(1, server.requestCount)
    }

    @Test
    fun missingJobIdIsInvalidResponse() = runTest {
        enqueue(200, """{"status":"queued"}""")

        try {
            service().startContainerBatchUpdateStream(listOf("a"), 1)
            fail("Expected an invalid response")
        } catch (expected: DockhandServiceError.InvalidResponse) {
            // expected
        }
    }

    @Test
    fun batchUpdateJobDecodesStagesTolerantly() = runTest {
        enqueue(
            200,
            """
            {
              "status": "done",
              "lines": [
                {"event": "progress", "data": {"type": "progress", "containerId": "a", "containerName": "alpha", "step": "pulling", "unknown": 1}},
                {"event": "progress", "data": {"type": "progress", "containerId": "a", "containerName": "alpha", "step": "done"}}
              ],
              "result": {"type": "complete", "summary": {"total": 1, "success": 1, "failed": 0, "blocked": 0, "skipped": 0}}
            }
            """.trimIndent()
        )

        val snapshot = service().fetchContainerBatchUpdateJob("job-1")

        assertEquals("done", snapshot.status)
        assertTrue(snapshot.lines.first().data.isTerminalStep.not())
        assertTrue(snapshot.lines.last().data.isTerminalStep)
        assertEquals("alpha", snapshot.lines.last().data.containerName)
        assertEquals(1, snapshot.result?.summary?.total)
        assertEquals("/api/jobs/job-1", server.takeRequest().url.encodedPath)
    }

    @Test
    fun createStackPostsComposeAndEnvWithoutStarting() = runTest {
        enqueue(200, """{"success":true}""")

        service().createStack(
            name = "web",
            compose = "services:\n  app:\n    image: nginx:alpine\n",
            environmentID = 5,
            envContent = "TAG=latest"
        )

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/stacks", recorded.url.encodedPath)
        assertEquals("5", recorded.url.queryParameter("env"))
        val body = dockhandJson.parseToJsonElement(recorded.body?.utf8().orEmpty()).jsonObject
        assertEquals("web", body.getValue("name").jsonPrimitive.content)
        assertEquals(
            "services:\n  app:\n    image: nginx:alpine\n",
            body.getValue("compose").jsonPrimitive.content
        )
        assertEquals("TAG=latest", body.getValue("rawEnvContent").jsonPrimitive.content)
        assertFalse(body.getValue("start").jsonPrimitive.boolean)
    }

    @Test
    fun createStackDefaultsToEmptyEnvContent() = runTest {
        enqueue(200, """{"success":true}""")

        service().createStack("web", "services:\n  app:\n    image: nginx\n", 5)

        val body = dockhandJson.parseToJsonElement(server.takeRequest().body?.utf8().orEmpty()).jsonObject
        assertEquals("", body.getValue("rawEnvContent").jsonPrimitive.content)
    }

    @Test
    fun createStackFailureMapsServerError() = runTest {
        enqueue(200, """{"success":false,"error":"name already taken"}""")

        try {
            service().createStack("web", "services:\n  app:\n    image: nginx\n", 5)
            fail("Expected a message error")
        } catch (expected: DockhandServiceError.Message) {
            assertEquals("name already taken", expected.text)
        }
    }

    @Test
    fun createStackFailureWithoutErrorUsesFallbackMessage() = runTest {
        enqueue(200, """{"success":false}""")

        try {
            service().createStack("web", "services:\n  app:\n    image: nginx\n", 5)
            fail("Expected a message error")
        } catch (expected: DockhandServiceError.Message) {
            assertEquals("Failed to create stack", expected.text)
        }
    }
}
