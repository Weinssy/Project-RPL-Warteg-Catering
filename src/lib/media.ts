export type MediaCategory = "menu" | "qris" | "admin" | "bukti";

const DEFAULT_FALLBACK: Record<Exclude<MediaCategory, "bukti">, string> = {
  menu: "/uploads/menu/ayam_goreng_sambal.jpg",
  qris: "/uploads/qris/qris_warteg.svg",
  admin: "/uploads/1.jpeg",
};

/**
 * Mengubah nilai foto dari database (URL Supabase Storage, nama file lokal, atau data URL legacy)
 * menjadi URL yang siap ditampilkan di <img>.
 * Khusus kategori "bukti", mengembalikan null jika kosong (TIDAK pernah menampilkan gambar contoh).
 */
export function resolveMediaUrl(
  value: string | null | undefined,
  category: MediaCategory
): string | null {
  const raw = (value ?? "").trim();
  if (!raw) {
    return category === "bukti" ? null : DEFAULT_FALLBACK[category];
  }

  // URL penuh (Supabase Storage public/signed URL) atau data URL legacy
  if (raw.startsWith("https://") || raw.startsWith("http://") || raw.startsWith("data:image/")) {
    return raw;
  }

  // Path internal Supabase Storage (diselesaikan di server menjadi Signed URL)
  if (raw.startsWith("storage:")) {
    return null;
  }

  // Sudah berupa path /uploads/...
  if (raw.startsWith("/uploads/")) {
    return raw;
  }
  if (raw.startsWith("uploads/")) {
    return `/${raw}`;
  }

  // Remap seed lama maupun file QRIS legacy ke aset QRIS resmi Warteg Pak Sanam
  if (
    category === "qris" &&
    (raw === "qris_warteg.svg" || raw === "qris_90ce220b97a92f248db3.jpg")
  ) {
    return DEFAULT_FALLBACK.qris;
  }

  // Bare filename (contoh: "ayam_goreng_sambal.jpg")
  return `/uploads/${category}/${raw}`;
}
