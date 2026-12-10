import { WARTEG_CONFIG } from "./config";

/**
 * Mengembalikan tanggal hari ini di zona waktu Asia/Jakarta (format YYYY-MM-DD).
 */
export function getJakartaTodayISO(now: Date = new Date()): string {
  const formatter = new Intl.DateTimeFormat("en-CA", {
    timeZone: WARTEG_CONFIG.TIMEZONE,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  });
  return formatter.format(now);
}

/**
 * Menambah atau mengurangi hari pada string tanggal ISO YYYY-MM-DD tanpa masalah DST/timezone.
 */
export function addDaysISO(isoDate: string, days: number): string {
  const [y, m, d] = isoDate.split("-").map(Number);
  const utc = new Date(Date.UTC(y, m - 1, d + days));
  const year = utc.getUTCFullYear();
  const month = String(utc.getUTCMonth() + 1).padStart(2, "0");
  const day = String(utc.getUTCDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export function getMinPickupDateISO(now: Date = new Date()): string {
  return addDaysISO(getJakartaTodayISO(now), WARTEG_CONFIG.MINIMAL_H_MINUS);
}

export function getMaxPickupDateISO(now: Date = new Date()): string {
  return addDaysISO(getJakartaTodayISO(now), WARTEG_CONFIG.MAKS_HARI_KE);
}

export function validatePickupDate(
  tanggal: string,
  now: Date = new Date()
): { valid: boolean; message?: string } {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(tanggal)) {
    return { valid: false, message: "Format tanggal pengambilan tidak valid." };
  }
  const minDate = getMinPickupDateISO(now);
  const maxDate = getMaxPickupDateISO(now);
  if (tanggal < minDate) {
    return {
      valid: false,
      message: `Pemesanan wajib minimal H-1 (paling cepat untuk tanggal ${minDate}).`,
    };
  }
  if (tanggal > maxDate) {
    return {
      valid: false,
      message: `Tanggal pengambilan maksimal ${WARTEG_CONFIG.MAKS_HARI_KE} hari ke depan (${maxDate}).`,
    };
  }
  return { valid: true };
}

export function validatePickupTime(jam: string): { valid: boolean; message?: string } {
  const clean = jam.trim().slice(0, 5);
  if (!/^\d{2}:\d{2}$/.test(clean)) {
    return { valid: false, message: "Format jam pengambilan tidak valid." };
  }
  if (clean < WARTEG_CONFIG.JAM_BUKA || clean > WARTEG_CONFIG.JAM_TUTUP) {
    return {
      valid: false,
      message: `Jam pengambilan hanya tersedia pukul ${WARTEG_CONFIG.JAM_BUKA} – ${WARTEG_CONFIG.JAM_TUTUP} WIB.`,
    };
  }
  return { valid: true };
}

/**
 * Validasi nama pemesan: wajib diisi minimal 2 karakter dan DILARANG mengandung angka (TC-09).
 */
export function validateCustomerName(nama: string): { valid: boolean; message?: string } {
  const clean = nama.trim();
  if (clean.length < 2) {
    return { valid: false, message: "Nama pemesan wajib diisi minimal 2 karakter." };
  }
  if (/\d/.test(clean)) {
    return { valid: false, message: "Nama tidak boleh mengandung angka." };
  }
  return { valid: true };
}

/**
 * Normalisasi nomor WhatsApp ke format digit saja (628xxx untuk tautan wa.me).
 */
export function normalizeWhatsAppDigits(input: string): string {
  const digits = input.replace(/\D/g, "");
  if (digits.startsWith("0")) {
    return `62${digits.slice(1)}`;
  }
  if (digits.startsWith("8")) {
    return `62${digits}`;
  }
  return digits;
}

/**
 * Mencocokkan dua nomor WhatsApp secara fleksibel (08xx vs 628xx vs +628xx).
 */
export function isSameWhatsApp(a: string, b: string): boolean {
  const na = normalizeWhatsAppDigits(a);
  const nb = normalizeWhatsAppDigits(b);
  return na.length >= 10 && na === nb;
}

export function validateWhatsApp(input: string): { valid: boolean; message?: string; normalized?: string } {
  const digits = input.replace(/\D/g, "");
  if (digits.length < 10 || digits.length > 15) {
    return {
      valid: false,
      message: "Nomor WhatsApp harus berisi 10 sampai 15 digit angka.",
    };
  }
  return { valid: true, normalized: normalizeWhatsAppDigits(digits) };
}

export interface PricingSummary {
  totalBox: number;
  totalPorsi: number;
  totalItems: number;
  subtotal: number;
  diskon: number;
  nominalBayar: number;
  isDiscountEligible: boolean;
  boxNeededForDiscount: number;
}

function resolveItemUnit(item: { kategori?: string; unit?: "box" | "porsi" }): "box" | "porsi" {
  return item.unit ?? (item.kategori ? getMenuUnit(item.kategori) : "box");
}

/**
 * Menghitung total box utama (`paket*` dan `nasi`) saja agar tambahan porsi tidak masuk hitungan kuota.
 */
export function countPrimaryBoxes(
  items: Array<{ jumlah: number; kategori?: string; unit?: "box" | "porsi" }>
): number {
  let totalBox = 0;
  for (const item of items) {
    if (resolveItemUnit(item) === "box") {
      totalBox += Math.max(0, Math.floor(item.jumlah));
    }
  }
  return totalBox;
}

/**
 * Perhitungan harga & voucher diskon 5% untuk pesanan >= 80 box utama (TC-06, TC-07, TC-08).
 */
export function calculateOrderPricing(
  items: Array<{ harga: number; jumlah: number; kategori?: string; unit?: "box" | "porsi" }>
): PricingSummary {
  let totalBox = 0;
  let totalPorsi = 0;
  let subtotal = 0;

  for (const item of items) {
    const qty = Math.max(0, Math.floor(item.jumlah));
    const price = Math.max(0, Math.floor(item.harga));
    if (resolveItemUnit(item) === "box") {
      totalBox += qty;
    } else {
      totalPorsi += qty;
    }
    subtotal += qty * price;
  }

  const totalItems = totalBox + totalPorsi;
  const isDiscountEligible = totalBox >= WARTEG_CONFIG.MIN_BOX_DISKON;
  const diskon = isDiscountEligible
    ? Math.round(subtotal * (WARTEG_CONFIG.PERSEN_DISKON / 100))
    : 0;
  const nominalBayar = Math.max(0, subtotal - diskon);
  const boxNeededForDiscount = Math.max(0, WARTEG_CONFIG.MIN_BOX_DISKON - totalBox);

  return {
    totalBox,
    totalPorsi,
    totalItems,
    subtotal,
    diskon,
    nominalBayar,
    isDiscountEligible,
    boxNeededForDiscount,
  };
}

/**
 * Validasi batas minimum 10 box & kapasitas harian 120 box (TC-01, TC-02, TC-04, TC-05).
 */
export function validateOrderQuantityAndQuota(
  requestedBox: number,
  kuotaTerpakai: number
): { valid: boolean; message?: string; sisaKuota: number } {
  const sisaKuota = Math.max(0, WARTEG_CONFIG.KAPASITAS_HARIAN - Math.max(0, kuotaTerpakai));

  if (!Number.isInteger(requestedBox) || requestedBox < WARTEG_CONFIG.MINIMAL_BOX) {
    return {
      valid: false,
      sisaKuota,
      message: `Minimal pemesanan katering adalah ${WARTEG_CONFIG.MINIMAL_BOX} box.`,
    };
  }

  if (requestedBox > sisaKuota) {
    return {
      valid: false,
      sisaKuota,
      message: `Kapasitas dapur penuh! Sisa kuota pada tanggal tersebut hanya ${sisaKuota} box.`,
    };
  }

  return { valid: true, sisaKuota };
}

export function getMenuUnit(kategori: string): "box" | "porsi" {
  const k = kategori.toLowerCase();
  if (k.startsWith("paket") || k === "nasi") {
    return "box";
  }
  return "porsi";
}
