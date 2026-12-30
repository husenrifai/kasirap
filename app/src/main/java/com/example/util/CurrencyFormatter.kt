package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CurrencyFormatter {
    private val idLocale = Locale.forLanguageTag("id-ID")
    private val symbols = DecimalFormatSymbols(idLocale).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    private val numberFormat = DecimalFormat("#,##0", symbols)
    private val dateTimeFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", idLocale)
    private val shortTimeFormat = SimpleDateFormat("HH:mm", idLocale)
    private val txStampFormat = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply {
        timeZone = TimeZone.getDefault()
    }

    fun formatRupiah(amount: Long): String = "Rp${numberFormat.format(amount)}"

    fun formatNumber(amount: Long): String = numberFormat.format(amount)

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "Belum pernah"
        return synchronized(dateTimeFormat) { dateTimeFormat.format(Date(millis)) }
    }

    fun formatTime(millis: Long): String =
        synchronized(shortTimeFormat) { shortTimeFormat.format(Date(millis)) }

    fun formatIsoTimestamp(millis: Long): String =
        synchronized(isoFormat) { isoFormat.format(Date(millis)) }

    fun generateTxId(deviceId: String, millis: Long): String {
        val stamp = synchronized(txStampFormat) { txStampFormat.format(Date(millis)) }
        val suffix = deviceId.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").ifEmpty { "POS" }
        return "TX-$suffix-$stamp"
    }
}
