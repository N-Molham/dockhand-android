package pro.dockhand.mobile.data

import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pro.dockhand.mobile.api.dockhandJson

class PersistenceCompatibilityTest {

    private val serializer = ListSerializer(ServerProfile.serializer())

    @Test
    fun legacyProfilesWithoutCleartextFlagStillDecode() {
        val legacy = """[{"id":"p1","name":"Home","baseUrl":"http://192.0.2.10:3230"}]"""

        val profiles = dockhandJson.decodeFromString(serializer, legacy)

        assertEquals(1, profiles.size)
        assertEquals("p1", profiles.first().id)
        assertEquals("Home", profiles.first().name)
        assertEquals("http://192.0.2.10:3230", profiles.first().baseUrl)
        assertFalse(profiles.first().allowCleartext)
    }

    @Test
    fun encodedProfileKeepsStableKeysForFutureVersions() {
        val encoded = dockhandJson.encodeToString(
            serializer,
            listOf(ServerProfile(id = "p1", name = "Home", baseUrl = "https://example.com"))
        )

        assertTrue(encoded.contains("\"id\""))
        assertTrue(encoded.contains("\"name\""))
        assertTrue(encoded.contains("\"baseUrl\""))
    }

    @Test
    fun oldSelectionAndEnvironmentDataShapeUnaffected() {
        val profiles = listOf(ServerProfile(id = "abc", name = "Lab", baseUrl = "http://192.0.2.10:3230"))
        val roundTrip = dockhandJson.decodeFromString(
            serializer,
            dockhandJson.encodeToString(serializer, profiles)
        )

        assertEquals(profiles, roundTrip)
    }
}
