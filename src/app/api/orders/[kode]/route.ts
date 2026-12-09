import { NextResponse, type NextRequest } from "next/server";
import { expireOrderIfNeeded, fetchStoreConfig, hydrateOrders } from "@/lib/queries";
import { createSupabaseServerClient } from "@/lib/supabase/server";
import type { OrderRow } from "@/lib/supabase/types";

export const dynamic = "force-dynamic";

export async function GET(
  request: NextRequest,
  context: { params: Promise<{ kode: string }> }
) {
  try {
    const { kode } = await context.params;
    const token =
      request.nextUrl.searchParams.get("t")?.trim() ||
      request.nextUrl.searchParams.get("token")?.trim() ||
      "";

    if (!kode || !token) {
      return NextResponse.json(
        { ok: false, pesan: "Kode pesanan dan token akses wajib disertakan." },
        { status: 400 }
      );
    }

    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase
      .from("pesanan")
      .select("*")
      .eq("kode", kode.trim().toUpperCase())
      .eq("token_nota", token)
      .maybeSingle();

    if (error) {
      return NextResponse.json(
        { ok: false, pesan: "Gagal memuat detail pesanan." },
        { status: 500 }
      );
    }

    if (!data) {
      return NextResponse.json(
        { ok: false, pesan: "Pesanan tidak ditemukan atau token akses tidak valid." },
        { status: 404 }
      );
    }

    const checked = await expireOrderIfNeeded(supabase, data as OrderRow);
    const [order] = await hydrateOrders(supabase, [checked], { includeToken: true });
    const config = await fetchStoreConfig(supabase);

    return NextResponse.json({ ok: true, order, config });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Terjadi kesalahan memuat pesanan.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
