package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BtPrinterDevice
import com.example.ui.PosUiState
import com.example.ui.components.AppsScriptGuideDialog
import com.example.ui.theme.JetBrainsMono
import com.example.util.CurrencyFormatter

private enum class PinPurpose {
    EDIT_STORE_NAME,
    EDIT_URL,
    CHANGE_PIN,
}

@Composable
fun SettingsScreen(
    uiState: PosUiState,
    requiredBluetoothPermissions: Array<String>,
    hasBluetoothPermissions: () -> Boolean,
    verifyPin: (String) -> Boolean,
    onSaveStoreName: (String) -> Unit,
    onSaveAppsScriptUrl: (String) -> Boolean,
    onChangePin: (String) -> Unit,
    onSyncNow: () -> Unit,
    onScanPrinters: () -> Unit,
    onSelectPrinter: (BtPrinterDevice) -> Unit,
    onClearPrinter: () -> Unit,
    onTestPrint: () -> Unit,
    onUpdateFeedback: (sound: Boolean, vibrate: Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    var pendingPinPurpose by remember { mutableStateOf<PinPurpose?>(null) }
    var showEditStoreNameDialog by remember { mutableStateOf(false) }
    var showEditUrlDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showScriptGuide by remember { mutableStateOf(false) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val allGranted = grants.values.all { it }
        if (allGranted) {
            onScanPrinters()
        } else {
            onShowMessage("Izin Bluetooth diperlukan untuk mencari & mencetak ke printer RPP02N.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Pengaturan Kasir",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )

        // 0. Store Identity Card (Customizable with PIN)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Storefront,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Profil Toko (Header Struk)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                ReadOnlyFieldRow(
                    label = "Nama Toko / Usaha",
                    value = uiState.settings.displayStoreName,
                    mono = false,
                )

                OutlinedButton(
                    onClick = { pendingPinPurpose = PinPurpose.EDIT_STORE_NAME },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("edit_store_name_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Ubah Nama Toko")
                }
            }
        }

        // 1. Locked Admin Identity Card (Strictly Read-Only, Remote Controlled)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Identitas Admin (Terkunci)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                ReadOnlyFieldRow(
                    label = "Device ID (Permanen)",
                    value = uiState.settings.deviceId.ifBlank { "-" },
                    mono = true,
                )
                ReadOnlyFieldRow(
                    label = "Nama Admin (Read-Only dari Server)",
                    value = uiState.settings.displayAdminIdentity,
                    mono = false,
                )
                Text(
                    text = "Update nama terakhir: ${CurrencyFormatter.formatDateTime(uiState.settings.lastAdminSyncAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Nama admin tidak dapat diubah dari aplikasi ini. Perubahan hanya dilakukan secara remote melalui Google Apps Script (sheet PEGAWAI / CONFIG) dan otomatis tercatat di LOG_PERUBAHAN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        // 2. Google Sheets / Apps Script Sync Card (PIN Protected)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudSync,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Sinkronisasi Google Sheets",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                ReadOnlyFieldRow(
                    label = "Apps Script Web App URL",
                    value = uiState.settings.appsScriptUrl.ifBlank { "Belum diatur" },
                    mono = true,
                )
                Text(
                    text = "Sync terakhir: ${CurrencyFormatter.formatDateTime(uiState.settings.lastSyncAt)} • ${uiState.products.size} produk di cache lokal",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onSyncNow,
                        enabled = !uiState.isSyncing,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_sync_now_button"),
                    ) {
                        if (uiState.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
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
                        Text("Sync Sekarang")
                    }

                    OutlinedButton(
                        onClick = { pendingPinPurpose = PinPurpose.EDIT_URL },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("edit_apps_script_url_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Ubah URL")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { showScriptGuide = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_script_guide_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Code,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Kode Apps Script")
                    }
                    OutlinedButton(
                        onClick = { pendingPinPurpose = PinPurpose.CHANGE_PIN },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("change_pin_button"),
                    ) {
                        Text("Ganti PIN")
                    }
                }
            }
        }

        // 3. Bluetooth 58mm Thermal Printer (RPP02N) Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Print,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Printer Thermal Bluetooth (58mm)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.settings.printerName.ifBlank { "Belum ada printer dipilih" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (uiState.settings.printerMac.isNotBlank()) {
                                    "MAC: ${uiState.settings.printerMac} • Kertas 58mm (32 kolom)"
                                } else {
                                    "Mendukung RPP02N & printer thermal ESC/POS 58mm"
                                },
                                fontFamily = if (uiState.settings.printerMac.isNotBlank()) JetBrainsMono else null,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (uiState.settings.printerMac.isNotBlank()) {
                            IconButton(
                                onClick = onClearPrinter,
                                modifier = Modifier.testTag("clear_printer_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Hapus printer tersimpan",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            if (hasBluetoothPermissions() || requiredBluetoothPermissions.isEmpty()) {
                                onScanPrinters()
                            } else {
                                btPermissionLauncher.launch(requiredBluetoothPermissions)
                            }
                        },
                        enabled = !uiState.isDiscoveringPrinters,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("scan_bt_printer_button"),
                    ) {
                        if (uiState.isDiscoveringPrinters) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.BluetoothSearching,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (uiState.isDiscoveringPrinters) "Memindai..." else "Scan Printer")
                    }

                    OutlinedButton(
                        onClick = onTestPrint,
                        enabled = uiState.settings.printerMac.isNotBlank() && !uiState.isPrinting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_print_button"),
                    ) {
                        if (uiState.isPrinting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Print,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Tes Cetak")
                    }
                }

                if (uiState.discoveredPrinters.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Pilih Printer Bluetooth:",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        uiState.discoveredPrinters.forEach { device ->
                            val selected = device.macAddress.equals(uiState.settings.printerMac, ignoreCase = true)
                            Surface(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectPrinter(device) }
                                    .testTag("bt_device_${device.macAddress}"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = device.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "${device.macAddress} • ${if (device.isPaired) "Paired" else "Ditemukan"}",
                                            fontFamily = JetBrainsMono,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Terpilih",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Scanner Feedback Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Vibration,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Umpan Balik Scan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Bunyi beep saat scan berhasil", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = uiState.settings.soundEnabled,
                        onCheckedChange = {
                            onUpdateFeedback(it, uiState.settings.vibrateEnabled)
                        },
                        modifier = Modifier.testTag("toggle_scan_sound"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Getar HP saat scan QR/barcode", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = uiState.settings.vibrateEnabled,
                        onCheckedChange = {
                            onUpdateFeedback(uiState.settings.soundEnabled, it)
                        },
                        modifier = Modifier.testTag("toggle_scan_vibrate"),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    pendingPinPurpose?.let { purpose ->
        PinPromptDialog(
            onDismiss = { pendingPinPurpose = null },
            onVerify = { pin ->
                if (verifyPin(pin)) {
                    pendingPinPurpose = null
                    when (purpose) {
                        PinPurpose.EDIT_STORE_NAME -> showEditStoreNameDialog = true
                        PinPurpose.EDIT_URL -> showEditUrlDialog = true
                        PinPurpose.CHANGE_PIN -> showChangePinDialog = true
                    }
                    true
                } else {
                    false
                }
            },
        )
    }

    if (showEditStoreNameDialog) {
        EditStoreNameDialog(
            currentName = uiState.settings.displayStoreName,
            onDismiss = { showEditStoreNameDialog = false },
            onSave = { name ->
                onSaveStoreName(name)
                showEditStoreNameDialog = false
            },
        )
    }

    if (showEditUrlDialog) {
        EditAppsScriptUrlDialog(
            currentUrl = uiState.settings.appsScriptUrl,
            onDismiss = { showEditUrlDialog = false },
            onSave = { url ->
                if (onSaveAppsScriptUrl(url)) {
                    showEditUrlDialog = false
                }
            },
        )
    }

    if (showChangePinDialog) {
        ChangePinDialog(
            onDismiss = { showChangePinDialog = false },
            onSave = { newPin ->
                onChangePin(newPin)
                showChangePinDialog = false
            },
        )
    }

    if (showScriptGuide) {
        AppsScriptGuideDialog(
            onCopied = { onShowMessage("Kode Google Apps Script disalin ke clipboard.") },
            onDismiss = { showScriptGuide = false },
        )
    }
}

@Composable
private fun ReadOnlyFieldRow(
    label: String,
    value: String,
    mono: Boolean,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                fontFamily = if (mono) JetBrainsMono else null,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PinPromptDialog(
    onDismiss: () -> Unit,
    onVerify: (String) -> Boolean,
) {
    var pin by remember { mutableStateOf("") }
    var wrongPin by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Masukkan PIN Pengaturan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "PIN default awal adalah 1234.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        pin = it.filter { ch -> ch.isDigit() }.take(8)
                        wrongPin = false
                    },
                    label = { Text("PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = wrongPin,
                    supportingText = if (wrongPin) {
                        { Text("PIN salah. Coba lagi.") }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_pin_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!onVerify(pin)) {
                        wrongPin = true
                    }
                },
                modifier = Modifier.testTag("verify_pin_button"),
            ) {
                Text("Buka")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}

@Composable
private fun EditAppsScriptUrlDialog(
    currentUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var url by remember { mutableStateOf(currentUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("URL Google Apps Script") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tempel URL Web App deployment dari Google Apps Script (diawali https://).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Web App URL") },
                    placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_url_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(url) },
                modifier = Modifier.testTag("save_url_button"),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}

@Composable
private fun ChangePinDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var newPin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ganti PIN Pengaturan") },
        text = {
            OutlinedTextField(
                value = newPin,
                onValueChange = { newPin = it.filter { ch -> ch.isDigit() }.take(8) },
                label = { Text("PIN Baru (min. 4 digit)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_pin_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(newPin) },
                enabled = newPin.length >= 4,
                modifier = Modifier.testTag("save_new_pin_button"),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}

@Composable
private fun EditStoreNameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Nama Toko") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Nama ini tampil di layar Kasir dan header/footer struk thermal 58mm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Toko / Usaha") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_store_name_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_store_name_button"),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}

