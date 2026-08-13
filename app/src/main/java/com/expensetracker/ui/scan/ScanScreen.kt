package com.expensetracker.ui.scan

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.expensetracker.ExpenseApp
import com.expensetracker.data.Category
import com.expensetracker.ui.util.Dates
import com.expensetracker.ui.util.Money

private const val MILLIS_PER_DAY = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(onDone: () -> Unit) {
    val app = LocalContext.current.applicationContext as ExpenseApp
    val viewModel: ScanViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ScanViewModel(
                    dao = app.container.expenseDao,
                    imageStore = app.container.billImageStore,
                    gemini = app.container.geminiBillReader,
                )
            }
        }
    )

    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(viewModel::onImagePicked) }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success -> if (success) cameraUri?.let(viewModel::onImagePicked) }

    val cancel = {
        viewModel.discard()
        onDone()
    }
    BackHandler(onBack = cancel)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (viewModel.state) {
                            is ScanState.Review -> "Review bill"
                            else -> "Scan bill"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = cancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel")
                    }
                },
            )
        },
    ) { innerPadding ->
        when (val state = viewModel.state) {
            ScanState.Pick -> PickContent(
                modifier = Modifier.padding(innerPadding),
                onTakePhoto = {
                    val uri = app.container.billImageStore.newCameraCaptureUri()
                    cameraUri = uri
                    cameraLauncher.launch(uri)
                },
                onPickGallery = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
            )

            ScanState.Reading -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text("Reading bill with Gemini…", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Extracting items and categories",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            is ScanState.Error -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("⚠️", style = MaterialTheme.typography.displayMedium)
                Spacer(Modifier.height(12.dp))
                Text(
                    state.message,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(24.dp))
                if (state.canRetry) {
                    Button(onClick = viewModel::retry, modifier = Modifier.fillMaxWidth()) {
                        Text("Try again")
                    }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedButton(onClick = viewModel::pickAnother, modifier = Modifier.fillMaxWidth()) {
                    Text("Pick another photo")
                }
            }

            is ScanState.Review -> ReviewContent(
                modifier = Modifier.padding(innerPadding),
                viewModel = viewModel,
                draft = state.draft,
                onSaved = onDone,
            )
        }
    }
}

@Composable
private fun PickContent(
    modifier: Modifier = Modifier,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "Photograph the bill, or pick it from your gallery. " +
                "Gemini will read the items, amounts and categories for you to review.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(32.dp))
        Button(onClick = onTakePhoto, modifier = Modifier.fillMaxWidth()) {
            Text("📷  Take photo")
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onPickGallery, modifier = Modifier.fillMaxWidth()) {
            Text("🖼️  Choose from gallery")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewContent(
    modifier: Modifier = Modifier,
    viewModel: ScanViewModel,
    draft: BillDraft,
    onSaved: () -> Unit,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val currencySymbol = remember { Money.currencySymbol() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            viewModel.importedFile?.let { file ->
                AsyncImage(
                    model = file,
                    contentDescription = "Bill photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            }
        }
        item {
            OutlinedTextField(
                value = draft.merchant,
                onValueChange = { draft.merchant = it },
                label = { Text("Merchant") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedButton(onClick = { showDatePicker = true }) {
                Icon(Icons.Filled.DateRange, contentDescription = null)
                Text("  ${Dates.formatDay(draft.dateEpochDay)}")
            }
        }
        item {
            Text("Items", style = MaterialTheme.typography.titleMedium)
        }
        itemsIndexed(draft.items) { index, item ->
            DraftItemCard(
                item = item,
                currencySymbol = currencySymbol,
                onRemove = { draft.items.removeAt(index) },
            )
        }
        item {
            TextButton(onClick = { draft.items.add(DraftItem("", "", Category.OTHER)) }) {
                Text("＋ Add item")
            }
        }
        item {
            TotalsSummary(draft)
        }
        item {
            Button(
                onClick = { viewModel.save(onSaved) },
                enabled = draft.canSave && !viewModel.saving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (viewModel.saving) "Saving…" else "Save ${draft.items.size} expense(s)")
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = draft.dateEpochDay * MILLIS_PER_DAY,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        draft.dateEpochDay = it / MILLIS_PER_DAY
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun DraftItemCard(
    item: DraftItem,
    currencySymbol: String,
    onRemove: () -> Unit,
) {
    ElevatedCard {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = item.name,
                    onValueChange = { item.name = it },
                    label = { Text("Item") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove item")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = item.amountText,
                    onValueChange = { input ->
                        item.amountText = input.filter { it.isDigit() || it == '.' }
                    },
                    label = { Text("Amount") },
                    prefix = { Text(currencySymbol) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = !item.isValid,
                    modifier = Modifier.width(150.dp),
                )
                Spacer(Modifier.width(12.dp))
                CategoryDropdown(
                    selected = item.category,
                    onSelect = { item.category = it },
                )
            }
        }
    }
}

@Composable
private fun CategoryDropdown(selected: Category, onSelect: (Category) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        AssistChip(
            onClick = { expanded = true },
            label = { Text("${selected.emoji} ${selected.label}") },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Category.entries.forEach { category ->
                DropdownMenuItem(
                    text = { Text("${category.emoji} ${category.label}") },
                    onClick = {
                        onSelect(category)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun TotalsSummary(draft: BillDraft) {
    Column {
        Row {
            Text("Items total", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Text(
                Money.formatMinor(draft.itemsTotalMinor),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        val detected = draft.detectedTotalMinor
        if (detected != null && detected != draft.itemsTotalMinor) {
            Spacer(Modifier.height(4.dp))
            Text(
                "The bill shows ${Money.formatMinor(detected)} — items don't add up. " +
                    "Check the amounts before saving.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
