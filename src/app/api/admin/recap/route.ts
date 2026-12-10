import { NextResponse, type NextRequest } from "next/server";
import { getVerifiedAdminSession } from "@/lib/auth";
import { getJakartaTodayISO, getMinPickupDateISO } from "@/lib/business-rules";
import { WARTEG_CONFIG } from "@/lib/config";
import {
  getJakartaDayRangeISO,
  isValidIsoDate,
  summarizePosTransactions,
} from "@/lib/pos-rules";
import { hydrateOrders } from "@/lib/queries";
import { createSupabaseServerClient } from "@/lib/supabase/server";
import type { OrderRow } from "@/lib/supabase/types";

export const dynamic = "force-dynamic";

const CANCELLED_PAY = new Set(["kedaluwarsa", "dibatalkan", "gagal"]);

export async function GET(request: NextRequest) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    const today = getJakartaTodayISO();
    const bulanParam = request.nextUrl.searchParams.get("bulan") || today.slice(0, 7);
    const tanggalParam = request.nextUrl.searchParams.get("tanggal") || getMinPickupDateISO();

    const [yearStr, monthStr] = bulanParam.split("-");
    const year = Number(yearStr) || Number(today.slice(0, 4));
    const month = Number(monthStr) || Number(today.slice(5, 7));
    const firstDay = `${year}-${String(month).padStart(2, "0")}-01`;
    const lastDayDate = new Date(Date.UTC(year, month, 0));
    const lastDay = `${year}-${String(month).padStart(2, "0")}-${String(
      lastDayDate.getUTCDate()
    ).padStart(2, "0")}`;

    const supabase = createSupabaseServerClient();

    const posSummaryPromise = (async () => {
      if (!isValidIsoDate(tanggalParam)) {
        return summarizePosTransactions([]);
      }
      const { start, end } = getJakartaDayRangeISO(tanggalParam);
      const { data, error } = await supabase
        .from("transaksi_pos")
        .select("metode_bayar, total_item, total_harga")
        .gte("dibuat_pada", start)
        .lte("dibuat_pada", end);

      if (error || !data) {
        return summarizePosTransactions([]);
      }

      return summarizePosTransactions(
        data as Array<{ metode_bayar: string; total_item: number; total_harga: number }>
      );
    })().catch(() => summarizePosTransactions([]));

    const [monthRes, dayRes, posSummary] = await Promise.all([
      supabase
        .from("pesanan")
        .select("id, tanggal_ambil, total_box, status, status_bayar")
        .gte("tanggal_ambil", firstDay)
        .lte("tanggal_ambil", lastDay),
      supabase
        .from("pesanan")
        .select("*")
        .eq("tanggal_ambil", tanggalParam)
        .order("jam_ambil", { ascending: true }),
      posSummaryPromise,
    ]);

    // Agregasi kalender per tanggal
    const calendarMap: Record<string, { total_box: number; jumlah_pesanan: number }> = {};
    for (const row of monthRes.data ?? []) {
      if (row.status === "Dibatalkan" || CANCELLED_PAY.has(String(row.status_bayar || ""))) {
        continue;
      }
      const key = String(row.tanggal_ambil).slice(0, 10);
      if (!calendarMap[key]) {
        calendarMap[key] = { total_box: 0, jumlah_pesanan: 0 };
      }
      calendarMap[key].total_box += Number(row.total_box || 0);
      calendarMap[key].jumlah_pesanan += 1;
    }

    const dayOrdersRaw = ((dayRes.data ?? []) as OrderRow[]).filter(
      (r) => r.status !== "Dibatalkan" && !CANCELLED_PAY.has(String(r.status_bayar || ""))
    );
    const dayOrders = await hydrateOrders(supabase, dayOrdersRaw, { includeToken: true });

    // Agregasi kebutuhan produksi dapur per menu untuk tanggal terpilih
    const menuSummaryMap = new Map<
      string,
      { menu_id: number; nama_menu: string; unit: string; total_jumlah: number; total_nominal: number }
    >();

    for (const order of dayOrders) {
      for (const item of order.items) {
        const key = `${item.menu_id}-${item.nama_menu || "Menu"}`;
        const existing = menuSummaryMap.get(key);
        if (existing) {
          existing.total_jumlah += Number(item.jumlah || 0);
          existing.total_nominal += Number(item.subtotal || 0);
        } else {
          menuSummaryMap.set(key, {
            menu_id: item.menu_id,
            nama_menu: item.nama_menu || `Menu #${item.menu_id}`,
            unit: item.unit || "box",
            total_jumlah: Number(item.jumlah || 0),
            total_nominal: Number(item.subtotal || 0),
          });
        }
      }
    }

    const totalBoxHari = dayOrders.reduce((s, o) => s + Number(o.total_box || 0), 0);
    const totalOmzetHari = dayOrders.reduce((s, o) => s + Number(o.nominal_bayar || 0), 0);

    return NextResponse.json({
      ok: true,
      bulan: `${year}-${String(month).padStart(2, "0")}`,
      tanggal: tanggalParam,
      kapasitas_harian: WARTEG_CONFIG.KAPASITAS_HARIAN,
      calendar: calendarMap,
      summary: {
        total_box: totalBoxHari,
        sisa_kuota: Math.max(0, WARTEG_CONFIG.KAPASITAS_HARIAN - totalBoxHari),
        jumlah_pesanan: dayOrders.length,
        total_omzet: totalOmzetHari,
      },
      menu_recap: Array.from(menuSummaryMap.values()).sort(
        (a, b) => b.total_jumlah - a.total_jumlah
      ),
      orders: dayOrders,
      pos_summary: posSummary,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat rekap pesanan.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
