package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.BtPrinterDevice
import com.example.data.model.ReceiptData
import com.example.util.EscPosReceiptBuilder
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BluetoothPrinterService(private val context: Context) {
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private val bluetoothAdapter: BluetoothAdapter?
        get() = context.getSystemService(BluetoothManager::class.java)?.adapter

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
            )
        } else {
            emptyArray()
        }
    }

    fun hasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothAvailable(): Boolean = bluetoothAdapter != null

    fun isBluetoothEnabled(): Boolean = runCatching { bluetoothAdapter?.isEnabled == true }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BtPrinterDevice> {
        if (!hasBluetoothPermissions()) return emptyList()
        val adapter = bluetoothAdapter ?: return emptyList()
        return runCatching {
            adapter.bondedDevices.orEmpty().map { device ->
                BtPrinterDevice(
                    name = device.name?.takeIf { it.isNotBlank() } ?: "Printer Bluetooth",
                    macAddress = device.address,
                    isPaired = true,
                )
            }.sortedBy { it.name.lowercase() }
        }.getOrDefault(emptyList())
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery(
        onDeviceFound: (BtPrinterDevice) -> Unit,
        onFinished: () -> Unit,
    ): BroadcastReceiver? {
        if (!hasBluetoothPermissions()) {
            onFinished()
            return null
        }
        val adapter = bluetoothAdapter ?: run {
            onFinished()
            return null
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device: BluetoothDevice? =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                            } else {
                                @Suppress("DEPRECATION")
                                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                            }
                        if (device != null && !device.address.isNullOrBlank()) {
                            onDeviceFound(
                                BtPrinterDevice(
                                    name = device.name?.takeIf { it.isNotBlank() } ?: "Perangkat Bluetooth",
                                    macAddress = device.address,
                                    isPaired = device.bondState == BluetoothDevice.BOND_BONDED,
                                ),
                            )
                        }
                    }

                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> onFinished()
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        runCatching {
            if (adapter.isDiscovering) adapter.cancelDiscovery()
            adapter.startDiscovery()
        }.onFailure {
            runCatching { context.unregisterReceiver(receiver) }
            onFinished()
            return null
        }
        return receiver
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery(receiver: BroadcastReceiver?) {
        runCatching {
            if (hasBluetoothPermissions()) {
                bluetoothAdapter?.takeIf { it.isDiscovering }?.cancelDiscovery()
            }
        }
        if (receiver != null) {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    suspend fun printReceipt(macAddress: String, receipt: ReceiptData): Result<String> {
        val bytes = EscPosReceiptBuilder.buildEscPosBytes(receipt)
        return sendRawBytes(macAddress, bytes)
    }

    suspend fun printTestReceipt(
        macAddress: String,
        storeName: String,
        printerName: String,
        adminLabel: String,
    ): Result<String> {
        val bytes = EscPosReceiptBuilder.buildTestPrintBytes(storeName, adminLabel, printerName)
        return sendRawBytes(macAddress, bytes)
    }

    @SuppressLint("MissingPermission")
    private suspend fun sendRawBytes(macAddress: String, bytes: ByteArray): Result<String> =
        withContext(Dispatchers.IO) {
            var socket: BluetoothSocket? = null
            try {
                if (!hasBluetoothPermissions()) {
                    return@withContext Result.failure(
                        SecurityException("Izin Bluetooth belum diberikan."),
                    )
                }
                val adapter = bluetoothAdapter
                    ?: return@withContext Result.failure(IOException("Perangkat tidak memiliki Bluetooth."))
                if (!adapter.isEnabled) {
                    return@withContext Result.failure(IOException("Bluetooth belum aktif. Nyalakan Bluetooth terlebih dahulu."))
                }
                val cleanMac = macAddress.trim().uppercase()
                if (cleanMac.isEmpty()) {
                    return@withContext Result.failure(IOException("Printer Bluetooth belum dipilih di Pengaturan."))
                }

                runCatching { if (adapter.isDiscovering) adapter.cancelDiscovery() }
                val device = adapter.getRemoteDevice(cleanMac)
                socket = device.createRfcommSocketToServiceRecord(sppUuid)
                socket.connect()
                socket.outputStream.use { out ->
                    out.write(bytes)
                    out.flush()
                    Thread.sleep(250)
                }
                Result.success("Struk terkirim ke printer.")
            } catch (e: Exception) {
                Result.failure(
                    IOException(
                        e.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Gagal mencetak ke printer Bluetooth. Pastikan RPP02N menyala & ter-pair.",
                    ),
                )
            } finally {
                runCatching { socket?.close() }
            }
        }
}
