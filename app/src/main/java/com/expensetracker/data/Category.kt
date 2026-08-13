package com.expensetracker.data

import androidx.compose.ui.graphics.Color

/**
 * Fixed set of expense categories. The enum names are also the vocabulary
 * Gemini is allowed to classify bill items into (see BillPrompt).
 */
enum class Category(val label: String, val emoji: String, val color: Color) {
    FOOD("Food & Dining", "🍔", Color(0xFFE65100)),
    GROCERIES("Groceries", "🛒", Color(0xFF2E7D32)),
    TRANSPORT("Transport", "🚌", Color(0xFF1565C0)),
    SHOPPING("Shopping", "🛍️", Color(0xFFAD1457)),
    BILLS_UTILITIES("Bills & Utilities", "🧾", Color(0xFF00838F)),
    ENTERTAINMENT("Entertainment", "🎬", Color(0xFF6A1B9A)),
    HEALTH("Health", "🏥", Color(0xFFC62828)),
    TRAVEL("Travel", "✈️", Color(0xFF283593)),
    EDUCATION("Education", "📚", Color(0xFF4E342E)),
    OTHER("Other", "📦", Color(0xFF546E7A));

    companion object {
        fun fromName(value: String?): Category =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: OTHER
    }
}
