package com.expensetracker.gemini

import kotlinx.serialization.Serializable

/** Structured result Gemini returns for a bill photo (matches BillPrompt.responseSchema). */
@Serializable
data class ParsedBill(
    val merchant: String? = null,
    val date: String? = null,
    val currency: String? = null,
    val total: Double? = null,
    val items: List<ParsedItem> = emptyList(),
)

@Serializable
data class ParsedItem(
    val name: String,
    val amount: Double,
    val category: String = "OTHER",
)
