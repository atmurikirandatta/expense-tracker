package com.expensetracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class CategoryTotal(val category: Category, val totalMinor: Long)

@Dao
interface ExpenseDao {

    @Insert
    suspend fun insertExpense(expense: Expense): Long

    @Insert
    suspend fun insertExpenses(expenses: List<Expense>)

    @Update
    suspend fun updateExpense(expense: Expense)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpense(id: Long)

    @Insert
    suspend fun insertBill(bill: Bill): Long

    @Transaction
    suspend fun insertBillWithExpenses(bill: Bill, items: List<Expense>): Long {
        val billId = insertBill(bill)
        insertExpenses(items.map { it.copy(billId = billId) })
        return billId
    }

    @Query(
        "SELECT * FROM expenses WHERE dateEpochDay BETWEEN :startDay AND :endDay " +
            "ORDER BY dateEpochDay DESC, id DESC"
    )
    fun observeExpenses(startDay: Long, endDay: Long): Flow<List<Expense>>

    @Query(
        "SELECT category, SUM(amountMinor) AS totalMinor FROM expenses " +
            "WHERE dateEpochDay BETWEEN :startDay AND :endDay " +
            "GROUP BY category ORDER BY totalMinor DESC"
    )
    fun observeCategoryTotals(startDay: Long, endDay: Long): Flow<List<CategoryTotal>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    fun observeExpense(id: Long): Flow<Expense?>

    @Query("SELECT * FROM bills WHERE id = :id")
    suspend fun getBill(id: Long): Bill?

    // Chat context: the digest builder loads everything and aggregates in Kotlin.
    @Query("SELECT * FROM expenses ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getAllExpenses(): List<Expense>

    @Query("SELECT * FROM bills")
    suspend fun getAllBills(): List<Bill>
}
