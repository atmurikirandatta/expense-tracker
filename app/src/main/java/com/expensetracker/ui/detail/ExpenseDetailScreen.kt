package com.expensetracker.ui.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.expensetracker.ExpenseApp
import com.expensetracker.data.Bill
import com.expensetracker.data.BillImageStore
import com.expensetracker.data.Expense
import com.expensetracker.data.ExpenseDao
import com.expensetracker.data.ExpenseSource
import com.expensetracker.ui.components.CategoryBadge
import com.expensetracker.ui.util.Dates
import com.expensetracker.ui.util.Money
import java.io.File
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DetailUiState(
    val loaded: Boolean = false,
    val expense: Expense? = null,
    val bill: Bill? = null,
    val billImage: File? = null,
)

class ExpenseDetailViewModel(
    private val dao: ExpenseDao,
    imageStore: BillImageStore,
    expenseId: Long,
) : ViewModel() {

    val uiState: StateFlow<DetailUiState> = dao.observeExpense(expenseId)
        .map { expense ->
            val bill = expense?.billId?.let { dao.getBill(it) }
            DetailUiState(
                loaded = true,
                expense = expense,
                bill = bill,
                billImage = bill?.let { imageStore.resolve(it.imagePath) },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState())

    fun delete(expense: Expense, onDeleted: () -> Unit) {
        viewModelScope.launch {
            dao.deleteExpense(expense.id)
            onDeleted()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDetailScreen(
    expenseId: Long,
    onEdit: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as ExpenseApp
    val viewModel: ExpenseDetailViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ExpenseDetailViewModel(app.container.expenseDao, app.container.billImageStore, expenseId)
            }
        }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    val expense = state.expense

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Expense") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (expense != null) {
                        IconButton(onClick = { onEdit(expense.id) }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit")
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (expense == null) {
            // Deleted or not found; nothing to show.
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(expense.category, size = 48)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        Money.formatMinor(expense.amountMinor),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        expense.category.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            DetailRow("Description", expense.description.ifBlank { "—" })
            DetailRow("Date", Dates.formatDay(expense.dateEpochDay))
            DetailRow(
                "Added",
                if (expense.source == ExpenseSource.SCAN) "From a scanned bill 📷" else "Manually"
            )

            val bill = state.bill
            if (bill != null) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                DetailRow("Merchant", bill.merchant.ifBlank { "—" })
                DetailRow("Bill total", Money.formatMinor(bill.totalMinor))
                state.billImage?.let { file ->
                    Spacer(Modifier.height(12.dp))
                    AsyncImage(
                        model = file,
                        contentDescription = "Bill photo",
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp)),
                    )
                }
            }
        }
    }

    if (confirmDelete && expense != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete expense?") },
            text = { Text("\"${expense.description.ifBlank { expense.category.label }}\" (${Money.formatMinor(expense.amountMinor)}) will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete(expense, onDeleted = onBack)
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 6.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(110.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
