import { NextResponse, type NextRequest } from "next/server";
import { z } from "zod";
import { getVerifiedAdminSession } from "@/lib/auth";
import { createSupabaseServerClient } from "@/lib/supabase/server";

const StatusSchema = z.object({
  status: z.enum([
    "Menunggu Konfirmasi",
    "Dikonfirmasi",
    "Sedang Dimasak",
    "Siap Diambil",
    "Selesai",
    "Dibatalkan",
  ]),
});

export async function PATCH(
  request: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    const { id } = await context.params;
    const pesananId = Number(id);
    if (!Number.isInteger(pesananId) || pesananId <= 0) {
      return NextResponse.json({ ok: false, pesan: "ID pesanan tidak valid." }, { status: 400 });
    }

    const body = await request.json();
    const parsed = StatusSchema.safeParse(body);
    if (!parsed.success) {
      return NextResponse.json(
        { ok: false, pesan: "Status pesanan tidak valid." },
        { status: 400 }
      );
    }

    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("admin_ubah_status_pesanan", {
      p_token: session.token,
      p_pesanan_id: pesananId,
      p_status: parsed.data.status,
    });

    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 400 });
    }

    const res = data as { ok?: boolean; pesan?: string; auth_expired?: boolean; status?: string; kode?: string };
    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal memperbarui status pesanan." },
        { status: res?.auth_expired ? 401 : 400 }
      );
    }

    return NextResponse.json({ ok: true, status: res.status, kode: res.kode });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal mengubah status pesanan.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
