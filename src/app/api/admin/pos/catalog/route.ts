import { NextResponse } from "next/server";
import { getVerifiedAdminSession } from "@/lib/auth";
import { getJakartaTodayISO } from "@/lib/business-rules";
import { filterPosCatalogMenus } from "@/lib/pos-rules";
import { fetchCatalogAndQuota, fetchStoreConfig } from "@/lib/queries";
import { createSupabaseServerClient } from "@/lib/supabase/server";

export const dynamic = "force-dynamic";

export async function GET() {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    const today = getJakartaTodayISO();
    const supabase = createSupabaseServerClient();

    const [catalog, config] = await Promise.all([
      fetchCatalogAndQuota(supabase, today, false),
      fetchStoreConfig(supabase),
    ]);

    return NextResponse.json({
      ok: true,
      tanggal: catalog.tanggal,
      menus: filterPosCatalogMenus(catalog.menus),
      config,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat katalog Fast POS.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
