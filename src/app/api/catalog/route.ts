import { NextResponse, type NextRequest } from "next/server";
import { fetchCatalogAndQuota } from "@/lib/queries";
import { createSupabaseServerClient } from "@/lib/supabase/server";

export const dynamic = "force-dynamic";

export async function GET(request: NextRequest) {
  try {
    const tanggal = request.nextUrl.searchParams.get("tanggal");
    const supabase = createSupabaseServerClient();
    const result = await fetchCatalogAndQuota(supabase, tanggal, false);
    return NextResponse.json({ ok: true, ...result });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat katalog menu.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
