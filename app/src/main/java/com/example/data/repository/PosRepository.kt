package com.example.data.repository

import com.example.data.local.AppPreferences
import com.example.data.local.PosDao
import com.example.data.local.ProductEntity
import com.example.data.local.TransactionLogEntity
import com.example.data.model.AppSettings
import com.example.data.model.CartItem
import com.example.data.model.CartJsonCodec
import com.example.data.model.PushResult
import com.example.data.model.ReceiptData
import com.example.data.model.SyncResult
import com.example.data.remote.GoogleSheetsApiClient
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.flow.Flow

class PosRepository(
    private val dao: PosDao,
    private val prefs: AppPreferences,
    private val api: GoogleSheetsApiClient,
) {
    val productsFlow: Flow<List<ProductEntity>> = dao.observeAllProducts()
    val transactionsFlow: Flow<List<TransactionLogEntity>> = dao.observeAllTransactions()
    val settingsFlow: Flow<AppSettings> = prefs.settingsFlow

    fun isValidAppsScriptUrl(url: String): Boolean = api.isValidAppsScriptUrl(url)

    suspend fun getProductByCode(code: String): ProductEntity? = dao.getProductByCode(code.trim())

    suspend fun lockInitialDeviceId(deviceId: String, storeName: String?, initialUrl: String?) {
        prefs.lockInitialDeviceId(deviceId, storeName, initialUrl)
    }

    suspend fun saveStoreName(storeName: String) = prefs.updateStoreName(storeName)

    suspend fun saveAppsScriptUrl(url: String) = prefs.updateAppsScriptUrl(url)

    suspend fun saveSettingsPin(pin: String) = prefs.updateSettingsPin(pin)

    suspend fun savePrinter(name: String, macAddress: String) = prefs.savePrinter(name, macAddress)

    suspend fun clearPrinter() = prefs.clearPrinter()

    suspend fun updateFeedbackPrefs(soundEnabled: Boolean, vibrateEnabled: Boolean) =
        prefs.updateFeedbackPrefs(soundEnabled, vibrateEnabled)

    suspend fun syncFromSheets(): SyncResult {
        val settings = prefs.getSnapshot()
        if (settings.appsScriptUrl.isBlank()) {
            return SyncResult.Error("URL Google Apps Script belum diisi. Atur di menu Pengaturan.")
        }
        val result = api.pullSync(settings.appsScriptUrl, settings.deviceId)
        return result.fold(
            onSuccess = { payload ->
                val now = System.currentTimeMillis()
                dao.replaceAllProducts(payload.products)
                prefs.updateLastSyncAt(now)
                if (!payload.adminLabel.isNullOrBlank()) {
                    prefs.updateRemoteAdminLabel(payload.adminLabel, now)
                }
                if (!payload.storeName.isNullOrBlank()) {
                    prefs.updateStoreName(payload.storeName)
                }
                val adminNote = if (!payload.adminLabel.isNullOrBlank()) {
                    " • Admin: ${payload.adminLabel}"
                } else {
                    ""
                }
                SyncResult.Success(
                    productCount = payload.products.size,
                    adminLabel = payload.adminLabel,
                    message = "Berhasil sinkronisasi ${payload.products.size} produk$adminNote",
                )
            },
            onFailure = { error ->
                SyncResult.Error(error.localizedMessage ?: "Gagal sinkronisasi Google Sheets.")
            },
        )
    }

    suspend fun saveProduct(
        isEdit: Boolean,
        oldKodeProduk: String?,
        kodeProduk: String,
        namaProduk: String,
        hargaJualRp: Long,
        satuan: String,
        stok: Int,
    ): PushResult {
        val settings = prefs.getSnapshot()
        if (settings.appsScriptUrl.isBlank()) {
            return PushResult.Failure("URL Google Apps Script belum diatur di menu Pengaturan.")
        }

        val cleanName = namaProduk.trim()
        if (cleanName.isEmpty()) {
            return PushResult.Failure("Nama produk wajib diisi.")
        }
        if (hargaJualRp <= 0L) {
            return PushResult.Failure("Harga jual harus lebih dari 0.")
        }

        val now = System.currentTimeMillis()
        val cleanOldCode = oldKodeProduk?.trim()?.takeIf { it.isNotEmpty() }
        val finalCode = kodeProduk.trim().ifEmpty {
            if (isEdit && cleanOldCode != null) {
                cleanOldCode
            } else {
                val suffix = (now % 1_000_000L).toString().padStart(6, '0')
                "BRG-$suffix"
            }
        }
        val cleanSatuan = satuan.trim().ifEmpty { "pcs" }
        val product = ProductEntity(
            kodeQr = finalCode,
            nama = cleanName,
            harga = hargaJualRp,
            satuan = cleanSatuan,
            stok = stok.coerceAtLeast(0),
            updatedAt = now,
        )

        val action = if (isEdit) "ubah_produk" else "tambah_produk"
        val result = api.saveProduct(
            baseUrl = settings.appsScriptUrl,
            action = action,
            product = product,
            deviceId = settings.deviceId,
            adminLabel = settings.displayAdminIdentity,
            oldKodeProduk = if (isEdit) cleanOldCode else null,
        )

        if (result is PushResult.Success) {
            if (isEdit && cleanOldCode != null && cleanOldCode != finalCode) {
                dao.replaceProduct(cleanOldCode, product)
            } else {
                dao.upsertProduct(product)
            }
        }
        return result
    }

    suspend fun recordAndSendTransaction(
        items: List<CartItem>,
        total: Long,
        bayar: Long,
        kembalian: Long,
    ): Pair<ReceiptData, PushResult> {
        val settings = prefs.getSnapshot()
        val now = System.currentTimeMillis()
        val txId = CurrencyFormatter.generateTxId(settings.deviceId, now)
        val adminLabel = settings.displayAdminIdentity
        val summary = items.joinToString(", ") { "${it.qty}x ${it.nama}" }
        val totalQty = items.sumOf { it.qty }
        val log = TransactionLogEntity(
            txId = txId,
            timestampMillis = now,
            deviceId = settings.deviceId,
            adminLabel = adminLabel,
            itemsJson = CartJsonCodec.encode(items),
            itemSummary = summary,
            totalQty = totalQty,
            total = total,
            bayar = bayar,
            kembalian = kembalian,
            syncStatus = "PENDING",
            syncMessage = "Menunggu pengiriman...",
        )
        dao.insertTransaction(log)

        val pushResult = if (settings.appsScriptUrl.isBlank()) {
            PushResult.Failure("Disimpan lokal. URL Apps Script belum diatur.")
        } else {
            api.pushTransaction(settings.appsScriptUrl, log)
        }

        val finalStatus = when (pushResult) {
            is PushResult.Success -> {
                dao.updateSyncStatus(txId, "SYNCED", pushResult.message)
                "SYNCED"
            }

            is PushResult.Failure -> {
                dao.updateSyncStatus(txId, "PENDING", pushResult.message)
                "PENDING"
            }
        }

        val receipt = ReceiptData(
            txId = txId,
            timestampMillis = now,
            deviceId = settings.deviceId,
            adminLabel = adminLabel,
            storeName = settings.displayStoreName,
            items = items,
            total = total,
            bayar = bayar,
            kembalian = kembalian,
            syncStatus = finalStatus,
        )
        return receipt to pushResult
    }

    suspend fun retryPendingTransactions(): Pair<Int, Int> {
        val settings = prefs.getSnapshot()
        if (settings.appsScriptUrl.isBlank()) return 0 to 0
        val pending = dao.getPendingTransactions()
        var synced = 0
        var failed = 0
        for (log in pending) {
            when (val res = api.pushTransaction(settings.appsScriptUrl, log)) {
                is PushResult.Success -> {
                    dao.updateSyncStatus(log.txId, "SYNCED", res.message)
                    synced++
                }

                is PushResult.Failure -> {
                    dao.updateSyncStatus(log.txId, "PENDING", res.message)
                    failed++
                }
            }
        }
        return synced to failed
    }
}
