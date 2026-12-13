# Sistem Informasi Pemesanan Katering Warteg Pak Sanam Berbasis Web

Proyek tugas akhir mata kuliah **Rekayasa Perangkat Lunak (RPL)** — **Kelompok 4** (Institut Teknologi dan Bisnis Ahmad Dahlan Jakarta) dengan tema **Bisnis & UMKM**. Sistem ini membantu pelanggan memesan pre-order katering nasi box untuk diambil mandiri (*self-pickup*) di **Warteg Pak Sanam**, serta membantu pengelola mengatur menu harian, kapasitas dapur 120 box/hari, verifikasi pembayaran QRIS, dan progres status pesanan.

Proyek menerapkan tahapan **Software Development Life Cycle (SDLC)** dengan model **Waterfall**: analisis kebutuhan, desain sistem (UML, ERD/CDM/PDM, antarmuka), implementasi, pengujian, dan evaluasi.

[Buka Aplikasi Web (Vercel)](https://project-rpl-warteg-catering.vercel.app/) · [Panduan Pemesanan](https://project-rpl-warteg-catering.vercel.app/cara-pemesanan) · [Panel Admin](https://project-rpl-warteg-catering.vercel.app/admin/login)

---

## Latar belakang dan tujuan

Pemesanan katering nasi box membutuhkan pencatatan menu, jumlah box, jadwal pengambilan, dan pembayaran yang saling terhubung. Pencatatan terpisah menyulitkan pengelola memantau kapasitas dapur harian dan progres verifikasi transfer.

Tujuan pengembangan:

- Menyediakan pemesanan katering melalui web tanpa registrasi atau login pelanggan (*guest checkout*).
- Membantu pengelola memantau kuota dapur (maksimum 120 box/tanggal) serta ketersediaan dan stok menu per tanggal.
- Menyediakan alur pembayaran QRIS statis, unggah bukti transfer, dan verifikasi pembayaran oleh admin.
- Menyediakan pengecekan status pesanan via nomor WhatsApp, invoice siap cetak, serta tautan konfirmasi WhatsApp otomatis.
- Mendokumentasikan desain sistem (UML, ERD/CDM/PDM), implementasi, dan pengujian sesuai ketentuan tugas akhir RPL.

---

## Profil mitra dan ruang lingkup

- **Nama Mitra:** Warteg Pak Sanam
- **Alamat Operasional:** Jalan BDN 1 Cilandak Barat, Jakarta Selatan
- **Kontak WhatsApp:** 0857-8342-3626 (`6285783423626`)
- **Ruang Lingkup:** Pemesanan pre-order katering nasi box berbasis web dengan pengambilan mandiri (*self-pickup*). Pengiriman kurir, perhitungan ongkos kirim, integrasi GPS/peta, dan modul kasir harian (*POS*) berada di luar ruang lingkup sistem.

### Aktor utama

| Aktor | Kegiatan utama |
| --- | --- |
| **Pelanggan** | Melihat katalog menu & sisa kuota harian, melakukan checkout tanpa akun, membayar via QRIS statis & mengunggah bukti transfer, memantau status pesanan, serta mencetak invoice. |
| **Admin** | Login & mengelola profil, mengatur menu & ketersediaan harian, memeriksa dan memverifikasi bukti pembayaran (terima/tolak), memperbarui status dapur (`Menunggu Konfirmasi` → `Sedang Dimasak` → `Siap Diambil` → `Selesai`), dan melihat kalender kuota serta rekap dapur. |
| **Owner** | Mewarisi seluruh hak akses Admin ditambah pengelolaan pengaturan QRIS statis/merchant dan manajemen akun staf admin. |

---

## Fitur sistem

### Sisi Pelanggan
- **Katalog Menu & Cek Kuota (`/`):** Pemilihan tanggal pengambilan (`H+1` s.d. `H+30`), indikator sisa kuota dari 120 box/hari, filter kategori, dan keranjang belanja persisten.
- **Checkout (`/` → `/checkout`):** Validasi nama (bebas angka), nomor WhatsApp (10–15 digit), tanggal, jam ambil (`09.00–19.00 WIB`), minimum 10 box utama, serta perhitungan otomatis voucher diskon 5% untuk pesanan mulai 80 box.
- **Pembayaran QRIS (`/pembayaran`):** Menampilkan kode pesanan (`WRT-YYYYMMDD-XXX`), nominal bersih, batas waktu bayar, gambar QRIS statis Warteg Pak Sanam, unggah bukti transfer ke Supabase Storage privat, dan tombol konfirmasi WhatsApp.
- **Cek Status (`/cek-status`):** Pencarian daftar pesanan cukup menggunakan nomor WhatsApp (+ kode pesanan opsional) untuk memantau status bayar, alasan penolakan (bila ditolak), dan progres dapur.
- **Invoice (`/invoice`):** Lembar rincian pesanan siap cetak/simpan PDF (`window.print()`); nota fisik asli diserahkan saat pengambilan di warteg.
- **Cara Pemesanan (`/cara-pemesanan`):** Panduan 7 langkah pemesanan katering.

### Sisi Pengelola (Admin & Owner)
- **Autentikasi (`/admin/login`):** Login staf dengan verifikasi bcrypt (`pgcrypto`) di database dan sesi `HttpOnly` secure cookie (`warteg_admin_session`) yang dilindungi `src/middleware.ts`.
- **Dashboard Operasional (`/admin`):** Ringkasan kuota harian 120 box, jumlah pesanan menunggu verifikasi, total menu tersedia, dan daftar pesanan terbaru.
- **Verifikasi Pembayaran (`/admin/verifikasi`):** Pratinjau bukti transfer asli melalui Signed URL Supabase Storage dengan aksi **Setujui Lunas** atau **Tolak Bukti** (wajib alasan) serta pencatatan otomatis ke `verifikasi_log`.
- **Daftar Pemesan (`/admin/pemesan`):** Pencarian/filter pesanan, pembaruan status produksi dapur hingga `Selesai`, dan tombol kirim notifikasi WhatsApp otomatis ke pelanggan.
- **Kalender Kuota & Rekap Dapur (`/admin/rekap`):** Kalender beban produksi bulanan dan rekap kebutuhan masak per menu per tanggal.
- **Menu Harian & Tambah Menu (`/admin/menu-harian`, `/admin/tambah-menu`):** Penjadwalan ketersediaan, pengaturan harga/stok harian, dan penambahan menu beserta unggah foto.
- **Pengaturan QRIS & Kelola Akun (`/admin/qris`, `/admin/akun` — khusus Owner):** Pengelolaan nama merchant, NMID, instruksi pembayaran, batas bayar, unggah poster QRIS, dan pembuatan/penghapusan akun staf.
- **Profil Saya (`/admin/profil`):** Pembaruan biodata, foto profil, dan kata sandi staf.

---

## Aturan bisnis utama

| Aturan | Ketentuan |
| --- | --- |
| Akun pelanggan | Pemesanan tanpa registrasi atau login (*guest checkout*). |
| Validasi nama | Minimal 2 karakter dan tidak boleh mengandung angka. |
| Minimum pesanan | 10 box utama (`paket a/b/c` atau `nasi`) per transaksi. |
| Kapasitas katering | Maksimum 120 box per tanggal pengambilan dengan *row-locking* (`FOR UPDATE`) pada tabel `kuota_harian`. |
| Jadwal pengambilan | Mulai besok (`H+1`) sampai 30 hari ke depan (`H+30`), pukul `09.00–19.00 WIB` (`Asia/Jakarta`). |
| Pengambilan | Pengambilan mandiri (*self-pickup*) langsung di Warteg Pak Sanam beserta penyerahan nota fisik. |
| Pembayaran utama | QRIS statis; nominal dimasukkan pelanggan sesuai tagihan bersih, lalu bukti transfer diunggah dan diverifikasi admin. |
| Voucher diskon | Potongan otomatis **5%** dari subtotal untuk pesanan minimal **80 box utama** dalam satu transaksi. |
| Kedaluwarsa otomatis | Vercel Cron (`/api/cron/expire-orders`) membatalkan pesanan yang melewati batas waktu bayar dan membebaskan kuota 120 box. |

---

## Teknologi dan struktur repositori

- **Frontend & Full-Stack Framework:** Next.js 15 (App Router), React 19, TypeScript 5, Tailwind CSS v4, Zod.
- **Backend & Keamanan:** Next.js Route Handlers (`/api/*`), Middleware proteksi rute `/admin/*` berbasis `HttpOnly` cookie, Vercel Cron (`sin1`).
- **Database & Storage:** Supabase PostgreSQL (10 tabel inti, Row Level Security ketat, fungsi RPC `SECURITY DEFINER` dengan penguncian baris `kuota_harian`) dan Supabase Storage (`bukti-bayar` privat, `menu-images`, `qris`, `admin-avatars`).
- **Pengujian Otomatis:** Vitest (`tests/business-rules.test.ts`).

```text
.
├── next.config.ts                       # Konfigurasi Next.js, security headers, & redirects
├── vercel.json                          # Konfigurasi Vercel (region sin1 & cron auto-expire)
├── .env.example                         # Template environment variables (Supabase & Cron Secret)
├── public/uploads/                      # Aset gambar bawaan menu, QRIS Warteg Pak Sanam, & avatar
├── supabase/
│   ├── supabase_setup.sql               # Skema 10 tabel PostgreSQL, RPC transaksi, & seed awal
│   └── migrations/
│       └── 20261209_vercel_hardening.sql  # RLS ketat pesanan, Storage buckets, & bulk auto-expire
├── src/
│   ├── middleware.ts                    # Proteksi rute /admin/* berbasis HttpOnly cookie
│   ├── lib/                             # Aturan bisnis, format, WhatsApp, auth, media, & Supabase server
│   ├── context/                         # CartContext (persistensi keranjang & tanggal pengambilan)
│   ├── components/                      # Komponen UI Pelanggan & AdminShell
│   └── app/
│       ├── (customer)/                  # /, /checkout, /pembayaran, /cek-status, /invoice, /cara-pemesanan
│       ├── admin/                       # /admin/login dan dashboard /admin/*
│       └── api/                         # Route Handlers Pelanggan, Admin/Owner, Upload, & Cron
├── tests/
│   └── business-rules.test.ts           # Pengujian otomatis Vitest (TC-01 s/d TC-09 & keamanan media/WA)
├── docs/
│   ├── diagrams/                        # Sumber & gambar UML (Use Case, Class, Sequence, Activity) & ERD/CDM/PDM
│   ├── designs/                         # Mockup desain UI
│   └── audits/                          # Catatan audit teknis prototipe sebelumnya
└── context.md                           # Dokumen baseline arsitektur, aturan bisnis, & matriks pengujian
```

> Catatan arsip: Eksperimen di luar ruang lingkup pengumpulan (prototipe PHP lokal, aplikasi Android uji coba, dan modul Fast POS) diarsipkan terpisah pada branch Git `archive/android-pos-php`.

---

## Menjalankan aplikasi

1. Salin `.env.example` menjadi `.env.local`, lalu isi `NEXT_PUBLIC_SUPABASE_URL`, `NEXT_PUBLIC_SUPABASE_ANON_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, dan `CRON_SECRET`.
2. Di **Supabase SQL Editor**, jalankan `supabase/supabase_setup.sql`, dilanjutkan `supabase/migrations/20261209_vercel_hardening.sql`.
3. Instal dependensi dan jalankan server pengembangan:
   ```bash
   npm install
   npm run dev
   ```
4. Buka `http://localhost:3000` (panel pengelola di `http://localhost:3000/admin/login`).
5. Jalankan pengujian otomatis, pemeriksaan tipe, dan build produksi:
   ```bash
   npm test
   npm run typecheck
   npm run build
   ```
6. **Deploy ke Vercel:** Hubungkan repositori di dashboard Vercel (Framework Preset: **Next.js**, Root Directory: `.`), isi Environment Variables dari `.env.example`, lalu deploy. Vercel otomatis mengaktifkan region `sin1` (Singapura) dan jadwal Cron `/api/cron/expire-orders`.

---

## Pengujian sistem

Pengujian dilakukan menggunakan metode **Black-Box Testing** dan pengujian unit otomatis berbasis **Vitest** pada [tests/business-rules.test.ts](tests/business-rules.test.ts):

| Test ID | Area Pengujian | Metode | Status |
| --- | --- | --- | --- |
| **TC-01 – TC-02** | Validasi batas minimum pesanan (9 box ditolak, 10 box diterima) | Vitest otomatis (`business-rules.test.ts`) | Lulus |
| **TC-03** | Validasi rentang tanggal pengambilan `H+1` s.d. `H+30` (`Asia/Jakarta`) & jam `09.00–19.00 WIB` | Vitest otomatis (`business-rules.test.ts`) | Lulus |
| **TC-04 – TC-05** | Validasi kapasitas dapur 120 box/hari (over-quota ditolak, pas 120 diterima) | Vitest otomatis (`business-rules.test.ts`) | Lulus |
| **TC-06 – TC-08** | Skema voucher diskon 5% (`>= 80 box` mendapat potongan 5%, `< 80 box` diskon Rp 0) | Vitest otomatis (`business-rules.test.ts`) | Lulus |
| **TC-09** | Validasi nama pemesan (menolak input mengandung angka) & normalisasi WhatsApp | Vitest otomatis (`business-rules.test.ts`) | Lulus |
| **TC-10** | Verifikasi bukti pembayaran QRIS oleh Admin, perubahan status Lunas, & cetak invoice | Pengujian fungsional end-to-end | Perlu bukti screenshot terbaru |

---

## Dokumentasi tugas akhir RPL

### Status kelengkapan di repositori

| Komponen | Status |
| --- | --- |
| Kode aplikasi Web & skema database (Next.js + Supabase) | Tersedia dan terverifikasi (`npm test`, `typecheck`, `build`). |
| Catatan kebutuhan dan arsitektur | Tersedia di [context.md](context.md). |
| Diagram UML (Use Case, Class, Sequence, Activity) & ERD/CDM/PDM | Tersedia di [docs/diagrams](docs/diagrams/). |
| Prototipe & referensi desain antarmuka | Tersedia di [docs/designs](docs/designs/). |
| Pengujian otomatis aturan bisnis (Vitest) | Tersedia di [tests/business-rules.test.ts](tests/business-rules.test.ts). |
| Laporan akhir PDF Bab I–VI | Disiapkan terpisah untuk pengumpulan UAS. |
| Video demo 3–5 menit / user manual | Panduan pelanggan tersedia di `/cara-pemesanan`; video demo disiapkan untuk UAS. |
| Pembagian peran anggota kelompok | NIM sudah terisi; kolom peran siap dilengkapi kelompok. |

### Tahapan presentasi dan pengumpulan

| Pertemuan | Materi |
| --- | --- |
| 5 | Analisis kebutuhan & SDLC, deskripsi sistem, kebutuhan fungsional/nonfungsional, aktor, dan ruang lingkup. |
| 11 | UML (Use Case, Class, Sequence, Activity), ERD/CDM/PDM, dan desain antarmuka. |
| 13–15 | Demo sistem web berjalan dan hasil pengujian black-box. |
| 16 / UAS | Laporan akhir PDF Bab I–VI, video demo/user manual, dokumentasi pengujian, dan bukti revisi. |

---

## Tim pengembang — Kelompok 4

| No | Nama | NIM | Peran utama dan tugas |
| --- | --- | --- | --- |
| 1 | Alif Arya | 2457201041 | *(Isi peran kelompok, mis. System Analyst / UI-UX Designer / Programmer / Tester & Documentator)* |
| 2 | Muhammad Arman Kurniawan | 2457201007 | *(Isi peran kelompok)* |
| 3 | Rifa Zam Zami | 2457201014 | *(Isi peran kelompok)* |
| 4 | Rizka Nanda Suncaesaria | 2457201011 | *(Isi peran kelompok)* |
| 5 | Navitasari | 2457201018 | *(Isi peran kelompok)* |
