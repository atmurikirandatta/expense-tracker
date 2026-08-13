package com.expensetracker

import com.expensetracker.data.Category
import com.expensetracker.gemini.GeminiApi
import com.expensetracker.gemini.GeminiBillReader
import com.expensetracker.gemini.GeminiException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Exercises response parsing against golden Gemini generateContent payloads,
 * without any HTTP. The inner `text` part is the JSON the response schema enforces.
 */
class BillParseTest {

    private val reader = GeminiBillReader(GeminiApi(apiKeyProvider = { "test-key" }))

    private fun envelope(billJson: String): String {
        val escaped = billJson
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
        return """
            {
              "candidates": [
                {
                  "content": { "parts": [ { "text": "$escaped" } ], "role": "model" },
                  "finishReason": "STOP"
                }
              ],
              "usageMetadata": { "promptTokenCount": 1290, "candidatesTokenCount": 120 },
              "modelVersion": "gemini-3.1-flash-lite"
            }
        """.trimIndent()
    }

    @Test
    fun `parses a full grocery bill`() {
        val bill = reader.parseBillJson(
            envelope(
                """
                {
                  "merchant": "Big Bazaar",
                  "date": "2026-07-12",
                  "currency": "INR",
                  "total": 1385.50,
                  "items": [
                    {"name": "Basmati rice 5kg", "amount": 620.00, "category": "GROCERIES"},
                    {"name": "Shampoo", "amount": 245.50, "category": "SHOPPING"},
                    {"name": "Taxes & charges", "amount": 520.00, "category": "GROCERIES"}
                  ]
                }
                """.trimIndent()
            )
        )

        assertEquals("Big Bazaar", bill.merchant)
        assertEquals("2026-07-12", bill.date)
        assertEquals(3, bill.items.size)
        assertEquals("GROCERIES", bill.items[0].category)
        assertEquals(620.00, bill.items[0].amount, 0.0001)
    }

    @Test
    fun `tolerates missing optional fields`() {
        val bill = reader.parseBillJson(
            envelope("""{"items": [{"name": "Coffee", "amount": 3.5, "category": "FOOD"}]}""")
        )
        assertNull(bill.merchant)
        assertNull(bill.total)
        assertEquals(1, bill.items.size)
    }

    @Test
    fun `unknown category falls back to OTHER`() {
        assertEquals(Category.OTHER, Category.fromName("SNACKS"))
        assertEquals(Category.OTHER, Category.fromName(null))
        assertEquals(Category.GROCERIES, Category.fromName("groceries"))
    }

    @Test
    fun `empty candidates raise a readable error`() {
        assertThrows(GeminiException::class.java) {
            reader.parseBillJson("""{"candidates": []}""")
        }
    }

    @Test
    fun `malformed bill json raises a readable error`() {
        assertThrows(GeminiException::class.java) {
            reader.parseBillJson(envelope("""{"items": [{"name": "broken"""))
        }
    }
}
