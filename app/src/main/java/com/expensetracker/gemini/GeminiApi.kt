package com.expensetracker.gemini

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class GeminiException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Shared HTTP core for all Gemini calls (bill scanning and chat):
 * sends a generateContent request and returns the first candidate's text.
 *
 * The key is read per request via [apiKeyProvider] so a key the user enters in
 * Settings takes effect immediately, with no restart.
 */
class GeminiApi(
    private val apiKeyProvider: () -> String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build(),
) {
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = false
    }

    suspend fun generateText(request: GeminiRequest): String = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider().trim()
        if (apiKey.isBlank()) {
            throw GeminiException(
                "No Gemini API key yet. Open the menu (☰) → Gemini API key and paste your key."
            )
        }

        val httpRequest = Request.Builder()
            .url("$BASE_URL/models/$MODEL:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(json.encodeToString(GeminiRequest.serializer(), request).toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val response = try {
            client.newCall(httpRequest).execute()
        } catch (e: IOException) {
            throw GeminiException("Network error: ${e.message ?: "could not reach Gemini"}", e)
        }

        response.use {
            val bodyText = it.body?.string().orEmpty()
            if (!it.isSuccessful) {
                val apiMessage = runCatching {
                    json.decodeFromString(GeminiErrorEnvelope.serializer(), bodyText).error?.message
                }.getOrNull()
                throw GeminiException(apiMessage ?: "Gemini request failed (HTTP ${it.code})")
            }
            extractText(bodyText)
        }
    }

    /** Split out so unit tests can exercise response handling without HTTP. */
    internal fun extractText(responseBody: String): String {
        val payload = runCatching {
            json.decodeFromString(GeminiResponse.serializer(), responseBody)
        }.getOrElse { throw GeminiException("Unexpected response from Gemini", it) }

        return payload.candidates.firstOrNull()?.content?.parts?.firstNotNullOfOrNull { it.text }
            ?: throw GeminiException("Gemini returned no result")
    }

    companion object {
        const val MODEL = "gemini-3.1-flash-lite"
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
