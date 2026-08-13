package com.expensetracker

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.expensetracker.data.ApiKeyStore
import com.expensetracker.data.AppDatabase
import com.expensetracker.data.BillImageStore
import com.expensetracker.data.ExpenseDao
import com.expensetracker.gemini.GeminiApi
import com.expensetracker.gemini.GeminiBillReader
import com.expensetracker.gemini.GeminiChatService

class ExpenseApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Manual dependency wiring - deliberately no DI framework for a single-module app. */
class AppContainer(context: Context) {
    private val database: AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "expenses.db").build()

    val apiKeyStore = ApiKeyStore(context)

    private val geminiApi = GeminiApi(apiKeyProvider = { apiKeyStore.key })

    val expenseDao: ExpenseDao = database.expenseDao()
    val billImageStore = BillImageStore(context)
    val geminiBillReader = GeminiBillReader(geminiApi)
    val geminiChatService = GeminiChatService(geminiApi)
}
