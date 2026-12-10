package com.wartegpaksanam.app.core.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

data class WaOrderItem(
    val namaMenu: String? = null,
    val jumlah: Int,
    val unit: String? = null,
    val subtotal: Int? = null
)

data class WaOrderPayload(
    val kode: String,
    val namaPelanggan: String,
    val noWa: String,
    val tanggalAmbil: String,
    val jamAmbil: String,
    val totalBox: Int,
    val totalHarga: Int,
    val diskon: Int,
    val nominalBayar: Int,
    val status: String,
    val statusBayar: String,
    val catatan: String? = null,
    val items: List<WaOrderItem> = emptyList()
)

data class PosShareItem(
    val namaMenu: String,
    val unit: String,
    val jumlah: Int,
    val subtotal: Int
)

data class PosSharePayload(
    val kodeStruk: String,
    val tipePesanan: String,
    val metodeBayar: String,
    val totalItem: Int,
    val totalHarga: Int,
    val uangDiterima: Int,
    val kembalian: Int,
    val dibuatPada: String,
    val catatan: String? = null,
    val items: List<PosShareItem> = emptyList()
)

enum class WaAdminEvent(val key: String) {
    LUNAS("lunas"),
    DITOLAK("ditolak"),
    DIMASAK("dimasak"),
    SIAP_DIAMBIL("siap_diambil"),
    SELESAI("selesai");

    companion object {
        fun fromKey(raw: String): WaAdminEvent {
            val normalized = raw.trim().lowercase(Locale.ROOT)
            return entries.firstOrNull { it.key == normalized }
                ?: throw IllegalArgumentException("Event notifikasi WhatsApp tidak dikenal: $raw")
        }
    }
}

/**
 * Pembangun tautan `wa.me` untuk konfirmasi pelanggan, notifikasi admin, dan berbagi struk Fast POS.
 */
object WhatsAppHelper {

    private fun encodeUrlComponent(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private fun formatItemsLines(items: List<WaOrderItem>): String {
        if (items.isEmpty()) return "- (Lihat rincian pesanan)"
        return items.joinToString("\n") { item ->
            val nama = item.namaMenu?.takeIf { it.isNotBlank() } ?: "Menu"
            val unit = item.unit?.takeIf { it.isNotBlank() } ?: "box"
            val sub = item.subtotal?.let { " (${Formatters.formatRupiah(it)})" }.orEmpty()
            "- $nama x ${item.jumlah} $unit$sub"
        }
    }

    /**
     * Tautan WhatsApp Pelanggan -> Warteg Pak Sanam untuk konfirmasi pesanan / pembayaran.
     */
    fun buildCustomerConfirmWaUrl(order: WaOrderPayload): String {
        val statusBayarLabel = Formatters.getPaymentStatusMeta(order.statusBayar).label
        val lines = mutableListOf(
            "Halo *${WartegConstants.NAMA_WARTEG}*, saya ingin mengonfirmasi pesanan katering berikut:",
            "",
            "Kode Pesanan: *${order.kode}*",
            "Nama Pemesan: ${order.namaPelanggan}",
            "No. WhatsApp: ${order.noWa}",
            "Jadwal Ambil: ${Formatters.formatTanggalIndo(order.tanggalAmbil)}, pukul ${Formatters.formatJamWib(order.jamAmbil)}",
            "Lokasi Ambil: ${WartegConstants.LOKASI_AMBIL}",
            "",
            "*Rincian Pesanan:*",
            formatItemsLines(order.items),
            "",
            "Total Jumlah: ${order.totalBox} box",
            "Subtotal: ${Formatters.formatRupiah(order.totalHarga)}"
        )

        if (order.diskon > 0) {
            lines.add("Voucher Diskon 5% (>=80 box): -${Formatters.formatRupiah(order.diskon)}")
        }

        lines.add("*Total Tagihan Bersih: ${Formatters.formatRupiah(order.nominalBayar)}*")
        lines.add("Status Pembayaran: $statusBayarLabel")

        if (!order.catatan.isNullOrBlank()) {
            lines.add("Catatan: ${order.catatan}")
        }

        lines.add("")
        lines.add("_Saya mengerti pesanan diambil mandiri di warteg dan nota fisik asli diserahkan saat pengambilan._")

        return "https://wa.me/${WartegConstants.WHATSAPP_NUMBER}?text=${encodeUrlComponent(lines.joinToString("\n"))}"
    }

    /**
     * Tautan WhatsApp Admin -> Pelanggan untuk notifikasi lunas, ditolak, dimasak, siap diambil, atau selesai.
     */
    fun buildAdminNotifyWaUrl(
        order: WaOrderPayload,
        event: WaAdminEvent,
        alasanTolak: String? = null
    ): String {
        val targetWa = BusinessRules.normalizeWhatsAppDigits(order.noWa)
        val reason = alasanTolak?.takeIf { it.isNotBlank() } ?: "Bukti tidak sesuai"
        val intro = when (event) {
            WaAdminEvent.LUNAS ->
                "Pembayaran pesanan katering Anda telah *TERVERIFIKASI LUNAS* oleh tim ${WartegConstants.NAMA_WARTEG}."
            WaAdminEvent.DITOLAK ->
                "Mohon maaf, bukti pembayaran untuk pesanan Anda *DITOLAK* dengan alasan: $reason. Silakan unggah ulang bukti transfer yang benar di halaman pembayaran."
            WaAdminEvent.DIMASAK ->
                "Pesanan katering Anda saat ini *SEDANG DIMASAK* oleh dapur ${WartegConstants.NAMA_WARTEG}."
            WaAdminEvent.SIAP_DIAMBIL ->
                "Kabar baik! Pesanan katering Anda sudah *SIAP DIAMBIL* di ${WartegConstants.LOKASI_AMBIL}."
            WaAdminEvent.SELESAI ->
                "Terima kasih! Pesanan katering Anda telah *SELESAI* diserahkan. Semoga berkenan dengan hidangan kami."
        }

        val lines = mutableListOf(
            "Halo Kak *${order.namaPelanggan}*,",
            "",
            intro,
            "",
            "Kode Pesanan: *${order.kode}*",
            "Jadwal Ambil: ${Formatters.formatTanggalIndo(order.tanggalAmbil)}, pukul ${Formatters.formatJamWib(order.jamAmbil)}",
            "",
            "*Rincian Pesanan:*",
            formatItemsLines(order.items),
            "",
            "Total Jumlah: ${order.totalBox} box"
        )

        if (order.diskon > 0) {
            lines.add("Subtotal: ${Formatters.formatRupiah(order.totalHarga)}")
            lines.add("Voucher Diskon 5%: -${Formatters.formatRupiah(order.diskon)}")
        }

        lines.add("*Total Tagihan: ${Formatters.formatRupiah(order.nominalBayar)}*")
        lines.add("")
        lines.add(
            "Silakan tunjukkan kode *${order.kode}* saat pengambilan di ${WartegConstants.NAMA_WARTEG} (${WartegConstants.ALAMAT}). *Nota fisik asli* akan diserahkan langsung saat pengambilan pesanan."
        )

        return "https://wa.me/$targetWa?text=${encodeUrlComponent(lines.joinToString("\n"))}"
    }

    fun buildAdminNotifyWaUrl(
        order: WaOrderPayload,
        event: String,
        alasanTolak: String? = null
    ): String = buildAdminNotifyWaUrl(order, WaAdminEvent.fromKey(event), alasanTolak)

    /**
     * Format teks struk Kasir Harian (Fast POS) untuk dibagikan lewat WhatsApp atau share sheet.
     */
    fun buildPosShareText(tx: PosSharePayload): String {
        val tipeLabel = if (tx.tipePesanan.equals("dine_in", ignoreCase = true)) {
            "Makan di Tempat"
        } else {
            "Bungkus"
        }
        val metodeLabel = if (tx.metodeBayar.equals("qris", ignoreCase = true)) {
            "QRIS"
        } else {
            "Tunai"
        }

        val lines = mutableListOf(
            "*Struk Kasir ${WartegConstants.NAMA_WARTEG}*",
            WartegConstants.ALAMAT,
            "",
            "Kode Struk: *${tx.kodeStruk}*",
            "Waktu: ${Formatters.formatDateTimeWib(tx.dibuatPada)}",
            "Tipe Pesanan: $tipeLabel",
            "Metode Bayar: $metodeLabel",
            "",
            "*Rincian Pesanan:*"
        )

        if (tx.items.isEmpty()) {
            lines.add("- (Lihat rincian transaksi)")
        } else {
            tx.items.forEach { item ->
                lines.add("- ${item.namaMenu} x ${item.jumlah} ${item.unit} (${Formatters.formatRupiah(item.subtotal)})")
            }
        }

        lines.add("")
        lines.add("Total Item: ${tx.totalItem}")
        lines.add("*Total Bayar: ${Formatters.formatRupiah(tx.totalHarga)}*")

        if (tx.metodeBayar.equals("tunai", ignoreCase = true)) {
            lines.add("Uang Diterima: ${Formatters.formatRupiah(tx.uangDiterima)}")
            lines.add("Kembalian: ${Formatters.formatRupiah(tx.kembalian)}")
        }

        if (!tx.catatan.isNullOrBlank()) {
            lines.add("Catatan: ${tx.catatan}")
        }

        lines.add("")
        lines.add("Terima kasih telah menikmati hidangan ${WartegConstants.NAMA_WARTEG}.")
        return lines.joinToString("\n")
    }

    fun buildPosShareWaUrl(tx: PosSharePayload): String =
        "https://wa.me/?text=${encodeUrlComponent(buildPosShareText(tx))}"

    fun openWhatsAppUrl(context: Context, url: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
