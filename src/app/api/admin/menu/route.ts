import { NextResponse, type NextRequest } from "next/server";
import { z } from "zod";
import { getVerifiedAdminSession } from "@/lib/auth";
import { fetchCatalogAndQuota } from "@/lib/queries";
import { createSupabaseServerClient } from "@/lib/supabase/server";

export const dynamic = "force-dynamic";

const SaveMenuSchema = z.object({
  id: z.number().int().positive().nullable().optional(),
  nama: z.string().trim().min(2, "Nama menu minimal 2 karakter.").max(120),
  deskripsi: z.string().trim().max(400).optional().default(""),
  harga: z.number().int().positive("Harga menu harus lebih dari 0."),
  kategori: z.enum(["paket a", "paket b", "paket c", "nasi", "lauk", "sayur"]),
  stok: z.number().int().min(0).max(120).nullable().optional(),
  foto: z.string().trim().max(1000).nullable().optional(),
  tanggal: z.string().regex(/^\d{4}-\d{2}-\d{2}$/).nullable().optional(),
});

export async function GET(request: NextRequest) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    const tanggal = request.nextUrl.searchParams.get("tanggal");
    const supabase = createSupabaseServerClient();
    const result = await fetchCatalogAndQuota(supabase, tanggal, true);
    return NextResponse.json({ ok: true, ...result });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat daftar menu.";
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
    const parsed = SaveMenuSchema.safeParse(body);
    if (!parsed.success) {
      return NextResponse.json(
        { ok: false, pesan: parsed.error.issues[0]?.message || "Data menu tidak valid." },
        { status: 400 }
      );
    }

    const d = parsed.data;
    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("admin_simpan_menu", {
      p_token: session.token,
      p_id: d.id ?? null,
      p_nama: d.nama,
      p_deskripsi: d.deskripsi || null,
      p_harga: d.harga,
      p_kategori: d.kategori,
      p_stok: d.stok ?? null,
      p_foto: d.foto ?? null,
      p_tanggal: d.tanggal ?? null,
    });

    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 400 });
    }

    const res = data as { ok?: boolean; pesan?: string; auth_expired?: boolean; id?: number };
    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal menyimpan menu." },
        { status: res?.auth_expired ? 401 : 400 }
      );
    }

    return NextResponse.json({ ok: true, id: res.id });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal menyimpan menu.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}

export async function DELETE(request: NextRequest) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    const idParam = request.nextUrl.searchParams.get("id");
    const menuId = Number(idParam);
    if (!Number.isInteger(menuId) || menuId <= 0) {
      return NextResponse.json({ ok: false, pesan: "ID menu tidak valid." }, { status: 400 });
    }

    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("admin_hapus_menu", {
      p_token: session.token,
      p_menu_id: menuId,
    });

    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 400 });
    }

    const res = data as { ok?: boolean; pesan?: string; auth_expired?: boolean };
    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal menghapus menu." },
        { status: res?.auth_expired ? 401 : 400 }
      );
    }

    return NextResponse.json({ ok: true });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal menghapus menu.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
