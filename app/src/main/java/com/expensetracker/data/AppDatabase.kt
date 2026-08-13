package com.expensetracker.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [Expense::class, Bill::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
}
