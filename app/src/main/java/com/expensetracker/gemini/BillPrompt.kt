package com.expensetracker.gemini

import com.expensetracker.data.Category
import java.time.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

object BillPrompt {

    fun promptText(today: LocalDate): String = """
        You are reading a photo of a purchase bill/receipt. Extract the data exactly as printed.
        - merchant: the store/business name.
        - date: the purchase date in ISO format (YYYY-MM-DD). Today is $today. If no date is printed, use today's date.
        - currency: 3-letter currency code if identifiable (e.g. INR, USD), otherwise null.
        - total: the final amount actually paid, as a plain decimal number.
        - items: every line item on the bill. For each item give its printed name, its amount as a decimal number,
          and the best matching category from this exact list: ${Category.entries.joinToString(", ") { it.name }}.
          Combine taxes, service charges, tips and delivery fees into a single item named "Taxes & charges",
          using the same category as most of the bill, so that the item amounts add up to the total.
        If a value is unreadable or missing, use null. Respond only with JSON matching the schema.
    """.trimIndent()

    // OpenAPI-style schema for generationConfig.response_schema.
    val responseSchema: JsonObject = buildJsonObject {
        put("type", "OBJECT")
        putJsonObject("properties") {
            putJsonObject("merchant") { put("type", "STRING"); put("nullable", true) }
            putJsonObject("date") { put("type", "STRING"); put("nullable", true) }
            putJsonObject("currency") { put("type", "STRING"); put("nullable", true) }
            putJsonObject("total") { put("type", "NUMBER"); put("nullable", true) }
            putJsonObject("items") {
                put("type", "ARRAY")
                putJsonObject("items") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("name") { put("type", "STRING") }
                        putJsonObject("amount") { put("type", "NUMBER") }
                        putJsonObject("category") {
                            put("type", "STRING")
                            putJsonArray("enum") {
                                Category.entries.forEach { add(it.name) }
                            }
                        }
                    }
                    putJsonArray("required") {
                        add("name")
                        add("amount")
                        add("category")
                    }
                }
            }
        }
        putJsonArray("required") { add("items") }
    }
}
