package com.expensetracker.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.expensetracker.ExpenseApp
import com.expensetracker.data.CategoryTotal
import com.expensetracker.data.Expense
import com.expensetracker.data.ExpenseDao
import com.expensetracker.ui.util.Dates.endEpochDay
import com.expensetracker.ui.util.Dates.startEpochDay
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class HomeUiState(
    val month: YearMonth,
    val expenses: List<Expense> = emptyList(),
    val categoryTotals: List<CategoryTotal> = emptyList(),
    val totalMinor: Long = 0,
)

class HomeViewModel(private val dao: ExpenseDao) : ViewModel() {

    private val month = MutableStateFlow(YearMonth.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = month
        .flatMapLatest { m ->
            combine(
                dao.observeExpenses(m.startEpochDay(), m.endEpochDay()),
                dao.observeCategoryTotals(m.startEpochDay(), m.endEpochDay()),
            ) { expenses, totals ->
                HomeUiState(
                    month = m,
                    expenses = expenses,
                    categoryTotals = totals,
                    totalMinor = totals.sumOf { it.totalMinor },
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState(YearMonth.now()))

    fun previousMonth() = month.update { it.minusMonths(1) }
    fun nextMonth() = month.update { it.plusMonths(1) }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ExpenseApp
                HomeViewModel(app.container.expenseDao)
            }
        }
    }
}
