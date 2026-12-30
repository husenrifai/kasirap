package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transaction_logs")
data class TransactionLogEntity(
    @PrimaryKey val txId: String,
    val timestampMillis: Long,
    val deviceId: String,
    val adminLabel: String,
    val itemsJson: String,
    val itemSummary: String,
    val totalQty: Int,
    val total: Long,
    val bayar: Long,
    val kembalian: Long,
    val syncStatus: String, // "SYNCED", "PENDING", "FAILED"
    val syncMessage: String = "",
)
