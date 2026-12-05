package com.example.data.remote

import android.util.Base64
import com.example.data.local.SecureKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ExtractedOrder(
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val product: String = "",
    val quantity: String = "",
    val note: String = ""
)

@Serializable
data class GeminiReplyResult(
    val reply: String = "একটু অপেক্ষা করুন, জানিয়ে দিচ্ছি।",
    val intent: String = "GENERAL",
    val order: ExtractedOrder? = null,
    val leadInterest: String = "",
    val handoverReason: String = "",
    val tokensUsed: Int = 0
)

sealed class GeminiCallOutcome {
    data class Success(val result: GeminiReplyResult) : GeminiCallOutcome()
    data class NoApiKey(val message: String) : GeminiCallOutcome()
    data class NetworkError(val message: String) : GeminiCallOutcome()
    data class ApiFailure(val message: String) : GeminiCallOutcome()
}

data class MediaPayload(
    val mimeType: String,
    val bytes: ByteArray
)

@Singleton
class GeminiApiClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val secureKeyStore: SecureKeyStore
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Volatile
    private var cachedWorkingModel: String? = null

    private val preferredModels = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.5-flash",
        "gemini-3-flash-preview",
        "gemini-flash-latest",
        "gemini-2.5-flash-lite",
        "gemini-2.5-flash"
    )

    private sealed class ModelAttempt {
        data class Success(val result: GeminiReplyResult) : ModelAttempt()
        data class TryNextModel(val error: String) : ModelAttempt()
        data class TryNextKey(val error: String, val cooldownReason: String) : ModelAttempt()
        data class NetworkFailure(val error: String) : ModelAttempt()
    }

    suspend fun generateReply(
        systemPrompt: String,
        userPrompt: String,
        media: MediaPayload? = null
    ): GeminiCallOutcome = withContext(Dispatchers.IO) {
        val candidates = secureKeyStore.getCandidateKeys()
        if (candidates.isEmpty()) {
            return@withContext GeminiCallOutcome.NoApiKey("কোনো সক্রিয় Gemini API Key নেই। অনুগ্রহ করে সেটিংস থেকে Key যোগ করুন।")
        }

        val jsonPayload = buildRequestJson(systemPrompt, userPrompt, media, enforceJsonMode = true)
        val plainPayload by lazy { buildRequestJson(systemPrompt, userPrompt, media, enforceJsonMode = false) }
        var lastError = "অজানা ত্রুটি"
        var hadNetworkFailure = false

        for (keyEntry in candidates) {
            val cleanKey = keyEntry.apiKey.replace(Regex("\\s+"), "")
            if (cleanKey.isBlank()) continue

            val triedModels = LinkedHashSet<String>()
            val initialModels = buildList {
                cachedWorkingModel?.let { add(it) }
                addAll(preferredModels)
            }.distinct()

            var moveToNextKey = false

            for (model in initialModels) {
                triedModels.add(model)
                when (val outcome = executeModelCall(cleanKey, model, jsonPayload) { plainPayload }) {
                    is ModelAttempt.Success -> {
                        cachedWorkingModel = model
                        secureKeyStore.clearKeyError(keyEntry.id)
                        return@withContext GeminiCallOutcome.Success(outcome.result)
                    }
                    is ModelAttempt.TryNextModel -> {
                        if (cachedWorkingModel == model) cachedWorkingModel = null
                        lastError = outcome.error
                    }
                    is ModelAttempt.TryNextKey -> {
                        lastError = outcome.error
                        secureKeyStore.markKeyCooldown(keyEntry.id, outcome.cooldownReason)
                        moveToNextKey = true
                        break
                    }
                    is ModelAttempt.NetworkFailure -> {
                        hadNetworkFailure = true
                        lastError = outcome.error
                        moveToNextKey = true
                        break
                    }
                }
            }

            if (moveToNextKey) continue

            // Dynamic auto-discovery if preferred models returned 404 or had zero free-tier quota
            val discovered = discoverAvailableModels(cleanKey).filterNot { it in triedModels }.take(5)
            for (model in discovered) {
                triedModels.add(model)
                when (val outcome = executeModelCall(cleanKey, model, jsonPayload) { plainPayload }) {
                    is ModelAttempt.Success -> {
                        cachedWorkingModel = model
                        secureKeyStore.clearKeyError(keyEntry.id)
                        return@withContext GeminiCallOutcome.Success(outcome.result)
                    }
                    is ModelAttempt.TryNextModel -> {
                        lastError = outcome.error
                    }
                    is ModelAttempt.TryNextKey -> {
                        lastError = outcome.error
                        secureKeyStore.markKeyCooldown(keyEntry.id, outcome.cooldownReason)
                        break
                    }
                    is ModelAttempt.NetworkFailure -> {
                        hadNetworkFailure = true
                        lastError = outcome.error
                        break
                    }
                }
            }
        }

        if (hadNetworkFailure) {
            GeminiCallOutcome.NetworkError(lastError)
        } else {
            GeminiCallOutcome.ApiFailure(lastError)
        }
    }

    private suspend fun executeModelCall(
        apiKey: String,
        model: String,
        primaryPayload: String,
        fallbackPlainPayload: () -> String
    ): ModelAttempt {
        var payload = primaryPayload
        var triedPlainFallback = false
        var attempt = 0

        while (attempt < 2) {
            attempt++
            try {
                val safeModel = model.removePrefix("models/")
                val url = "$BASE_URL/models/$safeModel:generateContent"
                val request = Request.Builder()
                    .url(url)
                    .header("x-goog-api-key", apiKey)
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                val response = okHttpClient.newCall(request).execute()
                val code = response.code
                val bodyStr = response.body?.string().orEmpty()
                response.close()

                if (code in 200..299) {
                    return ModelAttempt.Success(parseGeminiResponse(bodyStr))
                }

                val apiMsg = extractErrorMessage(bodyStr)
                val formattedErr = if (apiMsg.isNotBlank()) {
                    "HTTP $code ($safeModel): $apiMsg"
                } else {
                    "HTTP $code ($safeModel)"
                }

                return when (code) {
                    404 -> ModelAttempt.TryNextModel(formattedErr)
                    401, 403 -> ModelAttempt.TryNextKey(formattedErr, "অবৈধ বা ব্লকড Key ($code)")
                    429 -> {
                        if (apiMsg.contains("limit: 0", ignoreCase = true)) {
                            ModelAttempt.TryNextModel(formattedErr)
                        } else {
                            ModelAttempt.TryNextKey(formattedErr, "লিমিট শেষ (429)")
                        }
                    }
                    400 -> {
                        val lower = apiMsg.lowercase()
                        when {
                            !triedPlainFallback && (lower.contains("response_mime_type") || lower.contains("json mode")) -> {
                                triedPlainFallback = true
                                payload = fallbackPlainPayload()
                                attempt = 0
                                continue
                            }
                            lower.contains("api key") || lower.contains("api_key") -> {
                                ModelAttempt.TryNextKey(formattedErr, "অবৈধ API Key (400)")
                            }
                            else -> ModelAttempt.TryNextModel(formattedErr)
                        }
                    }
                    in 500..599 -> {
                        if (attempt < 2) {
                            delay(700L * attempt)
                            continue
                        }
                        ModelAttempt.TryNextModel(formattedErr)
                    }
                    else -> ModelAttempt.TryNextModel(formattedErr)
                }
            } catch (e: IOException) {
                if (attempt < 2) {
                    delay(600L)
                    continue
                }
                return ModelAttempt.NetworkFailure(e.localizedMessage ?: "ইন্টারনেট সংযোগ নেই")
            } catch (e: Exception) {
                return ModelAttempt.TryNextModel(e.localizedMessage ?: "পার্সিং ত্রুটি")
            }
        }
        return ModelAttempt.TryNextModel("অজানা ত্রুটি ($model)")
    }

    private fun discoverAvailableModels(apiKey: String): List<String> {
        return runCatching {
            val request = Request.Builder()
                .url("$BASE_URL/models?pageSize=100")
                .header("x-goog-api-key", apiKey)
                .get()
                .build()

            val response = okHttpClient.newCall(request).execute()
            val ok = response.isSuccessful
            val body = response.body?.string().orEmpty()
            response.close()
            if (!ok || body.isBlank()) return emptyList()

            val models = json.parseToJsonElement(body).jsonObject["models"]?.jsonArray ?: return emptyList()
            val excluded = listOf(
                "embedding", "imagen", "veo", "tts", "aqa", "audio",
                "live", "image", "robotics", "computer-use", "deep-research"
            )

            models.mapNotNull { elem ->
                val obj = elem.jsonObject
                val rawName = obj["name"]?.jsonPrimitive?.content?.removePrefix("models/") ?: return@mapNotNull null
                val lower = rawName.lowercase()
                if (!lower.startsWith("gemini")) return@mapNotNull null
                if (excluded.any { lower.contains(it) }) return@mapNotNull null

                val methods = obj["supportedGenerationMethods"]?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.content }
                    .orEmpty()
                if ("generateContent" !in methods) return@mapNotNull null
                rawName
            }.sortedByDescending { scoreModel(it) }
        }.getOrDefault(emptyList())
    }

    private fun scoreModel(model: String): Int {
        val lower = model.lowercase()
        val versionMatch = VERSION_REGEX.find(lower)
        val major = versionMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val minor = versionMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0

        var score = major * 100 + minor * 10
        score += when {
            lower.contains("flash-lite") -> 25
            lower.contains("flash") -> 20
            lower.contains("pro") -> 5
            else -> 0
        }
        if (lower.contains("latest")) score += 8
        if (lower.contains("preview")) score -= 5
        if (lower.contains("exp")) score -= 15
        if (DATED_SUFFIX_REGEX.containsMatchIn(lower)) score -= 3
        return score
    }

    private fun extractErrorMessage(rawBody: String): String {
        if (rawBody.isBlank()) return ""
        return runCatching {
            json.parseToJsonElement(rawBody).jsonObject["error"]
                ?.jsonObject?.get("message")
                ?.jsonPrimitive?.content
                ?.trim()
                ?.take(180)
                .orEmpty()
        }.getOrDefault("")
    }

    private fun buildRequestJson(
        systemPrompt: String,
        userPrompt: String,
        media: MediaPayload?,
        enforceJsonMode: Boolean
    ): String {
        val parts = buildJsonArray {
            add(buildJsonObject { put("text", userPrompt) })
            if (media != null) {
                add(buildJsonObject {
                    put("inlineData", buildJsonObject {
                        put("mimeType", media.mimeType)
                        put("data", Base64.encodeToString(media.bytes, Base64.NO_WRAP))
                    })
                })
            }
        }

        val root = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", systemPrompt) })
                })
            })
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", parts)
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.35)
                put("maxOutputTokens", 1024)
                if (enforceJsonMode) {
                    put("responseMimeType", "application/json")
                }
            })
        }
        return root.toString()
    }

    private fun parseGeminiResponse(rawBody: String): GeminiReplyResult {
        val root = json.parseToJsonElement(rawBody).jsonObject
        val totalTokens = root["usageMetadata"]?.jsonObject?.get("totalTokenCount")?.jsonPrimitive?.intOrNull ?: 0
        val parts = root["candidates"]?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
            .orEmpty()

        val answerText = parts
            .map { it.jsonObject }
            .filter { it["thought"]?.jsonPrimitive?.booleanOrNull != true }
            .mapNotNull { it["text"]?.jsonPrimitive?.content }
            .joinToString("\n")
            .trim()
            .ifBlank {
                parts.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.content?.trim().orEmpty()
            }

        val cleaned = answerText
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val direct = runCatching { json.decodeFromString<GeminiReplyResult>(cleaned) }.getOrNull()
        if (direct != null) return direct.copy(tokensUsed = totalTokens)

        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start >= 0 && end > start) {
            val extracted = runCatching {
                json.decodeFromString<GeminiReplyResult>(cleaned.substring(start, end + 1))
            }.getOrNull()
            if (extracted != null) return extracted.copy(tokensUsed = totalTokens)
        }

        return GeminiReplyResult(
            reply = cleaned.ifBlank { "একটু অপেক্ষা করুন, জানিয়ে দিচ্ছি।" },
            intent = "GENERAL",
            tokensUsed = totalTokens
        )
    }

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val VERSION_REGEX = Regex("""gemini-(\d+)(?:\.(\d+))?""")
        private val DATED_SUFFIX_REGEX = Regex("""-\d{2}-\d{2,4}$|-\d{3}$""")
    }
}
