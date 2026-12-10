package com.wartegpaksanam.app.core.util

import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.core.print.CateringPrintData
import com.wartegpaksanam.app.core.print.CateringPrintItem
import com.wartegpaksanam.app.core.print.PosPrintData
import com.wartegpaksanam.app.core.print.PosPrintItem
import com.wartegpaksanam.app.core.print.ReceiptPdfPrinter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.nio.file.Files

class WhatsAppAndMediaTest {

    @Test
    fun `resolveMediaUrl mengembalikan null untuk bukti kosong dan storage internal`() {
        val base = "https://warteg.vercel.app"
        assertNull(MediaHelper.resolveMediaUrl(null, "bukti", base))
        assertNull(MediaHelper.resolveMediaUrl("", "bukti", base))
        assertNull(MediaHelper.resolveMediaUrl("   ", "menu", base))
        assertNull(MediaHelper.resolveMediaUrl("storage:bukti-bayar/abc.jpg", "bukti", base))
    }

    @Test
    fun `resolveMediaUrl menormalkan trailing slash baseUrl dan menggabungkan path atau filename`() {
        assertEquals(
            "https://example.supabase.co/storage/v1/object/public/qris/a.png",
            MediaHelper.resolveMediaUrl(
                "https://example.supabase.co/storage/v1/object/public/qris/a.png",
                "qris",
                "https://warteg.vercel.app/"
            )
        )
        assertEquals(
            "http://10.0.2.2:3000/uploads/menu/a.jpg",
            MediaHelper.resolveMediaUrl("http://10.0.2.2:3000/uploads/menu/a.jpg", "menu", "https://warteg.vercel.app")
        )
        assertEquals(
            "https://warteg.vercel.app/uploads/menu/ayam.jpg",
            MediaHelper.resolveMediaUrl("/uploads/menu/ayam.jpg", "menu", "https://warteg.vercel.app/")
        )
        assertEquals(
            "http://10.0.2.2:3000/uploads/qris/qris.png",
            MediaHelper.resolveMediaUrl("/uploads/qris/qris.png", "qris", "http://10.0.2.2:3000")
        )
        assertEquals(
            "https://warteg.vercel.app/uploads/menu/ayam_goreng.jpg",
            MediaHelper.resolveMediaUrl("ayam_goreng.jpg", "menu", "https://warteg.vercel.app///")
        )
    }

    @Test
    fun `buildCustomerConfirmWaUrl membuat tautan wa me dengan rincian diskon dan nota fisik`() {
        val order = WaOrderPayload(
            kode = "WRT-20261210-001",
            namaPelanggan = "Budi Santoso",
            noWa = "081234567890",
            tanggalAmbil = "2026-12-10",
            jamAmbil = "11:00",
            totalBox = 80,
            totalHarga = 1_840_000,
            diskon = 92_000,
            nominalBayar = 1_748_000,
            status = "Menunggu Konfirmasi",
            statusBayar = "menunggu_verifikasi",
            catatan = "Tanpa sambal terasi",
            items = listOf(
                WaOrderItem(
                    namaMenu = "Paket Ayam Goreng Sambal",
                    jumlah = 80,
                    unit = "box",
                    subtotal = 1_840_000
                )
            )
        )

        val url = WhatsAppHelper.buildCustomerConfirmWaUrl(order)
        assertTrue(url.startsWith("https://wa.me/6285783423626?text="))
        val encoded = url.substringAfter("?text=")
        assertFalse(encoded.contains("+"))
        val decoded = URLDecoder.decode(encoded, StandardCharsets.UTF_8.name())
        assertTrue(decoded.contains("WRT-20261210-001"))
        assertTrue(decoded.contains("Budi Santoso"))
        assertTrue(decoded.contains("Voucher Diskon 5%"))
        assertTrue(decoded.contains("Rp 1.748.000"))
        assertTrue(decoded.contains("Menunggu Verifikasi"))
        assertTrue(decoded.contains("Tanpa sambal terasi"))
        assertTrue(decoded.contains("nota fisik asli"))
    }

    @Test
    fun `buildAdminNotifyWaUrl menormalkan nomor pelanggan dan menyusun pesan event`() {
        val order = WaOrderPayload(
            kode = "WRT-20261210-001",
            namaPelanggan = "Budi Santoso",
            noWa = "081234567890",
            tanggalAmbil = "2026-12-10",
            jamAmbil = "11:00",
            totalBox = 80,
            totalHarga = 1_840_000,
            diskon = 92_000,
            nominalBayar = 1_748_000,
            status = "Siap Diambil",
            statusBayar = "berhasil"
        )

        val siapUrl = WhatsAppHelper.buildAdminNotifyWaUrl(order, "siap_diambil")
        assertTrue(siapUrl.startsWith("https://wa.me/6281234567890?text="))
        val siapText = URLDecoder.decode(siapUrl.substringAfter("?text="), StandardCharsets.UTF_8.name())
        assertTrue(siapText.contains("SIAP DIAMBIL"))
        assertTrue(siapText.contains("WRT-20261210-001"))
        assertTrue(siapText.contains("Nota fisik asli"))

        val tolakUrl = WhatsAppHelper.buildAdminNotifyWaUrl(order, WaAdminEvent.DITOLAK, "Nominal transfer kurang")
        val tolakText = URLDecoder.decode(tolakUrl.substringAfter("?text="), StandardCharsets.UTF_8.name())
        assertTrue(tolakText.contains("DITOLAK"))
        assertTrue(tolakText.contains("Nominal transfer kurang"))

        val lunasText = URLDecoder.decode(
            WhatsAppHelper.buildAdminNotifyWaUrl(order, "lunas").substringAfter("?text="),
            StandardCharsets.UTF_8.name()
        )
        assertTrue(lunasText.contains("TERVERIFIKASI LUNAS"))

        val dimasakText = URLDecoder.decode(
            WhatsAppHelper.buildAdminNotifyWaUrl(order, "dimasak").substringAfter("?text="),
            StandardCharsets.UTF_8.name()
        )
        assertTrue(dimasakText.contains("SEDANG DIMASAK"))

        val selesaiText = URLDecoder.decode(
            WhatsAppHelper.buildAdminNotifyWaUrl(order, "selesai").substringAfter("?text="),
            StandardCharsets.UTF_8.name()
        )
        assertTrue(selesaiText.contains("SELESAI"))
    }

    @Test
    fun `buildPosShareText menyertakan rincian struk Fast POS tunai dan QRIS`() {
        val text = WhatsAppHelper.buildPosShareText(
            PosSharePayload(
                kodeStruk = "POS-20261210-003",
                tipePesanan = "bungkus",
                metodeBayar = "tunai",
                totalItem = 3,
                totalHarga = 45_000,
                uangDiterima = 50_000,
                kembalian = 5_000,
                dibuatPada = "2026-12-10T05:15:00Z",
                items = listOf(
                    PosShareItem(namaMenu = "Nasi Ayam Balado", unit = "porsi", jumlah = 2, subtotal = 36_000),
                    PosShareItem(namaMenu = "Es Teh Manis", unit = "porsi", jumlah = 1, subtotal = 9_000)
                )
            )
        )
        assertTrue(text.contains("POS-20261210-003"))
        assertTrue(text.contains("Bungkus"))
        assertTrue(text.contains("Tunai"))
        assertTrue(text.contains("Rp 45.000"))
        assertTrue(text.contains("Rp 50.000"))
        assertTrue(text.contains("Rp 5.000"))

        val qrisText = WhatsAppHelper.buildPosShareText(
            PosSharePayload(
                kodeStruk = "POS-20261210-004",
                tipePesanan = "dine_in",
                metodeBayar = "qris",
                totalItem = 1,
                totalHarga = 23_000,
                uangDiterima = 23_000,
                kembalian = 0,
                dibuatPada = "2026-12-10T06:00:00Z"
            )
        )
        assertTrue(qrisText.contains("Makan di Tempat"))
        assertTrue(qrisText.contains("QRIS"))
        assertFalse(qrisText.contains("Kembalian:"))
    }

    @Test
    fun `formatters memformat rupiah tanggal jam WIB dan metadata status dengan benar`() {
        assertEquals("Rp 0", Formatters.formatRupiah(0))
        assertEquals("Rp 1.840.000", Formatters.formatRupiah(1_840_000))
        assertEquals("-Rp 92.000", Formatters.formatRupiah(-92_000))
        assertEquals("Kamis, 10 Desember 2026", Formatters.formatTanggalIndo("2026-12-10"))
        assertEquals("10 Des 2026", Formatters.formatTanggalSingkat("2026-12-10"))
        assertEquals("-", Formatters.formatTanggalIndo(null))
        assertEquals("-", Formatters.formatJamWib(null))
        assertEquals("11:00 WIB", Formatters.formatJamWib("11:00:00"))
        assertTrue(Formatters.formatDateTimeWib("2026-12-10T04:30:00Z").contains("11:30 WIB"))
        assertEquals(WartegTone.OK, Formatters.getPaymentStatusMeta("berhasil").tone)
        assertEquals("LUNAS", Formatters.getPaymentStatusMeta("lunas").label)
        assertEquals(WartegTone.BAD, Formatters.getPaymentStatusMeta("ditolak").tone)
        assertEquals(WartegTone.OK, Formatters.getKitchenStatusMeta("Siap Diambil").tone)
        assertEquals(WartegTone.BAD, Formatters.getKitchenStatusMeta("Dibatalkan").tone)
        assertTrue(Formatters.isPaidStatus("berhasil"))
        assertFalse(Formatters.isPaidStatus("menunggu_verifikasi"))
    }

    @Test
    fun `ReceiptPdfPrinter melakukan HTML escaping pada field pengguna dan mencetak struk lengkap`() {
        val invoiceHtml = ReceiptPdfPrinter.buildCateringInvoiceHtml(
            CateringPrintData(
                kode = "WRT-20261210-001",
                namaPelanggan = "Budi <script>alert('xss')</script>",
                noWa = "081234567890",
                tanggalAmbil = "2026-12-10",
                jamAmbil = "11:00",
                status = "Siap Diambil",
                statusBayar = "berhasil",
                totalBox = 80,
                totalHarga = 1_840_000,
                diskon = 92_000,
                nominalBayar = 1_748_000,
                catatan = "Pakai \"box\" & sendok <br>",
                dibuatPada = "2026-12-09T03:00:00Z",
                items = listOf(
                    CateringPrintItem(
                        namaMenu = "Ayam & <Sambal>",
                        unit = "box",
                        jumlah = 80,
                        hargaSatuan = 23_000,
                        subtotal = 1_840_000
                    )
                )
            )
        )
        assertFalse(invoiceHtml.contains("<script>"))
        assertTrue(invoiceHtml.contains("Budi &lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt;"))
        assertTrue(invoiceHtml.contains("Pakai &quot;box&quot; &amp; sendok &lt;br&gt;"))
        assertTrue(invoiceHtml.contains("Ayam &amp; &lt;Sambal&gt;"))
        assertTrue(invoiceHtml.contains("Nota fisik asli"))
        assertTrue(invoiceHtml.contains("Rp 1.748.000"))

        val posHtml = ReceiptPdfPrinter.buildPosReceiptHtml(
            PosPrintData(
                kodeStruk = "POS-20261210-001",
                tipePesanan = "dine_in",
                metodeBayar = "tunai",
                totalItem = 2,
                totalHarga = 36_000,
                uangDiterima = 50_000,
                kembalian = 14_000,
                dibuatPada = "2026-12-10T05:00:00Z",
                catatan = "Pedas <extra>",
                items = listOf(
                    PosPrintItem(
                        namaMenu = "Nasi <Orek>",
                        unit = "porsi",
                        jumlah = 2,
                        hargaSatuan = 18_000,
                        subtotal = 36_000
                    )
                )
            )
        )
        assertTrue(posHtml.contains("POS-20261210-001"))
        assertTrue(posHtml.contains("Pedas &lt;extra&gt;"))
        assertTrue(posHtml.contains("Nasi &lt;Orek&gt;"))
        assertTrue(posHtml.contains("Rp 14.000"))
    }

    @Test
    fun `decideUploadAction memprioritaskan MIME hasil decode gambar dan menolak file rusak`() {
        val pngOctet = MediaHelper.decideUploadAction(
            fileSizeBytes = 512_000L,
            maxBytes = WartegConstants.MAX_UPLOAD_BYTES,
            decodedMime = "image/png",
            decodedWidth = 800,
            decodedHeight = 600,
            resolverMime = "application/octet-stream"
        )
        assertEquals(MediaHelper.UploadPlan.KEEP_ORIGINAL, pngOctet.plan)
        assertEquals("image/png", pngOctet.effectiveMime)

        val corruptSpoofedJpeg = MediaHelper.decideUploadAction(
            fileSizeBytes = 1024L,
            maxBytes = WartegConstants.MAX_UPLOAD_BYTES,
            decodedMime = null,
            decodedWidth = -1,
            decodedHeight = -1,
            resolverMime = "image/jpeg"
        )
        assertEquals(MediaHelper.UploadPlan.REJECT_INVALID_IMAGE, corruptSpoofedJpeg.plan)

        val heicSmall = MediaHelper.decideUploadAction(
            fileSizeBytes = 900_000L,
            maxBytes = WartegConstants.MAX_UPLOAD_BYTES,
            decodedMime = "image/heic",
            decodedWidth = 1200,
            decodedHeight = 1600,
            resolverMime = "image/heic"
        )
        assertEquals(MediaHelper.UploadPlan.COMPRESS_TO_JPEG, heicSmall.plan)

        val oversizedJpeg = MediaHelper.decideUploadAction(
            fileSizeBytes = 6L * 1024L * 1024L,
            maxBytes = WartegConstants.MAX_UPLOAD_BYTES,
            decodedMime = "image/jpeg",
            decodedWidth = 4000,
            decodedHeight = 3000,
            resolverMime = "image/jpeg"
        )
        assertEquals(MediaHelper.UploadPlan.COMPRESS_TO_JPEG, oversizedJpeg.plan)
    }

    @Test
    fun `resolveUniqueTargetFile menghindari penimpaan file yang sudah ada`() {
        val tempDir = Files.createTempDirectory("warteg-media-test").toFile()
        try {
            val first = MediaHelper.resolveUniqueTargetFile(tempDir, "qris.png") { "1700000" }
            assertEquals("qris.png", first.name)
            first.writeText("v1")

            val second = MediaHelper.resolveUniqueTargetFile(tempDir, "qris.png") { "1700000" }
            assertEquals("qris_1700000.png", second.name)
            second.writeText("v2")

            val third = MediaHelper.resolveUniqueTargetFile(tempDir, "qris.png") { "1700000" }
            assertEquals("qris_1700000_1.png", third.name)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
