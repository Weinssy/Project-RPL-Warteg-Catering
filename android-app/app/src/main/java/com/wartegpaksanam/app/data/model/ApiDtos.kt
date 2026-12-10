package com.wartegpaksanam.app.data.model

import com.wartegpaksanam.app.core.print.CateringPrintData
import com.wartegpaksanam.app.core.print.CateringPrintItem
import com.wartegpaksanam.app.core.print.PosPrintData
import com.wartegpaksanam.app.core.print.PosPrintItem
import com.wartegpaksanam.app.core.util.MediaHelper
import com.wartegpaksanam.app.core.util.PosShareItem
import com.wartegpaksanam.app.core.util.PosSharePayload
import com.wartegpaksanam.app.core.util.WaOrderItem
import com.wartegpaksanam.app.core.util.WaOrderPayload
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorResponse(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null
)

@Serializable
data class BasicOkResponse(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null
)

@Serializable
data class DailyQuotaDto(
    @SerialName("tanggal") val tanggal: String,
    @SerialName("kapasitas") val kapasitas: Int = 120,
    @SerialName("terpakai") val terpakai: Int = 0,
    @SerialName("sisa") val sisa: Int = 120,
    @SerialName("persen") val persen: Int = 0
)

@Serializable
data class CatalogMenuItemDto(
    @SerialName("id") val id: Long,
    @SerialName("nama") val nama: String,
    @SerialName("deskripsi") val deskripsi: String? = null,
    @SerialName("harga") val harga: Int,
    @SerialName("kategori") val kategori: String,
    @SerialName("foto") val foto: String? = null,
    @SerialName("stok_default") val stokDefault: Int? = null,
    @SerialName("aktif") val aktif: Boolean = true,
    @SerialName("dibuat_pada") val dibuatPada: String? = null,
    @SerialName("foto_url") val fotoUrl: String = "",
    @SerialName("tersedia_hari_ini") val tersediaHariIni: Boolean = true,
    @SerialName("stok_hari_ini") val stokHariIni: Int = 0,
    @SerialName("terpesan_hari_ini") val terpesanHariIni: Int = 0,
    @SerialName("sisa_stok_hari_ini") val sisaStokHariIni: Int = 0,
    @SerialName("unit") val unit: String = "box"
)

@Serializable
data class CatalogResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("tanggal") val tanggal: String,
    @SerialName("quota") val quota: DailyQuotaDto,
    @SerialName("menus") val menus: List<CatalogMenuItemDto> = emptyList()
)

@Serializable
data class StoreConfigDto(
    @SerialName("qris_gambar") val qrisGambar: String = "",
    @SerialName("qris_gambar_url") val qrisGambarUrl: String = "",
    @SerialName("qris_nama_merchant") val qrisNamaMerchant: String = "",
    @SerialName("qris_nmid") val qrisNmid: String = "",
    @SerialName("qris_instruksi") val qrisInstruksi: String = "",
    @SerialName("batas_bayar_jam") val batasBayarJam: Int = 24
)

@Serializable
data class ConfigResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("config") val config: StoreConfigDto? = null
)

@Serializable
data class OrderItemRequestDto(
    @SerialName("menu_id") val menuId: Long,
    @SerialName("jumlah") val jumlah: Int
)

@Serializable
data class CreateOrderRequestDto(
    @SerialName("nama_pelanggan") val namaPelanggan: String,
    @SerialName("no_wa") val noWa: String,
    @SerialName("tanggal_ambil") val tanggalAmbil: String,
    @SerialName("jam_ambil") val jamAmbil: String,
    @SerialName("catatan") val catatan: String = "",
    @SerialName("items") val items: List<OrderItemRequestDto>
)

@Serializable
data class CreateOrderResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("id") val id: Long? = null,
    @SerialName("kode") val kode: String? = null,
    @SerialName("token_nota") val tokenNota: String? = null,
    @SerialName("total_box") val totalBox: Int = 0,
    @SerialName("total_harga") val totalHarga: Int = 0,
    @SerialName("diskon") val diskon: Int = 0,
    @SerialName("nominal_bayar") val nominalBayar: Int = 0
)

@Serializable
data class LookupOrdersRequestDto(
    @SerialName("no_wa") val noWa: String,
    @SerialName("kode") val kode: String = ""
)

@Serializable
data class OrderDetailItemDto(
    @SerialName("id") val id: Long,
    @SerialName("pesanan_id") val pesananId: Long,
    @SerialName("menu_id") val menuId: Long,
    @SerialName("nama_menu") val namaMenu: String? = null,
    @SerialName("unit") val unit: String = "box",
    @SerialName("jumlah") val jumlah: Int,
    @SerialName("harga_satuan") val hargaSatuan: Int,
    @SerialName("subtotal") val subtotal: Int
)

@Serializable
data class OrderWithDetailsDto(
    @SerialName("id") val id: Long,
    @SerialName("kode") val kode: String,
    @SerialName("nama_pelanggan") val namaPelanggan: String,
    @SerialName("no_wa") val noWa: String,
    @SerialName("tanggal_ambil") val tanggalAmbil: String,
    @SerialName("jam_ambil") val jamAmbil: String,
    @SerialName("catatan") val catatan: String? = null,
    @SerialName("total_box") val totalBox: Int,
    @SerialName("total_harga") val totalHarga: Int,
    @SerialName("diskon") val diskon: Int = 0,
    @SerialName("nominal_bayar") val nominalBayar: Int,
    @SerialName("status") val status: String,
    @SerialName("metode_bayar") val metodeBayar: String = "qris",
    @SerialName("status_bayar") val statusBayar: String,
    @SerialName("bukti_bayar") val buktiBayar: String? = null,
    @SerialName("bukti_bayar_url") val buktiBayarUrl: String? = null,
    @SerialName("bukti_bayar_pada") val buktiBayarPada: String? = null,
    @SerialName("diverifikasi_oleh") val diverifikasiOleh: Long? = null,
    @SerialName("diverifikasi_pada") val diverifikasiPada: String? = null,
    @SerialName("alasan_tolak") val alasanTolak: String? = null,
    @SerialName("bayar_kedaluwarsa_pada") val bayarKedaluwarsaPada: String? = null,
    @SerialName("dibayar_pada") val dibayarPada: String? = null,
    @SerialName("diubah_pada") val diubahPada: String? = null,
    @SerialName("diserahkan_pada") val diserahkanPada: String? = null,
    @SerialName("token_nota") val tokenNota: String? = null,
    @SerialName("dibuat_pada") val dibuatPada: String,
    @SerialName("items") val items: List<OrderDetailItemDto> = emptyList()
)

@Serializable
data class LookupOrdersResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("orders") val orders: List<OrderWithDetailsDto> = emptyList()
)

@Serializable
data class OrderDetailResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("order") val order: OrderWithDetailsDto? = null,
    @SerialName("config") val config: StoreConfigDto? = null
)

@Serializable
data class UploadProofResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("bukti_bayar_url") val buktiBayarUrl: String? = null
)

@Serializable
data class AdminUserDto(
    @SerialName("id") val id: Long,
    @SerialName("username") val username: String,
    @SerialName("nama") val nama: String,
    @SerialName("role") val role: String,
    @SerialName("email") val email: String = "",
    @SerialName("no_hp") val noHp: String = "",
    @SerialName("jabatan") val jabatan: String = "",
    @SerialName("foto") val foto: String = "",
    @SerialName("foto_url") val fotoUrl: String? = null,
    @SerialName("terakhir_login") val terakhirLogin: String? = null,
    @SerialName("dibuat_pada") val dibuatPada: String? = null
)

@Serializable
data class LoginRequestDto(
    @SerialName("username") val username: String,
    @SerialName("password") val password: String
)

@Serializable
data class LoginResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("token") val token: String? = null,
    @SerialName("admin") val admin: AdminUserDto? = null
)

@Serializable
data class AdminMeResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("admin") val admin: AdminUserDto? = null
)

@Serializable
data class UpdateProfileRequestDto(
    @SerialName("nama") val nama: String,
    @SerialName("username") val username: String,
    @SerialName("jabatan") val jabatan: String = "",
    @SerialName("email") val email: String = "",
    @SerialName("no_hp") val noHp: String = "",
    @SerialName("foto") val foto: String? = null
)

@Serializable
data class UpdateProfileResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("admin") val admin: AdminUserDto? = null
)

@Serializable
data class ChangePasswordRequestDto(
    @SerialName("password_lama") val passwordLama: String,
    @SerialName("password_baru") val passwordBaru: String
)

@Serializable
data class DashboardStatsDto(
    @SerialName("kapasitas_harian") val kapasitasHarian: Int = 120,
    @SerialName("box_dipesan") val boxDipesan: Int = 0,
    @SerialName("sisa_kuota") val sisaKuota: Int = 120,
    @SerialName("persen_kuota") val persenKuota: Int = 0,
    @SerialName("total_stok_aktif") val totalStokAktif: Int = 0,
    @SerialName("menu_aktif_count") val menuAktifCount: Int = 0,
    @SerialName("menunggu_verifikasi") val menungguVerifikasi: Int = 0
)

@Serializable
data class DashboardResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("tanggal") val tanggal: String,
    @SerialName("stats") val stats: DashboardStatsDto,
    @SerialName("recent_orders") val recentOrders: List<OrderWithDetailsDto> = emptyList()
)

@Serializable
data class AdminOrdersResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("orders") val orders: List<OrderWithDetailsDto> = emptyList()
)

@Serializable
data class VerifyPaymentRequestDto(
    @SerialName("aksi") val aksi: String,
    @SerialName("alasan") val alasan: String = ""
)

@Serializable
data class VerifyPaymentResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("kode") val kode: String? = null
)

@Serializable
data class UpdateOrderStatusRequestDto(
    @SerialName("status") val status: String
)

@Serializable
data class UpdateOrderStatusResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("status") val status: String? = null,
    @SerialName("kode") val kode: String? = null
)

@Serializable
data class RecapCalendarDayDto(
    @SerialName("total_box") val totalBox: Int = 0,
    @SerialName("jumlah_pesanan") val jumlahPesanan: Int = 0
)

@Serializable
data class RecapSummaryDto(
    @SerialName("total_box") val totalBox: Int = 0,
    @SerialName("sisa_kuota") val sisaKuota: Int = 0,
    @SerialName("jumlah_pesanan") val jumlahPesanan: Int = 0,
    @SerialName("total_omzet") val totalOmzet: Int = 0
)

@Serializable
data class MenuRecapItemDto(
    @SerialName("menu_id") val menuId: Long,
    @SerialName("nama_menu") val namaMenu: String,
    @SerialName("unit") val unit: String = "box",
    @SerialName("total_jumlah") val totalJumlah: Int = 0,
    @SerialName("total_nominal") val totalNominal: Int = 0
)

@Serializable
data class PosSummaryDto(
    @SerialName("jumlah_transaksi") val jumlahTransaksi: Int = 0,
    @SerialName("total_item") val totalItem: Int = 0,
    @SerialName("omzet_tunai") val omzetTunai: Int = 0,
    @SerialName("omzet_qris") val omzetQris: Int = 0,
    @SerialName("total_omzet") val totalOmzet: Int = 0
)

@Serializable
data class RecapResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("bulan") val bulan: String,
    @SerialName("tanggal") val tanggal: String,
    @SerialName("kapasitas_harian") val kapasitasHarian: Int = 120,
    @SerialName("calendar") val calendar: Map<String, RecapCalendarDayDto> = emptyMap(),
    @SerialName("summary") val summary: RecapSummaryDto = RecapSummaryDto(),
    @SerialName("menu_recap") val menuRecap: List<MenuRecapItemDto> = emptyList(),
    @SerialName("orders") val orders: List<OrderWithDetailsDto> = emptyList(),
    @SerialName("pos_summary") val posSummary: PosSummaryDto = PosSummaryDto()
)

@Serializable
data class SaveMenuRequestDto(
    @SerialName("id") val id: Long? = null,
    @SerialName("nama") val nama: String,
    @SerialName("deskripsi") val deskripsi: String = "",
    @SerialName("harga") val harga: Int,
    @SerialName("kategori") val kategori: String,
    @SerialName("stok") val stok: Int? = null,
    @SerialName("foto") val foto: String? = null,
    @SerialName("tanggal") val tanggal: String? = null
)

@Serializable
data class SaveMenuResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("id") val id: Long? = null
)

@Serializable
data class ToggleMenuRequestDto(
    @SerialName("tanggal") val tanggal: String,
    @SerialName("menu_id") val menuId: Long,
    @SerialName("tersedia") val tersedia: Boolean? = null
)

@Serializable
data class ToggleMenuResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("tersedia") val tersedia: Boolean? = null
)

@Serializable
data class AdminUploadResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("url") val url: String? = null,
    @SerialName("preview_url") val previewUrl: String? = null
)

@Serializable
data class SaveQrisRequestDto(
    @SerialName("qris_nama_merchant") val qrisNamaMerchant: String,
    @SerialName("qris_nmid") val qrisNmid: String,
    @SerialName("qris_instruksi") val qrisInstruksi: String,
    @SerialName("batas_bayar_jam") val batasBayarJam: Int,
    @SerialName("qris_gambar") val qrisGambar: String? = null
)

@Serializable
data class AccountsListResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("items") val items: List<AdminUserDto> = emptyList()
)

@Serializable
data class CreateAccountRequestDto(
    @SerialName("username") val username: String,
    @SerialName("nama") val nama: String,
    @SerialName("password") val password: String,
    @SerialName("role") val role: String = "admin"
)

@Serializable
data class PosCatalogResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("tanggal") val tanggal: String,
    @SerialName("menus") val menus: List<CatalogMenuItemDto> = emptyList(),
    @SerialName("config") val config: StoreConfigDto? = null
)

@Serializable
data class PosTransactionItemDto(
    @SerialName("id") val id: Long,
    @SerialName("transaksi_id") val transaksiId: Long,
    @SerialName("menu_id") val menuId: Long,
    @SerialName("nama_menu") val namaMenu: String,
    @SerialName("unit") val unit: String,
    @SerialName("harga_satuan") val hargaSatuan: Int,
    @SerialName("jumlah") val jumlah: Int,
    @SerialName("subtotal") val subtotal: Int
)

@Serializable
data class PosTransactionDto(
    @SerialName("id") val id: Long,
    @SerialName("kode_struk") val kodeStruk: String,
    @SerialName("admin_id") val adminId: Long? = null,
    @SerialName("tipe_pesanan") val tipePesanan: String,
    @SerialName("metode_bayar") val metodeBayar: String,
    @SerialName("total_item") val totalItem: Int,
    @SerialName("total_harga") val totalHarga: Int,
    @SerialName("uang_diterima") val uangDiterima: Int,
    @SerialName("kembalian") val kembalian: Int,
    @SerialName("catatan") val catatan: String? = null,
    @SerialName("dibuat_pada") val dibuatPada: String,
    @SerialName("items") val items: List<PosTransactionItemDto> = emptyList()
)

@Serializable
data class PosTransactionsListResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("tanggal") val tanggal: String,
    @SerialName("summary") val summary: PosSummaryDto = PosSummaryDto(),
    @SerialName("transactions") val transactions: List<PosTransactionDto> = emptyList()
)

@Serializable
data class CreatePosTransactionItemRequestDto(
    @SerialName("menu_id") val menuId: Long,
    @SerialName("jumlah") val jumlah: Int
)

@Serializable
data class CreatePosTransactionRequestDto(
    @SerialName("tipe_pesanan") val tipePesanan: String,
    @SerialName("metode_bayar") val metodeBayar: String,
    @SerialName("uang_diterima") val uangDiterima: Int,
    @SerialName("catatan") val catatan: String = "",
    @SerialName("items") val items: List<CreatePosTransactionItemRequestDto>
)

@Serializable
data class CreatePosTransactionResponseDto(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("pesan") val pesan: String? = null,
    @SerialName("transaction") val transaction: PosTransactionDto? = null
)

fun CatalogMenuItemDto.resolveMedia(baseUrl: String): CatalogMenuItemDto {
    val raw = fotoUrl.ifBlank { foto.orEmpty() }
    val resolved = MediaHelper.resolveMediaUrl(raw, "menu", baseUrl).orEmpty()
    return copy(fotoUrl = resolved)
}

fun StoreConfigDto.resolveMedia(baseUrl: String): StoreConfigDto {
    val raw = qrisGambarUrl.ifBlank { qrisGambar }
    val resolved = MediaHelper.resolveMediaUrl(raw, "qris", baseUrl).orEmpty()
    return copy(qrisGambarUrl = resolved)
}

fun OrderWithDetailsDto.resolveMedia(baseUrl: String): OrderWithDetailsDto {
    val raw = buktiBayarUrl ?: buktiBayar
    val resolved = MediaHelper.resolveMediaUrl(raw, "bukti", baseUrl)
    return copy(buktiBayarUrl = resolved)
}

fun AdminUserDto.resolveMedia(baseUrl: String): AdminUserDto {
    val raw = fotoUrl ?: foto.ifBlank { "/uploads/1.jpeg" }
    val resolved = MediaHelper.resolveMediaUrl(raw, "admin", baseUrl)
    return copy(fotoUrl = resolved)
}

fun OrderWithDetailsDto.toWaOrderPayload(): WaOrderPayload = WaOrderPayload(
    kode = kode,
    namaPelanggan = namaPelanggan,
    noWa = noWa,
    tanggalAmbil = tanggalAmbil,
    jamAmbil = jamAmbil,
    totalBox = totalBox,
    totalHarga = totalHarga,
    diskon = diskon,
    nominalBayar = nominalBayar,
    status = status,
    statusBayar = statusBayar,
    catatan = catatan,
    items = items.map { item ->
        WaOrderItem(
            namaMenu = item.namaMenu,
            jumlah = item.jumlah,
            unit = item.unit,
            subtotal = item.subtotal
        )
    }
)

fun OrderWithDetailsDto.toCateringPrintData(): CateringPrintData = CateringPrintData(
    kode = kode,
    namaPelanggan = namaPelanggan,
    noWa = noWa,
    tanggalAmbil = tanggalAmbil,
    jamAmbil = jamAmbil,
    status = status,
    statusBayar = statusBayar,
    totalBox = totalBox,
    totalHarga = totalHarga,
    diskon = diskon,
    nominalBayar = nominalBayar,
    catatan = catatan,
    dibuatPada = dibuatPada,
    dibayarPada = dibayarPada,
    items = items.map { item ->
        CateringPrintItem(
            namaMenu = item.namaMenu ?: "Menu #${item.menuId}",
            unit = item.unit,
            jumlah = item.jumlah,
            hargaSatuan = item.hargaSatuan,
            subtotal = item.subtotal
        )
    }
)

fun PosTransactionDto.toPosPrintData(): PosPrintData = PosPrintData(
    kodeStruk = kodeStruk,
    tipePesanan = tipePesanan,
    metodeBayar = metodeBayar,
    totalItem = totalItem,
    totalHarga = totalHarga,
    uangDiterima = uangDiterima,
    kembalian = kembalian,
    dibuatPada = dibuatPada,
    catatan = catatan,
    items = items.map { item ->
        PosPrintItem(
            namaMenu = item.namaMenu,
            unit = item.unit,
            jumlah = item.jumlah,
            hargaSatuan = item.hargaSatuan,
            subtotal = item.subtotal
        )
    }
)

fun PosTransactionDto.toPosSharePayload(): PosSharePayload = PosSharePayload(
    kodeStruk = kodeStruk,
    tipePesanan = tipePesanan,
    metodeBayar = metodeBayar,
    totalItem = totalItem,
    totalHarga = totalHarga,
    uangDiterima = uangDiterima,
    kembalian = kembalian,
    dibuatPada = dibuatPada,
    catatan = catatan,
    items = items.map { item ->
        PosShareItem(
            namaMenu = item.namaMenu,
            unit = item.unit,
            jumlah = item.jumlah,
            subtotal = item.subtotal
        )
    }
)
