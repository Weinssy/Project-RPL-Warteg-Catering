import type { PosSummary } from "./supabase/types";

export type PosPaymentMethod = "tunai" | "qris";
export type PosOrderType = "dine_in" | "bungkus";

export interface PosPaymentValidationResult {
  valid: boolean;
  uangDiterima: number;
  kembalian: number;
  message?: string;
}

/**
 * Validasi pembayaran kasir Fast POS:
 * - Tunai wajib uang_diterima >= total_harga dan menghitung kembalian.
 * - QRIS menyetel uang_diterima = total_harga dan kembalian = 0.
 */
export function validatePosPayment(
  metode: PosPaymentMethod,
  totalHarga: number,
  uangDiterima: number
): PosPaymentValidationResult {
  if (!Number.isFinite(totalHarga) || !Number.isInteger(totalHarga) || totalHarga <= 0) {
    return {
      valid: false,
      uangDiterima: 0,
      kembalian: 0,
      message: "Total harga transaksi POS harus lebih dari 0.",
    };
  }

  if (metode === "qris") {
    return {
      valid: true,
      uangDiterima: totalHarga,
      kembalian: 0,
    };
  }

  if (metode === "tunai") {
    if (!Number.isFinite(uangDiterima) || !Number.isInteger(uangDiterima) || uangDiterima < 0) {
      return {
        valid: false,
        uangDiterima: 0,
        kembalian: 0,
        message: "Nominal uang diterima tidak valid.",
      };
    }

    if (uangDiterima < totalHarga) {
      return {
        valid: false,
        uangDiterima,
        kembalian: 0,
        message: "Uang diterima kurang dari total tagihan.",
      };
    }

    return {
      valid: true,
      uangDiterima,
      kembalian: uangDiterima - totalHarga,
    };
  }

  return {
    valid: false,
    uangDiterima: 0,
    kembalian: 0,
    message: "Metode pembayaran POS tidak valid.",
  };
}

/**
 * Mengagregasi daftar transaksi POS menjadi ringkasan omzet tunai vs QRIS.
 */
export function summarizePosTransactions(
  rows: Array<{ metode_bayar: string; total_item: number; total_harga: number }>
): PosSummary {
  let jumlahTransaksi = 0;
  let totalItem = 0;
  let omzetTunai = 0;
  let omzetQris = 0;
  let totalOmzet = 0;

  for (const row of rows) {
    jumlahTransaksi += 1;
    const itemCount = Number(row.total_item);
    const amount = Number(row.total_harga);
    const safeItem = Number.isFinite(itemCount) && itemCount > 0 ? itemCount : 0;
    const safeAmount = Number.isFinite(amount) && amount > 0 ? amount : 0;

    totalItem += safeItem;
    totalOmzet += safeAmount;

    const metode = String(row.metode_bayar || "").trim().toLowerCase();
    if (metode === "tunai") {
      omzetTunai += safeAmount;
    } else if (metode === "qris") {
      omzetQris += safeAmount;
    }
  }

  return {
    jumlah_transaksi: jumlahTransaksi,
    total_item: totalItem,
    omzet_tunai: omzetTunai,
    omzet_qris: omzetQris,
    total_omzet: totalOmzet,
  };
}

/**
 * Menyaring katalog Fast POS agar hanya memuat menu aktif
 * sembari tetap mempertahankan item dengan tersedia_hari_ini == false untuk badge "Habis".
 */
export function filterPosCatalogMenus<T extends { aktif: boolean }>(menus: T[]): T[] {
  return menus.filter((menu) => Boolean(menu.aktif));
}

/**
 * Memastikan string tanggal berformat YYYY-MM-DD dan merujuk ke tanggal kalender yang sah.
 */
export function isValidIsoDate(tanggal: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(tanggal)) return false;
  const [year, month, day] = tanggal.split("-").map(Number);
  const utc = new Date(Date.UTC(year, month - 1, day));
  return (
    utc.getUTCFullYear() === year &&
    utc.getUTCMonth() === month - 1 &&
    utc.getUTCDate() === day
  );
}

/**
 * Menghasilkan batas awal dan akhir hari untuk zona waktu Asia/Jakarta (+07:00).
 */
export function getJakartaDayRangeISO(tanggal: string): { start: string; end: string } {
  return {
    start: `${tanggal}T00:00:00+07:00`,
    end: `${tanggal}T23:59:59.999+07:00`,
  };
}
