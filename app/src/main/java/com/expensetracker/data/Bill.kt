package com.expensetracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One scanned receipt. imagePath is relative to the app's filesDir
 * (e.g. "bills/bill-<uuid>.jpg") so backups/restores keep working.
 */
@Entity(tableName = "bills")
data class Bill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val imagePath: String,
    val merchant: String,
    val dateEpochDay: Long,
    val totalMinor: Long,
    val rawJson: String,
    val createdAt: Long = System.currentTimeMillis(),
)
