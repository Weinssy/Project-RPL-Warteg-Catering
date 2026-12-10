package com.wartegpaksanam.app.feature.customer

import com.wartegpaksanam.app.data.model.CatalogMenuItemDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class CustomerStateTest {

    private val jakartaClock: Clock = Clock.fixed(
        Instant.parse("2026-12-09T03:00:00Z"), // 2026-12-09 10:00 WIB
        ZoneId.of("Asia/Jakarta")
    )

    private val paketA = CatalogMenuItemDto(
        id = 1L,
        nama = "Paket Ayam Goreng",
        harga = 25_000,
        kategori = "paket a",
        aktif = true,
        tersediaHariIni = true,
        sisaStokHariIni = 120,
        unit = "box"
    )

    private val nasiPutih = CatalogMenuItemDto(
        id = 2L,
        nama = "Nasi Putih Box",
        harga = 8_000,
        kategori = "nasi",
        aktif = true,
        tersediaHariIni = true,
        sisaStokHariIni = 100,
        unit = "box"
    )

    private val laukTambahan = CatalogMenuItemDto(
        id = 3L,
        nama = "Telur Balado",
        harga = 6_000,
        kategori = "lauk",
        aktif = true,
        tersediaHariIni = true,
        sisaStokHariIni = 40,
        unit = "porsi"
    )

    private val sayurTambahan = CatalogMenuItemDto(
        id = 4L,
        nama = "Tumis Kangkung",
        harga = 5_000,
        kategori = "sayur",
        aktif = true,
        tersediaHariIni = true,
        sisaStokHariIni = 30,
        unit = "porsi"
    )

    private val allMenus = listOf(paketA, nasiPutih, laukTambahan, sayurTambahan)

    @Test
    fun `box item dibatasi oleh sisa kuota harian dan stok item`() {
        val initial = mapOf(paketA.id to 80)
        val result = CustomerCartEngine.updateItemQuantity(
            quantities = initial,
            menu = nasiPutih,
            requestedQty = 50,
            menus = allMenus,
            sisaKuota = 110
        )

        // Sisa kuota 110 - 80 box paketA = max 30 box nasiPutih
        assertEquals(30, result.appliedQty)
        assertEquals(30, result.updatedQuantities[nasiPutih.id])
        assertNotNull(result.noticeMessage)
    }

    @Test
    fun `lauk dan sayur porsi tidak memakan kuota box walau total box sudah mencapai 120`() {
        val initial = mapOf(paketA.id to 120)
        val result = CustomerCartEngine.updateItemQuantity(
            quantities = initial,
            menu = laukTambahan,
            requestedQty = 25,
            menus = allMenus,
            sisaKuota = 120
        )

        assertEquals(25, result.appliedQty)
        assertEquals(25, result.updatedQuantities[laukTambahan.id])
        assertNull(result.noticeMessage)

        val cappedByStock = CustomerCartEngine.updateItemQuantity(
            quantities = result.updatedQuantities,
            menu = sayurTambahan,
            requestedQty = 50,
            menus = allMenus,
            sisaKuota = 120
        )
        assertEquals(30, cappedByStock.appliedQty)
        assertNotNull(cappedByStock.noticeMessage)
    }

    @Test
    fun `diskon 5 persen hanya aktif jika totalBox minimal 80 dan tidak menghitung porsi`() {
        val lines79Box = CustomerCartEngine.buildCartLines(
            quantities = mapOf(paketA.id to 79, laukTambahan.id to 20),
            menus = allMenus
        )
        val pricing79 = CustomerCartEngine.calculatePricing(lines79Box)
        assertEquals(79, pricing79.totalBox)
        assertEquals(20, pricing79.totalPorsi)
        assertEquals(0, pricing79.diskon)
        assertFalse(pricing79.isDiscountEligible)
        assertEquals(1, pricing79.boxNeededForDiscount)

        val lines80Box = CustomerCartEngine.buildCartLines(
            quantities = mapOf(paketA.id to 80, laukTambahan.id to 10),
            menus = allMenus
        )
        val pricing80 = CustomerCartEngine.calculatePricing(lines80Box)
        assertEquals(80, pricing80.totalBox)
        assertEquals(10, pricing80.totalPorsi)
        assertEquals(2_060_000, pricing80.subtotal)
        assertEquals(103_000, pricing80.diskon)
        assertEquals(1_957_000, pricing80.nominalBayar)
        assertTrue(pricing80.isDiscountEligible)
    }

    @Test
    fun `sinkronisasi katalog menghapus menu habis dan menyesuaikan stok serta harga terbaru`() {
        val updatedPaketA = paketA.copy(harga = 27_000, sisaStokHariIni = 15)
        val soldOutLauk = laukTambahan.copy(tersediaHariIni = false, sisaStokHariIni = 0)
        val newCatalog = listOf(updatedPaketA, soldOutLauk)

        val sync = CustomerCartEngine.syncQuantitiesWithCatalog(
            quantities = mapOf(paketA.id to 25, laukTambahan.id to 10),
            menus = newCatalog
        )

        assertEquals(mapOf(paketA.id to 15), sync.updatedQuantities)
        assertTrue(sync.adjustedMessages.isNotEmpty())

        val lines = CustomerCartEngine.buildCartLines(sync.updatedQuantities, newCatalog)
        assertEquals(1, lines.size)
        assertEquals(27_000, lines.first().harga)
        assertEquals(15, lines.first().jumlah)
    }

    @Test
    fun `tanggal dan jam pickup invalid otomatis jatuh ke default H+1 dan 11_00 WIB`() {
        assertEquals(30, CustomerCartEngine.availablePickupDates(jakartaClock).size)
        assertEquals(
            "2026-12-10",
            CustomerCartEngine.resolveEffectivePickupDate("2026-12-09", jakartaClock)
        )
        assertEquals(
            "2026-12-15",
            CustomerCartEngine.resolveEffectivePickupDate("2026-12-15", jakartaClock)
        )
        assertEquals("11:00", CustomerCartEngine.resolveEffectivePickupTime("07:00"))
        assertEquals("14:30", CustomerCartEngine.resolveEffectivePickupTime("14:30"))
    }

    @Test
    fun `filter kategori paket mencocokkan semua varian paket a b c`() {
        assertTrue(CustomerCartEngine.menuMatchesCategory(paketA, "semua"))
        assertTrue(CustomerCartEngine.menuMatchesCategory(paketA, "paket"))
        assertFalse(CustomerCartEngine.menuMatchesCategory(nasiPutih, "paket"))
        assertTrue(CustomerCartEngine.menuMatchesCategory(nasiPutih, "nasi"))
        assertTrue(CustomerCartEngine.menuMatchesCategory(laukTambahan, "lauk"))
        assertTrue(CustomerCartEngine.menuMatchesCategory(sayurTambahan, "sayur"))
    }
}
