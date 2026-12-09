import { NextResponse } from "next/server";
import { fetchStoreConfig } from "@/lib/queries";
import { createSupabaseServerClient } from "@/lib/supabase/server";

export const dynamic = "force-dynamic";

export async function GET() {
  try {
    const supabase = createSupabaseServerClient();
    const config = await fetchStoreConfig(supabase);
    return NextResponse.json({ ok: true, config });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat konfigurasi toko.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
