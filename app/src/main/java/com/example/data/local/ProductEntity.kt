package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val kodeQr: String,
    val nama: String,
    val harga: Long,
    val satuan: String = "pcs",
    val stok: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)
