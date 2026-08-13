package com.expensetracker.ui.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.data.ExpenseDao
import com.expensetracker.data.ExpenseDataDigest
import com.expensetracker.gemini.ChatTurn
import com.expensetracker.gemini.GeminiChatService
import com.expensetracker.gemini.GeminiException
import com.expensetracker.ui.util.Money
import java.time.LocalDate
import kotlinx.coroutines.launch

enum class ChatRole { USER, BOT }

data class ChatMessage(
    val role: ChatRole,
    val text: String,
    val isError: Boolean = false,
)

class ChatViewModel(
    private val dao: ExpenseDao,
    private val chat: GeminiChatService,
) : ViewModel() {

    val messages = mutableStateListOf(
        ChatMessage(
            ChatRole.BOT,
            "Hi! Ask me anything about your recorded expenses — totals, categories, months, merchants…",
        )
    )
    var sending by mutableStateOf(false)
        private set

    fun send(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || sending) return

        // History = the successful turns so far, excluding the static greeting.
        val history = messages
            .drop(1)
            .filterNot { it.isError }
            .map { ChatTurn(fromUser = it.role == ChatRole.USER, text = it.text) }

        messages += ChatMessage(ChatRole.USER, trimmed)
        sending = true
        viewModelScope.launch {
            try {
                // Rebuilt every question so answers always reflect the current data.
                val digest = ExpenseDataDigest.build(
                    expenses = dao.getAllExpenses(),
                    bills = dao.getAllBills(),
                    today = LocalDate.now(),
                    currencySymbol = Money.currencySymbol(),
                )
                val answer = chat.ask(digest, history, trimmed)
                messages += ChatMessage(ChatRole.BOT, answer)
            } catch (e: GeminiException) {
                messages += ChatMessage(
                    ChatRole.BOT,
                    e.message ?: "Something went wrong. Try again.",
                    isError = true,
                )
            } finally {
                sending = false
            }
        }
    }
}
