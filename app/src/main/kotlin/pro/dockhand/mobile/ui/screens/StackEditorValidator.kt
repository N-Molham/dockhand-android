package pro.dockhand.mobile.ui.screens

import org.snakeyaml.engine.v2.api.Load
import org.snakeyaml.engine.v2.api.LoadSettings

class StackEditorValidationException(message: String) : Exception(message)

object StackEditorValidator {

    private val envKeyPattern = Regex("^[A-Za-z_][A-Za-z0-9_]*$")
    private val stackNamePattern = Regex("^[a-z0-9][a-z0-9_-]*$")

    fun validateNewStack(name: String, compose: String, env: String, existingNames: List<String>) {
        if (!stackNamePattern.matches(name)) {
            throw StackEditorValidationException(
                "Use lowercase letters, numbers, hyphens or underscores. Start with a letter or number."
            )
        }
        if (existingNames.any { it.equals(name, ignoreCase = true) }) {
            throw StackEditorValidationException("A stack with this name already exists in this environment.")
        }
        validateCompose(compose)
        val root = try {
            Load(LoadSettings.builder().build()).loadFromString(compose)
        } catch (error: Exception) {
            throw StackEditorValidationException("Invalid YAML: ${error.message ?: "unknown error"}")
        }
        val services = (root as? Map<*, *>)?.get("services") as? Map<*, *>
        if (services.isNullOrEmpty() || services.values.any { it !is Map<*, *> }) {
            throw StackEditorValidationException("Compose must contain a non-empty services mapping.")
        }
        validateEnv(env)
    }

    fun validateCompose(text: String) {
        if (text.trim().isEmpty()) {
            throw StackEditorValidationException("Compose file cannot be empty.")
        }
        try {
            Load(LoadSettings.builder().build()).loadFromString(text)
        } catch (error: Exception) {
            throw StackEditorValidationException("Invalid YAML: ${error.message ?: "unknown error"}")
        }
    }

    fun validateEnv(text: String) {
        text.lines().forEachIndexed { index, rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEachIndexed

            val body = if (trimmed.startsWith("export ")) {
                trimmed.removePrefix("export ")
            } else {
                trimmed
            }

            val separatorIndex = body.indexOf('=')
            if (separatorIndex < 0) {
                throw StackEditorValidationException(
                    "Invalid .env on line ${index + 1}: Missing '=' separator"
                )
            }

            val key = body.substring(0, separatorIndex).trim()
            if (!envKeyPattern.matches(key)) {
                throw StackEditorValidationException(
                    "Invalid .env on line ${index + 1}: Invalid variable name '$key'"
                )
            }
        }
    }
}
