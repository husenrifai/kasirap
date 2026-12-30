package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.JetBrainsMono

private const val APPS_SCRIPT_SAMPLE = """// Google Apps Script Web App - Kasir POS Universal
// Sheets: PRODUK, PEGAWAI, LOG_PERUBAHAN
// Deploy -> Web App -> Execute as: Me -> Access: Anyone

function doGet(e) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const deviceId = (e.parameter.device_id || "").toLowerCase();

  const pRows = ss.getSheetByName("PRODUK").getDataRange().getValues().slice(1);
  const produk = pRows.filter(r => r[1]).map(r => ({
    kode_qr: String(r[0] || ""),
    nama: String(r[1] || ""),
    harga: Number(r[2] || 0),
    satuan: String(r[3] || "pcs"),
    stok: Number(r[4] || 0),
  }));

  const sRows = ss.getSheetByName("PEGAWAI").getDataRange().getValues().slice(1);
  let adminLabel = deviceId;
  sRows.forEach(r => {
    if (String(r[0] || "").toLowerCase() === deviceId) {
      adminLabel = String(r[1] || deviceId);
    }
  });

  return ContentService.createTextOutput(JSON.stringify({
    status: "ok",
    nama_toko: "", // opsional: isi jika ingin nama toko diatur dari server
    produk: produk,
    admin_label: adminLabel,
  })).setMimeType(ContentService.MimeType.JSON);
}

function doPost(e) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const data = JSON.parse(e.postData.contents);
  const log = ss.getSheetByName("LOG_PERUBAHAN");

  if (data.action === "set_admin") {
    // Remote update nama admin (mis. dari Termux curl)
    const sheet = ss.getSheetByName("PEGAWAI");
    const rows = sheet.getDataRange().getValues();
    let updated = false;
    for (let i = 1; i < rows.length; i++) {
      if (String(rows[i][0]).toLowerCase() === String(data.device_id).toLowerCase()) {
        sheet.getRange(i + 1, 2).setValue(data.admin_label);
        updated = true;
        break;
      }
    }
    if (!updated) sheet.appendRow([data.device_id, data.admin_label]);
    log.appendRow([new Date(), "UPDATE_ADMIN", data.device_id, data.admin_label, "", 0, 0, 0]);
    return ContentService.createTextOutput(JSON.stringify({ status: "ok" }))
      .setMimeType(ContentService.MimeType.JSON);
  }

  log.appendRow([
    data.timestamp,
    "TRANSAKSI",
    data.device_id,
    data.admin,
    data.ringkasan_item,
    data.total,
    data.bayar,
    data.kembalian
  ]);
  return ContentService.createTextOutput(JSON.stringify({ status: "ok", message: "Tersimpan" }))
    .setMimeType(ContentService.MimeType.JSON);
}"""

@Composable
fun AppsScriptGuideDialog(
    onCopied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "Panduan Google Apps Script",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Buat 3 tab sheet: PRODUK (kode_qr, nama, harga, satuan, stok), PEGAWAI (device_id, admin_label), dan LOG_PERUBAHAN.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = APPS_SCRIPT_SAMPLE,
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Apps Script Kasir POS", APPS_SCRIPT_SAMPLE))
                            onCopied()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_apps_script_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Salin Kode")
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("close_apps_script_dialog"),
                    ) {
                        Text("Tutup")
                    }
                }
            }
        }
    }
}
