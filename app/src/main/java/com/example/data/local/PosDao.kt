package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PosDao {
    @Query("SELECT * FROM products ORDER BY nama COLLATE NOCASE ASC")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE kodeQr = :kode LIMIT 1")
    suspend fun getProductByCode(kode: String): ProductEntity?

    @Query("SELECT COUNT(*) FROM products")
    suspend fun getProductCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(products: List<ProductEntity>)

    @Query("DELETE FROM products WHERE kodeQr = :kode")
    suspend fun deleteProductByCode(kode: String)

    @Transaction
    suspend fun replaceProduct(oldKode: String, product: ProductEntity) {
        if (oldKode.isNotBlank() && oldKode != product.kodeQr) {
            deleteProductByCode(oldKode)
        }
        upsertProduct(product)
    }

    @Query("DELETE FROM products")
    suspend fun clearProducts()

    @Transaction
    suspend fun replaceAllProducts(products: List<ProductEntity>) {
        clearProducts()
        if (products.isNotEmpty()) {
            upsertProducts(products)
        }
    }

    @Query("SELECT * FROM transaction_logs ORDER BY timestampMillis DESC")
    fun observeAllTransactions(): Flow<List<TransactionLogEntity>>

    @Query("SELECT * FROM transaction_logs WHERE syncStatus != 'SYNCED' ORDER BY timestampMillis ASC")
    suspend fun getPendingTransactions(): List<TransactionLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(log: TransactionLogEntity)

    @Query("UPDATE transaction_logs SET syncStatus = :status, syncMessage = :message WHERE txId = :txId")
    suspend fun updateSyncStatus(txId: String, status: String, message: String)
}
