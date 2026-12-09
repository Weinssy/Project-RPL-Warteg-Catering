import type { SupabaseClient } from "@supabase/supabase-js";
import { getMenuUnit, getMinPickupDateISO } from "./business-rules";
import { WARTEG_CONFIG } from "./config";
import { resolveMediaUrl } from "./media";
import { resolveServerMediaUrl } from "./supabase/server";
import type {
  CatalogMenuItem,
  DailyQuotaInfo,
  MenuDailyRow,
  MenuRow,
  OrderDetailRow,
  OrderRow,
  OrderWithDetails,
  StoreConfig,
} from "./supabase/types";

const CANCELLED_PAYMENT_STATUSES = new Set(["kedaluwarsa", "dibatalkan", "gagal"]);

/**
 * Mengambil konfigurasi toko (QRIS statis, merchant, instruksi, batas bayar).
 */
export async function fetchStoreConfig(supabase: SupabaseClient): Promise<StoreConfig> {
  const { data } = await supabase.from("konfigurasi_toko").select("kunci, nilai");
  const map: Record<string, string> = {};
  for (const row of data ?? []) {
    if (row.kunci) map[row.kunci] = row.nilai ?? "";
  }

  const qrisRaw = map.qris_gambar || "qris_warteg.svg";
  const qrisUrl =
    (await resolveServerMediaUrl(supabase, qrisRaw, "qris")) ||
    "/uploads/qris/qris_90ce220b97a92f248db3.jpg";

  return {
    qris_gambar: qrisRaw,
    qris_gambar_url: qrisUrl,
    qris_nama_merchant: map.qris_nama_merchant || WARTEG_CONFIG.NAMA_WARTEG,
    qris_nmid: map.qris_nmid || "ID1024000000001",
    qris_instruksi:
      map.qris_instruksi ||
      "Scan kode QRIS di atas dengan aplikasi pembayaran apa pun (BCA mobile, Livin, BRImo, GoPay, OVO, DANA, ShopeePay), masukkan nominal sesuai total tagihan, lalu unggah tangkapan layar bukti pembayaran di halaman ini.",
    batas_bayar_jam: Math.max(1, Number(map.batas_bayar_jam || 24) || 24),
  };
}

/**
 * Mengambil informasi kuota harian 120 box & daftar menu untuk tanggal pengambilan tertentu.
 */
export async function fetchCatalogAndQuota(
  supabase: SupabaseClient,
  tanggalInput?: string | null,
  includeInactive = false
): Promise<{ tanggal: string; quota: DailyQuotaInfo; menus: CatalogMenuItem[] }> {
  const tanggal =
    tanggalInput && /^\d{4}-\d{2}-\d{2}$/.test(tanggalInput)
      ? tanggalInput
      : getMinPickupDateISO();

  const [menuRes, dailyRes, ordersRes] = await Promise.all([
    supabase
      .from("menu")
      .select("id, nama, deskripsi, harga, kategori, foto, stok_default, aktif")
      .order("id", { ascending: true }),
    supabase
      .from("menu_harian")
      .select("id, tanggal, menu_id, tersedia, stok")
      .eq("tanggal", tanggal),
    supabase
      .from("pesanan")
      .select("id, total_box, status, status_bayar")
      .eq("tanggal_ambil", tanggal),
  ]);

  if (menuRes.error) {
    throw new Error(`Gagal memuat tabel menu: ${menuRes.error.message}`);
  }

  const rawMenus = (menuRes.data ?? []) as MenuRow[];
  const dailyRows = (dailyRes.data ?? []) as MenuDailyRow[];
  const dailyMap = new Map<number, MenuDailyRow>();
  for (const row of dailyRows) {
    dailyMap.set(Number(row.menu_id), row);
  }

  const activeOrders = (ordersRes.data ?? []).filter(
    (o) =>
      o.status !== "Dibatalkan" &&
      !CANCELLED_PAYMENT_STATUSES.has(String(o.status_bayar || "").toLowerCase())
  );

  const terpakai = activeOrders.reduce((sum, o) => sum + Number(o.total_box || 0), 0);
  const kapasitas = WARTEG_CONFIG.KAPASITAS_HARIAN;
  const sisa = Math.max(0, kapasitas - terpakai);
  const persen = Math.min(100, Math.round((terpakai / kapasitas) * 100));

  // Hitung qty terpesan per menu pada tanggal tersebut
  const orderedByMenu = new Map<number, number>();
  if (activeOrders.length > 0) {
    const orderIds = activeOrders.map((o) => o.id);
    const { data: details } = await supabase
      .from("detail_pesanan")
      .select("menu_id, jumlah")
      .in("pesanan_id", orderIds);
    for (const d of details ?? []) {
      const mId = Number(d.menu_id);
      orderedByMenu.set(mId, (orderedByMenu.get(mId) ?? 0) + Number(d.jumlah || 0));
    }
  }

  const menus: CatalogMenuItem[] = [];
  for (const m of rawMenus) {
    if (!includeInactive && !m.aktif) continue;
    const daily = dailyMap.get(Number(m.id));
    const tersediaHariIni = daily ? Boolean(daily.tersedia) : Boolean(m.aktif);
    const stokHariIni = Math.min(
      WARTEG_CONFIG.STOK_MAKS,
      Number(daily?.stok ?? m.stok_default ?? WARTEG_CONFIG.STOK_MAKS)
    );
    const terpesan = orderedByMenu.get(Number(m.id)) ?? 0;
    const sisaStok = tersediaHariIni ? Math.max(0, stokHariIni - terpesan) : 0;

    menus.push({
      ...m,
      foto_url: resolveMediaUrl(m.foto, "menu") || "/uploads/menu/ayam_goreng_sambal.jpg",
      tersedia_hari_ini: tersediaHariIni,
      stok_hari_ini: stokHariIni,
      terpesan_hari_ini: terpesan,
      sisa_stok_hari_ini: sisaStok,
      unit: getMenuUnit(m.kategori),
    });
  }

  return {
    tanggal,
    quota: { tanggal, kapasitas, terpakai, sisa, persen },
    menus,
  };
}

/**
 * Menggabungkan baris pesanan dengan detail_pesanan dan Signed URL bukti pembayaran.
 */
export async function hydrateOrders(
  supabase: SupabaseClient,
  orders: OrderRow[],
  options?: { includeToken?: boolean }
): Promise<OrderWithDetails[]> {
  if (orders.length === 0) return [];
  const ids = orders.map((o) => o.id);
  const { data: details } = await supabase
    .from("detail_pesanan")
    .select("*")
    .in("pesanan_id", ids)
    .order("id", { ascending: true });

  const rawDetails = (details ?? []) as OrderDetailRow[];
  const missingMenuIds = Array.from(
    new Set(rawDetails.filter((d) => !d.nama_menu).map((d) => Number(d.menu_id)))
  );
  const fallbackMenuNameMap = new Map<number, string>();
  if (missingMenuIds.length > 0) {
    const { data: fallbackMenus } = await supabase
      .from("menu")
      .select("id, nama")
      .in("id", missingMenuIds);
    for (const m of fallbackMenus ?? []) {
      fallbackMenuNameMap.set(Number(m.id), String(m.nama));
    }
  }

  const detailMap = new Map<number, OrderDetailRow[]>();
  for (const d of rawDetails) {
    const normalized: OrderDetailRow = {
      ...d,
      nama_menu: d.nama_menu || fallbackMenuNameMap.get(Number(d.menu_id)) || `Menu #${d.menu_id}`,
    };
    const list = detailMap.get(Number(d.pesanan_id)) ?? [];
    list.push(normalized);
    detailMap.set(Number(d.pesanan_id), list);
  }

  return Promise.all(
    orders.map(async (order) => {
      const buktiUrl = await resolveServerMediaUrl(supabase, order.bukti_bayar, "bukti");
      const { token_nota, ...rest } = order;
      const hydrated: OrderWithDetails = {
        ...rest,
        nominal_bayar: Number(order.nominal_bayar ?? Math.max(0, order.total_harga - (order.diskon || 0))),
        bukti_bayar_url: buktiUrl,
        items: detailMap.get(Number(order.id)) ?? [],
      };
      if (options?.includeToken) {
        hydrated.token_nota = token_nota;
      }
      return hydrated;
    })
  );
}

/**
 * Mengecek apakah pesanan belum bayar sudah melewati batas waktu, dan jika ya menandainya kedaluwarsa.
 */
export async function expireOrderIfNeeded(
  supabase: SupabaseClient,
  order: OrderRow
): Promise<OrderRow> {
  if (
    (order.status_bayar === "belum_bayar" || order.status_bayar === "menunggu") &&
    order.status !== "Dibatalkan" &&
    order.bayar_kedaluwarsa_pada &&
    new Date(order.bayar_kedaluwarsa_pada).getTime() < Date.now() &&
    order.token_nota
  ) {
    await supabase.rpc("tandai_pesanan_kedaluwarsa", {
      p_id: order.id,
      p_token: order.token_nota,
    });
    return {
      ...order,
      status_bayar: "kedaluwarsa",
      status: "Dibatalkan",
    };
  }
  return order;
}
