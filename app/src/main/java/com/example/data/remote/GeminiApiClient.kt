package com.example.data.remote

import android.util.Base64
import com.example.data.local.SecureKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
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
    val reply: String,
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

        val requestPayload = buildRequestJson(systemPrompt, userPrompt, media)
        var lastError = "অজানা ত্রুটি"
        var hadNetworkFailure = false

        for (keyEntry in candidates) {
            var attempt = 0
            while (attempt < 2) {
                attempt++
                try {
                    val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${keyEntry.apiKey}"
                    val request = Request.Builder()
                        .url(url)
                        .post(requestPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()

                    val response = okHttpClient.newCall(request).execute()
                    val code = response.code
                    val bodyStr = response.body?.string().orEmpty()
                    response.close()

                    if (code in 200..299) {
                        secureKeyStore.clearKeyError(keyEntry.id)
                        val parsed = parseGeminiResponse(bodyStr)
                        return@withContext GeminiCallOutcome.Success(parsed)
                    }

                    lastError = "HTTP $code"
                    if (code == 429 || code == 403 || code == 401 || code == 400) {
                        val reason = if (code == 429) "লিমিট শেষ (429)" else "অবৈধ বা ব্লকড Key ($code)"
                        secureKeyStore.markKeyCooldown(keyEntry.id, reason)
                        break // Move immediately to next API key
                    }

                    if (code >= 500 && attempt < 2) {
                        delay(700L * attempt)
                    } else {
                        break
                    }
                } catch (e: IOException) {
                    hadNetworkFailure = true
                    lastError = e.localizedMessage ?: "ইন্টারনেট সংযোগ নেই"
                    if (attempt < 2) delay(600L)
                } catch (e: Exception) {
                    lastError = e.localizedMessage ?: "পার্সিং ত্রুটি"
                    break
                }
            }
        }

        if (hadNetworkFailure) {
            GeminiCallOutcome.NetworkError(lastError)
        } else {
            GeminiCallOutcome.ApiFailure(lastError)
        }
    }

    private fun buildRequestJson(
        systemPrompt: String,
        userPrompt: String,
        media: MediaPayload?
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
                put("maxOutputTokens", 420)
                put("responseMimeType", "application/json")
            })
        }
        return root.toString()
    }

    private fun parseGeminiResponse(rawBody: String): GeminiReplyResult {
        val root = json.parseToJsonElement(rawBody).jsonObject
        val totalTokens = root["usageMetadata"]?.jsonObject?.get("totalTokenCount")?.jsonPrimitive?.intOrNull ?: 0
        val text = root["candidates"]?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("text")?.jsonPrimitive?.content
            ?.trim()
            .orEmpty()

        val cleanedJson = text
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        return try {
            val parsed = json.decodeFromString<GeminiReplyResult>(cleanedJson)
            parsed.copy(tokensUsed = totalTokens)
        } catch (_: Exception) {
            GeminiReplyResult(
                reply = text.ifBlank { "একটু অপেক্ষা করুন, জানিয়ে দিচ্ছি।" },
                intent = "GENERAL",
                tokensUsed = totalTokens
            )
        }
    }
}
