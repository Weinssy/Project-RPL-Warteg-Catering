import { NextResponse, type NextRequest } from "next/server";
import { z } from "zod";
import {
  validateCustomerName,
  validateOrderQuantityAndQuota,
  validatePickupDate,
  validatePickupTime,
  validateWhatsApp,
} from "@/lib/business-rules";
import { createSupabaseServerClient } from "@/lib/supabase/server";

const CreateOrderSchema = z.object({
  nama_pelanggan: z.string().trim().min(2, "Nama pemesan minimal 2 karakter.").max(120),
  no_wa: z.string().trim().min(10, "Nomor WhatsApp minimal 10 digit.").max(25),
  tanggal_ambil: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, "Format tanggal tidak valid."),
  jam_ambil: z.string().regex(/^\d{2}:\d{2}(:\d{2})?$/, "Format jam pengambilan tidak valid."),
  catatan: z.string().trim().max(500).optional().default(""),
  items: z
    .array(
      z.object({
        menu_id: z.number().int().positive(),
        jumlah: z.number().int().positive(),
      })
    )
    .min(1, "Pilih minimal satu menu katering."),
});

export async function POST(request: NextRequest) {
  try {
    const body = await request.json();
    const parsed = CreateOrderSchema.safeParse(body);
    if (!parsed.success) {
      const firstIssue = parsed.error.issues[0]?.message || "Data pesanan tidak valid.";
      return NextResponse.json({ ok: false, pesan: firstIssue }, { status: 400 });
    }

    const data = parsed.data;

    // 1. Validasi aturan bisnis mutlak di server (Asia/Jakarta)
    const nameCheck = validateCustomerName(data.nama_pelanggan);
    if (!nameCheck.valid) {
      return NextResponse.json({ ok: false, pesan: nameCheck.message }, { status: 400 });
    }

    const waCheck = validateWhatsApp(data.no_wa);
    if (!waCheck.valid) {
      return NextResponse.json({ ok: false, pesan: waCheck.message }, { status: 400 });
    }

    const dateCheck = validatePickupDate(data.tanggal_ambil);
    if (!dateCheck.valid) {
      return NextResponse.json({ ok: false, pesan: dateCheck.message }, { status: 400 });
    }

    const timeCheck = validatePickupTime(data.jam_ambil);
    if (!timeCheck.valid) {
      return NextResponse.json({ ok: false, pesan: timeCheck.message }, { status: 400 });
    }

    const totalBox = data.items.reduce((sum, it) => sum + it.jumlah, 0);
    const minCheck = validateOrderQuantityAndQuota(totalBox, 0);
    if (!minCheck.valid) {
      return NextResponse.json({ ok: false, pesan: minCheck.message }, { status: 400 });
    }

    // 2. Eksekusi transaksi atomik + row-locking kuota 120 box via RPC PostgreSQL
    const supabase = createSupabaseServerClient();
    const { data: rpcData, error: rpcError } = await supabase.rpc("buat_pesanan_katering", {
      p_nama_pelanggan: data.nama_pelanggan.trim(),
      p_no_wa: data.no_wa.trim(),
      p_tanggal_ambil: data.tanggal_ambil,
      p_jam_ambil: data.jam_ambil.slice(0, 5),
      p_catatan: data.catatan || null,
      p_items: data.items,
    });

    if (rpcError) {
      return NextResponse.json(
        { ok: false, pesan: rpcError.message || "Gagal memproses transaksi pesanan." },
        { status: 400 }
      );
    }

    const res = rpcData as {
      ok?: boolean;
      pesan?: string;
      id?: number;
      kode?: string;
      token_nota?: string;
      total_box?: number;
      total_harga?: number;
      diskon?: number;
      nominal_bayar?: number;
    };

    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Pesanan tidak dapat diproses." },
        { status: 400 }
      );
    }

    return NextResponse.json(
      {
        ok: true,
        id: res.id,
        kode: res.kode,
        token_nota: res.token_nota,
        total_box: res.total_box,
        total_harga: res.total_harga,
        diskon: res.diskon,
        nominal_bayar: res.nominal_bayar,
      },
      { status: 201 }
    );
  } catch (err) {
    const message = err instanceof Error ? err.message : "Terjadi kesalahan server saat checkout.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
