import { NextResponse, type NextRequest } from "next/server";
import { z } from "zod";
import { getVerifiedAdminSession } from "@/lib/auth";
import { createSupabaseServerClient } from "@/lib/supabase/server";

const VerifySchema = z.object({
  aksi: z.enum(["terima", "tolak"]),
  alasan: z.string().trim().max(300).optional().default(""),
});

export async function POST(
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
    const parsed = VerifySchema.safeParse(body);
    if (!parsed.success) {
      return NextResponse.json({ ok: false, pesan: "Data verifikasi tidak valid." }, { status: 400 });
    }

    if (parsed.data.aksi === "tolak" && !parsed.data.alasan) {
      return NextResponse.json(
        { ok: false, pesan: "Alasan penolakan wajib diisi." },
        { status: 400 }
      );
    }

    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("admin_verifikasi_pembayaran", {
      p_token: session.token,
      p_pesanan_id: pesananId,
      p_aksi: parsed.data.aksi,
      p_alasan: parsed.data.alasan || null,
    });

    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 400 });
    }

    const res = data as { ok?: boolean; pesan?: string; auth_expired?: boolean; kode?: string };
    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal memverifikasi pembayaran." },
        { status: res?.auth_expired ? 401 : 400 }
      );
    }

    return NextResponse.json({ ok: true, kode: res.kode });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memverifikasi pembayaran.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
