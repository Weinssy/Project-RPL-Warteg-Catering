import { describe, expect, it } from "vitest";
import {
  calculateOrderPricing,
  countPrimaryBoxes,
  isSameWhatsApp,
  normalizeWhatsAppDigits,
  validateCustomerName,
  validateOrderQuantityAndQuota,
  validatePickupDate,
  validatePickupTime,
  validateWhatsApp,
} from "@/lib/business-rules";
import { resolveMediaUrl } from "@/lib/media";
import { buildAdminNotifyWaUrl, buildCustomerConfirmWaUrl } from "@/lib/whatsapp";

describe("Aturan Bisnis Mutlak Warteg Pak Sanam (Matriks Black-Box TC-01 s/d TC-09)", () => {
  it("TC-01: menolak pemesanan di bawah 10 box (9 box)", () => {
    const res = validateOrderQuantityAndQuota(9, 0);
    expect(res.valid).toBe(false);
    expect(res.message).toContain("10 box");
  });

  it("TC-02: meloloskan pemesanan tepat 10 box", () => {
    const res = validateOrderQuantityAndQuota(10, 0);
    expect(res.valid).toBe(true);
    expect(res.sisaKuota).toBe(120);
  });

  it("TC-03: menolak pemesanan hari H dan menerima H+1 s/d H+30 (Asia/Jakarta)", () => {
    // 2026-12-09 10:00 WIB
    const fixedNow = new Date("2026-12-09T03:00:00Z");
    expect(validatePickupDate("2026-12-09", fixedNow).valid).toBe(false);
    expect(validatePickupDate("2026-12-08", fixedNow).valid).toBe(false);
    expect(validatePickupDate("2026-12-10", fixedNow).valid).toBe(true);
    expect(validatePickupDate("2027-01-08", fixedNow).valid).toBe(true);
    expect(validatePickupDate("2027-01-09", fixedNow).valid).toBe(false);
  });

  it("TC-04: menolak pesanan jika melebihi sisa kuota 120 box (terisi 115, pesan 10)", () => {
    const res = validateOrderQuantityAndQuota(10, 115);
    expect(res.valid).toBe(false);
    expect(res.sisaKuota).toBe(5);
    expect(res.message).toContain("5 box");
  });

  it("TC-05: menerima pesanan jika pas 120 box (terisi 110, pesan 10)", () => {
    const res = validateOrderQuantityAndQuota(10, 110);
    expect(res.valid).toBe(true);
    expect(res.sisaKuota).toBe(10);
  });

  it("TC-06: menerapkan voucher diskon 5% pada 80 box (subtotal 1.840.000 -> diskon 92.000)", () => {
    const pricing = calculateOrderPricing([{ harga: 23000, jumlah: 80 }]);
    expect(pricing.totalBox).toBe(80);
    expect(pricing.subtotal).toBe(1840000);
    expect(pricing.diskon).toBe(92000);
    expect(pricing.nominalBayar).toBe(1748000);
    expect(pricing.isDiscountEligible).toBe(true);
  });

  it("TC-07: menerapkan voucher diskon 5% pada 100 box (subtotal 2.300.000 -> diskon 115.000)", () => {
    const pricing = calculateOrderPricing([{ harga: 23000, jumlah: 100 }]);
    expect(pricing.totalBox).toBe(100);
    expect(pricing.subtotal).toBe(2300000);
    expect(pricing.diskon).toBe(115000);
    expect(pricing.nominalBayar).toBe(2185000);
  });

  it("TC-08: tidak memberi diskon di bawah 80 box (79 box -> diskon 0)", () => {
    const pricing = calculateOrderPricing([{ harga: 23000, jumlah: 79 }]);
    expect(pricing.totalBox).toBe(79);
    expect(pricing.subtotal).toBe(1817000);
    expect(pricing.diskon).toBe(0);
    expect(pricing.nominalBayar).toBe(1817000);
    expect(pricing.boxNeededForDiscount).toBe(1);
  });

  it("TC-09: menolak nama pemesan yang mengandung angka", () => {
    expect(validateCustomerName("Budi 123").valid).toBe(false);
    expect(validateCustomerName("Budi Santoso").valid).toBe(true);
  });

  it("validasi jam operasional 09:00 - 19:00 WIB & nomor WhatsApp", () => {
    expect(validatePickupTime("08:59").valid).toBe(false);
    expect(validatePickupTime("09:00").valid).toBe(true);
    expect(validatePickupTime("19:00").valid).toBe(true);
    expect(validatePickupTime("19:01").valid).toBe(false);

    expect(validateWhatsApp("08123").valid).toBe(false);
    expect(validateWhatsApp("0857-8342-3626").valid).toBe(true);
    expect(normalizeWhatsAppDigits("0857-8342-3626")).toBe("6285783423626");
    expect(isSameWhatsApp("081234567890", "+62 812-3456-7890")).toBe(true);
  });

  it("hanya menghitung paket/nasi sebagai totalBox dan tetap mendiskon total subtotal jika box >= 80", () => {
    const under80 = calculateOrderPricing([
      { harga: 23000, jumlah: 60, kategori: "paket a" },
      { harga: 5000, jumlah: 25, kategori: "lauk" },
    ]);
    expect(under80.totalBox).toBe(60);
    expect(under80.totalPorsi).toBe(25);
    expect(under80.isDiscountEligible).toBe(false);
    expect(under80.diskon).toBe(0);
    expect(under80.nominalBayar).toBe(60 * 23000 + 25 * 5000);

    const at80 = calculateOrderPricing([
      { harga: 23000, jumlah: 80, kategori: "paket a" },
      { harga: 5000, jumlah: 10, kategori: "sayur" },
    ]);
    expect(at80.totalBox).toBe(80);
    expect(at80.isDiscountEligible).toBe(true);
    expect(at80.subtotal).toBe(1890000);
    expect(at80.diskon).toBe(94500);
    expect(at80.nominalBayar).toBe(1795500);

    const at120PlusSides = countPrimaryBoxes([
      { jumlah: 120, kategori: "paket a" },
      { jumlah: 5, kategori: "sayur" },
    ]);
    expect(at120PlusSides).toBe(120);
    expect(validateOrderQuantityAndQuota(at120PlusSides, 0).valid).toBe(true);
  });
});

describe("Keamanan Media & Template WhatsApp", () => {
  it("tidak pernah mengembalikan gambar contoh fallback untuk bukti pembayaran kosong", () => {
    expect(resolveMediaUrl(null, "bukti")).toBeNull();
    expect(resolveMediaUrl("", "bukti")).toBeNull();
    expect(resolveMediaUrl("storage:bukti-bayar/abc.jpg", "bukti")).toBeNull();
    expect(resolveMediaUrl("ayam_goreng.jpg", "menu")).toBe("/uploads/menu/ayam_goreng.jpg");
    expect(resolveMediaUrl("https://example.supabase.co/storage/v1/object/public/qris/a.png", "qris")).toBe(
      "https://example.supabase.co/storage/v1/object/public/qris/a.png"
    );
  });

  it("membuat tautan WhatsApp konfirmasi dengan rincian diskon dan nota fisik", () => {
    const url = buildCustomerConfirmWaUrl({
      kode: "WRT-20261210-001",
      nama_pelanggan: "Budi Santoso",
      no_wa: "081234567890",
      tanggal_ambil: "2026-12-10",
      jam_ambil: "11:00",
      total_box: 80,
      total_harga: 1840000,
      diskon: 92000,
      nominal_bayar: 1748000,
      status: "Menunggu Konfirmasi",
      status_bayar: "menunggu_verifikasi",
      items: [{ nama_menu: "Paket Ayam Goreng Sambal", jumlah: 80, unit: "box", subtotal: 1840000 }],
    });

    expect(url.startsWith("https://wa.me/6285783423626?text=")).toBe(true);
    const decoded = decodeURIComponent(url.split("?text=")[1]);
    expect(decoded).toContain("WRT-20261210-001");
    expect(decoded).toContain("Voucher Diskon 5%");
    expect(decoded).toContain("nota fisik asli");

    const adminUrl = buildAdminNotifyWaUrl(
      {
        kode: "WRT-20261210-001",
        nama_pelanggan: "Budi Santoso",
        no_wa: "081234567890",
        tanggal_ambil: "2026-12-10",
        jam_ambil: "11:00",
        total_box: 80,
        total_harga: 1840000,
        diskon: 92000,
        nominal_bayar: 1748000,
        status: "Siap Diambil",
        status_bayar: "berhasil",
      },
      "siap_diambil"
    );
    expect(adminUrl.startsWith("https://wa.me/6281234567890?text=")).toBe(true);
  });
});
