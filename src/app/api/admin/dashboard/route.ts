import { NextResponse, type NextRequest } from "next/server";
import { getVerifiedAdminSession } from "@/lib/auth";
import { getMinPickupDateISO } from "@/lib/business-rules";
import { WARTEG_CONFIG } from "@/lib/config";
import { fetchCatalogAndQuota, hydrateOrders } from "@/lib/queries";
import { createSupabaseServerClient } from "@/lib/supabase/server";
import type { OrderRow } from "@/lib/supabase/types";

export const dynamic = "force-dynamic";

export async function GET(request: NextRequest) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    const tanggal = request.nextUrl.searchParams.get("tanggal") || getMinPickupDateISO();
    const supabase = createSupabaseServerClient();

    const [catalog, pendingRes, recentRes] = await Promise.all([
      fetchCatalogAndQuota(supabase, tanggal, true),
      supabase
        .from("pesanan")
        .select("id", { count: "exact", head: true })
        .eq("status_bayar", "menunggu_verifikasi"),
      supabase
        .from("pesanan")
        .select("*")
        .order("dibuat_pada", { ascending: false })
        .limit(10),
    ]);

    const totalStokAktif = catalog.menus
      .filter((m) => m.aktif && m.tersedia_hari_ini)
      .reduce((sum, m) => sum + m.sisa_stok_hari_ini, 0);

    const recentOrders = await hydrateOrders(supabase, (recentRes.data ?? []) as OrderRow[], {
      includeToken: true,
    });

    return NextResponse.json({
      ok: true,
      tanggal: catalog.tanggal,
      stats: {
        kapasitas_harian: WARTEG_CONFIG.KAPASITAS_HARIAN,
        box_dipesan: catalog.quota.terpakai,
        sisa_kuota: catalog.quota.sisa,
        persen_kuota: catalog.quota.persen,
        total_stok_aktif: totalStokAktif,
        menu_aktif_count: catalog.menus.filter((m) => m.aktif && m.tersedia_hari_ini).length,
        menunggu_verifikasi: pendingRes.count ?? 0,
      },
      recent_orders: recentOrders,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat dashboard.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
