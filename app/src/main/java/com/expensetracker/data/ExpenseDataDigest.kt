package com.expensetracker.data

import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/**
 * Renders the user's expense data as a compact plain-text digest that is sent
 * to Gemini as chat context. Monthly per-category totals always cover the whole
 * history; item-level lines are capped at [maxDetailLines] (most recent first)
 * to bound the prompt size.
 */
object ExpenseDataDigest {

    const val MAX_DETAIL_LINES = 800

    fun build(
        expenses: List<Expense>,
        bills: List<Bill>,
        today: LocalDate,
        currencySymbol: String,
        maxDetailLines: Int = MAX_DETAIL_LINES,
    ): String = buildString {
        appendLine("TODAY: $today")
        appendLine("CURRENCY: $currencySymbol (all amounts below are plain decimal numbers in this currency)")

        if (expenses.isEmpty()) {
            appendLine()
            appendLine("The user has no expenses recorded yet.")
            return@buildString
        }

        val sorted = expenses.sortedWith(
            compareByDescending<Expense> { it.dateEpochDay }.thenByDescending { it.id }
        )
        val merchantByBillId = bills.associate { it.id to it.merchant }

        appendLine()
        appendLine("MONTHLY TOTALS (month | category | total):")
        val byMonth = sorted.groupBy { YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) }
        byMonth.entries.sortedByDescending { it.key }.forEach { (month, monthExpenses) ->
            monthExpenses
                .groupBy { it.category }
                .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
                .entries.sortedByDescending { it.value }
                .forEach { (category, total) ->
                    appendLine("$month | ${category.label} | ${money(total)}")
                }
        }

        appendLine()
        appendLine("MONTH GRAND TOTALS (month | total | expense count):")
        byMonth.entries.sortedByDescending { it.key }.forEach { (month, monthExpenses) ->
            appendLine("$month | ${money(monthExpenses.sumOf { it.amountMinor })} | ${monthExpenses.size}")
        }

        appendLine()
        appendLine("EXPENSE LIST, most recent first (date | description | category | amount | merchant | entry type):")
        sorted.take(maxDetailLines).forEach { expense ->
            val merchant = expense.billId?.let { merchantByBillId[it] }.orEmpty()
            val entryType = if (expense.source == ExpenseSource.SCAN) "scanned bill" else "manual"
            appendLine(
                listOf(
                    LocalDate.ofEpochDay(expense.dateEpochDay).toString(),
                    clean(expense.description.ifBlank { expense.category.label }),
                    expense.category.label,
                    money(expense.amountMinor),
                    clean(merchant),
                    entryType,
                ).joinToString(" | ")
            )
        }
        if (sorted.size > maxDetailLines) {
            appendLine(
                "NOTE: the expense list above is truncated to the $maxDetailLines most recent entries; " +
                    "older entries are covered only by the monthly totals."
            )
        }
    }

    private fun money(minor: Long): String = String.format(Locale.US, "%.2f", minor / 100.0)

    /** Keeps user text from breaking the pipe-separated format. */
    private fun clean(text: String): String = text.replace('|', '/').replace('\n', ' ').trim()
}
