import { NextResponse, type NextRequest } from "next/server";
import { z } from "zod";
import { getVerifiedAdminSession } from "@/lib/auth";
import { createSupabaseServerClient } from "@/lib/supabase/server";

const ToggleSchema = z.object({
  tanggal: z.string().regex(/^\d{4}-\d{2}-\d{2}$/),
  menu_id: z.number().int().positive(),
  tersedia: z.boolean().nullable().optional(),
});

export async function PATCH(request: NextRequest) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    const body = await request.json();
    const parsed = ToggleSchema.safeParse(body);
    if (!parsed.success) {
      return NextResponse.json({ ok: false, pesan: "Data toggle tidak valid." }, { status: 400 });
    }

    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("admin_toggle_menu_harian", {
      p_token: session.token,
      p_tanggal: parsed.data.tanggal,
      p_menu_id: parsed.data.menu_id,
      p_tersedia: parsed.data.tersedia ?? null,
    });

    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 400 });
    }

    const res = data as { ok?: boolean; pesan?: string; auth_expired?: boolean; tersedia?: boolean };
    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal mengubah status menu harian." },
        { status: res?.auth_expired ? 401 : 400 }
      );
    }

    return NextResponse.json({ ok: true, tersedia: res.tersedia });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal mengubah ketersediaan menu.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
