import { NextResponse, type NextRequest } from "next/server";
import { getVerifiedAdminSession } from "@/lib/auth";
import { WARTEG_CONFIG } from "@/lib/config";
import { createSupabaseServerClient, uploadImageToStorage } from "@/lib/supabase/server";

export async function POST(request: NextRequest) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    const formData = await request.formData();
    const category = String(formData.get("category") || "").trim();
    const file = formData.get("file");

    if (!(file instanceof File) || file.size === 0) {
      return NextResponse.json({ ok: false, pesan: "Pilih file gambar terlebih dahulu." }, { status: 400 });
    }

    if (file.size > WARTEG_CONFIG.MAX_UPLOAD_BYTES) {
      return NextResponse.json({ ok: false, pesan: "Ukuran file maksimal 5 MB." }, { status: 400 });
    }

    let bucket: string;
    let allowedTypes: readonly string[];

    if (category === "menu") {
      bucket = WARTEG_CONFIG.BUCKETS.MENU;
      allowedTypes = WARTEG_CONFIG.ALLOWED_IMAGE_TYPES;
    } else if (category === "qris") {
      if (session.admin.role !== "owner") {
        return NextResponse.json({ ok: false, pesan: "Hanya Owner yang dapat mengunggah QRIS." }, { status: 403 });
      }
      bucket = WARTEG_CONFIG.BUCKETS.QRIS;
      allowedTypes = WARTEG_CONFIG.ALLOWED_QRIS_TYPES;
    } else if (category === "avatar") {
      bucket = WARTEG_CONFIG.BUCKETS.AVATAR;
      allowedTypes = WARTEG_CONFIG.ALLOWED_IMAGE_TYPES;
    } else {
      return NextResponse.json({ ok: false, pesan: "Kategori upload tidak valid." }, { status: 400 });
    }

    if (!allowedTypes.includes(file.type)) {
      return NextResponse.json(
        { ok: false, pesan: "Format gambar tidak didukung (gunakan JPG, PNG, atau WebP)." },
        { status: 400 }
      );
    }

    const supabase = createSupabaseServerClient();
    const uploadRes = await uploadImageToStorage(
      supabase,
      bucket,
      file,
      `${category}-${session.admin.id}`,
      false
    );

    if (!uploadRes.ok) {
      return NextResponse.json({ ok: false, pesan: uploadRes.error }, { status: 500 });
    }

    return NextResponse.json({
      ok: true,
      url: uploadRes.storedValue,
      preview_url: uploadRes.previewUrl,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal mengunggah gambar.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
