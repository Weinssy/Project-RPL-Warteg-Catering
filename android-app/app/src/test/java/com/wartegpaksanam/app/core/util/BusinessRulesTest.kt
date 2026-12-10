package com.wartegpaksanam.app.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class BusinessRulesTest {

    private val jakartaClock: Clock = Clock.fixed(
        Instant.parse("2026-12-09T03:00:00Z"), // 2026-12-09 10:00 WIB
        ZoneId.of("Asia/Jakarta")
    )

    @Test
    fun `TC-01 menolak pemesanan di bawah 10 box`() {
        val res = BusinessRules.validateOrderQuantityAndQuota(requestedBox = 9, kuotaTerpakai = 0)
        assertFalse(res.valid)
        assertTrue(res.message.orEmpty().contains("10 box"))
    }

    @Test
    fun `TC-02 meloloskan pemesanan tepat 10 box`() {
        val res = BusinessRules.validateOrderQuantityAndQuota(requestedBox = 10, kuotaTerpakai = 0)
        assertTrue(res.valid)
        assertEquals(120, res.sisaKuota)
    }

    @Test
    fun `TC-03 menolak pemesanan hari H dan menerima H+1 sampai H+30 di Asia Jakarta`() {
        assertEquals(LocalDate.of(2026, 12, 9), BusinessRules.jakartaToday(jakartaClock))
        assertFalse(BusinessRules.validatePickupDate(LocalDate.of(2026, 12, 9), jakartaClock).valid)
        assertFalse(BusinessRules.validatePickupDate(LocalDate.of(2026, 12, 8), jakartaClock).valid)
        assertTrue(BusinessRules.validatePickupDate(LocalDate.of(2026, 12, 10), jakartaClock).valid)
        assertTrue(BusinessRules.validatePickupDate(LocalDate.of(2027, 1, 8), jakartaClock).valid)
        assertFalse(BusinessRules.validatePickupDate(LocalDate.of(2027, 1, 9), jakartaClock).valid)
    }

    @Test
    fun `jakartaToday dan validatePickupDate tetap memakai zona Asia Jakarta walau clock berzona UTC`() {
        // 2026-12-09T18:00:00Z = 2026-12-10 01:00 WIB
        val utcBoundaryClock = Clock.fixed(Instant.parse("2026-12-09T18:00:00Z"), ZoneOffset.UTC)
        assertEquals(LocalDate.of(2026, 12, 10), BusinessRules.jakartaToday(utcBoundaryClock))
        assertFalse(BusinessRules.validatePickupDate(LocalDate.of(2026, 12, 10), utcBoundaryClock).valid)
        assertTrue(BusinessRules.validatePickupDate(LocalDate.of(2026, 12, 11), utcBoundaryClock).valid)
    }

    @Test
    fun `validatePickupDate string ISO menolak format tidak sah dan tanggal kalender fiktif`() {
        assertFalse(BusinessRules.validatePickupDate("2026-02-30", jakartaClock).valid)
        assertFalse(BusinessRules.validatePickupDate("10-12-2026", jakartaClock).valid)
        assertFalse(BusinessRules.validatePickupDate("2026-12-09", jakartaClock).valid)
        assertTrue(BusinessRules.validatePickupDate("2026-12-10", jakartaClock).valid)
    }

    @Test
    fun `TC-04 menolak pesanan jika melebihi sisa kuota 120 box`() {
        val res = BusinessRules.validateOrderQuantityAndQuota(requestedBox = 10, kuotaTerpakai = 115)
        assertFalse(res.valid)
        assertEquals(5, res.sisaKuota)
        assertTrue(res.message.orEmpty().contains("5 box"))
    }

    @Test
    fun `TC-05 menerima pesanan jika pas 120 box`() {
        val res = BusinessRules.validateOrderQuantityAndQuota(requestedBox = 10, kuotaTerpakai = 110)
        assertTrue(res.valid)
        assertEquals(10, res.sisaKuota)
    }

    @Test
    fun `TC-06 menerapkan voucher diskon 5 persen pada 80 box`() {
        val pricing = BusinessRules.calculateOrderPricing(
            listOf(PricingLine(harga = 23_000, jumlah = 80))
        )
        assertEquals(80, pricing.totalBox)
        assertEquals(1_840_000, pricing.subtotal)
        assertEquals(92_000, pricing.diskon)
        assertEquals(1_748_000, pricing.nominalBayar)
        assertTrue(pricing.isDiscountEligible)
        assertEquals(0, pricing.boxNeededForDiscount)
    }

    @Test
    fun `TC-07 menerapkan voucher diskon 5 persen pada 100 box`() {
        val pricing = BusinessRules.calculateOrderPricing(
            listOf(PricingLine(harga = 23_000, jumlah = 100))
        )
        assertEquals(100, pricing.totalBox)
        assertEquals(2_300_000, pricing.subtotal)
        assertEquals(115_000, pricing.diskon)
        assertEquals(2_185_000, pricing.nominalBayar)
        assertTrue(pricing.isDiscountEligible)
    }

    @Test
    fun `TC-08 tidak memberi diskon di bawah 80 box`() {
        val pricing = BusinessRules.calculateOrderPricing(
            listOf(PricingLine(harga = 23_000, jumlah = 79))
        )
        assertEquals(79, pricing.totalBox)
        assertEquals(1_817_000, pricing.subtotal)
        assertEquals(0, pricing.diskon)
        assertEquals(1_817_000, pricing.nominalBayar)
        assertFalse(pricing.isDiscountEligible)
        assertEquals(1, pricing.boxNeededForDiscount)
    }

    @Test
    fun `TC-09 menolak nama pemesan yang mengandung angka atau kurang dari 2 karakter`() {
        val invalid = BusinessRules.validateCustomerName("Budi 123")
        assertFalse(invalid.valid)
        assertEquals("Nama tidak boleh mengandung angka.", invalid.message)

        assertFalse(BusinessRules.validateCustomerName("A").valid)
        assertFalse(BusinessRules.validateCustomerName("   ").valid)
        assertTrue(BusinessRules.validateCustomerName("Budi Santoso").valid)
    }

    @Test
    fun `validasi jam operasional 09_00 sampai 19_00 WIB dan normalisasi WhatsApp`() {
        assertFalse(BusinessRules.validatePickupTime("08:59").valid)
        assertTrue(BusinessRules.validatePickupTime("09:00").valid)
        assertTrue(BusinessRules.validatePickupTime("19:00").valid)
        assertFalse(BusinessRules.validatePickupTime("19:01").valid)
        assertFalse(BusinessRules.validatePickupTime("12:99").valid)

        assertFalse(BusinessRules.validateWhatsApp("08123").valid)
        val waValid = BusinessRules.validateWhatsApp("0857-8342-3626")
        assertTrue(waValid.valid)
        assertEquals("6285783423626", waValid.normalized)
        assertEquals("6285783423626", BusinessRules.normalizeWhatsAppDigits("0857-8342-3626"))
        assertEquals("6281234567890", BusinessRules.normalizeWhatsAppDigits("81234567890"))
        assertTrue(BusinessRules.isSameWhatsApp("081234567890", "+62 812-3456-7890"))
    }

    @Test
    fun `keranjang campuran hanya menghitung paket dan nasi ke totalBox serta mendiskon seluruh subtotal saat box minimal 80`() {
        assertEquals("box", BusinessRules.getMenuUnit("paket a"))
        assertEquals("box", BusinessRules.getMenuUnit("paket c"))
        assertEquals("box", BusinessRules.getMenuUnit("nasi"))
        assertEquals("porsi", BusinessRules.getMenuUnit("lauk"))
        assertEquals("porsi", BusinessRules.getMenuUnit("sayur"))

        val under80 = BusinessRules.calculateOrderPricing(
            listOf(
                PricingLine(harga = 23_000, jumlah = 60, kategori = "paket a"),
                PricingLine(harga = 5_000, jumlah = 25, kategori = "lauk")
            )
        )
        assertEquals(60, under80.totalBox)
        assertEquals(25, under80.totalPorsi)
        assertEquals(85, under80.totalItems)
        assertFalse(under80.isDiscountEligible)
        assertEquals(0, under80.diskon)
        assertEquals(60 * 23_000 + 25 * 5_000, under80.nominalBayar)

        val at80 = BusinessRules.calculateOrderPricing(
            listOf(
                PricingLine(harga = 23_000, jumlah = 80, kategori = "paket a"),
                PricingLine(harga = 5_000, jumlah = 10, kategori = "sayur")
            )
        )
        assertEquals(80, at80.totalBox)
        assertEquals(10, at80.totalPorsi)
        assertEquals(90, at80.totalItems)
        assertTrue(at80.isDiscountEligible)
        assertEquals(1_890_000, at80.subtotal)
        assertEquals(94_500, at80.diskon)
        assertEquals(1_795_500, at80.nominalBayar)

        val boxesOnly = BusinessRules.countPrimaryBoxes(
            listOf(
                PricingLine(harga = 23_000, jumlah = 120, kategori = "paket a"),
                PricingLine(harga = 5_000, jumlah = 5, kategori = "sayur")
            )
        )
        assertEquals(120, boxesOnly)
        assertTrue(BusinessRules.validateOrderQuantityAndQuota(boxesOnly, 0).valid)
    }

    @Test
    fun `kalkulasi kembalian Fast POS untuk Tunai dan QRIS`() {
        val kurang = BusinessRules.calculatePosChange("tunai", totalHarga = 45_000, uangDiterima = 40_000)
        assertFalse(kurang.valid)

        val tepat = BusinessRules.calculatePosChange("tunai", totalHarga = 45_000, uangDiterima = 45_000)
        assertTrue(tepat.valid)
        assertEquals(45_000, tepat.uangDiterima)
        assertEquals(0, tepat.kembalian)

        val lebih = BusinessRules.calculatePosChange("tunai", totalHarga = 45_000, uangDiterima = 50_000)
        assertTrue(lebih.valid)
        assertEquals(50_000, lebih.uangDiterima)
        assertEquals(5_000, lebih.kembalian)

        val qris = BusinessRules.calculatePosChange("qris", totalHarga = 45_000, uangDiterima = 0)
        assertTrue(qris.valid)
        assertEquals(45_000, qris.uangDiterima)
        assertEquals(0, qris.kembalian)

        val qrisOverpaid = BusinessRules.calculatePosChange("qris", totalHarga = 45_000, uangDiterima = 100_000)
        assertTrue(qrisOverpaid.valid)
        assertEquals(45_000, qrisOverpaid.uangDiterima)
        assertEquals(0, qrisOverpaid.kembalian)

        assertFalse(BusinessRules.calculatePosChange("tunai", totalHarga = 0, uangDiterima = 50_000).valid)
        assertFalse(BusinessRules.calculatePosChange("tunai", totalHarga = 25_000, uangDiterima = -5_000).valid)
        assertFalse(BusinessRules.calculatePosChange("debit", totalHarga = 25_000, uangDiterima = 25_000).valid)
    }
}
