package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.local.ProductEntity
import com.example.ui.PosUiState
import com.example.ui.components.BarcodeScannerView
import com.example.ui.theme.JetBrainsMono
import com.example.util.CurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    uiState: PosUiState,
    onSyncClick: () -> Unit,
    onQuickAddToCart: (ProductEntity) -> Unit,
    onSaveProduct: (
        isEdit: Boolean,
        oldKodeProduk: String?,
        kodeProduk: String,
        namaProduk: String,
        hargaJualRp: Long,
        satuan: String,
        stok: Int,
        onResult: (success: Boolean, message: String) -> Unit,
    ) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var showFormSheet by rememberSaveable { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    val filtered = remember(query, uiState.products) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            uiState.products
        } else {
            uiState.products.filter {
                it.nama.lowercase().contains(q) || it.kodeQr.lowercase().contains(q)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Katalog Produk",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${uiState.products.size} produk lokal • Sync: ${CurrencyFormatter.formatDateTime(uiState.settings.lastSyncAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = onSyncClick,
                    enabled = !uiState.isSyncing,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("products_sync_button"),
                ) {
                    if (uiState.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Sync")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari kode atau nama barang...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Hapus filter")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("products_search_input"),
            )

            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = 72.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Inventory2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (uiState.products.isEmpty()) {
                            "Belum ada produk tersimpan"
                        } else {
                            "Produk tidak ditemukan"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (uiState.products.isEmpty()) {
                            "Tekan tombol + di kanan bawah untuk tambah barang baru, atau Sync dari Google Sheets."
                        } else {
                            "Coba kata kunci atau kode produk lain."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 88.dp),
                ) {
                    items(items = filtered, key = { it.kodeQr }) { product ->
                        val lowStock = product.stok <= 5
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onQuickAddToCart(product) }
                                .testTag("catalog_product_${product.kodeQr}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = product.nama,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = CurrencyFormatter.formatRupiah(product.harga),
                                        fontFamily = JetBrainsMono,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = product.kodeQr,
                                            fontFamily = JetBrainsMono,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Surface(
                                            color = if (lowStock) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            },
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                text = "Stok ${product.stok} ${product.satuan}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (lowStock) {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            editingProduct = product
                                            formError = null
                                            showFormSheet = true
                                        },
                                        modifier = Modifier.testTag("edit_catalog_${product.kodeQr}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Ubah ${product.nama}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onQuickAddToCart(product) },
                                        modifier = Modifier.testTag("add_catalog_${product.kodeQr}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AddShoppingCart,
                                            contentDescription = "Tambah ${product.nama} ke keranjang",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingProduct = null
                formError = null
                showFormSheet = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_product_fab"),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Tambah barang baru",
            )
        }
    }

    if (showFormSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                if (!uiState.isSavingProduct) {
                    showFormSheet = false
                    formError = null
                }
            },
            sheetState = sheetState,
        ) {
            ProductFormSheetContent(
                initialProduct = editingProduct,
                adminIdentity = uiState.settings.displayAdminIdentity,
                isSaving = uiState.isSavingProduct,
                errorMessage = formError,
                onDismiss = {
                    showFormSheet = false
                    formError = null
                },
                onSubmit = { oldKode, kode, nama, harga, satuan, stok ->
                    formError = null
                    onSaveProduct(
                        editingProduct != null,
                        oldKode,
                        kode,
                        nama,
                        harga,
                        satuan,
                        stok,
                    ) { success, message ->
                        if (success) {
                            showFormSheet = false
                            formError = null
                        } else {
                            formError = message
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun ProductFormSheetContent(
    initialProduct: ProductEntity?,
    adminIdentity: String,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (oldKode: String?, kode: String, nama: String, harga: Long, satuan: String, stok: Int) -> Unit,
) {
    val context = LocalContext.current
    val isEdit = initialProduct != null
    val oldKodeProduk = remember(initialProduct) { initialProduct?.kodeQr }
    val unitPresets = remember { listOf("pcs", "kg", "liter", "bks", "botol", "dus") }

    var kodeText by remember(initialProduct) { mutableStateOf(initialProduct?.kodeQr.orEmpty()) }
    var namaText by remember(initialProduct) { mutableStateOf(initialProduct?.nama.orEmpty()) }
    var hargaText by remember(initialProduct) {
        mutableStateOf(initialProduct?.harga?.toString().orEmpty())
    }
    var satuanText by remember(initialProduct) {
        mutableStateOf(initialProduct?.satuan ?: "pcs")
    }
    var stokText by remember(initialProduct) {
        mutableStateOf(initialProduct?.stok?.toString() ?: "0")
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var showScannerDialog by remember { mutableStateOf(false) }
    var scanPaused by remember { mutableStateOf(false) }
    var scanCaptured by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            scanCaptured = false
            scanPaused = false
            showScannerDialog = true
        }
    }

    val displayedError = validationError ?: errorMessage

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (isEdit) "Ubah Barang" else "Tambah Barang Baru",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "Tercatat atas nama: $adminIdentity",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        OutlinedTextField(
            value = kodeText,
            onValueChange = {
                kodeText = it
                validationError = null
            },
            label = { Text("Kode Produk (kode_produk)") },
            placeholder = {
                Text(
                    if (isEdit) "Ketik atau scan kode produk"
                    else "Opsional — kosongkan untuk auto-generate",
                )
            },
            supportingText = {
                Text(
                    if (isEdit) "Ketik manual atau tekan ikon kamera untuk scan QR/barcode baru."
                    else "Dapat diisi manual, scan QR/barcode, atau dikosongkan.",
                )
            },
            trailingIcon = {
                IconButton(
                    onClick = {
                        if (hasCameraPermission) {
                            scanCaptured = false
                            scanPaused = false
                            showScannerDialog = true
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("product_form_scan_code_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.QrCodeScanner,
                        contentDescription = "Scan barcode atau QR kode produk",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            enabled = !isSaving,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("product_form_code_input"),
        )

        OutlinedTextField(
            value = namaText,
            onValueChange = {
                namaText = it
                validationError = null
            },
            label = { Text("Nama Produk *") },
            placeholder = { Text("mis. Beras Premium 5kg") },
            enabled = !isSaving,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("product_form_name_input"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = hargaText,
                onValueChange = { raw ->
                    hargaText = raw.filter { it.isDigit() }
                    validationError = null
                },
                label = { Text("Harga Jual (Rp) *") },
                placeholder = { Text("0") },
                enabled = !isSaving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("product_form_price_input"),
            )
            OutlinedTextField(
                value = stokText,
                onValueChange = { raw ->
                    stokText = raw.filter { it.isDigit() }
                    validationError = null
                },
                label = { Text("Stok") },
                placeholder = { Text("0") },
                enabled = !isSaving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(0.7f)
                    .testTag("product_form_stock_input"),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = satuanText,
                onValueChange = { satuanText = it },
                label = { Text("Satuan") },
                placeholder = { Text("pcs") },
                enabled = !isSaving,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_form_unit_input"),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                unitPresets.forEach { preset ->
                    FilterChip(
                        selected = satuanText.equals(preset, ignoreCase = true),
                        onClick = { if (!isSaving) satuanText = preset },
                        label = { Text(preset) },
                        modifier = Modifier.testTag("unit_chip_$preset"),
                    )
                }
            }
        }

        if (!displayedError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = displayedError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("product_form_cancel_button"),
            ) {
                Text(
                    text = "Batal",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Button(
                onClick = {
                    val cleanName = namaText.trim()
                    val harga = hargaText.toLongOrNull() ?: 0L
                    val stok = stokText.toIntOrNull() ?: 0
                    val satuan = satuanText.trim().ifEmpty { "pcs" }
                    if (cleanName.isEmpty()) {
                        validationError = "Nama produk wajib diisi."
                        return@Button
                    }
                    if (harga <= 0L) {
                        validationError = "Harga jual harus lebih dari 0."
                        return@Button
                    }
                    validationError = null
                    onSubmit(oldKodeProduk, kodeText.trim(), cleanName, harga, satuan, stok)
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("product_form_save_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Menyimpan...",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Simpan",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    if (showScannerDialog) {
        Dialog(
            onDismissRequest = { showScannerDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Scan Kode Produk",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(
                            onClick = { showScannerDialog = false },
                            modifier = Modifier.testTag("close_product_scanner_dialog"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Tutup scanner",
                            )
                        }
                    }

                    BarcodeScannerView(
                        hasCameraPermission = hasCameraPermission,
                        isPaused = scanPaused,
                        scanBanner = null,
                        onTogglePause = { scanPaused = !scanPaused },
                        onRequestPermission = {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onBarcodeDetected = { rawCode ->
                            val clean = rawCode.trim()
                            if (!scanCaptured && clean.isNotEmpty()) {
                                scanCaptured = true
                                kodeText = clean
                                validationError = null
                                showScannerDialog = false
                            }
                        },
                        onAddUnknownCode = {},
                    )

                    Text(
                        text = "Arahkan kamera ke barcode atau QR barang untuk mengisi kode otomatis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { showScannerDialog = false }) {
                            Text("Batal")
                        }
                    }
                }
            }
        }
    }
}
