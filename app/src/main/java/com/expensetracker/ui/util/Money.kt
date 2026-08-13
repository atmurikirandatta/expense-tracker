package com.expensetracker.ui.util

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.roundToLong

object Money {

    /** Currency symbol for the device locale, e.g. "₹" or "$". */
    fun currencySymbol(locale: Locale = Locale.getDefault()): String =
        runCatching { Currency.getInstance(locale).getSymbol(locale) }.getOrDefault("")

    /** Formats minor units (paise/cents) with the device locale's currency symbol. */
    fun formatMinor(minor: Long, locale: Locale = Locale.getDefault()): String =
        NumberFormat.getCurrencyInstance(locale).format(minor / 100.0)

    /**
     * Parses user/bill text like "1,234.50", "₹ 1234", "$12.99" into minor units.
     * Returns null when no valid amount can be read.
     */
    fun parseToMinor(input: String): Long? {
        val cleaned = input.filter { it.isDigit() || it == '.' }
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        return (value * 100).roundToLong()
    }

    fun minorFromDouble(value: Double): Long = (value * 100).roundToLong()
}
