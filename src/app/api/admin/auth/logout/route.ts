import { NextResponse } from "next/server";
import { clearAdminSessionCookie, getAdminTokenFromCookie } from "@/lib/auth";
import { createSupabaseServerClient } from "@/lib/supabase/server";

export async function POST() {
  try {
    const token = await getAdminTokenFromCookie();
    if (token) {
      const supabase = createSupabaseServerClient();
      await supabase.rpc("logout_admin_session", { p_token: token });
    }
  } catch {
    // Tetap bersihkan cookie walau RPC gagal
  }

  await clearAdminSessionCookie();
  return NextResponse.json({ ok: true });
}
