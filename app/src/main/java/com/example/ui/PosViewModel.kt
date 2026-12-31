package com.example.ui

import android.content.BroadcastReceiver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.ProductEntity
import com.example.data.local.TransactionLogEntity
import com.example.data.model.AppSettings
import com.example.data.model.BtPrinterDevice
import com.example.data.model.CartItem
import com.example.data.model.CartJsonCodec
import com.example.data.model.PushResult
import com.example.data.model.ReceiptData
import com.example.data.model.SyncResult
import com.example.data.repository.PosRepository
import com.example.service.BluetoothPrinterService
import com.example.util.CurrencyFormatter
import com.example.util.FeedbackHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab {
    CASHIER,
    PRODUCTS,
    LOGS,
    SETTINGS,
}

data class ScanBanner(
    val text: String,
    val isWarning: Boolean = false,
    val unknownCode: String? = null,
    val nonce: Long = System.currentTimeMillis(),
)

data class PosUiState(
    val settings: AppSettings = AppSettings(),
    val products: List<ProductEntity> = emptyList(),
    val transactions: List<TransactionLogEntity> = emptyList(),
    val cart: List<CartItem> = emptyList(),
    val isSyncing: Boolean = false,
    val isSavingProduct: Boolean = false,
    val isProcessingPayment: Boolean = false,
    val isPrinting: Boolean = false,
    val isDiscoveringPrinters: Boolean = false,
    val discoveredPrinters: List<BtPrinterDevice> = emptyList(),
    val scanBanner: ScanBanner? = null,
    val lastSyncedStatus: String? = null,
    val activeReceipt: ReceiptData? = null,
    val pendingCount: Int = 0,
    val todaySalesTotal: Long = 0L,
    val todayTxCount: Int = 0,
    val prefsLoaded: Boolean = false,
) {
    val cartTotal: Long get() = cart.sumOf { it.subtotal }
    val cartTotalQty: Int get() = cart.sumOf { it.qty }
}

class PosViewModel(
    private val repository: PosRepository,
    private val printerService: BluetoothPrinterService,
    private val feedbackHelper: FeedbackHelper,
) : ViewModel() {

    private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
    private val _isSyncing = MutableStateFlow(false)
    private val _isSavingProduct = MutableStateFlow(false)
    private val _isProcessingPayment = MutableStateFlow(false)
    private val _isPrinting = MutableStateFlow(false)
    private val _isDiscoveringPrinters = MutableStateFlow(false)
    private val _discoveredPrinters = MutableStateFlow<List<BtPrinterDevice>>(emptyList())
    private val _scanBanner = MutableStateFlow<ScanBanner?>(null)
    private val _lastSyncStatus = MutableStateFlow<String?>(null)
    private val _activeReceipt = MutableStateFlow<ReceiptData?>(null)
    private val _settingsLoaded = MutableStateFlow(false)

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    // Continuous scan cooldown map: kode_qr -> lastAcceptedTimestampMillis
    private val lastScannedTimestamps = HashMap<String, Long>()
    private var discoveryReceiver: BroadcastReceiver? = null

    private val settingsState: StateFlow<AppSettings> = repository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AppSettings(),
        )

    private val productsState: StateFlow<List<ProductEntity>> = repository.productsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList(),
        )

    private val transactionsState: StateFlow<List<TransactionLogEntity>> = repository.transactionsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList(),
        )

    private val _transientState = combine(
        _cart,
        _isSyncing,
        _isSavingProduct,
        _isProcessingPayment,
        _isPrinting,
    ) { cart, syncing, savingProduct, paying, printing ->
        TransientTuple(cart, syncing, savingProduct, paying, printing)
    }

    private val _deviceState = combine(
        _isDiscoveringPrinters,
        _discoveredPrinters,
        _lastSyncStatus,
        _activeReceipt,
        _settingsLoaded,
    ) { discovering, printers, syncStatus, receipt, loaded ->
        DeviceTuple(discovering, printers, syncStatus, receipt, loaded)
    }

    private val _coreCombined = combine(
        settingsState,
        productsState,
        transactionsState,
        _transientState,
        _deviceState,
    ) { settings, products, logs, transient, device ->
        val startOfDay = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todayLogs = logs.filter { it.timestampMillis >= startOfDay }
        PosUiState(
            settings = settings,
            products = products,
            transactions = logs,
            cart = transient.cart,
            isSyncing = transient.isSyncing,
            isSavingProduct = transient.isSavingProduct,
            isProcessingPayment = transient.isProcessingPayment,
            isPrinting = transient.isPrinting,
            isDiscoveringPrinters = device.discovering,
            discoveredPrinters = device.printers,
            lastSyncedStatus = device.syncStatus,
            activeReceipt = device.receipt,
            pendingCount = logs.count { it.syncStatus != "SYNCED" },
            todaySalesTotal = todayLogs.sumOf { it.total },
            todayTxCount = todayLogs.size,
            prefsLoaded = device.prefsLoaded,
        )
    }

    val uiState: StateFlow<PosUiState> = combine(
        _coreCombined,
        _scanBanner,
    ) { state, banner ->
        state.copy(scanBanner = banner)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PosUiState(),
    )

    init {
        viewModelScope.launch {
            repository.settingsFlow.collect {
                if (!_settingsLoaded.value) _settingsLoaded.value = true
            }
        }
    }

    fun isValidAppsScriptUrl(url: String): Boolean = repository.isValidAppsScriptUrl(url)

    fun completeInitialSetup(deviceId: String, storeName: String?, initialUrl: String?) {
        viewModelScope.launch {
            repository.lockInitialDeviceId(deviceId, storeName, initialUrl)
            if (!initialUrl.isNullOrBlank() && repository.isValidAppsScriptUrl(initialUrl)) {
                syncFromSheets()
            } else {
                emitSnackbar("Perangkat dikunci sebagai ${deviceId.trim().lowercase()}")
            }
        }
    }

    fun saveStoreName(storeName: String) {
        val clean = storeName.trim()
        if (clean.isEmpty()) {
            emitSnackbar("Nama toko tidak boleh kosong.")
            return
        }
        viewModelScope.launch {
            repository.saveStoreName(clean)
            emitSnackbar("Nama toko diperbarui menjadi $clean")
        }
    }

    fun onBarcodeDetected(rawCode: String) {
        val code = rawCode.trim()
        if (code.isEmpty()) return

        val now = System.currentTimeMillis()
        val lastSeen = lastScannedTimestamps[code]
        if (lastSeen != null && (now - lastSeen) < SCAN_COOLDOWN_MS) {
            return
        }
        lastScannedTimestamps[code] = now

        val settings = settingsState.value
        val matched = productsState.value.firstOrNull {
            it.kodeQr.equals(code, ignoreCase = true)
        }

        if (matched != null) {
            addProductToCart(matched)
            feedbackHelper.scanSuccess(settings.soundEnabled, settings.vibrateEnabled)
            showScanBanner(
                ScanBanner(
                    text = "+1 ${matched.nama} • ${CurrencyFormatter.formatRupiah(matched.harga)}",
                    isWarning = false,
                    nonce = now,
                ),
            )
        } else {
            feedbackHelper.scanWarning(settings.soundEnabled, settings.vibrateEnabled)
            showScanBanner(
                ScanBanner(
                    text = "Kode tidak ditemukan: $code",
                    isWarning = true,
                    unknownCode = code,
                    nonce = now,
                ),
            )
        }
    }

    private fun showScanBanner(banner: ScanBanner) {
        _scanBanner.value = banner
        viewModelScope.launch {
            delay(2800L)
            if (_scanBanner.value?.nonce == banner.nonce) {
                _scanBanner.value = null
            }
        }
    }

    fun addProductToCart(product: ProductEntity) {
        _cart.update { list ->
            val idx = list.indexOfFirst { !it.isManual && it.kodeQr.equals(product.kodeQr, ignoreCase = true) }
            if (idx >= 0) {
                list.toMutableList().apply {
                    val existing = this[idx]
                    this[idx] = existing.copy(qty = existing.qty + 1)
                }
            } else {
                list + CartItem(
                    kodeQr = product.kodeQr,
                    nama = product.nama,
                    harga = product.harga,
                    satuan = product.satuan,
                    qty = 1,
                    isManual = false,
                )
            }
        }
    }

    fun addManualItemToCart(name: String, price: Long, qty: Int, code: String = "") {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || price <= 0L || qty <= 0) return
        val manualCode = code.trim().ifEmpty { "MANUAL-${System.currentTimeMillis() % 10000}" }
        _cart.update { list ->
            list + CartItem(
                kodeQr = manualCode,
                nama = cleanName,
                harga = price,
                satuan = "pcs",
                qty = qty,
                isManual = true,
            )
        }
        emitSnackbar("Ditambahkan: ${qty}x $cleanName")
    }

    fun incrementCartItem(item: CartItem) {
        _cart.update { list ->
            list.map {
                if (it.kodeQr == item.kodeQr && it.nama == item.nama && it.isManual == item.isManual) {
                    it.copy(qty = it.qty + 1)
                } else {
                    it
                }
            }
        }
    }

    fun decrementCartItem(item: CartItem) {
        _cart.update { list ->
            list.mapNotNull {
                if (it.kodeQr == item.kodeQr && it.nama == item.nama && it.isManual == item.isManual) {
                    if (it.qty > 1) it.copy(qty = it.qty - 1) else null
                } else {
                    it
                }
            }
        }
    }

    fun removeCartItem(item: CartItem) {
        _cart.update { list ->
            list.filterNot {
                it.kodeQr == item.kodeQr && it.nama == item.nama && it.isManual == item.isManual
            }
        }
    }

    fun clearCart() {
        _cart.value = emptyList()
    }

    fun syncFromSheets() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            when (val result = repository.syncFromSheets()) {
                is SyncResult.Success -> {
                    _lastSyncStatus.value = result.message
                    emitSnackbar(result.message)
                }

                is SyncResult.Error -> {
                    _lastSyncStatus.value = result.message
                    emitSnackbar(result.message)
                }
            }
            _isSyncing.value = false
        }
    }

    fun saveProduct(
        isEdit: Boolean,
        oldKodeProduk: String?,
        kodeProduk: String,
        namaProduk: String,
        hargaJualRp: Long,
        satuan: String,
        stok: Int,
        onResult: (success: Boolean, message: String) -> Unit,
    ) {
        if (_isSavingProduct.value) return
        viewModelScope.launch {
            _isSavingProduct.value = true
            when (
                val result = repository.saveProduct(
                    isEdit = isEdit,
                    oldKodeProduk = oldKodeProduk,
                    kodeProduk = kodeProduk,
                    namaProduk = namaProduk,
                    hargaJualRp = hargaJualRp,
                    satuan = satuan,
                    stok = stok,
                )
            ) {
                is PushResult.Success -> {
                    emitSnackbar(result.message)
                    onResult(true, result.message)
                }

                is PushResult.Failure -> {
                    emitSnackbar(result.message)
                    onResult(false, result.message)
                }
            }
            _isSavingProduct.value = false
        }
    }

    fun checkoutAndPrint(bayar: Long, printAfterSave: Boolean) {
        val currentItems = _cart.value
        if (currentItems.isEmpty() || _isProcessingPayment.value) return
        val total = currentItems.sumOf { it.subtotal }
        if (bayar < total) {
            emitSnackbar("Nominal bayar kurang dari total belanja.")
            return
        }
        val kembalian = bayar - total

        viewModelScope.launch {
            _isProcessingPayment.value = true
            val (receipt, pushResult) = repository.recordAndSendTransaction(
                items = currentItems,
                total = total,
                bayar = bayar,
                kembalian = kembalian,
            )
            _cart.value = emptyList()
            _activeReceipt.value = receipt

            when (pushResult) {
                is PushResult.Success -> emitSnackbar("Transaksi tersimpan & tercatat ke Google Sheets.")
                is PushResult.Failure -> emitSnackbar("Tersimpan lokal (pending): ${pushResult.message}")
            }

            if (printAfterSave) {
                val mac = settingsState.value.printerMac
                if (mac.isNotBlank()) {
                    printReceiptInternal(receipt, mac)
                } else {
                    emitSnackbar("Pilih printer Bluetooth di Pengaturan untuk cetak otomatis.")
                }
            }
            _isProcessingPayment.value = false
        }
    }

    fun reprintReceipt(receipt: ReceiptData) {
        val mac = settingsState.value.printerMac
        if (mac.isBlank()) {
            emitSnackbar("Printer Bluetooth belum dipilih di Pengaturan.")
            return
        }
        viewModelScope.launch {
            printReceiptInternal(receipt, mac)
        }
    }

    private suspend fun printReceiptInternal(receipt: ReceiptData, mac: String) {
        _isPrinting.value = true
        val res = printerService.printReceipt(mac, receipt)
        res.fold(
            onSuccess = { emitSnackbar("Struk berhasil dicetak ke printer 58mm.") },
            onFailure = { err -> emitSnackbar(err.localizedMessage ?: "Gagal mencetak struk.") },
        )
        _isPrinting.value = false
    }

    fun testPrintPrinter() {
        val settings = settingsState.value
        if (settings.printerMac.isBlank()) {
            emitSnackbar("Pilih printer Bluetooth terlebih dahulu.")
            return
        }
        viewModelScope.launch {
            _isPrinting.value = true
            val res = printerService.printTestReceipt(
                macAddress = settings.printerMac,
                storeName = settings.displayStoreName,
                printerName = settings.printerName.ifBlank { settings.printerMac },
                adminLabel = settings.displayAdminIdentity,
            )
            res.fold(
                onSuccess = { emitSnackbar("Tes cetak terkirim ke ${settings.printerName.ifBlank { settings.printerMac }}.") },
                onFailure = { err -> emitSnackbar(err.localizedMessage ?: "Tes cetak gagal.") },
            )
            _isPrinting.value = false
        }
    }

    fun retryPendingTransactions() {
        viewModelScope.launch {
            _isSyncing.value = true
            val (synced, failed) = repository.retryPendingTransactions()
            if (synced == 0 && failed == 0) {
                emitSnackbar("Tidak ada transaksi pending atau URL Apps Script belum diatur.")
            } else {
                emitSnackbar("Kirim ulang selesai: $synced berhasil, $failed masih pending.")
            }
            _isSyncing.value = false
        }
    }

    fun openReceiptFromLog(log: TransactionLogEntity) {
        _activeReceipt.value = ReceiptData(
            txId = log.txId,
            timestampMillis = log.timestampMillis,
            deviceId = log.deviceId,
            adminLabel = log.adminLabel,
            storeName = settingsState.value.displayStoreName,
            items = CartJsonCodec.decode(log.itemsJson),
            total = log.total,
            bayar = log.bayar,
            kembalian = log.kembalian,
            syncStatus = log.syncStatus,
        )
    }

    fun dismissReceiptDialog() {
        _activeReceipt.value = null
    }

    fun verifyPin(inputPin: String): Boolean = inputPin.trim() == settingsState.value.settingsPin

    fun saveAppsScriptUrl(url: String): Boolean {
        val clean = url.trim()
        if (clean.isNotEmpty() && !repository.isValidAppsScriptUrl(clean)) {
            emitSnackbar("URL harus diawali https:// (Web App Google Apps Script).")
            return false
        }
        viewModelScope.launch {
            repository.saveAppsScriptUrl(clean)
            emitSnackbar("URL Google Apps Script tersimpan.")
        }
        return true
    }

    fun changeSettingsPin(newPin: String) {
        val clean = newPin.trim()
        if (clean.length < 4) {
            emitSnackbar("PIN minimal 4 digit.")
            return
        }
        viewModelScope.launch {
            repository.saveSettingsPin(clean)
            emitSnackbar("PIN pengaturan berhasil diperbarui.")
        }
    }

    fun updateFeedbackPrefs(soundEnabled: Boolean, vibrateEnabled: Boolean) {
        viewModelScope.launch {
            repository.updateFeedbackPrefs(soundEnabled, vibrateEnabled)
        }
    }

    fun requiredBluetoothPermissions(): Array<String> = printerService.requiredPermissions()

    fun hasBluetoothPermissions(): Boolean = printerService.hasBluetoothPermissions()

    fun isBluetoothEnabled(): Boolean = printerService.isBluetoothEnabled()

    fun refreshPairedPrintersAndScan() {
        if (!printerService.hasBluetoothPermissions()) {
            emitSnackbar("Berikan izin Bluetooth untuk memindai printer.")
            return
        }
        if (!printerService.isBluetoothAvailable()) {
            emitSnackbar("Perangkat ini tidak mendukung Bluetooth.")
            return
        }
        if (!printerService.isBluetoothEnabled()) {
            emitSnackbar("Aktifkan Bluetooth di perangkat Anda terlebih dahulu.")
            return
        }

        val paired = printerService.getPairedDevices()
        _discoveredPrinters.value = paired
        stopPrinterDiscovery()
        _isDiscoveringPrinters.value = true
        discoveryReceiver = printerService.startDiscovery(
            onDeviceFound = { found ->
                _discoveredPrinters.update { current ->
                    if (current.any { it.macAddress.equals(found.macAddress, ignoreCase = true) }) {
                        current
                    } else {
                        current + found
                    }
                }
            },
            onFinished = {
                _isDiscoveringPrinters.value = false
            },
        )
    }

    fun stopPrinterDiscovery() {
        printerService.stopDiscovery(discoveryReceiver)
        discoveryReceiver = null
        _isDiscoveringPrinters.value = false
    }

    fun selectPrinter(device: BtPrinterDevice) {
        stopPrinterDiscovery()
        viewModelScope.launch {
            repository.savePrinter(device.name, device.macAddress)
            emitSnackbar("Printer dipilih: ${device.name} (${device.macAddress})")
        }
    }

    fun clearSavedPrinter() {
        viewModelScope.launch {
            repository.clearPrinter()
            emitSnackbar("Printer tersimpan dihapus.")
        }
    }

    fun emitSnackbar(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    override fun onCleared() {
        super.onCleared()
        stopPrinterDiscovery()
        feedbackHelper.release()
    }

    private data class TransientTuple(
        val cart: List<CartItem>,
        val isSyncing: Boolean,
        val isSavingProduct: Boolean,
        val isProcessingPayment: Boolean,
        val isPrinting: Boolean,
    )

    private data class DeviceTuple(
        val discovering: Boolean,
        val printers: List<BtPrinterDevice>,
        val syncStatus: String?,
        val receipt: ReceiptData?,
        val prefsLoaded: Boolean,
    )

    companion object {
        const val SCAN_COOLDOWN_MS = 1500L

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PosViewModel(
                        repository = container.repository,
                        printerService = container.printerService,
                        feedbackHelper = container.feedbackHelper,
                    ) as T
                }
            }
    }
}
