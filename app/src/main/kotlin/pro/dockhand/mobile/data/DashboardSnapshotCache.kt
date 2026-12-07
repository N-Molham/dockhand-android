package pro.dockhand.mobile.data

import pro.dockhand.mobile.api.DashboardEnvironmentSnapshot
import pro.dockhand.mobile.api.DashboardHostSnapshot
import pro.dockhand.mobile.api.dockhandJson

/** Dashboard state restored from preferences before the network request. */
data class CachedDashboardSnapshot(
    val snapshot: DashboardEnvironmentSnapshot,
    val host: DashboardHostSnapshot? = null,
    val lastUpdatedAt: Long? = null
)

/**
 * Serializes the dashboard snapshots persisted between app launches.
 *
 * Entries are stored as independent preference keys (snapshot, host, updatedAt)
 * so older installs keep a snapshot-only cache and new keys can fail to decode
 * without discarding the rest of the cache.
 */
object DashboardSnapshotCache {

    fun encodeSnapshot(snapshot: DashboardEnvironmentSnapshot): String =
        dockhandJson.encodeToString(DashboardEnvironmentSnapshot.serializer(), snapshot)

    fun decodeSnapshot(json: String?): DashboardEnvironmentSnapshot? {
        if (json.isNullOrBlank()) return null
        return try {
            dockhandJson.decodeFromString(DashboardEnvironmentSnapshot.serializer(), json)
        } catch (error: Exception) {
            null
        }
    }

    fun encodeHost(host: DashboardHostSnapshot): String =
        dockhandJson.encodeToString(DashboardHostSnapshot.serializer(), host)

    fun decodeHost(json: String?): DashboardHostSnapshot? {
        if (json.isNullOrBlank()) return null
        return try {
            dockhandJson.decodeFromString(DashboardHostSnapshot.serializer(), json)
        } catch (error: Exception) {
            null
        }
    }
}
