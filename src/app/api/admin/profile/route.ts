import { NextResponse, type NextRequest } from "next/server";
import { z } from "zod";
import { getVerifiedAdminSession } from "@/lib/auth";
import { resolveMediaUrl } from "@/lib/media";
import { createSupabaseServerClient } from "@/lib/supabase/server";
import type { AdminUser } from "@/lib/supabase/types";

const UpdateProfileSchema = z.object({
  nama: z.string().trim().min(2, "Nama lengkap wajib diisi.").max(100),
  username: z.string().trim().min(3, "Username minimal 3 karakter.").max(50),
  jabatan: z.string().trim().max(100).optional().default(""),
  email: z.string().trim().max(120).optional().default(""),
  no_hp: z.string().trim().max(30).optional().default(""),
  foto: z.string().trim().max(1000).nullable().optional(),
});

const ChangePasswordSchema = z.object({
  password_lama: z.string().min(1, "Password saat ini wajib diisi."),
  password_baru: z.string().min(6, "Password baru minimal 6 karakter.").max(100),
});

export async function PATCH(request: NextRequest) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    const body = await request.json();
    const parsed = UpdateProfileSchema.safeParse(body);
    if (!parsed.success) {
      return NextResponse.json(
        { ok: false, pesan: parsed.error.issues[0]?.message || "Data profil tidak valid." },
        { status: 400 }
      );
    }

    const d = parsed.data;
    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("admin_update_profil", {
      p_token: session.token,
      p_nama: d.nama,
      p_username: d.username,
      p_jabatan: d.jabatan || "",
      p_email: d.email || "",
      p_no_hp: d.no_hp || "",
      p_foto: d.foto ?? null,
    });

    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 400 });
    }

    const res = data as { ok?: boolean; pesan?: string; auth_expired?: boolean; admin?: AdminUser };
    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal memperbarui profil." },
        { status: res?.auth_expired ? 401 : 400 }
      );
    }

    return NextResponse.json({
      ok: true,
      admin: res.admin
        ? {
            ...res.admin,
            foto_url: resolveMediaUrl(res.admin.foto, "admin") || "/uploads/1.jpeg",
          }
        : session.admin,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memperbarui profil.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}

export async function POST(request: NextRequest) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    const body = await request.json();
    const parsed = ChangePasswordSchema.safeParse(body);
    if (!parsed.success) {
      return NextResponse.json(
        { ok: false, pesan: parsed.error.issues[0]?.message || "Data kata sandi tidak valid." },
        { status: 400 }
      );
    }

    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("admin_ubah_password", {
      p_token: session.token,
      p_password_lama: parsed.data.password_lama,
      p_password_baru: parsed.data.password_baru,
    });

    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 400 });
    }

    const res = data as { ok?: boolean; pesan?: string; auth_expired?: boolean };
    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal mengubah kata sandi." },
        { status: res?.auth_expired ? 401 : 400 }
      );
    }

    return NextResponse.json({ ok: true, pesan: res.pesan || "Password berhasil diperbarui." });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal mengubah kata sandi.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
