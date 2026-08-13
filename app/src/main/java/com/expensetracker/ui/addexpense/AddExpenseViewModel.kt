package com.expensetracker.ui.addexpense

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.data.Category
import com.expensetracker.data.Expense
import com.expensetracker.data.ExpenseDao
import com.expensetracker.data.ExpenseSource
import com.expensetracker.ui.util.Money
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Backs both "add" (expenseId == 0) and "edit" (expenseId > 0) modes. */
class AddExpenseViewModel(
    private val dao: ExpenseDao,
    private val expenseId: Long,
) : ViewModel() {

    var amountText by mutableStateOf("")
    var category by mutableStateOf<Category?>(null)
    var dateEpochDay by mutableStateOf(LocalDate.now().toEpochDay())
    var description by mutableStateOf("")

    val isEdit: Boolean get() = expenseId > 0
    private var original: Expense? = null

    init {
        if (isEdit) {
            viewModelScope.launch {
                dao.observeExpense(expenseId).first()?.let { expense ->
                    original = expense
                    // Locale.US keeps the decimal point that parseToMinor expects.
                    amountText = String.format(Locale.US, "%.2f", expense.amountMinor / 100.0)
                    category = expense.category
                    dateEpochDay = expense.dateEpochDay
                    description = expense.description
                }
            }
        }
    }

    val canSave: Boolean
        get() = category != null && (Money.parseToMinor(amountText) ?: 0L) > 0L

    fun save(onSaved: () -> Unit) {
        val amountMinor = Money.parseToMinor(amountText) ?: return
        val selectedCategory = category ?: return
        viewModelScope.launch {
            val existing = original
            if (existing != null) {
                dao.updateExpense(
                    existing.copy(
                        amountMinor = amountMinor,
                        category = selectedCategory,
                        dateEpochDay = dateEpochDay,
                        description = description.trim(),
                    )
                )
            } else {
                dao.insertExpense(
                    Expense(
                        dateEpochDay = dateEpochDay,
                        description = description.trim(),
                        category = selectedCategory,
                        amountMinor = amountMinor,
                        source = ExpenseSource.MANUAL,
                    )
                )
            }
            onSaved()
        }
    }
}
