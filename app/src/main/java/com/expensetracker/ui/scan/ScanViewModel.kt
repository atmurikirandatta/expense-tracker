package com.expensetracker.ui.scan

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.data.Bill
import com.expensetracker.data.BillImageStore
import com.expensetracker.data.Category
import com.expensetracker.data.Expense
import com.expensetracker.data.ExpenseDao
import com.expensetracker.data.ExpenseSource
import com.expensetracker.gemini.GeminiBillReader
import com.expensetracker.gemini.GeminiException
import com.expensetracker.gemini.ParsedBill
import com.expensetracker.ui.util.Dates
import com.expensetracker.ui.util.Money
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class DraftItem(name: String, amountText: String, category: Category) {
    var name by mutableStateOf(name)
    var amountText by mutableStateOf(amountText)
    var category by mutableStateOf(category)

    val amountMinor: Long? get() = Money.parseToMinor(amountText)
    val isValid: Boolean get() = (amountMinor ?: 0L) > 0L
}

class BillDraft(
    merchant: String,
    dateEpochDay: Long,
    val detectedTotalMinor: Long?,
    items: List<DraftItem>,
    val rawJson: String,
) {
    var merchant by mutableStateOf(merchant)
    var dateEpochDay by mutableStateOf(dateEpochDay)
    val items: SnapshotStateList<DraftItem> = items.toMutableStateList()

    val itemsTotalMinor: Long get() = items.sumOf { it.amountMinor ?: 0L }
    val canSave: Boolean get() = items.isNotEmpty() && items.all { it.isValid }
}

sealed interface ScanState {
    data object Pick : ScanState
    data object Reading : ScanState
    data class Review(val draft: BillDraft) : ScanState
    data class Error(val message: String, val canRetry: Boolean) : ScanState
}

class ScanViewModel(
    private val dao: ExpenseDao,
    private val imageStore: BillImageStore,
    private val gemini: GeminiBillReader,
) : ViewModel() {

    var state by mutableStateOf<ScanState>(ScanState.Pick)
        private set
    var saving by mutableStateOf(false)
        private set

    private var imported: BillImageStore.ImportedImage? = null
    private var saved = false
    private val json = Json { encodeDefaults = true }

    /** File of the imported photo, for previews. */
    val importedFile: File?
        get() = imported?.let { imageStore.resolve(it.relativePath) }

    fun onImagePicked(uri: Uri) {
        viewModelScope.launch {
            state = ScanState.Reading
            discardImportedFile() // a previously imported photo was abandoned
            val image = runCatching { withContext(Dispatchers.IO) { imageStore.import(uri) } }
                .getOrElse {
                    state = ScanState.Error("Could not read that image. Try another photo.", canRetry = false)
                    return@launch
                }
            imported = image
            readBill(image)
        }
    }

    fun retry() {
        val image = imported ?: run { state = ScanState.Pick; return }
        viewModelScope.launch {
            state = ScanState.Reading
            readBill(image)
        }
    }

    fun pickAnother() {
        state = ScanState.Pick
    }

    private suspend fun readBill(image: BillImageStore.ImportedImage) {
        state = try {
            val parsed = gemini.readBill(image.jpegBytes)
            ScanState.Review(parsed.toDraft())
        } catch (e: GeminiException) {
            ScanState.Error(e.message ?: "Could not read the bill.", canRetry = true)
        }
    }

    private fun ParsedBill.toDraft() = BillDraft(
        merchant = merchant.orEmpty(),
        dateEpochDay = Dates.parseIsoOrToday(date).toEpochDay(),
        detectedTotalMinor = total?.let(Money::minorFromDouble),
        items = items.map {
            DraftItem(
                name = it.name,
                amountText = String.format(Locale.US, "%.2f", it.amount),
                category = Category.fromName(it.category),
            )
        },
        rawJson = json.encodeToString(ParsedBill.serializer(), this),
    )

    fun save(onSaved: () -> Unit) {
        val draft = (state as? ScanState.Review)?.draft ?: return
        val image = imported ?: return
        if (!draft.canSave || saving) return
        viewModelScope.launch {
            saving = true
            dao.insertBillWithExpenses(
                bill = Bill(
                    imagePath = image.relativePath,
                    merchant = draft.merchant.trim(),
                    dateEpochDay = draft.dateEpochDay,
                    totalMinor = draft.itemsTotalMinor,
                    rawJson = draft.rawJson,
                ),
                items = draft.items.map { item ->
                    Expense(
                        dateEpochDay = draft.dateEpochDay,
                        description = item.name.trim().ifBlank { item.category.label },
                        category = item.category,
                        amountMinor = item.amountMinor ?: 0L,
                        source = ExpenseSource.SCAN,
                    )
                },
            )
            saved = true
            saving = false
            onSaved()
        }
    }

    /** Deletes the stored photo if the user leaves without saving. */
    fun discard() {
        if (!saved) discardImportedFile()
    }

    private fun discardImportedFile() {
        if (!saved) {
            imported?.let { imageStore.resolve(it.relativePath).delete() }
            imported = null
        }
    }

    override fun onCleared() {
        discard()
    }
}
