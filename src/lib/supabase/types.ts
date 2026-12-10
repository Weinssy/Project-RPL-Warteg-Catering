export interface MenuRow {
  id: number;
  nama: string;
  deskripsi: string | null;
  harga: number;
  kategori: "paket a" | "paket b" | "paket c" | "nasi" | "lauk" | "sayur" | string;
  foto: string | null;
  stok_default: number | null;
  aktif: boolean;
  dibuat_pada?: string;
}

export interface MenuDailyRow {
  id: number;
  tanggal: string;
  menu_id: number;
  tersedia: boolean;
  stok: number | null;
}

export interface CatalogMenuItem extends MenuRow {
  foto_url: string;
  tersedia_hari_ini: boolean;
  stok_hari_ini: number;
  terpesan_hari_ini: number;
  sisa_stok_hari_ini: number;
  unit: "box" | "porsi";
}

export interface OrderDetailRow {
  id: number;
  pesanan_id: number;
  menu_id: number;
  nama_menu: string | null;
  unit: string;
  jumlah: number;
  harga_satuan: number;
  subtotal: number;
}

export interface OrderRow {
  id: number;
  kode: string;
  nama_pelanggan: string;
  no_wa: string;
  tanggal_ambil: string;
  jam_ambil: string;
  catatan: string | null;
  total_box: number;
  total_harga: number;
  diskon: number;
  nominal_bayar: number | null;
  status: string;
  metode_bayar: string;
  status_bayar: string;
  bukti_bayar: string | null;
  bukti_bayar_pada: string | null;
  diverifikasi_oleh: number | null;
  diverifikasi_pada: string | null;
  alasan_tolak: string | null;
  bayar_kedaluwarsa_pada: string | null;
  dibayar_pada: string | null;
  diubah_pada: string | null;
  diserahkan_pada: string | null;
  token_nota: string | null;
  dibuat_pada: string;
}

export interface OrderWithDetails extends Omit<OrderRow, "token_nota"> {
  nominal_bayar: number;
  bukti_bayar_url: string | null;
  token_nota?: string | null;
  items: OrderDetailRow[];
}

export interface AdminUser {
  id: number;
  username: string;
  nama: string;
  role: "owner" | "admin";
  email: string;
  no_hp: string;
  jabatan: string;
  foto: string;
  foto_url?: string;
  terakhir_login: string | null;
  dibuat_pada: string | null;
}

export interface StoreConfig {
  qris_gambar: string;
  qris_gambar_url: string;
  qris_nama_merchant: string;
  qris_nmid: string;
  qris_instruksi: string;
  batas_bayar_jam: number;
}

export interface DailyQuotaInfo {
  tanggal: string;
  kapasitas: number;
  terpakai: number;
  sisa: number;
  persen: number;
}

export interface PosTransactionItemRow {
  id: number;
  transaksi_id: number;
  menu_id: number;
  nama_menu: string;
  unit: string;
  harga_satuan: number;
  jumlah: number;
  subtotal: number;
}

export interface PosTransactionRow {
  id: number;
  kode_struk: string;
  admin_id: number | null;
  tipe_pesanan: "dine_in" | "bungkus" | string;
  metode_bayar: "tunai" | "qris" | string;
  total_item: number;
  total_harga: number;
  uang_diterima: number;
  kembalian: number;
  catatan: string | null;
  dibuat_pada: string;
  items?: PosTransactionItemRow[];
}

export interface PosTransactionWithItems extends PosTransactionRow {
  items: PosTransactionItemRow[];
}

export interface PosSummary {
  jumlah_transaksi: number;
  total_item: number;
  omzet_tunai: number;
  omzet_qris: number;
  total_omzet: number;
}
