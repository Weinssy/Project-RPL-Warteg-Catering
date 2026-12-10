package com.wartegpaksanam.app.core.util

import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Konstanta aturan bisnis mutlak Warteg Pak Sanam (selaras dengan `src/lib/config.ts`).
 */
object WartegConstants {
    const val KAPASITAS_HARIAN = 120
    const val MINIMAL_BOX = 10
    const val STOK_MAKS = 120
    const val MIN_BOX_DISKON = 80
    const val PERSEN_DISKON = 5
    const val TIMEZONE = "Asia/Jakarta"
    val JAKARTA_ZONE: ZoneId = ZoneId.of(TIMEZONE)
    const val JAM_BUKA = "09:00"
    const val JAM_TUTUP = "19:00"
    const val MIN_H_MINUS = 1L
    const val MAX_HARI_KE = 30L
    const val WHATSAPP_NUMBER = "6285783423626"
    const val TELEPON_DISPLAY = "0857-8342-3626"
    const val NAMA_WARTEG = "Warteg Pak Sanam"
    const val ALAMAT = "Jalan BDN 1 Cilandak Barat, Jakarta Selatan"
    const val LOKASI_AMBIL = "Warteg Pak Sanam, Jalan BDN 1 Cilandak Barat, Jakarta Selatan (ambil sendiri)"
    const val MAX_UPLOAD_BYTES = 5 * 1024 * 1024
}

data class ValidationResult(
    val valid: Boolean,
    val message: String? = null,
    val normalized: String? = null
)

data class PricingLine(
    val harga: Int,
    val jumlah: Int,
    val kategori: String? = null,
    val unit: String? = null
)

data class PricingSummary(
    val totalBox: Int,
    val totalPorsi: Int,
    val totalItems: Int,
    val subtotal: Int,
    val diskon: Int,
    val nominalBayar: Int,
    val isDiscountEligible: Boolean,
    val boxNeededForDiscount: Int
)

data class QuotaValidationResult(
    val valid: Boolean,
    val sisaKuota: Int,
    val message: String? = null
)

data class PosPaymentCalcResult(
    val valid: Boolean,
    val uangDiterima: Int,
    val kembalian: Int,
    val message: String? = null
)

/**
 * Implementasi aturan bisnis katering dan Fast POS Warteg Pak Sanam.
 * Seluruh operasi tanggal deterministik terhadap zona waktu Asia/Jakarta melalui injeksi [Clock].
 */
object BusinessRules {

    private fun defaultClock(): Clock = Clock.system(WartegConstants.JAKARTA_ZONE)

    fun jakartaToday(clock: Clock = defaultClock()): LocalDate {
        return clock.instant().atZone(WartegConstants.JAKARTA_ZONE).toLocalDate()
    }

    fun minPickupDate(clock: Clock = defaultClock()): LocalDate =
        jakartaToday(clock).plusDays(WartegConstants.MIN_H_MINUS)

    fun maxPickupDate(clock: Clock = defaultClock()): LocalDate =
        jakartaToday(clock).plusDays(WartegConstants.MAX_HARI_KE)

    fun validatePickupDate(
        date: LocalDate,
        clock: Clock = defaultClock()
    ): ValidationResult {
        val minDate = minPickupDate(clock)
        val maxDate = maxPickupDate(clock)
        if (date.isBefore(minDate)) {
            return ValidationResult(
                valid = false,
                message = "Pemesanan wajib minimal H-1 (paling cepat untuk tanggal $minDate)."
            )
        }
        if (date.isAfter(maxDate)) {
            return ValidationResult(
                valid = false,
                message = "Tanggal pengambilan maksimal ${WartegConstants.MAX_HARI_KE} hari ke depan ($maxDate)."
            )
        }
        return ValidationResult(valid = true)
    }

    fun validatePickupDate(
        isoDate: String,
        clock: Clock = defaultClock()
    ): ValidationResult {
        val clean = isoDate.trim()
        if (!Regex("""^\d{4}-\d{2}-\d{2}$""").matches(clean)) {
            return ValidationResult(
                valid = false,
                message = "Format tanggal pengambilan tidak valid."
            )
        }
        val parsed = try {
            LocalDate.parse(clean, DateTimeFormatter.ISO_LOCAL_DATE)
        } catch (_: DateTimeParseException) {
            return ValidationResult(
                valid = false,
                message = "Format tanggal pengambilan tidak valid."
            )
        }
        return validatePickupDate(parsed, clock)
    }

    fun validatePickupTime(jam: String): ValidationResult {
        val clean = jam.trim().take(5)
        if (!Regex("""^\d{2}:\d{2}$""").matches(clean)) {
            return ValidationResult(
                valid = false,
                message = "Format jam pengambilan tidak valid."
            )
        }
        val parsedTime = try {
            LocalTime.parse(clean, DateTimeFormatter.ofPattern("HH:mm"))
        } catch (_: DateTimeParseException) {
            return ValidationResult(
                valid = false,
                message = "Format jam pengambilan tidak valid."
            )
        }
        val buka = LocalTime.parse(WartegConstants.JAM_BUKA)
        val tutup = LocalTime.parse(WartegConstants.JAM_TUTUP)
        if (parsedTime.isBefore(buka) || parsedTime.isAfter(tutup)) {
            return ValidationResult(
                valid = false,
                message = "Jam pengambilan hanya tersedia pukul ${WartegConstants.JAM_BUKA} – ${WartegConstants.JAM_TUTUP} WIB."
            )
        }
        return ValidationResult(valid = true)
    }

    /**
     * Validasi nama pemesan: minimal 2 karakter dan dilarang mengandung angka (TC-09).
     */
    fun validateCustomerName(nama: String): ValidationResult {
        val clean = nama.trim()
        if (clean.length < 2) {
            return ValidationResult(
                valid = false,
                message = "Nama pemesan wajib diisi minimal 2 karakter."
            )
        }
        if (clean.any { it.isDigit() }) {
            return ValidationResult(
                valid = false,
                message = "Nama tidak boleh mengandung angka."
            )
        }
        return ValidationResult(valid = true)
    }

    fun normalizeWhatsAppDigits(input: String): String {
        val digits = input.filter { it in '0'..'9' }
        return when {
            digits.startsWith("0") -> "62${digits.drop(1)}"
            digits.startsWith("8") -> "62$digits"
            else -> digits
        }
    }

    fun isSameWhatsApp(a: String, b: String): Boolean {
        val na = normalizeWhatsAppDigits(a)
        val nb = normalizeWhatsAppDigits(b)
        return na.length >= 10 && na == nb
    }

    fun validateWhatsApp(input: String): ValidationResult {
        val digits = input.filter { it in '0'..'9' }
        if (digits.length < 10 || digits.length > 15) {
            return ValidationResult(
                valid = false,
                message = "Nomor WhatsApp harus berisi 10 sampai 15 digit angka."
            )
        }
        return ValidationResult(
            valid = true,
            normalized = normalizeWhatsAppDigits(digits)
        )
    }

    fun getMenuUnit(kategori: String): String {
        val k = kategori.trim().lowercase(Locale.ROOT)
        return if (k.startsWith("paket") || k == "nasi") "box" else "porsi"
    }

    private fun resolveItemUnit(line: PricingLine): String = when {
        !line.unit.isNullOrBlank() -> line.unit.trim().lowercase(Locale.ROOT)
        !line.kategori.isNullOrBlank() -> getMenuUnit(line.kategori)
        else -> "box"
    }

    fun countPrimaryBoxes(items: List<PricingLine>): Int =
        items.sumOf { line ->
            if (resolveItemUnit(line) == "box") maxOf(0, line.jumlah) else 0
        }

    /**
     * Menghitung harga & diskon 5% bila total box utama >= 80 box (TC-06, TC-07, TC-08).
     * Diskon 5% diterapkan ke total subtotal gabungan (box + porsi).
     */
    fun calculateOrderPricing(items: List<PricingLine>): PricingSummary {
        var totalBox = 0
        var totalPorsi = 0
        var subtotalLong = 0L

        for (item in items) {
            val qty = maxOf(0, item.jumlah)
            val price = maxOf(0, item.harga)
            if (resolveItemUnit(item) == "box") {
                totalBox += qty
            } else {
                totalPorsi += qty
            }
            subtotalLong += qty.toLong() * price.toLong()
        }

        val subtotal = subtotalLong.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val totalItems = totalBox + totalPorsi
        val isDiscountEligible = totalBox >= WartegConstants.MIN_BOX_DISKON
        val diskon = if (isDiscountEligible) {
            Math.round(subtotalLong * WartegConstants.PERSEN_DISKON / 100.0).toInt()
        } else {
            0
        }
        val nominalBayar = maxOf(0, subtotal - diskon)
        val boxNeededForDiscount = maxOf(0, WartegConstants.MIN_BOX_DISKON - totalBox)

        return PricingSummary(
            totalBox = totalBox,
            totalPorsi = totalPorsi,
            totalItems = totalItems,
            subtotal = subtotal,
            diskon = diskon,
            nominalBayar = nominalBayar,
            isDiscountEligible = isDiscountEligible,
            boxNeededForDiscount = boxNeededForDiscount
        )
    }

    fun validateOrderQuantityAndQuota(
        requestedBox: Int,
        kuotaTerpakai: Int
    ): QuotaValidationResult {
        val sisaKuota = maxOf(0, WartegConstants.KAPASITAS_HARIAN - maxOf(0, kuotaTerpakai))

        if (requestedBox < WartegConstants.MINIMAL_BOX) {
            return QuotaValidationResult(
                valid = false,
                sisaKuota = sisaKuota,
                message = "Minimal pemesanan katering adalah ${WartegConstants.MINIMAL_BOX} box."
            )
        }

        if (requestedBox > sisaKuota) {
            return QuotaValidationResult(
                valid = false,
                sisaKuota = sisaKuota,
                message = "Kapasitas dapur penuh! Sisa kuota pada tanggal tersebut hanya $sisaKuota box."
            )
        }

        return QuotaValidationResult(valid = true, sisaKuota = sisaKuota)
    }

    fun calculatePosChange(
        metode: String,
        totalHarga: Int,
        uangDiterima: Int
    ): PosPaymentCalcResult {
        if (totalHarga <= 0) {
            return PosPaymentCalcResult(
                valid = false,
                uangDiterima = 0,
                kembalian = 0,
                message = "Total harga transaksi POS harus lebih dari 0."
            )
        }

        return when (metode.trim().lowercase(Locale.ROOT)) {
            "qris" -> PosPaymentCalcResult(
                valid = true,
                uangDiterima = totalHarga,
                kembalian = 0
            )
            "tunai" -> when {
                uangDiterima < 0 -> PosPaymentCalcResult(
                    valid = false,
                    uangDiterima = 0,
                    kembalian = 0,
                    message = "Nominal uang diterima tidak valid."
                )
                uangDiterima < totalHarga -> PosPaymentCalcResult(
                    valid = false,
                    uangDiterima = uangDiterima,
                    kembalian = 0,
                    message = "Uang diterima kurang dari total tagihan."
                )
                else -> PosPaymentCalcResult(
                    valid = true,
                    uangDiterima = uangDiterima,
                    kembalian = uangDiterima - totalHarga
                )
            }
            else -> PosPaymentCalcResult(
                valid = false,
                uangDiterima = 0,
                kembalian = 0,
                message = "Metode pembayaran POS tidak valid."
            )
        }
    }
}

fun jakartaToday(clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)): LocalDate =
    BusinessRules.jakartaToday(clock)

fun validatePickupDate(date: LocalDate, clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)): ValidationResult =
    BusinessRules.validatePickupDate(date, clock)

fun validatePickupDate(isoDate: String, clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)): ValidationResult =
    BusinessRules.validatePickupDate(isoDate, clock)

fun validatePickupTime(jam: String): ValidationResult =
    BusinessRules.validatePickupTime(jam)

fun validateCustomerName(nama: String): ValidationResult =
    BusinessRules.validateCustomerName(nama)

fun normalizeWhatsAppDigits(input: String): String =
    BusinessRules.normalizeWhatsAppDigits(input)

fun isSameWhatsApp(a: String, b: String): Boolean =
    BusinessRules.isSameWhatsApp(a, b)

fun validateWhatsApp(input: String): ValidationResult =
    BusinessRules.validateWhatsApp(input)

fun getMenuUnit(kategori: String): String =
    BusinessRules.getMenuUnit(kategori)

fun countPrimaryBoxes(items: List<PricingLine>): Int =
    BusinessRules.countPrimaryBoxes(items)

fun calculateOrderPricing(items: List<PricingLine>): PricingSummary =
    BusinessRules.calculateOrderPricing(items)

fun validateOrderQuantityAndQuota(requestedBox: Int, kuotaTerpakai: Int): QuotaValidationResult =
    BusinessRules.validateOrderQuantityAndQuota(requestedBox, kuotaTerpakai)

fun calculatePosChange(metode: String, totalHarga: Int, uangDiterima: Int): PosPaymentCalcResult =
    BusinessRules.calculatePosChange(metode, totalHarga, uangDiterima)
