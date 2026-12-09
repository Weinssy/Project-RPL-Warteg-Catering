import { normalizeWhatsAppDigits } from "./business-rules";
import { WARTEG_CONFIG } from "./config";
import { formatJamWib, formatRupiah, formatTanggalIndo, getPaymentStatusMeta } from "./format";

export interface WaOrderPayload {
  kode: string;
  nama_pelanggan: string;
  no_wa: string;
  tanggal_ambil: string;
  jam_ambil: string;
  total_box: number;
  total_harga: number;
  diskon: number;
  nominal_bayar: number;
  status: string;
  status_bayar: string;
  catatan?: string | null;
  items?: Array<{
    nama_menu?: string | null;
    jumlah: number;
    unit?: string | null;
    subtotal?: number;
  }>;
}

function formatItemsLines(items: WaOrderPayload["items"]): string {
  if (!items || items.length === 0) return "- (Lihat rincian pesanan)";
  return items
    .map((it) => {
      const nama = it.nama_menu || "Menu";
      const unit = it.unit || "box";
      const sub = typeof it.subtotal === "number" ? ` (${formatRupiah(it.subtotal)})` : "";
      return `- ${nama} x ${it.jumlah} ${unit}${sub}`;
    })
    .join("\n");
}

/**
 * Tautan WhatsApp Pelanggan -> Warteg Pak Sanam untuk konfirmasi pesanan / pembayaran.
 */
export function buildCustomerConfirmWaUrl(order: WaOrderPayload): string {
  const statusBayarLabel = getPaymentStatusMeta(order.status_bayar).label;
  const lines = [
    `Halo *${WARTEG_CONFIG.NAMA_WARTEG}*, saya ingin mengonfirmasi pesanan katering berikut:`,
    "",
    `Kode Pesanan: *${order.kode}*`,
    `Nama Pemesan: ${order.nama_pelanggan}`,
    `No. WhatsApp: ${order.no_wa}`,
    `Jadwal Ambil: ${formatTanggalIndo(order.tanggal_ambil)}, pukul ${formatJamWib(order.jam_ambil)}`,
    `Lokasi Ambil: ${WARTEG_CONFIG.LOKASI_AMBIL}`,
    "",
    "*Rincian Pesanan:*",
    formatItemsLines(order.items),
    "",
    `Total Jumlah: ${order.total_box} box`,
    `Subtotal: ${formatRupiah(order.total_harga)}`,
  ];

  if (order.diskon > 0) {
    lines.push(`Voucher Diskon 5% (>=80 box): -${formatRupiah(order.diskon)}`);
  }

  lines.push(
    `*Total Tagihan Bersih: ${formatRupiah(order.nominal_bayar)}*`,
    `Status Pembayaran: ${statusBayarLabel}`
  );

  if (order.catatan) {
    lines.push(`Catatan: ${order.catatan}`);
  }

  lines.push(
    "",
    "_Saya mengerti pesanan diambil mandiri di warteg dan nota fisik asli diserahkan saat pengambilan._"
  );

  return `https://wa.me/${WARTEG_CONFIG.WHATSAPP_NUMBER}?text=${encodeURIComponent(lines.join("\n"))}`;
}

/**
 * Tautan WhatsApp Admin -> Pelanggan untuk notifikasi LUNAS, Sedang Dimasak, Siap Diambil, atau Ditolak.
 */
export function buildAdminNotifyWaUrl(
  order: WaOrderPayload,
  event: "lunas" | "ditolak" | "dimasak" | "siap_diambil" | "selesai",
  alasanTolak?: string | null
): string {
  const targetWa = normalizeWhatsAppDigits(order.no_wa);
  const introMap: Record<typeof event, string> = {
    lunas: `Pembayaran pesanan katering Anda telah *TERVERIFIKASI LUNAS* oleh tim ${WARTEG_CONFIG.NAMA_WARTEG}.`,
    ditolak: `Mohon maaf, bukti pembayaran untuk pesanan Anda *DITOLAK* dengan alasan: ${alasanTolak || "Bukti tidak sesuai"}. Silakan unggah ulang bukti transfer yang benar di halaman pembayaran.`,
    dimasak: `Pesanan katering Anda saat ini *SEDANG DIMASAK* oleh dapur ${WARTEG_CONFIG.NAMA_WARTEG}.`,
    siap_diambil: `Kabar baik! Pesanan katering Anda sudah *SIAP DIAMBIL* di ${WARTEG_CONFIG.LOKASI_AMBIL}.`,
    selesai: `Terima kasih! Pesanan katering Anda telah *SELESAI* diserahkan. Semoga berkenan dengan hidangan kami.`,
  };

  const lines = [
    `Halo Kak *${order.nama_pelanggan}*,`,
    "",
    introMap[event],
    "",
    `Kode Pesanan: *${order.kode}*`,
    `Jadwal Ambil: ${formatTanggalIndo(order.tanggal_ambil)}, pukul ${formatJamWib(order.jam_ambil)}`,
    "",
    "*Rincian Pesanan:*",
    formatItemsLines(order.items),
    "",
    `Total Jumlah: ${order.total_box} box`,
  ];

  if (order.diskon > 0) {
    lines.push(`Subtotal: ${formatRupiah(order.total_harga)}`);
    lines.push(`Voucher Diskon 5%: -${formatRupiah(order.diskon)}`);
  }

  lines.push(
    `*Total Tagihan: ${formatRupiah(order.nominal_bayar)}*`,
    "",
    `Silakan tunjukkan kode *${order.kode}* saat pengambilan di ${WARTEG_CONFIG.NAMA_WARTEG} (${WARTEG_CONFIG.ALAMAT}). *Nota fisik asli* akan diserahkan langsung saat pengambilan pesanan.`
  );

  return `https://wa.me/${targetWa}?text=${encodeURIComponent(lines.join("\n"))}`;
}
