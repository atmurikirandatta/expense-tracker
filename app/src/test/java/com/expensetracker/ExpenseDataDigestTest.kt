package com.expensetracker

import com.expensetracker.data.Bill
import com.expensetracker.data.Category
import com.expensetracker.data.Expense
import com.expensetracker.data.ExpenseDataDigest
import com.expensetracker.data.ExpenseSource
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseDataDigestTest {

    private val today = LocalDate.of(2026, 7, 15)

    private fun expense(
        id: Long,
        date: LocalDate,
        description: String,
        category: Category,
        amountMinor: Long,
        source: ExpenseSource = ExpenseSource.MANUAL,
        billId: Long? = null,
    ) = Expense(
        id = id,
        dateEpochDay = date.toEpochDay(),
        description = description,
        category = category,
        amountMinor = amountMinor,
        source = source,
        billId = billId,
    )

    @Test
    fun `aggregates monthly totals per category`() {
        val digest = ExpenseDataDigest.build(
            expenses = listOf(
                expense(1, LocalDate.of(2026, 7, 2), "Rice", Category.GROCERIES, 62000),
                expense(2, LocalDate.of(2026, 7, 9), "Milk", Category.GROCERIES, 8000),
                expense(3, LocalDate.of(2026, 7, 10), "Lunch", Category.FOOD, 24000),
                expense(4, LocalDate.of(2026, 6, 20), "Bus pass", Category.TRANSPORT, 50000),
            ),
            bills = emptyList(),
            today = today,
            currencySymbol = "₹",
        )

        assertTrue(digest.contains("2026-07 | Groceries | 700.00"))
        assertTrue(digest.contains("2026-07 | Food & Dining | 240.00"))
        assertTrue(digest.contains("2026-06 | Transport | 500.00"))
        assertTrue(digest.contains("2026-07 | 940.00 | 3"))
        assertTrue(digest.contains("2026-06 | 500.00 | 1"))
        assertTrue(digest.contains("TODAY: 2026-07-15"))
    }

    @Test
    fun `annotates scanned expenses with the bill merchant`() {
        val digest = ExpenseDataDigest.build(
            expenses = listOf(
                expense(
                    1, LocalDate.of(2026, 7, 12), "Shampoo", Category.SHOPPING, 24550,
                    source = ExpenseSource.SCAN, billId = 7,
                ),
            ),
            bills = listOf(
                Bill(id = 7, imagePath = "bills/x.jpg", merchant = "Big Bazaar",
                    dateEpochDay = 0, totalMinor = 0, rawJson = "{}"),
            ),
            today = today,
            currencySymbol = "₹",
        )

        assertTrue(digest.contains("2026-07-12 | Shampoo | Shopping | 245.50 | Big Bazaar | scanned bill"))
    }

    @Test
    fun `caps the detail list and says so`() {
        val many = (1..5L).map {
            expense(it, LocalDate.of(2026, 7, it.toInt()), "Item $it", Category.OTHER, 1000)
        }
        val digest = ExpenseDataDigest.build(
            expenses = many,
            bills = emptyList(),
            today = today,
            currencySymbol = "₹",
            maxDetailLines = 2,
        )

        assertTrue(digest.contains("truncated to the 2 most recent"))
        // Most recent kept, oldest dropped from the detail list.
        assertTrue(digest.contains("2026-07-05 | Item 5"))
        assertFalse(digest.contains("2026-07-01 | Item 1"))
        // ...but month totals still cover everything.
        assertTrue(digest.contains("2026-07 | 50.00 | 5"))
    }

    @Test
    fun `states clearly when there is no data`() {
        val digest = ExpenseDataDigest.build(
            expenses = emptyList(),
            bills = emptyList(),
            today = today,
            currencySymbol = "₹",
        )
        assertTrue(digest.contains("no expenses recorded yet"))
    }
}
