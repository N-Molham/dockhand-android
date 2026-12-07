package pro.dockhand.mobile.data

import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import pro.dockhand.mobile.api.dockhandJson

@Serializable
data class ExportedCredential(
    val token: String = "",
    val headers: Map<String, String> = emptyMap()
)

@Serializable
data class ProfileBundle(
    val profiles: List<ServerProfile> = emptyList(),
    val credentials: Map<String, ExportedCredential> = emptyMap()
)

data class ProfileMergeResult(
    val profiles: List<ServerProfile>,
    val credentials: Map<String, ExportedCredential>
)

class ProfileTransferException(message: String, cause: Throwable? = null) : Exception(message, cause)

object ProfileTransfer {

    const val ENVELOPE_VERSION = 1
    const val KDF_NAME = "PBKDF2WithHmacSHA256"
    const val MIN_ITERATIONS = 100_000
    const val DEFAULT_ITERATIONS = 150_000

    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_LENGTH = 16
    private const val IV_LENGTH = 12
    private const val TAG_LENGTH_BITS = 128
    private const val INVALID_FILE = "This file is not a Dockhand server export."
    private const val WRONG_PASSWORD = "Incorrect password or damaged export file."

    @Serializable
    private data class Envelope(
        val version: Int,
        val kdf: String,
        val iterations: Int,
        val saltB64: String,
        val ivB64: String,
        val ciphertextB64: String
    )

    fun encrypt(
        bundle: ProfileBundle,
        password: String,
        iterations: Int = DEFAULT_ITERATIONS
    ): String {
        if (password.isEmpty()) throw ProfileTransferException("Enter a password.")
        if (iterations < MIN_ITERATIONS) {
            throw ProfileTransferException("Export key derivation is too weak.")
        }
        val random = SecureRandom()
        val salt = ByteArray(SALT_LENGTH).also(random::nextBytes)
        val iv = ByteArray(IV_LENGTH).also(random::nextBytes)
        val plaintext = dockhandJson.encodeToString(ProfileBundle.serializer(), bundle)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            deriveKey(password, salt, iterations),
            GCMParameterSpec(TAG_LENGTH_BITS, iv)
        )
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val envelope = Envelope(
            version = ENVELOPE_VERSION,
            kdf = KDF_NAME,
            iterations = iterations,
            saltB64 = encode(salt),
            ivB64 = encode(iv),
            ciphertextB64 = encode(ciphertext)
        )
        return dockhandJson.encodeToString(Envelope.serializer(), envelope)
    }

    fun decrypt(json: String, password: String): ProfileBundle {
        if (password.isEmpty()) throw ProfileTransferException(WRONG_PASSWORD)
        val envelope = try {
            dockhandJson.decodeFromString(Envelope.serializer(), json)
        } catch (error: Exception) {
            throw ProfileTransferException(INVALID_FILE, error)
        }
        if (envelope.version != ENVELOPE_VERSION) {
            throw ProfileTransferException("Unsupported export version ${envelope.version}.")
        }
        if (envelope.kdf != KDF_NAME) {
            throw ProfileTransferException("Unsupported key derivation ${envelope.kdf}.")
        }
        if (envelope.iterations < MIN_ITERATIONS) {
            throw ProfileTransferException(INVALID_FILE)
        }
        return try {
            val salt = decode(envelope.saltB64)
            val iv = decode(envelope.ivB64)
            val ciphertext = decode(envelope.ciphertextB64)
            if (salt.size != SALT_LENGTH || iv.size != IV_LENGTH) {
                throw ProfileTransferException(INVALID_FILE)
            }
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                deriveKey(password, salt, envelope.iterations),
                GCMParameterSpec(TAG_LENGTH_BITS, iv)
            )
            val plaintext = cipher.doFinal(ciphertext)
            dockhandJson.decodeFromString(
                ProfileBundle.serializer(),
                String(plaintext, Charsets.UTF_8)
            )
        } catch (error: ProfileTransferException) {
            throw error
        } catch (error: AEADBadTagException) {
            throw ProfileTransferException(WRONG_PASSWORD, error)
        } catch (error: GeneralSecurityException) {
            throw ProfileTransferException(WRONG_PASSWORD, error)
        } catch (error: Exception) {
            throw ProfileTransferException(INVALID_FILE, error)
        }
    }

    suspend fun collectBundle(
        profiles: List<ServerProfile>,
        secureStore: SecureStore
    ): ProfileBundle = ProfileBundle(
        profiles = profiles,
        credentials = profiles.associate { profile ->
            profile.id to ExportedCredential(
                token = secureStore.readToken(profile.id),
                headers = secureStore.readCustomHeaders(profile.id)
            )
        }
    )

    fun merge(
        existing: List<ServerProfile>,
        bundle: ProfileBundle,
        generateId: () -> String = { UUID.randomUUID().toString() }
    ): ProfileMergeResult {
        val usedIds = existing.mapTo(mutableSetOf()) { it.id }
        val imported = mutableListOf<ServerProfile>()
        val credentials = linkedMapOf<String, ExportedCredential>()
        bundle.profiles.forEach { profile ->
            var newId = generateId()
            var attempts = 0
            while (newId in usedIds && attempts < 32) {
                newId = generateId()
                attempts += 1
            }
            usedIds += newId
            imported += profile.copy(id = newId)
            bundle.credentials[profile.id]?.let { credentials[newId] = it }
        }
        return ProfileMergeResult(existing + imported, credentials)
    }

    suspend fun importInto(
        preferences: PreferencesRepository,
        secureStore: SecureStore,
        existing: List<ServerProfile>,
        bundle: ProfileBundle
    ): ProfileMergeResult {
        val merged = merge(existing, bundle)
        preferences.saveProfiles(merged.profiles)
        merged.credentials.forEach { (profileId, credential) ->
            secureStore.writeToken(profileId, credential.token)
            secureStore.writeCustomHeaders(profileId, credential.headers)
        }
        return merged
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int) =
        SecretKeySpec(
            SecretKeyFactory.getInstance(KDF_NAME)
                .generateSecret(
                    PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
                )
                .encoded,
            "AES"
        )

    private fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    private fun decode(value: String): ByteArray = Base64.getDecoder().decode(value)
}
