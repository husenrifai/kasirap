package com.example.util

import com.example.data.model.ReceiptData
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.Locale

/**
 * ESC/POS formatter tailored for 58mm thermal printers such as RPP02N (32 characters per line).
 */
object EscPosReceiptBuilder {
    const val PAPER_COLS_58MM = 32
    private val charset: Charset = Charsets.ISO_8859_1

    private val CMD_INIT = byteArrayOf(0x1B, 0x40)
    private val CMD_ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00)
    private val CMD_ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01)
    private val CMD_BOLD_ON = byteArrayOf(0x1B, 0x45, 0x01)
    private val CMD_BOLD_OFF = byteArrayOf(0x1B, 0x45, 0x00)
    private val CMD_SIZE_NORMAL = byteArrayOf(0x1D, 0x21, 0x00)
    private val CMD_SIZE_DOUBLE = byteArrayOf(0x1D, 0x21, 0x11)
    private val CMD_FEED_4 = byteArrayOf(0x1B, 0x64, 0x04)

    fun buildPlainTextPreview(receipt: ReceiptData): String {
        val divider = "-".repeat(PAPER_COLS_58MM)
        val storeTitle = receipt.storeName.trim().ifBlank { "KASIR POS" }
        val sb = StringBuilder()
        sb.appendLine(centerText(storeTitle.uppercase(Locale.getDefault())))
        sb.appendLine(centerText("Struk Kasir 58mm"))
        sb.appendLine(divider)
        sb.appendLine(leftRight("Tgl", CurrencyFormatter.formatDateTime(receipt.timestampMillis)))
        sb.appendLine(leftRight("Admin", truncate(receipt.adminLabel, 24)))
        sb.appendLine(leftRight("No.", truncate(receipt.txId, 24)))
        sb.appendLine(divider)
        receipt.items.forEach { item ->
            sb.appendLine(truncate(item.nama, PAPER_COLS_58MM))
            val qtyPrice = "  ${item.qty} x ${CurrencyFormatter.formatNumber(item.harga)}"
            val subtotal = CurrencyFormatter.formatNumber(item.subtotal)
            sb.appendLine(leftRight(qtyPrice, subtotal))
        }
        sb.appendLine(divider)
        sb.appendLine(leftRight("TOTAL", CurrencyFormatter.formatRupiah(receipt.total)))
        sb.appendLine(leftRight("Tunai", CurrencyFormatter.formatRupiah(receipt.bayar)))
        sb.appendLine(leftRight("Kembalian", CurrencyFormatter.formatRupiah(receipt.kembalian)))
        sb.appendLine(divider)
        sb.appendLine(centerText("Terima kasih telah berbelanja"))
        sb.appendLine(centerText("di $storeTitle!"))
        return sb.toString().trimEnd()
    }

    fun buildEscPosBytes(receipt: ReceiptData): ByteArray {
        val out = ByteArrayOutputStream()
        val divider = "-".repeat(PAPER_COLS_58MM)
        val storeTitle = receipt.storeName.trim().ifBlank { "KASIR POS" }

        out.write(CMD_INIT)
        out.write(CMD_ALIGN_CENTER)
        out.write(CMD_BOLD_ON)
        out.write(CMD_SIZE_DOUBLE)
        out.writeLine(storeTitle.uppercase(Locale.getDefault()))
        out.write(CMD_SIZE_NORMAL)
        out.write(CMD_BOLD_OFF)
        out.writeLine("Struk Penjualan")
        out.write(CMD_ALIGN_LEFT)
        out.writeLine(divider)
        out.writeLine(leftRight("Tgl", CurrencyFormatter.formatDateTime(receipt.timestampMillis)))
        out.writeLine(leftRight("Admin", truncate(receipt.adminLabel, 24)))
        out.writeLine(leftRight("No.", truncate(receipt.txId, 24)))
        out.writeLine(divider)

        receipt.items.forEach { item ->
            out.writeLine(truncate(item.nama, PAPER_COLS_58MM))
            val qtyPrice = "  ${item.qty} x ${CurrencyFormatter.formatNumber(item.harga)}"
            val subtotal = CurrencyFormatter.formatNumber(item.subtotal)
            out.writeLine(leftRight(qtyPrice, subtotal))
        }

        out.writeLine(divider)
        out.write(CMD_BOLD_ON)
        out.writeLine(leftRight("TOTAL", CurrencyFormatter.formatRupiah(receipt.total)))
        out.write(CMD_BOLD_OFF)
        out.writeLine(leftRight("Tunai", CurrencyFormatter.formatRupiah(receipt.bayar)))
        out.writeLine(leftRight("Kembalian", CurrencyFormatter.formatRupiah(receipt.kembalian)))
        out.writeLine(divider)
        out.write(CMD_ALIGN_CENTER)
        out.writeLine("Terima kasih telah berbelanja")
        out.writeLine("di $storeTitle!")
        out.write(CMD_FEED_4)
        out.write(CMD_ALIGN_LEFT)
        return out.toByteArray()
    }

    fun buildTestPrintBytes(storeName: String, adminLabel: String, printerName: String): ByteArray {
        val out = ByteArrayOutputStream()
        val divider = "-".repeat(PAPER_COLS_58MM)
        val storeTitle = storeName.trim().ifBlank { "KASIR POS" }
        out.write(CMD_INIT)
        out.write(CMD_ALIGN_CENTER)
        out.write(CMD_BOLD_ON)
        out.write(CMD_SIZE_DOUBLE)
        out.writeLine(storeTitle.uppercase(Locale.getDefault()))
        out.write(CMD_SIZE_NORMAL)
        out.write(CMD_BOLD_OFF)
        out.writeLine("TES CETAK PRINTER 58mm")
        out.write(CMD_ALIGN_LEFT)
        out.writeLine(divider)
        out.writeLine(leftRight("Printer", truncate(printerName, 22)))
        out.writeLine(leftRight("Admin", truncate(adminLabel, 24)))
        out.writeLine(leftRight("Waktu", CurrencyFormatter.formatDateTime(System.currentTimeMillis())))
        out.writeLine(divider)
        out.write(CMD_ALIGN_CENTER)
        out.writeLine("Koneksi Bluetooth berhasil!")
        out.write(CMD_FEED_4)
        out.write(CMD_ALIGN_LEFT)
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.writeLine(text: String) {
        val clean = sanitizeAscii(text)
        write(clean.toByteArray(charset))
        write(0x0A)
    }

    private fun sanitizeAscii(text: String): String =
        text.map { ch -> if (ch.code in 32..126) ch else ' ' }.joinToString("")

    private fun leftRight(left: String, right: String): String {
        val maxLeft = (PAPER_COLS_58MM - right.length - 1).coerceAtLeast(1)
        val trimmedLeft = truncate(left, maxLeft)
        val spaces = (PAPER_COLS_58MM - trimmedLeft.length - right.length).coerceAtLeast(1)
        return trimmedLeft + " ".repeat(spaces) + right
    }

    private fun centerText(text: String): String {
        val clean = truncate(text, PAPER_COLS_58MM)
        val pad = ((PAPER_COLS_58MM - clean.length) / 2).coerceAtLeast(0)
        return " ".repeat(pad) + clean
    }

    private fun truncate(text: String, maxLen: Int): String {
        val clean = text.trim()
        return if (clean.length <= maxLen) clean else clean.take(maxLen)
    }
}
