import { NextResponse, type NextRequest } from "next/server";
import { WARTEG_CONFIG } from "@/lib/config";
import { createSupabaseServerClient, uploadImageToStorage } from "@/lib/supabase/server";

export async function POST(
  request: NextRequest,
  context: { params: Promise<{ kode: string }> }
) {
  try {
    const { kode } = await context.params;
    const formData = await request.formData();
    const token = String(formData.get("token") || "").trim();
    const file = formData.get("file");

    if (!kode || !token) {
      return NextResponse.json(
        { ok: false, pesan: "Kode pesanan dan token akses wajib diisi." },
        { status: 400 }
      );
    }

    if (!(file instanceof File) || file.size === 0) {
      return NextResponse.json(
        { ok: false, pesan: "Pilih file gambar bukti transfer terlebih dahulu." },
        { status: 400 }
      );
    }

    if (!(WARTEG_CONFIG.ALLOWED_IMAGE_TYPES as readonly string[]).includes(file.type)) {
      return NextResponse.json(
        { ok: false, pesan: "Format bukti transfer harus JPG, PNG, atau WebP." },
        { status: 400 }
      );
    }

    if (file.size > WARTEG_CONFIG.MAX_UPLOAD_BYTES) {
      return NextResponse.json(
        { ok: false, pesan: "Ukuran file bukti transfer maksimal 5 MB." },
        { status: 400 }
      );
    }

    const supabase = createSupabaseServerClient();

    // Verifikasi pesanan & token terlebih dahulu sebelum mengunggah file ke Storage
    const { data: order } = await supabase
      .from("pesanan")
      .select("id, kode, status, status_bayar")
      .eq("kode", kode.trim().toUpperCase())
      .eq("token_nota", token)
      .maybeSingle();

    if (!order) {
      return NextResponse.json(
        { ok: false, pesan: "Pesanan tidak ditemukan atau token akses tidak valid." },
        { status: 404 }
      );
    }

    if (order.status_bayar === "berhasil" || order.status_bayar === "lunas") {
      return NextResponse.json(
        { ok: false, pesan: "Pembayaran pesanan ini sudah terverifikasi lunas." },
        { status: 400 }
      );
    }

    if (order.status === "Dibatalkan" || order.status_bayar === "kedaluwarsa") {
      return NextResponse.json(
        { ok: false, pesan: "Pesanan ini sudah dibatalkan atau kedaluwarsa." },
        { status: 400 }
      );
    }

    // Upload ke bucket privat `bukti-bayar` di Supabase Storage
    const uploadResult = await uploadImageToStorage(
      supabase,
      WARTEG_CONFIG.BUCKETS.BUKTI,
      file,
      order.kode,
      true
    );

    if (!uploadResult.ok) {
      return NextResponse.json({ ok: false, pesan: uploadResult.error }, { status: 500 });
    }

    const { data: rpcData, error: rpcError } = await supabase.rpc("unggah_bukti_pembayaran", {
      p_kode: order.kode,
      p_token: token,
      p_bukti_bayar: uploadResult.storedValue,
    });

    if (rpcError) {
      return NextResponse.json(
        { ok: false, pesan: rpcError.message || "Gagal mencatat bukti pembayaran." },
        { status: 400 }
      );
    }

    const res = rpcData as { ok?: boolean; pesan?: string };
    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal memperbarui status bukti pembayaran." },
        { status: 400 }
      );
    }

    return NextResponse.json({
      ok: true,
      bukti_bayar_url: uploadResult.previewUrl,
      pesan: "Bukti pembayaran berhasil diunggah. Menunggu verifikasi admin.",
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal mengunggah bukti pembayaran.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
