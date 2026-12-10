package com.wartegpaksanam.app.core.util

import com.wartegpaksanam.app.core.designsystem.WartegTone
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

data class BadgeMeta(
    val label: String,
    val tone: WartegTone
)

/**
 * Formatter Rupiah, tanggal/waktu WIB, dan pemetaan label status pembayaran & dapur.
 */
object Formatters {

    private val idLocale: Locale = Locale.forLanguageTag("id-ID")
    private val indoFullDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", idLocale)
    private val indoShortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", idLocale)
    private val indoDateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", idLocale)

    private fun rupiahSymbols(): DecimalFormatSymbols =
        DecimalFormatSymbols(idLocale).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }

    fun formatRupiah(amount: Int?): String = formatRupiah((amount ?: 0).toLong())

    fun formatRupiah(amount: Long?): String {
        val value = amount ?: 0L
        val formatted = DecimalFormat("#,##0", rupiahSymbols()).format(abs(value))
        return if (value < 0L) "-Rp $formatted" else "Rp $formatted"
    }

    fun formatTanggalIndo(date: LocalDate): String =
        date.format(indoFullDateFormatter)

    fun formatTanggalIndo(isoDate: String?): String {
        val raw = isoDate?.trim().orEmpty()
        if (raw.isEmpty()) return "-"
        val clean = raw.take(10)
        return try {
            LocalDate.parse(clean, DateTimeFormatter.ISO_LOCAL_DATE).format(indoFullDateFormatter)
        } catch (_: Exception) {
            raw
        }
    }

    fun formatTanggalSingkat(date: LocalDate): String =
        date.format(indoShortDateFormatter)

    fun formatTanggalSingkat(isoDate: String?): String {
        val raw = isoDate?.trim().orEmpty()
        if (raw.isEmpty()) return "-"
        val clean = raw.take(10)
        return try {
            LocalDate.parse(clean, DateTimeFormatter.ISO_LOCAL_DATE).format(indoShortDateFormatter)
        } catch (_: Exception) {
            raw
        }
    }

    fun formatDateTimeWib(isoTimestamp: String?): String {
        val raw = isoTimestamp?.trim().orEmpty()
        if (raw.isEmpty()) return "-"
        val zoned = runCatching {
            OffsetDateTime.parse(raw).atZoneSameInstant(WartegConstants.JAKARTA_ZONE)
        }.recoverCatching {
            Instant.parse(raw).atZone(WartegConstants.JAKARTA_ZONE)
        }.recoverCatching {
            LocalDateTime.parse(raw).atZone(WartegConstants.JAKARTA_ZONE)
        }.getOrNull() ?: return raw

        return "${zoned.format(indoDateTimeFormatter)} WIB"
    }

    fun formatJamWib(jam: String?): String {
        val raw = jam?.trim().orEmpty()
        if (raw.isEmpty()) return "-"
        return "${raw.take(5)} WIB"
    }

    fun getPaymentStatusMeta(statusBayar: String): BadgeMeta = when (statusBayar) {
        "berhasil", "lunas" -> BadgeMeta(label = "LUNAS", tone = WartegTone.OK)
        "menunggu_verifikasi" -> BadgeMeta(label = "Menunggu Verifikasi", tone = WartegTone.NEUTRAL)
        "ditolak" -> BadgeMeta(label = "Bukti Ditolak", tone = WartegTone.BAD)
        "kedaluwarsa" -> BadgeMeta(label = "Kedaluwarsa", tone = WartegTone.BAD)
        "dibatalkan", "gagal" -> BadgeMeta(label = "Dibatalkan", tone = WartegTone.BAD)
        else -> BadgeMeta(label = "Belum Dibayar", tone = WartegTone.WARN)
    }

    fun getKitchenStatusMeta(status: String): BadgeMeta = when (status) {
        "Sedang Dimasak" -> BadgeMeta(label = "Sedang Dimasak", tone = WartegTone.NEUTRAL)
        "Siap Diambil" -> BadgeMeta(label = "Siap Diambil", tone = WartegTone.OK)
        "Selesai" -> BadgeMeta(label = "Selesai", tone = WartegTone.OK)
        "Dibatalkan" -> BadgeMeta(label = "Dibatalkan", tone = WartegTone.BAD)
        "Dikonfirmasi" -> BadgeMeta(label = "Dikonfirmasi", tone = WartegTone.NEUTRAL)
        else -> BadgeMeta(
            label = status.ifBlank { "Menunggu Konfirmasi" },
            tone = WartegTone.WARN
        )
    }

    fun isPaidStatus(statusBayar: String): Boolean =
        statusBayar == "berhasil" || statusBayar == "lunas"
}

fun formatRupiah(amount: Int?): String = Formatters.formatRupiah(amount)

fun formatRupiah(amount: Long?): String = Formatters.formatRupiah(amount)

fun formatTanggalIndo(isoDate: String?): String = Formatters.formatTanggalIndo(isoDate)

fun formatTanggalIndo(date: LocalDate): String = Formatters.formatTanggalIndo(date)

fun formatTanggalSingkat(isoDate: String?): String = Formatters.formatTanggalSingkat(isoDate)

fun formatTanggalSingkat(date: LocalDate): String = Formatters.formatTanggalSingkat(date)

fun formatDateTimeWib(isoTimestamp: String?): String = Formatters.formatDateTimeWib(isoTimestamp)

fun formatJamWib(jam: String?): String = Formatters.formatJamWib(jam)

fun getPaymentStatusMeta(statusBayar: String): BadgeMeta = Formatters.getPaymentStatusMeta(statusBayar)

fun getKitchenStatusMeta(status: String): BadgeMeta = Formatters.getKitchenStatusMeta(status)

fun isPaidStatus(statusBayar: String): Boolean = Formatters.isPaidStatus(statusBayar)
