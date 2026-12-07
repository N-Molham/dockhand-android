package pro.dockhand.mobile.ui.screens

import org.junit.Assert.assertThrows
import org.junit.Test

class StackEditorValidatorTest {

    @Test
    fun validComposePasses() {
        val compose = """
            services:
              web:
                image: nginx:latest
                ports:
                  - "8080:80"
            """.trimIndent()

        StackEditorValidator.validateCompose(compose)
    }

    @Test
    fun emptyComposeFails() {
        assertThrows(StackEditorValidationException::class.java) {
            StackEditorValidator.validateCompose("   \n  ")
        }
    }

    @Test
    fun brokenComposeFails() {
        assertThrows(StackEditorValidationException::class.java) {
            StackEditorValidator.validateCompose("services:\n  web:\n    image: [nginx\n")
        }
    }

    @Test
    fun validEnvPasses() {
        val env = """
            # comment
            IMAGE_TAG=latest

            export PORT=8080
            DB_PASSWORD="secret"
            """.trimIndent()

        StackEditorValidator.validateEnv(env)
    }

    @Test
    fun badEnvKeyFails() {
        assertThrows(StackEditorValidationException::class.java) {
            StackEditorValidator.validateEnv("2BAD=value")
        }
    }

    @Test
    fun envLineWithoutSeparatorFails() {
        assertThrows(StackEditorValidationException::class.java) {
            StackEditorValidator.validateEnv("GOOD=1\nMISSING_SEPARATOR")
        }
    }

    @Test
    fun validNewStackPasses() {
        StackEditorValidator.validateNewStack(
            name = "web-stack",
            compose = "services:\n  web:\n    image: nginx:latest\n",
            env = "TAG=latest",
            existingNames = listOf("other")
        )
    }

    @Test
    fun newStackNameMustBeDnsSafe() {
        assertThrows(StackEditorValidationException::class.java) {
            StackEditorValidator.validateNewStack(
                name = "Web Stack",
                compose = "services:\n  web:\n    image: nginx:latest\n",
                env = "",
                existingNames = emptyList()
            )
        }
    }

    @Test
    fun newStackNameMustNotExistCaseInsensitively() {
        assertThrows(StackEditorValidationException::class.java) {
            StackEditorValidator.validateNewStack(
                name = "web",
                compose = "services:\n  web:\n    image: nginx:latest\n",
                env = "",
                existingNames = listOf("Web")
            )
        }
    }

    @Test
    fun newStackComposeRequiresServicesMapping() {
        assertThrows(StackEditorValidationException::class.java) {
            StackEditorValidator.validateNewStack(
                name = "web",
                compose = "version: \"3\"\n",
                env = "",
                existingNames = emptyList()
            )
        }
    }

    @Test
    fun newStackRejectsInvalidEnv() {
        assertThrows(StackEditorValidationException::class.java) {
            StackEditorValidator.validateNewStack(
                name = "web",
                compose = "services:\n  web:\n    image: nginx:latest\n",
                env = "MISSING_SEPARATOR",
                existingNames = emptyList()
            )
        }
    }
}
