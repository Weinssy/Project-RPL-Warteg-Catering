import { NextResponse, type NextRequest } from "next/server";
import { z } from "zod";
import { getVerifiedAdminSession } from "@/lib/auth";
import { createSupabaseServerClient } from "@/lib/supabase/server";

export const dynamic = "force-dynamic";

const CreateAccountSchema = z.object({
  username: z.string().trim().min(3, "Username minimal 3 karakter.").max(50),
  nama: z.string().trim().min(2, "Nama lengkap minimal 2 karakter.").max(100),
  password: z.string().min(6, "Kata sandi minimal 6 karakter.").max(100),
  role: z.enum(["admin", "owner"]).default("admin"),
});

export async function GET() {
  const session = await getVerifiedAdminSession({ requireOwner: true });
  if (!session) {
    return NextResponse.json(
      { ok: false, pesan: "Akses ditolak. Khusus Owner." },
      { status: 403 }
    );
  }

  try {
    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("admin_daftar_akun", {
      p_token: session.token,
    });

    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 400 });
    }

    const res = data as { ok?: boolean; pesan?: string; auth_expired?: boolean; items?: unknown[] };
    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal memuat daftar akun." },
        { status: res?.auth_expired ? 401 : 400 }
      );
    }

    return NextResponse.json({ ok: true, items: res.items ?? [] });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat daftar akun.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}

export async function POST(request: NextRequest) {
  const session = await getVerifiedAdminSession({ requireOwner: true });
  if (!session) {
    return NextResponse.json(
      { ok: false, pesan: "Akses ditolak. Khusus Owner." },
      { status: 403 }
    );
  }

  try {
    const body = await request.json();
    const parsed = CreateAccountSchema.safeParse(body);
    if (!parsed.success) {
      return NextResponse.json(
        { ok: false, pesan: parsed.error.issues[0]?.message || "Data akun tidak valid." },
        { status: 400 }
      );
    }

    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("admin_tambah_akun", {
      p_token: session.token,
      p_username: parsed.data.username,
      p_nama: parsed.data.nama,
      p_password: parsed.data.password,
      p_role: parsed.data.role,
    });

    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 400 });
    }

    const res = data as { ok?: boolean; pesan?: string; auth_expired?: boolean };
    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal menambahkan akun." },
        { status: res?.auth_expired ? 401 : 400 }
      );
    }

    return NextResponse.json({ ok: true }, { status: 201 });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal menambahkan akun staf.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}

export async function DELETE(request: NextRequest) {
  const session = await getVerifiedAdminSession({ requireOwner: true });
  if (!session) {
    return NextResponse.json(
      { ok: false, pesan: "Akses ditolak. Khusus Owner." },
      { status: 403 }
    );
  }

  try {
    const id = Number(request.nextUrl.searchParams.get("id"));
    if (!Number.isInteger(id) || id <= 0) {
      return NextResponse.json({ ok: false, pesan: "ID akun tidak valid." }, { status: 400 });
    }

    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("admin_hapus_akun", {
      p_token: session.token,
      p_target_id: id,
    });

    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 400 });
    }

    const res = data as { ok?: boolean; pesan?: string; auth_expired?: boolean };
    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal menghapus akun." },
        { status: res?.auth_expired ? 401 : 400 }
      );
    }

    return NextResponse.json({ ok: true });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal menghapus akun.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
