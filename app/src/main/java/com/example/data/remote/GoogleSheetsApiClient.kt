package com.example.data.remote

import com.example.data.local.ProductEntity
import com.example.data.local.TransactionLogEntity
import com.example.data.model.CartJsonCodec
import com.example.data.model.PushResult
import com.example.data.model.SyncPayload
import com.example.util.CurrencyFormatter
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class GoogleSheetsApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build(),
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun isValidAppsScriptUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://") && trimmed.contains(".") && !trimmed.contains(" ")
    }

    suspend fun pullSync(baseUrl: String, deviceId: String): Result<SyncPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = baseUrl.trim()
                require(isValidAppsScriptUrl(trimmed)) {
                    "URL Apps Script harus diawali https:// dan valid."
                }
                val separator = if (trimmed.contains("?")) "&" else "?"
                val encodedId = URLEncoder.encode(deviceId, "UTF-8")
                val fullUrl = "${trimmed}${separator}action=sync&device_id=$encodedId"

                val request = Request.Builder()
                    .url(fullUrl)
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IOException("HTTP ${response.code}: Gagal menghubungi Apps Script.")
                    }
                    if (body.isBlank()) {
                        throw IOException("Respons kosong dari Google Apps Script.")
                    }
                    if (body.trimStart().startsWith("<")) {
                        throw IOException("Respons berupa HTML. Pastikan deployment Web App disetel ke 'Anyone'.")
                    }
                    parseSyncPayload(body, deviceId)
                }
            }
        }

    suspend fun pushTransaction(baseUrl: String, log: TransactionLogEntity): PushResult =
        withContext(Dispatchers.IO) {
            try {
                val trimmed = baseUrl.trim()
                if (!isValidAppsScriptUrl(trimmed)) {
                    return@withContext PushResult.Failure("URL Apps Script belum dikonfigurasi.")
                }

                val items = CartJsonCodec.decode(log.itemsJson)
                val itemsArray = JSONArray().apply {
                    items.forEach { item ->
                        put(
                            JSONObject()
                                .put("kode_qr", item.kodeQr)
                                .put("nama", item.nama)
                                .put("harga", item.harga)
                                .put("satuan", item.satuan)
                                .put("qty", item.qty)
                                .put("subtotal", item.subtotal),
                        )
                    }
                }

                val payload = JSONObject()
                    .put("action", "transaksi")
                    .put("sheet", "LOG_PERUBAHAN")
                    .put("tx_id", log.txId)
                    .put("timestamp", CurrencyFormatter.formatIsoTimestamp(log.timestampMillis))
                    .put("waktu_lokal", CurrencyFormatter.formatDateTime(log.timestampMillis))
                    .put("device_id", log.deviceId)
                    .put("admin", log.adminLabel)
                    .put("items", itemsArray)
                    .put("ringkasan_item", log.itemSummary)
                    .put("total_qty", log.totalQty)
                    .put("total", log.total)
                    .put("bayar", log.bayar)
                    .put("kembalian", log.kembalian)

                val request = Request.Builder()
                    .url(trimmed)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .header("Content-Type", "application/json; charset=utf-8")
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        if (body.trimStart().startsWith("<")) {
                            return@withContext PushResult.Failure(
                                "Deployment Apps Script belum publik ('Anyone').",
                            )
                        }
                        val parsed = runCatching { JSONObject(body) }.getOrNull()
                        val status = parsed?.optString("status", "ok")?.lowercase()
                        if (status == "error" || status == "fail") {
                            val errMsg = parsed.optString("message", "Ditolak server Apps Script.")
                            return@withContext PushResult.Failure(errMsg)
                        }
                        PushResult.Success(
                            parsed?.optString("message")?.takeIf { it.isNotBlank() }
                                ?: "Tercatat di LOG_PERUBAHAN",
                        )
                    } else {
                        PushResult.Failure("HTTP ${response.code} saat kirim transaksi.")
                    }
                }
            } catch (e: Exception) {
                PushResult.Failure(e.localizedMessage ?: "Gagal terhubung ke internet.")
            }
        }

    suspend fun saveProduct(
        baseUrl: String,
        action: String,
        product: ProductEntity,
        deviceId: String,
        adminLabel: String,
        oldKodeProduk: String? = null,
    ): PushResult = withContext(Dispatchers.IO) {
        try {
            val trimmed = baseUrl.trim()
            if (!isValidAppsScriptUrl(trimmed)) {
                return@withContext PushResult.Failure("URL Apps Script belum dikonfigurasi.")
            }

            val now = System.currentTimeMillis()
            val payload = JSONObject()
                .put("action", action)
                .put("kode_produk", product.kodeQr)
                .put("nama_produk", product.nama)
                .put("harga_jual_rp", product.harga)
                .put("satuan", product.satuan)
                .put("stok", product.stok)
                .put("device_id", deviceId)
                .put("admin", adminLabel)
                .put("timestamp", CurrencyFormatter.formatIsoTimestamp(now))
                .put("waktu_lokal", CurrencyFormatter.formatDateTime(now))
            if (action == "ubah_produk" && !oldKodeProduk.isNullOrBlank()) {
                payload.put("kode_produk_lama", oldKodeProduk.trim())
            }

            val request = Request.Builder()
                .url(trimmed)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("Content-Type", "application/json; charset=utf-8")
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext PushResult.Failure("HTTP ${response.code} saat menyimpan produk.")
                }
                if (body.trimStart().startsWith("<")) {
                    return@withContext PushResult.Failure(
                        "Deployment Apps Script belum publik ('Anyone').",
                    )
                }
                val parsed = runCatching { JSONObject(body) }.getOrNull()
                val status = parsed?.optString("status", "ok")?.lowercase()
                if (status == "error" || status == "fail") {
                    val errMsg = parsed.optString("message", "Ditolak server Apps Script.")
                    return@withContext PushResult.Failure(errMsg)
                }
                val defaultMsg = if (action == "ubah_produk") {
                    "Barang berhasil diperbarui"
                } else {
                    "Barang baru berhasil ditambahkan"
                }
                PushResult.Success(
                    parsed?.optString("message")?.takeIf { it.isNotBlank() } ?: defaultMsg,
                )
            }
        } catch (e: Exception) {
            PushResult.Failure(e.localizedMessage ?: "Gagal terhubung ke internet.")
        }
    }

    internal fun parseSyncPayload(rawJson: String, deviceId: String): SyncPayload {
        val trimmed = rawJson.trim()
        val now = System.currentTimeMillis()
        if (trimmed.startsWith("[")) {
            val products = parseProductsArray(JSONArray(trimmed), now)
            return SyncPayload(
                products = products,
                adminLabel = null,
                storeName = null,
                serverMessage = null,
            )
        }

        val root = JSONObject(trimmed)
        if (root.optString("status").equals("error", ignoreCase = true)) {
            throw IOException(root.optString("message", "Apps Script mengembalikan error."))
        }

        val productsArray = root.optJSONArray("hasil")
            ?: root.optJSONArray("produk")
            ?: root.optJSONArray("products")
            ?: root.optJSONArray("PRODUK")
            ?: JSONArray()
        val products = parseProductsArray(productsArray, now)

        val adminLabel = extractAdminLabel(root, deviceId)
        val configObj = root.optJSONObject("config") ?: root.optJSONObject("CONFIG")
        val storeName = root.optString("nama_toko")
            .ifBlank { root.optString("store_name") }
            .ifBlank { configObj?.optString("nama_toko").orEmpty() }
            .ifBlank { configObj?.optString("store_name").orEmpty() }
            .trim()
            .takeIf { it.isNotBlank() }
        val message = root.optString("message").takeIf { it.isNotBlank() }

        return SyncPayload(
            products = products,
            adminLabel = adminLabel,
            storeName = storeName,
            serverMessage = message,
        )
    }

    private fun parseProductsArray(array: JSONArray, now: Long): List<ProductEntity> {
        val result = ArrayList<ProductEntity>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val kode = (
                obj.optString("kode_produk").ifBlank {
                    obj.optString("kode_qr").ifBlank {
                        obj.optString("kode").ifBlank { obj.optString("barcode") }
                    }
                }
                ).trim()
            val nama = obj.optString("nama_produk").ifBlank {
                obj.optString("nama").ifBlank { obj.optString("name") }
            }.trim()
            if (nama.isEmpty()) continue
            val finalKode = kode.ifEmpty { "SKU-${i + 1}-${nama.take(6).uppercase()}" }
            val harga = when {
                obj.has("harga_jual_rp") -> obj.optDouble("harga_jual_rp", 0.0)
                obj.has("harga") -> obj.optDouble("harga", 0.0)
                else -> obj.optDouble("price", 0.0)
            }.toLong().coerceAtLeast(0L)
            val satuan = obj.optString("satuan", obj.optString("unit", "pcs")).ifBlank { "pcs" }.trim()
            val stok = obj.optDouble("stok", obj.optDouble("stock", 0.0)).toInt()
            result.add(
                ProductEntity(
                    kodeQr = finalKode,
                    nama = nama,
                    harga = harga,
                    satuan = satuan,
                    stok = stok,
                    updatedAt = now,
                ),
            )
        }
        return result
    }

    private fun extractAdminLabel(root: JSONObject, deviceId: String): String? {
        val direct = root.optString("admin_label")
            .ifBlank { root.optString("nama_admin") }
            .ifBlank { root.optString("admin") }
        if (direct.isNotBlank()) return direct.trim()

        val config = root.optJSONObject("config") ?: root.optJSONObject("CONFIG")
        if (config != null) {
            val fromConfig = config.optString(deviceId)
                .ifBlank { config.optString("admin_label") }
                .ifBlank { config.optString("label") }
            if (fromConfig.isNotBlank()) return formatAdminLabel(deviceId, fromConfig)
        }

        val staffArray = root.optJSONArray("pegawai")
            ?: root.optJSONArray("PEGAWAI")
            ?: root.optJSONArray("admins")
            ?: return null

        val target = deviceId.trim().lowercase()
        for (i in 0 until staffArray.length()) {
            val obj = staffArray.optJSONObject(i) ?: continue
            val rowId = obj.optString("device_id")
                .ifBlank { obj.optString("id") }
                .ifBlank { obj.optString("kode") }
                .trim()
                .lowercase()
            if (rowId == target) {
                val label = obj.optString("label")
                    .ifBlank { obj.optString("nama_admin") }
                    .ifBlank { obj.optString("nama") }
                if (label.isNotBlank()) return formatAdminLabel(deviceId, label)
            }
        }
        return null
    }

    private fun formatAdminLabel(deviceId: String, rawLabel: String): String {
        val clean = rawLabel.trim()
        return if (clean.lowercase().startsWith(deviceId.lowercase())) {
            clean
        } else {
            "$deviceId - $clean"
        }
    }
}
