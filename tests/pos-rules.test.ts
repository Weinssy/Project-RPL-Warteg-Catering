import { NextRequest } from "next/server";
import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  filterPosCatalogMenus,
  getJakartaDayRangeISO,
  isValidIsoDate,
  summarizePosTransactions,
  validatePosPayment,
} from "@/lib/pos-rules";

const mockGetVerifiedAdminSession = vi.fn();
const mockFetchCatalogAndQuota = vi.fn();
const mockFetchStoreConfig = vi.fn();
const mockHydrateOrders = vi.fn();
const mockFrom = vi.fn();
const mockRpc = vi.fn();

vi.mock("@/lib/auth", () => ({
  getVerifiedAdminSession: (...args: unknown[]) => mockGetVerifiedAdminSession(...args),
}));

vi.mock("@/lib/queries", () => ({
  fetchCatalogAndQuota: (...args: unknown[]) => mockFetchCatalogAndQuota(...args),
  fetchStoreConfig: (...args: unknown[]) => mockFetchStoreConfig(...args),
  hydrateOrders: (...args: unknown[]) => mockHydrateOrders(...args),
}));

vi.mock("@/lib/supabase/server", () => ({
  createSupabaseServerClient: () => ({
    from: mockFrom,
    rpc: mockRpc,
  }),
}));

import { GET as posCatalogGet } from "@/app/api/admin/pos/catalog/route";
import {
  GET as posTransactionsGet,
  POST as posTransactionsPost,
} from "@/app/api/admin/pos/transactions/route";
import { GET as recapGet } from "@/app/api/admin/recap/route";

describe("Aturan bisnis Kasir Harian (Fast POS)", () => {
  it("menolak pembayaran tunai jika uang diterima kurang dari total harga dan menghitung kembalian", () => {
    const kurang = validatePosPayment("tunai", 45000, 40000);
    expect(kurang.valid).toBe(false);
    expect(kurang.message).toBeDefined();

    const tepat = validatePosPayment("tunai", 45000, 45000);
    expect(tepat.valid).toBe(true);
    expect(tepat.uangDiterima).toBe(45000);
    expect(tepat.kembalian).toBe(0);

    const pas = validatePosPayment("tunai", 45000, 50000);
    expect(pas.valid).toBe(true);
    expect(pas.uangDiterima).toBe(50000);
    expect(pas.kembalian).toBe(5000);
  });

  it("menyetel uang diterima sama dengan total dan kembalian 0 untuk QRIS", () => {
    const qris = validatePosPayment("qris", 45000, 0);
    expect(qris.valid).toBe(true);
    expect(qris.uangDiterima).toBe(45000);
    expect(qris.kembalian).toBe(0);

    const qrisOverpaid = validatePosPayment("qris", 45000, 100000);
    expect(qrisOverpaid.valid).toBe(true);
    expect(qrisOverpaid.uangDiterima).toBe(45000);
    expect(qrisOverpaid.kembalian).toBe(0);
  });

  it("menolak total harga non-positif atau uang diterima negatif", () => {
    expect(validatePosPayment("tunai", 0, 50000).valid).toBe(false);
    expect(validatePosPayment("qris", -1000, 0).valid).toBe(false);
    expect(validatePosPayment("tunai", 25000, -5000).valid).toBe(false);
  });

  it("hanya meloloskan menu aktif dan memisahkan omzet tunai vs qris", () => {
    const menus = filterPosCatalogMenus([
      { id: 1, aktif: true, tersedia_hari_ini: false },
      { id: 2, aktif: false, tersedia_hari_ini: false },
      { id: 3, aktif: true, tersedia_hari_ini: true },
    ]);
    expect(menus.map((m) => m.id)).toEqual([1, 3]);

    const summary = summarizePosTransactions([
      { metode_bayar: "tunai", total_item: 3, total_harga: 50000 },
      { metode_bayar: "qris", total_item: 2, total_harga: 35000 },
    ]);
    expect(summary).toEqual({
      jumlah_transaksi: 2,
      total_item: 5,
      omzet_tunai: 50000,
      omzet_qris: 35000,
      total_omzet: 85000,
    });

    expect(summarizePosTransactions([])).toEqual({
      jumlah_transaksi: 0,
      total_item: 0,
      omzet_tunai: 0,
      omzet_qris: 0,
      total_omzet: 0,
    });
  });

  it("memvalidasi format tanggal ISO dan membentuk rentang hari Asia/Jakarta", () => {
    expect(isValidIsoDate("2026-12-10")).toBe(true);
    expect(isValidIsoDate("2026-02-30")).toBe(false);
    expect(isValidIsoDate("10-12-2026")).toBe(false);

    expect(getJakartaDayRangeISO("2026-12-10")).toEqual({
      start: "2026-12-10T00:00:00+07:00",
      end: "2026-12-10T23:59:59.999+07:00",
    });
  });
});

describe("Endpoint Fast POS & Recap API", () => {
  const fakeSession = {
    token: "tok_admin_123",
    admin: { id: 7, username: "kasir", nama: "Kasir", role: "admin" },
  };

  beforeEach(() => {
    mockGetVerifiedAdminSession.mockReset();
    mockFetchCatalogAndQuota.mockReset();
    mockFetchStoreConfig.mockReset();
    mockHydrateOrders.mockReset();
    mockFrom.mockReset();
    mockRpc.mockReset();
  });

  it("GET /api/admin/pos/catalog menolak sesi invalid dan meloloskan menu aktif termasuk Habis", async () => {
    mockGetVerifiedAdminSession.mockResolvedValueOnce(null);
    const unauth = await posCatalogGet();
    expect(unauth.status).toBe(401);

    mockGetVerifiedAdminSession.mockResolvedValueOnce(fakeSession);
    mockFetchCatalogAndQuota.mockResolvedValueOnce({
      tanggal: "2026-12-10",
      quota: { tanggal: "2026-12-10", kapasitas: 120, terpakai: 120, sisa: 0, persen: 100 },
      menus: [
        { id: 1, nama: "Paket Ayam", aktif: true, tersedia_hari_ini: false, sisa_stok_hari_ini: 0 },
        { id: 2, nama: "Menu Nonaktif", aktif: false, tersedia_hari_ini: false, sisa_stok_hari_ini: 0 },
        { id: 3, nama: "Es Teh", aktif: true, tersedia_hari_ini: true, sisa_stok_hari_ini: 0 },
      ],
    });
    mockFetchStoreConfig.mockResolvedValueOnce({
      qris_gambar: "qris.png",
      qris_gambar_url: "/uploads/qris/qris.png",
      qris_nama_merchant: "Warteg Pak Sanam",
      qris_nmid: "ID1024",
      qris_instruksi: "Scan QRIS",
      batas_bayar_jam: 24,
    });

    const res = await posCatalogGet();
    const json = await res.json();
    expect(res.status).toBe(200);
    expect(json.ok).toBe(true);
    expect(json.tanggal).toBe("2026-12-10");
    expect(json.menus.map((m: { id: number }) => m.id)).toEqual([1, 3]);
    expect(json.config.qris_nama_merchant).toBe("Warteg Pak Sanam");
  });

  it("GET /api/admin/pos/transactions memfilter rentang Jakarta, melampirkan items, dan menghitung summary", async () => {
    const gteCalls: Array<[string, string]> = [];
    const lteCalls: Array<[string, string]> = [];

    mockGetVerifiedAdminSession.mockResolvedValueOnce(fakeSession);
    mockFrom.mockImplementation((table: string) => {
      if (table === "transaksi_pos") {
        const chain = {
          select: () => chain,
          gte: (col: string, val: string) => {
            gteCalls.push([col, val]);
            return chain;
          },
          lte: (col: string, val: string) => {
            lteCalls.push([col, val]);
            return chain;
          },
          order: async () => ({
            data: [
              {
                id: 11,
                kode_struk: "POS-20261210-001",
                admin_id: null,
                tipe_pesanan: "dine_in",
                metode_bayar: "tunai",
                total_item: 2,
                total_harga: 46000,
                uang_diterima: 50000,
                kembalian: 4000,
                catatan: null,
                dibuat_pada: "2026-12-10T04:00:00Z",
              },
            ],
            error: null,
          }),
        };
        return chain;
      }
      if (table === "detail_transaksi_pos") {
        const chain = {
          select: () => chain,
          in: () => chain,
          order: async () => ({
            data: [
              {
                id: 101,
                transaksi_id: 11,
                menu_id: 1,
                nama_menu: "Paket Ayam",
                unit: "box",
                harga_satuan: 23000,
                jumlah: 2,
                subtotal: 46000,
              },
            ],
            error: null,
          }),
        };
        return chain;
      }
      throw new Error(`Unexpected table ${table}`);
    });

    const req = new NextRequest("http://localhost/api/admin/pos/transactions?tanggal=2026-12-10");
    const res = await posTransactionsGet(req);
    const json = await res.json();

    expect(res.status).toBe(200);
    expect(json.ok).toBe(true);
    expect(json.tanggal).toBe("2026-12-10");
    expect(gteCalls).toEqual([["dibuat_pada", "2026-12-10T00:00:00+07:00"]]);
    expect(lteCalls).toEqual([["dibuat_pada", "2026-12-10T23:59:59.999+07:00"]]);
    expect(json.summary).toEqual({
      jumlah_transaksi: 1,
      total_item: 2,
      omzet_tunai: 46000,
      omzet_qris: 0,
      total_omzet: 46000,
    });
    expect(json.transactions).toHaveLength(1);
    expect(json.transactions[0].items).toHaveLength(1);
  });

  it("GET /api/admin/pos/transactions menolak format tanggal tidak valid", async () => {
    mockGetVerifiedAdminSession.mockResolvedValueOnce(fakeSession);
    const req = new NextRequest("http://localhost/api/admin/pos/transactions?tanggal=2026-02-30");
    const res = await posTransactionsGet(req);
    expect(res.status).toBe(400);
  });

  it("POST /api/admin/pos/transactions memvalidasi Zod, memanggil buat_transaksi_pos, dan mengembalikan status 201", async () => {
    mockGetVerifiedAdminSession.mockResolvedValueOnce(fakeSession);
    const badReq = new NextRequest("http://localhost/api/admin/pos/transactions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        tipe_pesanan: "dine_in",
        metode_bayar: "tunai",
        uang_diterima: 50000,
        items: [],
      }),
    });
    const badRes = await posTransactionsPost(badReq);
    expect(badRes.status).toBe(400);

    mockGetVerifiedAdminSession.mockResolvedValueOnce(fakeSession);
    const hydratedTx = {
      id: 12,
      kode_struk: "POS-20261210-002",
      admin_id: 7,
      tipe_pesanan: "bungkus",
      metode_bayar: "qris",
      total_item: 2,
      total_harga: 46000,
      uang_diterima: 46000,
      kembalian: 0,
      catatan: "Tanpa sambal",
      dibuat_pada: "2026-12-10T05:00:00Z",
      items: [
        {
          id: 201,
          transaksi_id: 12,
          menu_id: 1,
          nama_menu: "Paket Ayam",
          unit: "box",
          harga_satuan: 23000,
          jumlah: 2,
          subtotal: 46000,
        },
      ],
    };
    mockRpc.mockResolvedValueOnce({
      data: { ok: true, transaction: hydratedTx },
      error: null,
    });

    const okReq = new NextRequest("http://localhost/api/admin/pos/transactions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        tipe_pesanan: "bungkus",
        metode_bayar: "qris",
        uang_diterima: 0,
        catatan: "Tanpa sambal",
        items: [{ menu_id: 1, jumlah: 2 }],
      }),
    });
    const okRes = await posTransactionsPost(okReq);
    const okJson = await okRes.json();

    expect(okRes.status).toBe(201);
    expect(okJson.ok).toBe(true);
    expect(okJson.transaction).toEqual(hydratedTx);
    expect(mockRpc).toHaveBeenCalledWith("buat_transaksi_pos", {
      p_token: "tok_admin_123",
      p_tipe_pesanan: "bungkus",
      p_metode_bayar: "qris",
      p_uang_diterima: 0,
      p_catatan: "Tanpa sambal",
      p_items: [{ menu_id: 1, jumlah: 2 }],
    });

    // Fallback hidrasi bila RPC hanya mengembalikan header tanpa array items
    mockGetVerifiedAdminSession.mockResolvedValueOnce(fakeSession);
    mockRpc.mockResolvedValueOnce({
      data: {
        ok: true,
        transaction: {
          id: 13,
          kode_struk: "POS-20261210-003",
          admin_id: 7,
          tipe_pesanan: "dine_in",
          metode_bayar: "tunai",
          total_item: 1,
          total_harga: 23000,
          uang_diterima: 25000,
          kembalian: 2000,
          catatan: null,
          dibuat_pada: "2026-12-10T06:00:00Z",
        },
      },
      error: null,
    });
    mockFrom.mockImplementation((table: string) => {
      if (table === "detail_transaksi_pos") {
        const chain = {
          select: () => chain,
          eq: () => chain,
          order: async () => ({
            data: [
              {
                id: 301,
                transaksi_id: 13,
                menu_id: 1,
                nama_menu: "Paket Ayam",
                unit: "box",
                harga_satuan: 23000,
                jumlah: 1,
                subtotal: 23000,
              },
            ],
            error: null,
          }),
        };
        return chain;
      }
      throw new Error(`Unexpected table ${table}`);
    });

    const fallbackReq = new NextRequest("http://localhost/api/admin/pos/transactions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        tipe_pesanan: "dine_in",
        metode_bayar: "tunai",
        uang_diterima: 25000,
        items: [{ menu_id: 1, jumlah: 1 }],
      }),
    });
    const fallbackRes = await posTransactionsPost(fallbackReq);
    const fallbackJson = await fallbackRes.json();
    expect(fallbackRes.status).toBe(201);
    expect(fallbackJson.transaction.items).toHaveLength(1);

    // Mapping auth_expired ke 401
    mockGetVerifiedAdminSession.mockResolvedValueOnce(fakeSession);
    mockRpc.mockResolvedValueOnce({
      data: { ok: false, auth_expired: true, pesan: "Sesi login telah berakhir." },
      error: null,
    });
    const expiredReq = new NextRequest("http://localhost/api/admin/pos/transactions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        tipe_pesanan: "dine_in",
        metode_bayar: "qris",
        items: [{ menu_id: 1, jumlah: 1 }],
      }),
    });
    const expiredRes = await posTransactionsPost(expiredReq);
    expect(expiredRes.status).toBe(401);

    // Menolak integer melebihi batas 32-bit signed int (2_147_483_647) di Zod
    for (const overflowPayload of [
      {
        tipe_pesanan: "dine_in",
        metode_bayar: "tunai",
        uang_diterima: 2_147_483_648,
        items: [{ menu_id: 1, jumlah: 1 }],
      },
      {
        tipe_pesanan: "dine_in",
        metode_bayar: "qris",
        uang_diterima: 0,
        items: [{ menu_id: 2_147_483_648, jumlah: 1 }],
      },
      {
        tipe_pesanan: "dine_in",
        metode_bayar: "qris",
        uang_diterima: 0,
        items: [{ menu_id: 1, jumlah: 2_147_483_648 }],
      },
    ]) {
      mockGetVerifiedAdminSession.mockResolvedValueOnce(fakeSession);
      const overflowReq = new NextRequest("http://localhost/api/admin/pos/transactions", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(overflowPayload),
      });
      const overflowRes = await posTransactionsPost(overflowReq);
      expect(overflowRes.status).toBe(400);
    }
    expect(mockRpc).toHaveBeenCalledTimes(3);
  });

  it("GET /api/admin/recap menyertakan pos_summary dan fallback nol bila tabel POS belum tersedia", async () => {
    mockGetVerifiedAdminSession.mockResolvedValueOnce(fakeSession);
    mockHydrateOrders.mockResolvedValueOnce([]);
    mockFrom.mockImplementation((table: string) => {
      if (table === "pesanan") {
        const chain = {
          select: () => chain,
          gte: () => chain,
          lte: async () => ({ data: [], error: null }),
          eq: () => chain,
          order: async () => ({ data: [], error: null }),
        };
        return chain;
      }
      if (table === "transaksi_pos") {
        const chain = {
          select: () => chain,
          gte: () => chain,
          lte: async () => ({
            data: null,
            error: { message: "Could not find the table 'public.transaksi_pos'" },
          }),
        };
        return chain;
      }
      throw new Error(`Unexpected table ${table}`);
    });

    const req = new NextRequest("http://localhost/api/admin/recap?bulan=2026-12&tanggal=2026-12-10");
    const res = await recapGet(req);
    const json = await res.json();

    expect(res.status).toBe(200);
    expect(json.ok).toBe(true);
    expect(json.summary).toEqual({
      total_box: 0,
      sisa_kuota: 120,
      jumlah_pesanan: 0,
      total_omzet: 0,
    });
    expect(json.pos_summary).toEqual({
      jumlah_transaksi: 0,
      total_item: 0,
      omzet_tunai: 0,
      omzet_qris: 0,
      total_omzet: 0,
    });

    // Kasus tabel POS tersedia dan berisi transaksi tunai + qris
    mockGetVerifiedAdminSession.mockResolvedValueOnce(fakeSession);
    mockHydrateOrders.mockResolvedValueOnce([]);
    mockFrom.mockImplementation((table: string) => {
      if (table === "pesanan") {
        const chain = {
          select: () => chain,
          gte: () => chain,
          lte: async () => ({ data: [], error: null }),
          eq: () => chain,
          order: async () => ({ data: [], error: null }),
        };
        return chain;
      }
      if (table === "transaksi_pos") {
        const chain = {
          select: () => chain,
          gte: () => chain,
          lte: async () => ({
            data: [
              { metode_bayar: "tunai", total_item: 3, total_harga: 50000 },
              { metode_bayar: "qris", total_item: 2, total_harga: 35000 },
            ],
            error: null,
          }),
        };
        return chain;
      }
      throw new Error(`Unexpected table ${table}`);
    });

    const okReq = new NextRequest("http://localhost/api/admin/recap?bulan=2026-12&tanggal=2026-12-10");
    const okRes = await recapGet(okReq);
    const okJson = await okRes.json();

    expect(okRes.status).toBe(200);
    expect(okJson.pos_summary).toEqual({
      jumlah_transaksi: 2,
      total_item: 5,
      omzet_tunai: 50000,
      omzet_qris: 35000,
      total_omzet: 85000,
    });
  });
});
