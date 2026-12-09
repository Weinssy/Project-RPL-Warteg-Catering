export const WARTEG_CONFIG = {
  NAMA_WARTEG: "Warteg Pak Sanam",
  SUBTITLE: "Katering Nasi Box & Masakan Rumahan",
  ALAMAT: "Jalan BDN 1 Cilandak Barat, Jakarta Selatan",
  TELEPON_DISPLAY: "0857-8342-3626",
  WHATSAPP_NUMBER: "6285783423626",
  LOKASI_AMBIL: "Warteg Pak Sanam, Jalan BDN 1 Cilandak Barat, Jakarta Selatan (ambil sendiri)",

  // Aturan bisnis mutlak (context.md)
  KAPASITAS_HARIAN: 120,
  MINIMAL_BOX: 10,
  STOK_MAKS: 120,
  MIN_BOX_DISKON: 80,
  PERSEN_DISKON: 5,

  // Operasional (WIB / Asia/Jakarta)
  TIMEZONE: "Asia/Jakarta",
  JAM_BUKA: "09:00",
  JAM_TUTUP: "19:00",
  MINIMAL_H_MINUS: 1,
  MAKS_HARI_KE: 30,

  // Kategori menu
  KATEGORI_LIST: [
    { key: "semua", label: "Semua Menu" },
    { key: "paket", label: "Paket Box" },
    { key: "nasi", label: "Nasi" },
    { key: "lauk", label: "Lauk Utama" },
    { key: "sayur", label: "Sayur & Minuman" },
  ] as const,

  // Upload constraints
  MAX_UPLOAD_BYTES: 5 * 1024 * 1024, // 5 MB
  ALLOWED_IMAGE_TYPES: ["image/jpeg", "image/png", "image/webp"] as const,
  ALLOWED_QRIS_TYPES: ["image/jpeg", "image/png", "image/webp", "image/svg+xml"] as const,

  // Storage buckets
  BUCKETS: {
    BUKTI: "bukti-bayar",
    MENU: "menu-images",
    QRIS: "qris",
    AVATAR: "admin-avatars",
  } as const,
} as const;

export const ADMIN_COOKIE_NAME = "warteg_admin_session";
export const ADMIN_COOKIE_MAX_AGE = 60 * 60 * 8; // 8 jam
