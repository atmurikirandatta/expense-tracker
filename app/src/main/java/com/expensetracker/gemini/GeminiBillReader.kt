package com.expensetracker.gemini

import java.time.LocalDate
import java.util.Base64

/**
 * Sends a bill photo to Gemini and returns the structured extraction,
 * enforced by a JSON response schema.
 */
class GeminiBillReader(private val api: GeminiApi) {

    suspend fun readBill(jpegBytes: ByteArray): ParsedBill {
        val request = GeminiRequest(
            contents = listOf(
                Content(
                    parts = listOf(
                        Part(inlineData = InlineData("image/jpeg", Base64.getEncoder().encodeToString(jpegBytes))),
                        Part(text = BillPrompt.promptText(LocalDate.now())),
                    )
                )
            ),
            generationConfig = GenerationConfig(
                responseMimeType = "application/json",
                responseSchema = BillPrompt.responseSchema,
                temperature = 0.1,
            ),
        )
        return decodeBill(api.generateText(request))
    }

    private fun decodeBill(text: String): ParsedBill = runCatching {
        api.json.decodeFromString(ParsedBill.serializer(), text)
    }.getOrElse { throw GeminiException("Could not parse the bill data from Gemini's response", it) }

    /** For unit tests: full generateContent envelope -> ParsedBill, without HTTP. */
    internal fun parseBillJson(responseBody: String): ParsedBill = decodeBill(api.extractText(responseBody))
}
