package com.example.data.local

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class ApiKeyEntry(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val apiKey: String,
    val isEnabled: Boolean = true,
    val cooldownUntilMs: Long = 0L,
    val lastError: String = ""
)

class SecureKeyStore(context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private val prefs = run {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "autoreply_secure_keys",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val _keysFlow = MutableStateFlow(loadKeys())
    val keysFlow: StateFlow<List<ApiKeyEntry>> = _keysFlow.asStateFlow()

    private fun loadKeys(): List<ApiKeyEntry> {
        val raw = prefs.getString(KEY_API_KEYS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<ApiKeyEntry>>(raw) }.getOrDefault(emptyList())
    }

    private fun saveKeys(list: List<ApiKeyEntry>) {
        prefs.edit().putString(KEY_API_KEYS, json.encodeToString(list)).apply()
        _keysFlow.value = list
    }

    fun addKey(label: String, apiKey: String) {
        val trimmed = apiKey.replace(Regex("\\s+"), "")
        if (trimmed.isBlank()) return
        val current = loadKeys().toMutableList()
        current.add(
            ApiKeyEntry(
                label = label.ifBlank { "Key #${current.size + 1}" },
                apiKey = trimmed
            )
        )
        saveKeys(current)
    }

    fun removeKey(id: String) {
        saveKeys(loadKeys().filterNot { it.id == id })
    }

    fun toggleKey(id: String, enabled: Boolean) {
        saveKeys(loadKeys().map { if (it.id == id) it.copy(isEnabled = enabled) else it })
    }

    fun getCandidateKeys(): List<ApiKeyEntry> {
        val now = System.currentTimeMillis()
        val enabled = loadKeys().filter { it.isEnabled && it.apiKey.isNotBlank() }
        val ready = enabled.filter { it.cooldownUntilMs <= now }
        val cooling = enabled.filter { it.cooldownUntilMs > now }.sortedBy { it.cooldownUntilMs }
        return ready + cooling
    }

    fun markKeyCooldown(id: String, error: String, durationMs: Long = 5 * 60 * 1000L) {
        val until = System.currentTimeMillis() + durationMs
        saveKeys(loadKeys().map {
            if (it.id == id) it.copy(cooldownUntilMs = until, lastError = error) else it
        })
    }

    fun clearKeyError(id: String) {
        saveKeys(loadKeys().map {
            if (it.id == id && (it.lastError.isNotEmpty() || it.cooldownUntilMs > 0L)) {
                it.copy(cooldownUntilMs = 0L, lastError = "")
            } else it
        })
    }

    fun clearAll() {
        saveKeys(emptyList())
    }

    companion object {
        private const val KEY_API_KEYS = "gemini_api_keys_json"
    }
}
