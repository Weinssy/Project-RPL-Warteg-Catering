import { createClient, type SupabaseClient } from "@supabase/supabase-js";
import { WARTEG_CONFIG } from "../config";
import { resolveMediaUrl, type MediaCategory } from "../media";

const FALLBACK_URL = "https://cqkzitjxqylznxdykmqt.supabase.co";

export function getSupabaseUrl(): string {
  return process.env.NEXT_PUBLIC_SUPABASE_URL || FALLBACK_URL;
}

export function hasServiceRoleKey(): boolean {
  return Boolean(process.env.SUPABASE_SERVICE_ROLE_KEY?.trim());
}

/**
 * Server-only Supabase client.
 * Menggunakan SUPABASE_SERVICE_ROLE_KEY jika dikonfigurasi (direkomendasikan untuk produksi
 * agar tabel `pesanan` bisa dikunci total via RLS). Jika belum diisi saat dev awal,
 * fallback otomatis ke NEXT_PUBLIC_SUPABASE_ANON_KEY.
 */
export function createSupabaseServerClient(): SupabaseClient {
  const url = getSupabaseUrl();
  const key =
    process.env.SUPABASE_SERVICE_ROLE_KEY?.trim() ||
    process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY?.trim() ||
    "";

  if (!url || !key) {
    throw new Error(
      "Konfigurasi Supabase belum lengkap. Isi NEXT_PUBLIC_SUPABASE_URL dan SUPABASE_SERVICE_ROLE_KEY di .env.local."
    );
  }

  return createClient(url, key, {
    auth: {
      persistSession: false,
      autoRefreshToken: false,
    },
  });
}

/**
 * Menyelesaikan nilai path media di database menjadi URL yang bisa ditampilkan di browser.
 * Untuk file privat di Supabase Storage (`storage:bukti-bayar/...`), membuat Signed URL berjangka 1 jam.
 */
export async function resolveServerMediaUrl(
  supabase: SupabaseClient,
  value: string | null | undefined,
  category: MediaCategory
): Promise<string | null> {
  const raw = (value ?? "").trim();
  if (!raw) {
    return resolveMediaUrl(raw, category);
  }

  if (raw.startsWith("storage:")) {
    const rest = raw.slice("storage:".length);
    const slashIdx = rest.indexOf("/");
    if (slashIdx <= 0) return null;
    const bucket = rest.slice(0, slashIdx);
    const filePath = rest.slice(slashIdx + 1);

    if (bucket === WARTEG_CONFIG.BUCKETS.BUKTI) {
      const { data, error } = await supabase.storage
        .from(bucket)
        .createSignedUrl(filePath, 60 * 60);
      if (error || !data?.signedUrl) {
        return null;
      }
      return data.signedUrl;
    }

    const { data } = supabase.storage.from(bucket).getPublicUrl(filePath);
    return data?.publicUrl ?? null;
  }

  return resolveMediaUrl(raw, category);
}

/**
 * Mengunggah file gambar ke Supabase Storage (dipanggil dari Route Handler server-side).
 * Mengembalikan nilai referensi yang akan disimpan di kolom database (`storage:bucket/path` untuk privat,
 * atau public URL untuk bucket publik).
 */
export async function uploadImageToStorage(
  supabase: SupabaseClient,
  bucket: string,
  file: File,
  folderPrefix: string,
  isPrivate: boolean
): Promise<{ ok: true; storedValue: string; previewUrl: string } | { ok: false; error: string }> {
  const extMap: Record<string, string> = {
    "image/jpeg": "jpg",
    "image/png": "png",
    "image/webp": "webp",
    "image/svg+xml": "svg",
  };
  const ext = extMap[file.type] || "jpg";
  const safePrefix = folderPrefix.replace(/[^a-zA-Z0-9_-]/g, "");
  const uniqueName = `${safePrefix}-${Date.now()}-${Math.random().toString(36).slice(2, 8)}.${ext}`;
  const filePath = `${safePrefix}/${uniqueName}`;

  const arrayBuffer = await file.arrayBuffer();
  const buffer = Buffer.from(arrayBuffer);

  const { error: uploadError } = await supabase.storage.from(bucket).upload(filePath, buffer, {
    contentType: file.type,
    upsert: false,
  });

  if (uploadError) {
    return {
      ok: false,
      error: `Gagal mengunggah ke Supabase Storage (${bucket}): ${uploadError.message}. Pastikan migrasi SQL Storage sudah dijalankan dan SUPABASE_SERVICE_ROLE_KEY terisi.`,
    };
  }

  if (isPrivate) {
    const { data: signed } = await supabase.storage
      .from(bucket)
      .createSignedUrl(filePath, 60 * 60);
    return {
      ok: true,
      storedValue: `storage:${bucket}/${filePath}`,
      previewUrl: signed?.signedUrl || "",
    };
  }

  const { data: pub } = supabase.storage.from(bucket).getPublicUrl(filePath);
  return {
    ok: true,
    storedValue: pub.publicUrl,
    previewUrl: pub.publicUrl,
  };
}
