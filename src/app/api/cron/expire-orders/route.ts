import { NextResponse, type NextRequest } from "next/server";
import { createSupabaseServerClient } from "@/lib/supabase/server";

export const dynamic = "force-dynamic";

export async function GET(request: NextRequest) {
  const cronSecret = process.env.CRON_SECRET?.trim();
  if (cronSecret) {
    const authHeader = request.headers.get("authorization");
    if (authHeader !== `Bearer ${cronSecret}`) {
      return NextResponse.json({ ok: false, pesan: "Unauthorized" }, { status: 401 });
    }
  }

  try {
    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("kedaluwarsa_pesanan_otomatis");

    if (error) {
      return NextResponse.json(
        { ok: false, pesan: error.message || "Gagal menjalankan pembersihan pesanan kedaluwarsa." },
        { status: 500 }
      );
    }

    return NextResponse.json({ ok: true, result: data });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Cron job error.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
