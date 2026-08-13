package com.expensetracker.ui.util

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

object Dates {
    private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy")
    private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy")

    fun YearMonth.startEpochDay(): Long = atDay(1).toEpochDay()
    fun YearMonth.endEpochDay(): Long = atEndOfMonth().toEpochDay()

    fun formatDay(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(dayFormat)
    fun monthTitle(month: YearMonth): String = month.format(monthFormat)

    /** Parses an ISO date (as requested from Gemini); falls back to today. */
    fun parseIsoOrToday(value: String?): LocalDate =
        runCatching { LocalDate.parse(value) }.getOrDefault(LocalDate.now())
}
