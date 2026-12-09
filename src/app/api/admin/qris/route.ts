import { NextResponse, type NextRequest } from "next/server";
import { z } from "zod";
import { getVerifiedAdminSession } from "@/lib/auth";
import { fetchStoreConfig } from "@/lib/queries";
import { createSupabaseServerClient } from "@/lib/supabase/server";

export const dynamic = "force-dynamic";

const QrisConfigSchema = z.object({
  qris_nama_merchant: z.string().trim().min(2).max(120),
  qris_nmid: z.string().trim().min(3).max(80),
  qris_instruksi: z.string().trim().min(10).max(1000),
  batas_bayar_jam: z.coerce.number().int().min(1).max(72),
  qris_gambar: z.string().trim().max(1000).optional(),
});

export async function GET() {
  const session = await getVerifiedAdminSession({ requireOwner: true });
  if (!session) {
    return NextResponse.json(
      { ok: false, pesan: "Akses khusus Owner." },
      { status: 403 }
    );
  }

  try {
    const supabase = createSupabaseServerClient();
    const config = await fetchStoreConfig(supabase);
    return NextResponse.json({ ok: true, config });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat konfigurasi QRIS.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}

export async function POST(request: NextRequest) {
  const session = await getVerifiedAdminSession({ requireOwner: true });
  if (!session) {
    return NextResponse.json(
      { ok: false, pesan: "Akses ditolak. Hanya Owner yang dapat mengubah pengaturan QRIS." },
      { status: 403 }
    );
  }

  try {
    const body = await request.json();
    const parsed = QrisConfigSchema.safeParse(body);
    if (!parsed.success) {
      return NextResponse.json(
        { ok: false, pesan: parsed.error.issues[0]?.message || "Data konfigurasi QRIS tidak valid." },
        { status: 400 }
      );
    }

    const items: Record<string, string> = {
      qris_nama_merchant: parsed.data.qris_nama_merchant,
      qris_nmid: parsed.data.qris_nmid,
      qris_instruksi: parsed.data.qris_instruksi,
      batas_bayar_jam: String(parsed.data.batas_bayar_jam),
    };
    if (parsed.data.qris_gambar) {
      items.qris_gambar = parsed.data.qris_gambar;
    }

    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("admin_simpan_konfigurasi", {
      p_token: session.token,
      p_items: items,
    });

    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 400 });
    }

    const res = data as { ok?: boolean; pesan?: string; auth_expired?: boolean };
    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal menyimpan konfigurasi QRIS." },
        { status: res?.auth_expired ? 401 : 400 }
      );
    }

    const updated = await fetchStoreConfig(supabase);
    return NextResponse.json({ ok: true, config: updated });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal menyimpan pengaturan QRIS.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
