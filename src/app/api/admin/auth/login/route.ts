import { NextResponse, type NextRequest } from "next/server";
import { z } from "zod";
import { isAndroidClient, setAdminSessionCookie } from "@/lib/auth";
import { resolveMediaUrl } from "@/lib/media";
import { createSupabaseServerClient } from "@/lib/supabase/server";
import type { AdminUser } from "@/lib/supabase/types";

const LoginSchema = z.object({
  username: z.string().trim().min(1, "Username wajib diisi."),
  password: z.string().min(1, "Kata sandi wajib diisi."),
});

export async function POST(request: NextRequest) {
  try {
    const body = await request.json();
    const parsed = LoginSchema.safeParse(body);
    if (!parsed.success) {
      return NextResponse.json(
        { ok: false, pesan: parsed.error.issues[0]?.message || "Data login tidak valid." },
        { status: 400 }
      );
    }

    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("login_admin", {
      p_username: parsed.data.username,
      p_password: parsed.data.password,
    });

    if (error) {
      return NextResponse.json(
        { ok: false, pesan: error.message || "Gagal menghubungi layanan autentikasi." },
        { status: 500 }
      );
    }

    const res = data as { ok?: boolean; pesan?: string; token?: string; admin?: AdminUser };
    if (!res?.ok || !res.token || !res.admin) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Username atau kata sandi salah." },
        { status: 401 }
      );
    }

    await setAdminSessionCookie(res.token);

    return NextResponse.json({
      ok: true,
      ...(isAndroidClient(request) ? { token: res.token } : {}),
      admin: {
        ...res.admin,
        foto_url: resolveMediaUrl(res.admin.foto, "admin") || "/uploads/1.jpeg",
      },
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Terjadi kesalahan saat login.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
