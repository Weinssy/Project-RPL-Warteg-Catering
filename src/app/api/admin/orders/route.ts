import { NextResponse, type NextRequest } from "next/server";
import { getVerifiedAdminSession } from "@/lib/auth";
import { expireOrderIfNeeded, hydrateOrders } from "@/lib/queries";
import { createSupabaseServerClient } from "@/lib/supabase/server";
import type { OrderRow } from "@/lib/supabase/types";

export const dynamic = "force-dynamic";

export async function GET(request: NextRequest) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    const params = request.nextUrl.searchParams;
    const tanggal = params.get("tanggal")?.trim() || "";
    const status = params.get("status")?.trim() || "";
    const statusBayar = params.get("status_bayar")?.trim() || "";
    const q = params.get("q")?.trim().toLowerCase() || "";

    const supabase = createSupabaseServerClient();
    let query = supabase
      .from("pesanan")
      .select("*")
      .order("dibuat_pada", { ascending: false })
      .limit(300);

    if (tanggal && /^\d{4}-\d{2}-\d{2}$/.test(tanggal)) {
      query = query.eq("tanggal_ambil", tanggal);
    }
    if (status && status !== "semua") {
      query = query.eq("status", status);
    }
    if (statusBayar && statusBayar !== "semua") {
      query = query.eq("status_bayar", statusBayar);
    }

    const { data, error } = await query;
    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 500 });
    }

    let rows = (data ?? []) as OrderRow[];
    rows = await Promise.all(rows.map((r) => expireOrderIfNeeded(supabase, r)));

    if (q) {
      rows = rows.filter(
        (r) =>
          r.kode.toLowerCase().includes(q) ||
          r.nama_pelanggan.toLowerCase().includes(q) ||
          r.no_wa.toLowerCase().includes(q)
      );
    }

    const orders = await hydrateOrders(supabase, rows, { includeToken: true });

    return NextResponse.json({ ok: true, orders });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat daftar pemesan.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
