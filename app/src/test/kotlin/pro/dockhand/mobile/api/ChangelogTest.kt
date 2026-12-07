package pro.dockhand.mobile.api

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ChangelogTest {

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

    // --- version decoding -------------------------------------------------

    @Test
    fun serverVersionUsesOwnContainerOciLabel() {
        val payload = """
            {
              "docker": {"version": "27.1.0", "serverVersion": "27.1.0"},
              "host": {"name": "home"},
              "runtime": {
                "node": "22.4.0",
                "ownContainer": {"labels": {"version": "1.0.50", "build": "abc"}}
              }
            }
        """.trimIndent()

        assertEquals("1.0.50", DockhandDecoding.decodeServerVersion(payload))
    }

    @Test
    fun serverVersionFallsBackToLegacyFields() {
        assertEquals(
            "1.0.23",
            DockhandDecoding.decodeServerVersion("""{"docker":{"version":"27.1.0"},"dockhandVersion":"1.0.23"}""")
        )
        assertEquals(
            "1.0.22",
            DockhandDecoding.decodeServerVersion("""{"docker":{"version":"27.1.0"},"version":"1.0.22"}""")
        )
        assertEquals(
            "1.0.21",
            DockhandDecoding.decodeServerVersion("""{"dockhand":{"version":"1.0.21"},"docker":{"version":"27.1.0"}}""")
        )
    }

    @Test
    fun serverVersionIgnoresDockerAndNodeVersions() {
        val payload = """
            {
              "docker": {"version": "27.1.0", "serverVersion": "27.1.0"},
              "runtime": {"node": "22.4.0", "ownContainer": {"labels": {}}}
            }
        """.trimIndent()

        assertNull(DockhandDecoding.decodeServerVersion(payload))
    }

    @Test
    fun serverVersionRequestUsesSystemEndpointAndEnvironmentQuery() = runTest {
        enqueue(
            200,
            """{"docker":{"version":"27.1.0"},"host":{"name":"home"},"runtime":{"ownContainer":{"labels":{"version":"1.0.50"}}}}"""
        )

        assertEquals("1.0.50", service().fetchServerVersion(7))

        val recorded = server.takeRequest()
        assertEquals("GET", recorded.method)
        assertEquals("/api/system", recorded.url.encodedPath)
        assertEquals("7", recorded.url.queryParameter("env"))
    }

    // --- version compatibility gate ---------------------------------------

    @Test
    fun changelogSupportedFromOneZeroFour() {
        assertTrue(DockhandChangelogSupport.supportsChangelog("1.0.4"))
        assertTrue(DockhandChangelogSupport.supportsChangelog("v1.0.50"))
        assertTrue(DockhandChangelogSupport.supportsChangelog("1.1.0"))
        assertTrue(DockhandChangelogSupport.supportsChangelog("2.0.0"))
        assertFalse(DockhandChangelogSupport.supportsChangelog("1.0.3"))
        assertFalse(DockhandChangelogSupport.supportsChangelog("1.0.4-beta"))
        assertFalse(DockhandChangelogSupport.supportsChangelog("not-a-version"))
        assertFalse(DockhandChangelogSupport.supportsChangelog(null))
    }

    @Test
    fun changelogGateProbesOnlyWhenVersionIsMissing() {
        assertEquals(ChangelogAccess.REQUEST, DockhandChangelogSupport.access("1.0.4"))
        assertEquals(ChangelogAccess.PROBE, DockhandChangelogSupport.access(null))
        assertEquals(ChangelogAccess.PROBE, DockhandChangelogSupport.access("  "))
        assertEquals(ChangelogAccess.UNSUPPORTED, DockhandChangelogSupport.access("1.0.2"))
        assertEquals(ChangelogAccess.UNSUPPORTED, DockhandChangelogSupport.access("unknown"))
    }

    @Test
    fun serverVersionParsesPrereleaseAndBuildMetadata() {
        assertEquals(ServerVersion(1, 0, 50, prerelease = false), DockhandChangelogSupport.parseVersion("1.0.50+build.7"))
        assertEquals(ServerVersion(1, 0, 4, prerelease = true), DockhandChangelogSupport.parseVersion("1.0.4-rc.1"))
        assertEquals(ServerVersion(2, 3, 4, prerelease = false), DockhandChangelogSupport.parseVersion("v2.3.4"))
        assertNull(DockhandChangelogSupport.parseVersion("1.0"))
        assertNull(DockhandChangelogSupport.parseVersion(""))
    }

    // --- changelog decoding -----------------------------------------------

    @Test
    fun changelogDecodesTypedAndStringChangesAndFiltersComingSoon() {
        val payload = """
            [
              {
                "version": "1.0.50",
                "date": "2026-09-20",
                "comingSoon": false,
                "changes": [
                  {"type": "feature", "text": "Live dashboard refresh", "extra": true},
                  {"type": "fix", "text": "Fixed logout"},
                  "Plain string change",
                  {"type": "unknown", "text": "Something else"}
                ]
              },
              {
                "version": "1.1.0",
                "comingSoon": true,
                "changes": [{"type": "feature", "text": "Future release"}]
              },
              {
                "version": "1.0.49",
                "changes": ["Only a string"]
              }
            ]
        """.trimIndent()

        val entries = DockhandDecoding.decodeChangelog(payload)

        assertEquals(listOf("1.0.50", "1.0.49"), entries.map { it.version })
        val first = entries.first()
        assertEquals("2026-09-20", first.date)
        assertEquals(4, first.changes.size)
        assertEquals(ChangelogChange("feature", "Live dashboard refresh"), first.changes[0])
        assertEquals(ChangelogChange("fix", "Fixed logout"), first.changes[1])
        assertEquals(ChangelogChange(null, "Plain string change"), first.changes[2])
        assertNull(entries.last().date)
        assertEquals(listOf(ChangelogChange(null, "Only a string")), entries.last().changes)
    }

    @Test
    fun changelogSkipsEntriesWithoutVersionOrChanges() {
        val payload = """
            [
              {"changes": [{"type": "fix", "text": "No version"}]},
              {"version": "1.0.40"},
              {"version": "", "changes": ["Empty version"]},
              {"version": "1.0.41", "changes": [{"type": "fix"}]}
            ]
        """.trimIndent()

        val entries = DockhandDecoding.decodeChangelog(payload)

        assertEquals(listOf("1.0.41"), entries.map { it.version })
        assertTrue(entries.first().changes.isEmpty())
    }

    @Test
    fun changelogRequestDecodesReleaseHistory() = runTest {
        enqueue(
            200,
            """[{"version":"1.0.50","date":"2026-09-20","changes":[{"type":"feature","text":"Live refresh"},{"type":"fix","text":"Login"}]}]"""
        )

        val entries = service().fetchChangelog(3)

        assertEquals(1, entries.size)
        assertEquals("1.0.50", entries.first().version)
        assertEquals(2, entries.first().changes.size)

        val recorded = server.takeRequest()
        assertEquals("GET", recorded.method)
        assertEquals("/api/changelog", recorded.url.encodedPath)
        assertEquals("3", recorded.url.queryParameter("env"))
    }

    @Test
    fun changelogRequestTreats404AsUnavailable() = runTest {
        enqueue(404, """{"error":"Not found"}""")

        try {
            service().fetchChangelog(1)
            error("Expected UnexpectedStatus(404)")
        } catch (expected: DockhandServiceError.UnexpectedStatus) {
            assertEquals(404, expected.code)
        }
    }

    @Test
    fun changelogRejectsNonArrayPayload() = runTest {
        enqueue(200, """{"releases":[]}""")

        try {
            service().fetchChangelog(1)
            error("Expected InvalidResponse")
        } catch (expected: DockhandServiceError.InvalidResponse) {
            // expected
        }
    }

    @Test
    fun serverVersionSupportsOciImageLabelAndPrimitiveDockhand() {
        val ociPayload = """
            {
              "docker": {"version": "27.1.0"},
              "runtime": {
                "ownContainer": {
                  "labels": {"org.opencontainers.image.version": "1.0.50"}
                }
              }
            }
        """.trimIndent()
        assertEquals("1.0.50", DockhandDecoding.decodeServerVersion(ociPayload))

        assertEquals(
            "1.0.48",
            DockhandDecoding.decodeServerVersion("""{"dockhand":"1.0.48","docker":{"version":"27.1.0"}}""")
        )
    }

    @Test
    fun installedVersionBackfillsFromChangelogWhenReportedVersionMissing() {
        val releases = listOf(
            ChangelogEntry(version = "1.0.50", date = null, changes = emptyList()),
            ChangelogEntry(version = "1.0.49", date = null, changes = emptyList())
        )

        assertEquals("1.0.50", DockhandChangelogSupport.installedVersion(null, releases))
        assertEquals("1.0.50", DockhandChangelogSupport.installedVersion("  ", releases))
        assertEquals("1.0.49", DockhandChangelogSupport.installedVersion("1.0.49", releases))
        assertNull(DockhandChangelogSupport.installedVersion(null, emptyList()))
        assertNull(DockhandChangelogSupport.installedVersion(null, null))
    }
}
