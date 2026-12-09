import { NextResponse, type NextRequest } from "next/server";
import { z } from "zod";
import { isSameWhatsApp, validateWhatsApp } from "@/lib/business-rules";
import { expireOrderIfNeeded, hydrateOrders } from "@/lib/queries";
import { createSupabaseServerClient } from "@/lib/supabase/server";
import type { OrderRow } from "@/lib/supabase/types";

const LookupSchema = z.object({
  no_wa: z.string().trim().min(10, "Masukkan nomor WhatsApp yang valid (minimal 10 digit)."),
  kode: z.string().trim().optional().default(""),
});

export async function POST(request: NextRequest) {
  try {
    const body = await request.json();
    const parsed = LookupSchema.safeParse(body);
    if (!parsed.success) {
      return NextResponse.json(
        { ok: false, pesan: parsed.error.issues[0]?.message || "Input pencarian tidak valid." },
        { status: 400 }
      );
    }

    const waCheck = validateWhatsApp(parsed.data.no_wa);
    if (!waCheck.valid) {
      return NextResponse.json({ ok: false, pesan: waCheck.message }, { status: 400 });
    }

    const supabase = createSupabaseServerClient();
    let query = supabase
      .from("pesanan")
      .select("*")
      .order("dibuat_pada", { ascending: false })
      .limit(200);

    if (parsed.data.kode) {
      query = query.ilike("kode", parsed.data.kode.trim());
    }

    const { data, error } = await query;
    if (error) {
      return NextResponse.json(
        {
          ok: false,
          pesan:
            "Tidak dapat mencari pesanan saat ini. Pastikan konfigurasi server database aktif.",
        },
        { status: 500 }
      );
    }

    const matched = ((data ?? []) as OrderRow[]).filter((row) =>
      isSameWhatsApp(row.no_wa, parsed.data.no_wa)
    );

    const checked = await Promise.all(matched.map((row) => expireOrderIfNeeded(supabase, row)));
    // Kembalikan token_nota HANYA untuk pesanan yang nomor WhatsApp-nya benar-benar cocok
    // agar pelanggan dapat membuka tautan pembayaran / invoice miliknya sendiri.
    const hydrated = await hydrateOrders(supabase, checked, { includeToken: true });

    return NextResponse.json({
      ok: true,
      orders: hydrated,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memeriksa status pesanan.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
