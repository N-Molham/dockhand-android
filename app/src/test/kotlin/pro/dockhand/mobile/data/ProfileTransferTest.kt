package pro.dockhand.mobile.data

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import pro.dockhand.mobile.api.dockhandJson

class ProfileTransferTest {

    private val profiles = listOf(
        ServerProfile(id = "home", name = "Home", baseUrl = "https://home.example.com"),
        ServerProfile(
            id = "lab",
            name = "Lab",
            baseUrl = "http://192.0.2.10:3230",
            allowCleartext = true
        )
    )

    private val bundle = ProfileBundle(
        profiles = profiles,
        credentials = mapOf(
            "home" to ExportedCredential(
                token = "token-home",
                headers = mapOf("X-Api-Key" to "secret")
            ),
            "lab" to ExportedCredential(token = "token-lab")
        )
    )

    @Test
    fun roundTripWithCorrectPassword() {
        val encrypted = ProfileTransfer.encrypt(bundle, "correct horse battery")

        val decrypted = ProfileTransfer.decrypt(encrypted, "correct horse battery")

        assertEquals(bundle, decrypted)
    }

    @Test
    fun wrongPasswordFailsWithClearMessage() {
        val encrypted = ProfileTransfer.encrypt(bundle, "correct horse battery")

        try {
            ProfileTransfer.decrypt(encrypted, "wrong password")
            fail("Expected a ProfileTransferException for a wrong password")
        } catch (error: ProfileTransferException) {
            assertTrue(error.message.orEmpty().contains("Incorrect password"))
        }
    }

    @Test
    fun envelopeJsonHasExpectedFields() {
        val encrypted = ProfileTransfer.encrypt(bundle, "correct horse battery")
        val envelope = dockhandJson.parseToJsonElement(encrypted).jsonObject

        assertEquals(1, envelope.getValue("version").jsonPrimitive.int)
        assertEquals("PBKDF2WithHmacSHA256", envelope.getValue("kdf").jsonPrimitive.content)
        assertTrue(envelope.getValue("iterations").jsonPrimitive.long >= 100_000L)
        assertEquals(16, decodeLength(envelope.getValue("saltB64").jsonPrimitive.content))
        assertEquals(12, decodeLength(envelope.getValue("ivB64").jsonPrimitive.content))
        assertTrue(envelope.getValue("ciphertextB64").jsonPrimitive.content.isNotEmpty())
    }

    @Test
    fun mergeRegeneratesIdsAndCopiesCredentials() {
        val existing = listOf(
            ServerProfile(id = "home", name = "Existing", baseUrl = "https://existing.example.com")
        )

        val merged = ProfileTransfer.merge(existing, bundle) { java.util.UUID.randomUUID().toString() }

        assertEquals(3, merged.profiles.size)
        assertEquals("home", merged.profiles.first().id)
        val imported = merged.profiles.drop(1)
        assertEquals(listOf("Home", "Lab"), imported.map { it.name })
        assertEquals(listOf("https://home.example.com", "http://192.0.2.10:3230"), imported.map { it.baseUrl })
        assertEquals(listOf(false, true), imported.map { it.allowCleartext })
        assertNotEquals("home", imported[0].id)
        assertNotEquals("lab", imported[1].id)
        assertNotEquals(imported[0].id, imported[1].id)
        assertEquals(
            ExportedCredential(token = "token-home", headers = mapOf("X-Api-Key" to "secret")),
            merged.credentials[imported[0].id]
        )
        assertEquals(ExportedCredential(token = "token-lab"), merged.credentials[imported[1].id])
        assertEquals(setOf(imported[0].id, imported[1].id), merged.credentials.keys)
    }

    @Test
    fun collectBundleReadsTokensAndHeadersFromSecureStore() = runTest {
        val secureStore = InMemorySecureStore()
        secureStore.writeToken("home", "token-home")
        secureStore.writeCustomHeaders("home", mapOf("X-Api-Key" to "secret"))
        secureStore.writeToken("lab", "token-lab")

        val collected = ProfileTransfer.collectBundle(profiles, secureStore)

        assertEquals(profiles, collected.profiles)
        assertEquals(
            ExportedCredential(token = "token-home", headers = mapOf("X-Api-Key" to "secret")),
            collected.credentials["home"]
        )
        assertEquals(ExportedCredential(token = "token-lab"), collected.credentials["lab"])
    }

    private fun decodeLength(base64: String): Int =
        java.util.Base64.getDecoder().decode(base64).size
}
