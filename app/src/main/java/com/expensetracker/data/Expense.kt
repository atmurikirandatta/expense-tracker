package com.expensetracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ExpenseSource { MANUAL, SCAN }

/**
 * One categorized amount - the unit of all tracking. A manual entry is one
 * Expense; a scanned bill becomes one Expense per line item, linked to a Bill.
 * Amounts are stored in minor units (paise/cents) to avoid float money bugs.
 */
@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val description: String,
    val category: Category,
    val amountMinor: Long,
    val source: ExpenseSource,
    val billId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
