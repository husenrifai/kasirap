package com.example.data.model

import com.example.data.local.ProductEntity
import org.json.JSONArray
import org.json.JSONObject

data class CartItem(
    val kodeQr: String,
    val nama: String,
    val harga: Long,
    val satuan: String,
    val qty: Int,
    val isManual: Boolean = false,
) {
    val subtotal: Long get() = harga * qty
}

data class ReceiptData(
    val txId: String,
    val timestampMillis: Long,
    val deviceId: String,
    val adminLabel: String,
    val storeName: String,
    val items: List<CartItem>,
    val total: Long,
    val bayar: Long,
    val kembalian: Long,
    val syncStatus: String = "PENDING",
)

data class BtPrinterDevice(
    val name: String,
    val macAddress: String,
    val isPaired: Boolean,
)

data class SyncPayload(
    val products: List<ProductEntity>,
    val adminLabel: String?,
    val storeName: String?,
    val serverMessage: String?,
)

sealed interface SyncResult {
    data class Success(
        val productCount: Int,
        val adminLabel: String?,
        val message: String,
    ) : SyncResult

    data class Error(val message: String) : SyncResult
}

sealed interface PushResult {
    data class Success(val message: String) : PushResult
    data class Failure(val message: String) : PushResult
}

data class AppSettings(
    val storeName: String = DEFAULT_STORE_NAME,
    val deviceId: String = "",
    val adminLabel: String = "",
    val appsScriptUrl: String = "",
    val settingsPin: String = DEFAULT_PIN,
    val printerMac: String = "",
    val printerName: String = "",
    val lastSyncAt: Long = 0L,
    val lastAdminSyncAt: Long = 0L,
    val soundEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
) {
    val isDeviceSetupComplete: Boolean get() = deviceId.isNotBlank()
    val displayStoreName: String get() = storeName.trim().ifBlank { DEFAULT_STORE_NAME }
    val displayAdminIdentity: String
        get() = when {
            adminLabel.isNotBlank() -> adminLabel
            deviceId.isNotBlank() -> "$deviceId (belum sync nama)"
            else -> "Belum diatur"
        }

    companion object {
        const val DEFAULT_PIN = "1234"
        const val DEFAULT_STORE_NAME = "Toko Saya"
    }
}

object CartJsonCodec {
    fun encode(items: List<CartItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
                .put("kode_qr", item.kodeQr)
                .put("nama", item.nama)
                .put("harga", item.harga)
                .put("satuan", item.satuan)
                .put("qty", item.qty)
                .put("subtotal", item.subtotal)
                .put("manual", item.isManual)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decode(json: String): List<CartItem> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        CartItem(
                            kodeQr = obj.optString("kode_qr", ""),
                            nama = obj.optString("nama", "Barang"),
                            harga = obj.optLong("harga", 0L),
                            satuan = obj.optString("satuan", "pcs"),
                            qty = obj.optInt("qty", 1).coerceAtLeast(1),
                            isManual = obj.optBoolean("manual", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
