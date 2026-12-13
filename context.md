# PROJECT MEMORY & ARSITEKTUR BASELINE
**Dokumen Acuan Analisis & Audit Repositori Pengembangan**

Dokumen ini memuat keputusan arsitektur, aturan bisnis (*business rules*), profil mitra, skema basis data, pemetaan rute, serta matriks pengujian sistem untuk proyek **Sistem Informasi Pemesanan Katering Warteg Pak Sanam Berbasis Web** (Next.js 15 + Supabase + Vercel).

---

### 1. Identitas & Batasan Kontekstual Sistem

* **Judul Proyek:** Sistem Informasi Pemesanan Katering Warteg Berbasis Web
* **Mata Kuliah:** Rekayasa Perangkat Lunak (RPL) – Projek Besar Ujian Akhir Semester (UAS)
* **Institusi:** Institut Teknologi dan Bisnis Ahmad Dahlan Jakarta
* **Kelompok:** Kelompok 4
* **Platform Produksi:** Aplikasi Web Full-Stack di Vercel (`https://project-rpl-warteg-catering.vercel.app`)
* **Model SDLC:** Waterfall (Sekuensial Linier)
* **Profil Mitra:**
  * **Nama Mitra:** Warteg Pak Sanam
  * **Alamat Operasional:** Jalan BDN 1 Cilandak Barat, Jakarta Selatan
  * **Kontak Layanan / WhatsApp:** 0857-8342-3626 (Internasional: `6285783423626`)
  * **Karakteristik Usaha:** Warteg skala mikro-kecil dengan kapasitas dapur maksimal 120 box per hari yang melayani pre-order katering nasi box berbasis pengambilan mandiri (*self-pickup*).

---

### 2. Aturan Bisnis Mutlak (Non-Negotiable Business Rules)

Setiap implementasi kode di repositori **wajib** memenuhi aturan berikut:

1. **Guest Checkout (Tanpa Autentikasi Pelanggan):**
   * Pelanggan katering tidak melakukan registrasi maupun login akun.
   * Identitas pemesan divalidasi melalui input utama: `nama_pelanggan` (minimal 2 karakter, bebas angka), `no_wa` (10–15 digit angka), `tanggal_ambil`, dan `jam_ambil`.
2. **Sistem Ambil Mandiri (*Self-Pickup Only*):**
   * Sistem **tidak menyediakan** fitur kurir, integrasi peta/GPS, alamat pengantaran, maupun ongkos kirim.
   * Seluruh pesanan diambil langsung di Warteg Pak Sanam (Jalan BDN 1 Cilandak Barat, Jakarta Selatan) pada pukul `09.00–19.00 WIB`.
3. **Batas Kuantitas Minimum (10 Box Utama):**
   * Validasi menolak pemesanan jika total box utama (`paket a`, `paket b`, `paket c`, atau `nasi`) `< 10`.
   * Item tambahan (`lauk` dan `sayur` bersatuan `porsi`) dihitung ke subtotal harga, namun tidak dihitung sebagai box utama pada batas minimum, kuota 120 box, maupun ambang diskon 80 box.
4. **Batas Kapasitas Maksimum Harian (120 Box/Hari):**
   * Kapasitas dapur dibatasi maksimal 120 box per tanggal pengambilan untuk akumulasi seluruh pesanan aktif (`status <> 'Dibatalkan'` dan `status_bayar NOT IN ('gagal', 'kedaluwarsa', 'dibatalkan')`).
   * Formula: `Sisa Kuota = 120 - Total Box Pesanan Aktif`.
   * Transaksi wajib dikunci di tingkat database (`FOR UPDATE` pada `kuota_harian`) agar aman dari *race condition* dan menolak transaksi yang melebihi sisa kuota.
5. **Validasi Waktu Pemesanan (`H+1` s.d. `H+30`):**
   * Pemesanan tidak dapat dilakukan untuk hari H. Tanggal pengambilan minimal besok (`H+1` / paling lambat H-1 sebelum hari ambil) hingga maksimal 30 hari ke depan (`H+30`) berdasarkan zona waktu `Asia/Jakarta`.
6. **Pembayaran QRIS Statis & Verifikasi Admin:**
   * Pembayaran dilakukan melalui QRIS Statis merchant **Warteg Pak Sanam**.
   * Pelanggan mengunggah bukti transfer (JPG/PNG/WebP, maks. 5 MB) ke bucket privat `bukti-bayar` di Supabase Storage.
   * Admin memeriksa bukti asli (via Signed URL) dan melakukan aksi `terima` (`status_bayar = 'berhasil'`) atau `tolak` (`status_bayar = 'ditolak'` disertai `alasan_tolak` agar pelanggan mengunggah ulang). Pesanan belum lunas tidak dapat dipindahkan ke status `Sedang Dimasak`.
7. **Skema Perhitungan Harga & Voucher Diskon 5% (`>= 80 Box`):**
   * Subtotal: `SUM(harga_satuan * jumlah)` untuk seluruh item di keranjang.
   * Jika `total_box >= 80`: `diskon = round(subtotal * 0.05)`. Jika `total_box < 80`: `diskon = 0`.
   * Tagihan bersih: `nominal_bayar = max(0, subtotal - diskon)`.
   * Rincian subtotal, diskon, dan tagihan bersih ditampilkan pada katalog, checkout, pembayaran, cek status, invoice, dan template WhatsApp.
8. **Notifikasi WhatsApp, Invoice Cetak, & Nota Fisik:**
   * Status pesanan dipantau melalui `/cek-status` (cukup memasukkan nomor WhatsApp, dengan kode pesanan opsional).
   * Tautan click-to-chat WhatsApp otomatis (`https://wa.me/...`) disediakan untuk konfirmasi Pelanggan → Warteg dan kabar progres Admin → Pelanggan.
   * Lembar invoice digital tersedia pada `/invoice` (dengan fitur cetak/simpan PDF `window.print()`), sementara **nota fisik asli** diserahkan langsung saat pengambilan pesanan di warteg.
9. **Kedaluwarsa Otomatis:**
   * Pesanan yang melewati `bayar_kedaluwarsa_pada` tanpa pembayaran ditandai `kedaluwarsa` / `Dibatalkan` melalui RPC `tandai_pesanan_kedaluwarsa` dan Cron harian `/api/cron/expire-orders` (`kedaluwarsa_pesanan_otomatis`) sehingga kuota harian kembali terbuka.

---

### 3. Arsitektur & Tech Stack Produksi

* **Hosting Platform:** Vercel (Region `sin1` Singapura, Serverless Route Handlers, Edge Middleware, Vercel Cron auto-expire).
* **Framework Full-Stack:** Next.js 15 (App Router), React 19, TypeScript 5, Tailwind CSS v4, Zod.
* **Cloud Database & Storage:** Supabase (PostgreSQL 15+ dengan 10 tabel inti, fungsi RPC `SECURITY DEFINER`, Row Level Security / RLS ketat `deny_all` pada data sensitif & pesanan, serta Supabase Storage untuk `bukti-bayar` privat, `menu-images`, `qris`, dan `admin-avatars`).
* **Autentikasi Admin/Owner:** `HttpOnly` Secure Cookie (`warteg_admin_session`, masa berlaku 8 jam) diverifikasi di server (`src/lib/auth.ts` + `src/middleware.ts`) terhadap tabel `admin_sessions` dan RPC `admin_cek_sesi`.
* **Concurrency Guard:** PostgreSQL RPC `buat_pesanan_katering` menggunakan `PERFORM 1 FROM kuota_harian WHERE tanggal = p_tanggal_ambil FOR UPDATE`.

---

### 4. Skema Basis Data (10 Tabel Inti PostgreSQL)

```text
[admin] (role: 'owner' | 'admin')
   ├── (1:N) ──> [admin_sessions]
   ├── (1:N) ──> [aktivitas_admin]
   ├── (1:N) ──> [verifikasi_log] <── (N:1) ── [pesanan] (1:N) ──> [detail_pesanan] (N:1) ──> [menu]
   └── (1:N) ──> [pesanan] (diverifikasi_oleh)                                                  │
                                                                                                └── (1:N) ──> [menu_harian]

[kuota_harian]       (PK: tanggal — target row-locking kuota 120 box/hari)
[konfigurasi_toko]   (PK: kunci — pengaturan QRIS merchant, NMID, instruksi, batas bayar)
```

Ringkasan 10 tabel pada `supabase/supabase_setup.sql`:
1. `admin` (`id`, `username`, `password_hash`, `nama`, `role`, `email`, `no_hp`, `jabatan`, `foto`, `terakhir_login`, `dibuat_pada`)
2. `admin_sessions` (`token`, `admin_id`, `kadaluwarsa_pada`, `dibuat_pada`)
3. `aktivitas_admin` (`id`, `admin_id`, `aksi`, `keterangan`, `dibuat_pada`)
4. `menu` (`id`, `nama`, `deskripsi`, `harga`, `kategori`, `foto`, `stok_default`, `aktif`, `dibuat_pada`)
5. `menu_harian` (`id`, `tanggal`, `menu_id`, `tersedia`, `stok`, `UNIQUE(tanggal, menu_id)`)
6. `pesanan` (`id`, `kode`, `nama_pelanggan`, `no_wa`, `tanggal_ambil`, `jam_ambil`, `catatan`, `total_box`, `total_harga`, `status`, `metode_bayar`, `status_bayar`, `diskon`, `nominal_bayar`, `bukti_bayar`, `bukti_bayar_pada`, `diverifikasi_oleh`, `diverifikasi_pada`, `alasan_tolak`, `qris_payload`, `bayar_kedaluwarsa_pada`, `dibayar_pada`, `diubah_pada`, `diserahkan_pada`, `token_nota`, `dibuat_pada`)
7. `detail_pesanan` (`id`, `pesanan_id`, `menu_id`, `nama_menu`, `unit`, `jumlah`, `harga_satuan`, `subtotal`)
8. `verifikasi_log` (`id`, `pesanan_id`, `admin_id`, `aksi`, `catatan`, `dibuat_pada`)
9. `kuota_harian` (`tanggal`, `terpakai`, `diperbarui_pada`)
10. `konfigurasi_toko` (`kunci`, `nilai`, `diperbarui_pada`)

---

### 5. Pemetaan Rute Aplikasi Web (Next.js App Router)

#### Halaman Pelanggan (`src/app/(customer)/`)
| Rute | Fungsi |
| :--- | :--- |
| `/` | Beranda katalog menu, pilih tanggal pengambilan (`H+1` s.d. `H+30`), live kuota 120 box, dan keranjang belanja. |
| `/checkout` | Ringkasan pesanan, kalkulasi otomatis diskon 5% (`>= 80 box`), formulir identitas & jadwal ambil. |
| `/pembayaran` | Detail tagihan bersih, QRIS statis Warteg Pak Sanam, unggah bukti transfer, dan tombol konfirmasi WA. |
| `/cek-status` | Pencarian status pembayaran & progres dapur berdasarkan nomor WhatsApp (+ kode opsional). |
| `/invoice` | Lembar invoice resmi siap cetak/simpan PDF (`window.print()`). |
| `/cara-pemesanan` | Panduan 7 langkah pemesanan katering mandiri. |

#### Halaman Pengelola (`src/app/admin/`)
| Rute | Hak Akses | Fungsi |
| :--- | :--- | :--- |
| `/admin/login` | Publik | Autentikasi staf admin/owner. |
| `/admin` | Admin & Owner | Dashboard operasional kuota harian & pesanan terbaru. |
| `/admin/verifikasi` | Admin & Owner | Antrean verifikasi bukti pembayaran QRIS (Setujui Lunas / Tolak). |
| `/admin/pemesan` | Admin & Owner | Daftar pemesan, pembaruan status dapur, dan notifikasi WA. |
| `/admin/rekap` | Admin & Owner | Kalender kuota bulanan dan rekap kebutuhan masak per menu. |
| `/admin/menu-harian` | Admin & Owner | Pengaturan ketersediaan, harga, dan stok menu per tanggal. |
| `/admin/tambah-menu` | Admin & Owner | Formulir penambahan menu baru & unggah foto. |
| `/admin/qris` | Khusus Owner | Pengaturan nama merchant, NMID, instruksi, batas bayar, & poster QRIS. |
| `/admin/akun` | Khusus Owner | Manajemen tambah/hapus akun staf Admin & Owner. |
| `/admin/profil` | Admin & Owner | Pengelolaan biodata, foto profil, dan ubah kata sandi. |

#### Route Handlers Backend (`src/app/api/`)
* **Pelanggan:** `GET /api/catalog`, `GET /api/config`, `POST /api/orders`, `GET /api/orders/[kode]`, `POST /api/orders/[kode]/proof`, `POST /api/orders/lookup`.
* **Admin/Owner:** `POST /api/admin/auth/login`, `POST /api/admin/auth/logout`, `GET /api/admin/auth/me`, `GET /api/admin/dashboard`, `GET /api/admin/orders`, `POST /api/admin/orders/[id]/verify`, `PATCH /api/admin/orders/[id]/status`, `GET /api/admin/recap`, `GET/POST/DELETE /api/admin/menu`, `PATCH /api/admin/menu/toggle`, `GET/POST /api/admin/qris`, `GET/POST/DELETE /api/admin/accounts`, `PATCH/POST /api/admin/profile`, `POST /api/admin/upload`.
* **Cron:** `GET /api/cron/expire-orders` (dilindungi `CRON_SECRET`).

---

### 6. Matriks Pengujian Black-Box

| Test ID | Modul / Fitur | Kondisi Masukan (Input) | Hasil yang Diharapkan | Status |
| :--- | :--- | :--- | :--- | :--- |
| **TC-01** | Validasi Min. Box | Input `jumlah_box = 9` | Ditolak: minimal pemesanan katering adalah 10 box. | Lolos (Vitest) |
| **TC-02** | Validasi Min. Box | Input `jumlah_box = 10` | Lolos validasi kuantitas minimum. | Lolos (Vitest) |
| **TC-03** | Validasi Tanggal | Input `tanggal_ambil = Hari Ini` | Ditolak: pemesanan wajib minimal H-1 (`H+1` s.d. `H+30`). | Lolos (Vitest) |
| **TC-04** | Validasi Kuota (Over) | Kuota terisi 115 box, pesanan baru 10 box. | Ditolak dengan informasi sisa kuota 5 box. | Lolos (Vitest) |
| **TC-05** | Validasi Kuota (Pas) | Kuota terisi 110 box, pesanan baru 10 box. | Diterima; kuota tanggal menjadi 120/120. | Lolos (Vitest) |
| **TC-06** | Diskon 80 Box (5%) | 80 box, subtotal Rp 1.840.000 | Diskon 5% = Rp 92.000; tagihan akhir = Rp 1.748.000. | Lolos (Vitest) |
| **TC-07** | Diskon 100 Box (5%) | 100 box, subtotal Rp 2.300.000 | Diskon 5% = Rp 115.000; tagihan akhir = Rp 2.185.000. | Lolos (Vitest) |
| **TC-08** | Non-Diskon (< 80 Box) | 79 box, subtotal Rp 1.817.000 | Diskon = Rp 0; tagihan akhir = Rp 1.817.000. | Lolos (Vitest) |
| **TC-09** | Validasi Nama | `nama_pelanggan = "Budi 123"` | Ditolak: nama tidak boleh mengandung angka. | Lolos (Vitest) |
| **TC-10** | Verifikasi Pembayaran | Admin menyetujui bukti transfer QRIS valid. | Status bayar menjadi `berhasil` (LUNAS), tercatat di `verifikasi_log`, dan invoice menampilkan status Lunas. | Siap uji live |
