package pro.dockhand.mobile.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import pro.dockhand.mobile.api.DashboardEnvironmentSnapshot
import pro.dockhand.mobile.api.DashboardHostSnapshot

class DashboardSnapshotCacheTest {

    private val snapshot = DashboardEnvironmentSnapshot(
        id = 2,
        name = "Prod",
        port = 3230,
        online = true,
        containers = DashboardEnvironmentSnapshot.Containers(
            total = 12,
            running = 9,
            stopped = 2,
            paused = 1,
            restarting = 0,
            unhealthy = 1,
            pendingUpdates = 3
        ),
        images = DashboardEnvironmentSnapshot.Images(total = 7, totalSize = 1_048_576),
        volumes = DashboardEnvironmentSnapshot.Volumes(total = 4, totalSize = 2_048),
        networks = DashboardEnvironmentSnapshot.Networks(total = 3),
        stacks = DashboardEnvironmentSnapshot.Stacks(total = 2, running = 1, stopped = 1),
        metrics = DashboardEnvironmentSnapshot.Metrics(
            cpuPercent = 12.5,
            memoryPercent = 41.25,
            memoryUsed = 1024,
            memoryTotal = 4096
        ),
        events = DashboardEnvironmentSnapshot.Events(total = 100, today = 5)
    )

    private val host = DashboardHostSnapshot(
        dockhand = DashboardHostSnapshot.Dockhand(
            version = "1.0.50",
            runtime = "node",
            database = "sqlite"
        ),
        docker = DashboardHostSnapshot.Docker(
            version = "27.1.0",
            apiVersion = "1.46",
            os = "linux",
            arch = "amd64",
            kernelVersion = "6.8",
            serverVersion = "27.1.0",
            connectionType = "socket",
            socketPath = "/var/run/docker.sock"
        ),
        host = DashboardHostSnapshot.Host(
            name = "home",
            cpus = 8,
            memory = 16_000_000_000,
            storageDriver = "overlay2"
        )
    )

    @Test
    fun snapshotRoundTripsThroughJson() {
        val json = DashboardSnapshotCache.encodeSnapshot(snapshot)

        val decoded = DashboardSnapshotCache.decodeSnapshot(json)

        assertEquals(snapshot, decoded)
    }

    @Test
    fun hostRoundTripsThroughJson() {
        val json = DashboardSnapshotCache.encodeHost(host)

        val decoded = DashboardSnapshotCache.decodeHost(json)

        assertEquals(host, decoded)
    }

    @Test
    fun cachedSnapshotKeepsLastUpdatedTimestamp() {
        val cached = CachedDashboardSnapshot(
            snapshot = snapshot,
            host = host,
            lastUpdatedAt = 1_790_000_000_000L
        )

        assertEquals(1_790_000_000_000L, cached.lastUpdatedAt)
        assertEquals("1.0.50", cached.host?.dockhand?.version)
    }

    @Test
    fun missingOrCorruptJsonDecodesToNull() {
        assertNull(DashboardSnapshotCache.decodeSnapshot(null))
        assertNull(DashboardSnapshotCache.decodeSnapshot(""))
        assertNull(DashboardSnapshotCache.decodeSnapshot("not json"))
        assertNull(DashboardSnapshotCache.decodeHost("   "))
        assertNull(DashboardSnapshotCache.decodeHost("not json"))
    }

    @Test
    fun decodedSnapshotToleratesMissingOptionalSections() {
        val decoded = DashboardSnapshotCache.decodeSnapshot("""{"id":9,"name":"Lab"}""")

        assertEquals(9, decoded?.id)
        assertEquals("Lab", decoded?.name)
        assertFalse(decoded!!.online)
        assertEquals(0, decoded.containers.total)
        assertEquals(0.0, decoded.metrics.cpuPercent, 0.0)
    }
}
