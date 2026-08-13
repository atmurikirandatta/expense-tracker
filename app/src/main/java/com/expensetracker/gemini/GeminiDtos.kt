package com.expensetracker.gemini

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// Request/response shapes for the generateContent REST endpoint.

@Serializable
data class GeminiRequest(
    val contents: List<Content>,
    @SerialName("generation_config") val generationConfig: GenerationConfig,
    @SerialName("system_instruction") val systemInstruction: Content? = null,
)

@Serializable
data class Content(
    val parts: List<Part> = emptyList(),
    val role: String? = null,
)

@Serializable
data class Part(
    val text: String? = null,
    @SerialName("inline_data") val inlineData: InlineData? = null,
)

@Serializable
data class InlineData(
    @SerialName("mime_type") val mimeType: String,
    val data: String,
)

@Serializable
data class GenerationConfig(
    @SerialName("response_mime_type") val responseMimeType: String? = null,
    @SerialName("response_schema") val responseSchema: JsonObject? = null,
    val temperature: Double? = null,
)

@Serializable
data class GeminiResponse(
    val candidates: List<Candidate> = emptyList(),
)

@Serializable
data class Candidate(
    val content: ResponseContent? = null,
    val finishReason: String? = null,
)

@Serializable
data class ResponseContent(
    val parts: List<ResponsePart> = emptyList(),
)

@Serializable
data class ResponsePart(
    val text: String? = null,
)

@Serializable
data class GeminiErrorEnvelope(
    val error: GeminiApiError? = null,
)

@Serializable
data class GeminiApiError(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null,
)
