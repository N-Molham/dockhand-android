package pro.dockhand.mobile.api

/** Numeric `major.minor.patch` server version parsed from the `/api/system` response. */
data class ServerVersion(val major: Int, val minor: Int, val patch: Int, val prerelease: Boolean) {

    override fun toString(): String = "$major.$minor.$patch"
}

/**
 * Compatibility gate for `GET /api/changelog`.
 *
 * Mirrors the iOS client: the endpoint and `runtime.ownContainer.labels.version`
 * label are verified in official releases from 1.0.4 onward. Unknown or older
 * versions do not trigger a changelog request; a missing version is probed once
 * because the endpoint itself proves support.
 */
object DockhandChangelogSupport {

    val minimumVersion = ServerVersion(1, 0, 4, prerelease = false)

    fun parseVersion(raw: String?): ServerVersion? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        val unprefixed = if (value.startsWith("v") || value.startsWith("V")) value.drop(1) else value
        if (unprefixed.isEmpty()) return null
        val core = unprefixed.substringBefore('-').substringBefore('+')
        val prerelease = unprefixed.contains('-')
        val parts = core.split('.')
        if (parts.size != 3) return null
        if (parts.any { part -> part.isEmpty() || part.any { !it.isDigit() } }) return null
        val major = parts[0].toIntOrNull() ?: return null
        val minor = parts[1].toIntOrNull() ?: return null
        val patch = parts[2].toIntOrNull() ?: return null
        return ServerVersion(major, minor, patch, prerelease)
    }

    fun supportsChangelog(version: String?): Boolean {
        val parsed = parseVersion(version) ?: return false
        if (parsed.major != 1) return parsed.major > 1
        if (parsed.minor != 0) return parsed.minor > 0
        return parsed.patch > minimumVersion.patch ||
            (parsed.patch == minimumVersion.patch && !parsed.prerelease)
    }

    /** True when a read-only changelog probe is allowed because the version is unknown. */
    fun shouldProbe(version: String?): Boolean = version.isNullOrBlank()

    /**
     * Installed version to display: the version reported by `/api/system`, or the newest
     * entry from the server's bundled changelog when the API omits the version (matches iOS).
     */
    fun installedVersion(reported: String?, fallbackEntries: List<ChangelogEntry>?): String? =
        reported?.takeIf { it.isNotBlank() }
            ?: fallbackEntries?.firstOrNull()?.version?.takeIf { it.isNotBlank() }

    fun access(version: String?): ChangelogAccess = when {
        version.isNullOrBlank() -> ChangelogAccess.PROBE
        supportsChangelog(version) -> ChangelogAccess.REQUEST
        else -> ChangelogAccess.UNSUPPORTED
    }
}

enum class ChangelogAccess {
    /** Version parses to >= 1.0.4; the changelog endpoint is expected. */
    REQUEST,

    /** Version is missing; one read-only request verifies endpoint support. */
    PROBE,

    /** Known older or unparseable version; no request is made. */
    UNSUPPORTED
}
