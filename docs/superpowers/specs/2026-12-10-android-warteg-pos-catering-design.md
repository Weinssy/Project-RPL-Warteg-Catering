# Dokumen Desain: Aplikasi Native Android Warteg Pak Sanam (Pre-Order Katering & Fast POS)

**Tanggal:** 10 Desember 2026  
**Repositori Target:** `Project-RPL-Warteg-Catering`  
- **Status:** Draft Final — Siap Disetujui Pengguna (Telah Direview Builder)

---

## 1. Tujuan & Latar Belakang (*Intent & Why*)

Proyek **Warteg Pak Sanam** saat ini memiliki aplikasi web berbasis **Next.js 15 (App Router) + React 19 + Tailwind CSS v4 + Supabase** yang berjalan di Vercel (`https://project-rpl-warteg-catering.vercel.app`) untuk alur pre-order katering dan panel admin. Namun, terdapat dua kebutuhan utama yang belum terpenuhi:

1. **Aplikasi Native Android Terpadu:** Pelanggan dan pengelola (Admin/Owner) membutuhkan aplikasi Native Android agar pemesanan katering, pengunggahan bukti bayar QRIS dari kamera/galeri, penyimpanan kode QRIS ke galeri, cetak/simpan invoice PDF, serta pengelolaan pesanan oleh admin dapat dilakukan langsung dengan pengalaman mobile native yang responsif.
2. **Modul Kasir Harian (*Fast POS*) Terisolasi:** Sesuai spesifikasi proyek pada `context.md`, sistem harus mencakup **Point of Sale (POS)** harian (*dine-in* dan *bungkus*) yang berdiri terpisah dan **tidak memotong kuota katering 120 box/hari**. Modul dan skema database POS ini belum tersedia di backend maupun web saat ini, sehingga perlu ditambahkan pada backend Next.js + Supabase sekaligus dibangun antarmukanya di Android.

---

## 2. Tujuan, Non-Tujuan, dan Anti-Tujuan (*Goals, Non-Goals, Anti-Goals*)

### Goals
- Membangun **1 aplikasi Native Android** (`android-app/` di dalam repositori `Project-RPL-Warteg-Catering`) menggunakan **Kotlin + Jetpack Compose (Material 3)** dengan sistem desain Warteg Pak Sanam (`#FAF7F2`, `#EFE7DC`, `#231815`, `#9E3700`).
- Beranda aplikasi langsung masuk ke **mode Pelanggan** (tanpa login), sedangkan pintu masuk **Login Admin/Owner** disembunyikan dari navigasi pelanggan (diakses melalui tekan-tahan logo/judul header atau ketuk 5x info versi di halaman Panduan).
- Mengimplementasikan alur lengkap **Pelanggan Katering**, **Admin/Owner**, dan modul baru **Kasir Harian (Fast POS)** dalam satu APK.
- Menghubungkan Android secara aman ke **Next.js REST API (`/api/*`)** dengan menambahkan dukungan `Authorization: Bearer <token>` di server serta endpoint `/api/admin/pos/*`.
- Menyediakan migrasi SQL Supabase baru (`supabase/migrations/20261210_fast_pos.sql`) untuk tabel dan RPC transaksi Fast POS yang terisolasi dari kuota katering.
- Menghasilkan output struk POS & invoice katering di layar, **cetak/simpan PDF** via Android `PrintManager`, dan tautan **bagikan/konfirmasi ke WhatsApp**.
- Menyediakan konfigurasi Base URL server (default ke produksi Vercel, dengan opsi ubah ke `http://10.0.2.2:3000` atau IP LAN untuk uji lokal) serta menghasilkan **Debug APK** siap instal.

### Non-Goals
- Tidak mengubah alur transaksi halaman web Pelanggan dan Admin yang sudah berjalan di Vercel (penyesuaian kecil hanya dilakukan di endpoint bersama `/api/orders` dan helper harga untuk menyamakan perhitungan `box utama` dengan RPC database).
- Tidak membangun integrasi **Printer Thermal Bluetooth (ESC/POS)** atau perangkat keras kasir khusus.
- Tidak menyediakan fitur kurir, GPS/peta ongkos kirim, atau alamat pengantaran (sistem tetap *self-pickup*).
- Tidak menambahkan registrasi/login akun untuk pelanggan (tetap *guest checkout*).
- Tidak mengintegrasikan *payment gateway* otomatis (pembayaran tetap QRIS statis + verifikasi bukti manual untuk katering, serta Tunai/QRIS konfirmasi kasir untuk Fast POS).

### Anti-Goals (Kondisi Gagal)
- Transaksi Fast POS **dilarang keras** mengurangi sisa kuota katering 120 box/hari atau menyentuh tabel `pesanan`/`kuota_harian`.
- APK **tidak boleh** menyimpan `SUPABASE_SERVICE_ROLE_KEY` atau melakukan akses tulis langsung ke tabel sensitif di Supabase.
- Halaman pelanggan **tidak boleh** menampilkan tombol atau tab Login Admin secara terbuka.
- Admin **tidak boleh** menyetujui pembayaran pesanan katering yang `bukti_bayar_url`-nya kosong (`null`) atau menampilkan gambar contoh pengganti.
- Perhitungan harga, diskon 5%, minimal 10 box, H-1 s/d H+30, jam 09.00–19.00 WIB, dan total POS **tidak boleh** hanya mengandalkan validasi sisi Android—semua transaksi wajib tetap divalidasi ulang oleh server dan RPC PostgreSQL.

---

## 3. Batasan Lingkungan & Ketergantungan (*Constraints*)

- **Lingkungan Build Lokal:** JDK `21.0.8`, Android SDK terpasang (`android-34` s/d `android-37.0`, `build-tools` `34.0.0`–`36.0.0`), dan cache distribusi Gradle tersedia lokal; belum ada AVD emulator maupun perangkat ADB aktif saat ini.
- **Konfigurasi SDK Android:** `minSdk = 26` (Android 8.0), `compileSdk = 35`, `targetSdk = 35` (disesuaikan dengan SDK 35 yang tersedia lokal).
- **RLS Database Ketat:** Migrasi `supabase/migrations/20261209_vercel_hardening.sql` menutup akses baca publik pada `pesanan` dan `detail_pesanan` (`deny_all`), dan bucket `bukti-bayar` bersifat privat. Karena itu, Android wajib mengakses data melalui Next.js API (`/api/*`).
- **Ketergantungan Deployment:**
  - Tabel & RPC Fast POS pada `supabase/migrations/20261210_fast_pos.sql` perlu dijalankan di **Supabase SQL Editor** agar fitur POS aktif pada database cloud.
  - Perubahan API Next.js (`/api/admin/auth/*`, `src/lib/auth.ts`, `/api/admin/pos/*`) perlu di-deploy ke **Vercel** (`wein6/project-rpl-warteg-catering`) agar APK dengan URL default produksi bisa langsung memakai fitur Bearer auth dan Fast POS (atau diuji sementara terhadap `http://10.0.2.2:3000` secara lokal).

---

## 4. Pendekatan yang Dipertimbangkan & Dipilih (*Approaches*)

| Pendekatan | Ringkasan Teknis | Trade-Off | Status |
| :--- | :--- | :--- | :--- |
| **1. Clean MVVM Modular Single-Module `:app` (Tanpa Hilt/Room)** | Satu modul `:app` terstruktur `core/*` + `feature/*`, DI manual lewat `AppContainer`, Retrofit 2 + OkHttp + Kotlinx Serialization, Coil, DataStore Preferences, Android `PrintManager`. | Build Gradle cepat dan stabil di JDK 21 + SDK 35; struktur bersih tanpa kompleksitas KSP/Hilt/Room sinkronisasi offline (karena kuota 120 box tetap harus real-time dari server). | **Dipilih (Recommended)** |
| **2. Clean MVVM + Hilt DI (KSP) + Room Database** | Sama seperti Pendekatan 1 ditambah Hilt codegen & cache SQLite Room penuh. | Caching offline lebih kaya, namun menambah risiko ketidakcocokan versi Kotlin/KSP/Hilt dan overhead sinkronisasi stok/kuota yang tetap wajib authoritative di server. | Ditolak |
| **3. Hybrid WebView + Fast POS Native** | Katering & admin membungkus web Next.js di dalam `WebView`; hanya Fast POS yang Compose native. | Paling cepat untuk bagian katering, tetapi pengalaman pelanggan tidak benar-benar Native Android. | Ditolak |

---

## 5. Spesifikasi Backend & Database (Next.js + Supabase)

### 5.1 Dukungan Bearer Token untuk Android (`src/lib/auth.ts`, `login`, `logout`)
Untuk menjaga keamanan sesi browser web tetap berbasis `HttpOnly` cookie sementara Android menggunakan header `Authorization: Bearer <token>`:

1. **`src/lib/auth.ts` — `getAdminTokenFromCookie()` (dipertahankan namanya atau dibungkus oleh `getAdminTokenFromRequest()`):**
   - Membaca `headers()` dari `next/headers`. Jika terdapat header `Authorization: Bearer <token>` yang tidak kosong, gunakan token tersebut.
   - Jika tidak ada header `Authorization`, fallback membaca cookie `warteg_admin_session`.
2. **`POST /api/admin/auth/login` (`src/app/api/admin/auth/login/route.ts`):**
   - Tetap memanggil `await setAdminSessionCookie(res.token)` untuk klien web.
   - Jika request menyertakan header `X-Client-Platform: android`, sertakan `token: res.token` dalam JSON response `{ ok: true, token: res.token, admin: { ... } }` sehingga klien web browser tetap tidak pernah menerima raw token di JSON body.
3. **`POST /api/admin/auth/logout` (`src/app/api/admin/auth/logout/route.ts`):**
   - Membaca token melalui helper bersama (Bearer header atau cookie) agar token sesi Android juga dicabut di tabel `admin_sessions` melalui RPC `logout_admin_session`.

### 5.2 Skema & Migrasi Fast POS (`supabase/migrations/20261210_fast_pos.sql`)

```sql
CREATE TABLE IF NOT EXISTS public.transaksi_pos (
    id BIGSERIAL PRIMARY KEY,
    kode_struk TEXT NOT NULL UNIQUE,
    admin_id BIGINT NOT NULL REFERENCES public.admin(id),
    tipe_pesanan TEXT NOT NULL CHECK (tipe_pesanan IN ('dine_in', 'bungkus')),
    metode_bayar TEXT NOT NULL CHECK (metode_bayar IN ('tunai', 'qris')),
    total_item INTEGER NOT NULL CHECK (total_item > 0),
    total_harga INTEGER NOT NULL CHECK (total_harga > 0),
    uang_diterima INTEGER NOT NULL CHECK (uang_diterima >= 0),
    kembalian INTEGER NOT NULL CHECK (kembalian >= 0),
    catatan TEXT,
    dibuat_pada TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.detail_transaksi_pos (
    id BIGSERIAL PRIMARY KEY,
    transaksi_id BIGINT NOT NULL REFERENCES public.transaksi_pos(id) ON DELETE CASCADE,
    menu_id BIGINT NOT NULL REFERENCES public.menu(id),
    nama_menu TEXT NOT NULL,
    unit TEXT NOT NULL DEFAULT 'porsi',
    harga_satuan INTEGER NOT NULL CHECK (harga_satuan > 0),
    jumlah INTEGER NOT NULL CHECK (jumlah > 0),
    subtotal INTEGER NOT NULL CHECK (subtotal > 0)
);
```

- **RLS & Hak Akses:** Kedua tabel mengaktifkan RLS dengan kebijakan `deny_all` untuk `anon` dan `authenticated` (hanya diakses melalui `service_role` di Next.js API dan RPC `SECURITY DEFINER`), konsisten dengan `20261209_vercel_hardening.sql`.
- **RPC Atomik `public.buat_transaksi_pos(p_token TEXT, p_tipe_pesanan TEXT, p_metode_bayar TEXT, p_uang_diterima INTEGER, p_catatan TEXT, p_items JSONB)`:**
  - Memverifikasi sesi admin/owner via `_verify_admin_session(p_token, FALSE)`.
  - Mengagregasi `p_items` per `menu_id`. Memastikan setiap menu eksis di `menu` (`aktif = TRUE`) dan tidak ditandai tidak tersedia (`tersedia = FALSE`) pada tanggal **hari ini (`(NOW() AT TIME ZONE 'Asia/Jakarta')::date`)** di `menu_harian`.
  - Menghitung `total_item` dan `total_harga` secara authoritative dari `menu.harga` di database (tidak memakai harga dari request client).
  - Validasi pembayaran:
    - Jika `p_metode_bayar = 'tunai'`: wajib `p_uang_diterima >= total_harga`; `kembalian = p_uang_diterima - total_harga`.
    - Jika `p_metode_bayar = 'qris'`: `uang_diterima = total_harga`, `kembalian = 0`.
  - Membuat `kode_struk` unik berformat `POS-YYYYMMDD-XXX` (tanggal `Asia/Jakarta`).
  - Menyimpan ke `transaksi_pos` & `detail_transaksi_pos`, mencatat ke `aktivitas_admin` (`aksi = 'transaksi_pos'`), dan mengembalikan objek struk lengkap.
  - **Isolasi mutlak:** Sama sekali tidak membaca atau mengubah `pesanan`, `detail_pesanan`, maupun `kuota_harian`.

### 5.3 Aturan Konsistensi Perhitungan Box Utama (`box` vs `porsi`)
Sesuai aturan RPC `buat_pesanan_katering` (`supabase/supabase_setup.sql`) dan keputusan desain:
- **Box Utama (`unit = "box"`, kategori `paket a`, `paket b`, `paket c`, `paket*`, `nasi`):** satu-satunya yang dihitung ke batas minimal **10 box**, kuota harian **120 box**, dan ambang **Voucher Diskon 5% (>= 80 box)**.
- **Tambahan Lauk & Sayur (`unit = "porsi"`, kategori `lauk`, `sayur`):** ikut masuk perhitungan `subtotal` dan ikut mendapat potongan 5% apabila `totalBox >= 80`, namun **tidak** memakan kuota box dapur maupun menghalangi keranjang saat box utama sudah 120.
- **Penyesuaian Server & Test:** `POST /api/orders` (`src/app/api/orders/route.ts`) diselaraskan agar tidak menganggap porsi `lauk`/`sayur` sebagai `totalBox` pada pra-validasi (menghitung dari master menu kategori box atau mendelegasikan ke `buat_pesanan_katering`), dan `calculateOrderPricing` pada `src/lib/business-rules.ts` mendukung parameter opsional `kategori`/`unit` (default `"box"` bila tidak diisi sehingga unit test `tests/business-rules.test.ts` tetap lulus). Android (`BusinessRules.kt`) menerapkan logika identik.

### 5.4 Endpoint API Fast POS Baru di Next.js

1. **`GET /api/admin/pos/catalog`** (Admin/Owner):
   - Mengambil `fetchCatalogAndQuota(supabase, getJakartaTodayISO(), false)` agar hanya menu aktif (`menu.aktif = true`) yang tampil (menu hasil soft-delete `admin_hapus_menu` tidak mengotori grid POS), namun menu aktif dengan `tersedia_hari_ini == false` tetap dikembalikan untuk ditampilkan sebagai kartu abu-abu nonaktif berlabel **"Habis"** (*Keputusan implementasi*).
   - Fast POS **mengabaikan** `sisa_stok_hari_ini` milik pre-order katering hari ini dan hanya memeriksa `aktif` + `tersedia_hari_ini` pada tanggal hari ini, sehingga stok katering dan transaksi walk-in POS benar-benar terisolasi (*Keputusan implementasi*).
   - Mengembalikan juga `config` (QRIS statis merchant) agar kasir bisa langsung menampilkan QRIS saat pelanggan di warung memilih bayar QRIS.
2. **`GET /api/admin/pos/transactions?tanggal=YYYY-MM-DD`** (Admin/Owner):
   - Default `tanggal = getJakartaTodayISO()`. Memfilter `dibuat_pada` dalam rentang `00:00:00+07:00` s/d `23:59:59.999+07:00` untuk tanggal tersebut di zona `Asia/Jakarta`.
   - Mengembalikan daftar transaksi POS terhidrasi beserta item detailnya serta ringkasan: `jumlah_transaksi`, `total_item`, `omzet_tunai`, `omzet_qris`, `total_omzet`.
3. **`POST /api/admin/pos/transactions`** (Admin/Owner):
   - Validasi input Zod (`tipe_pesanan`: `'dine_in' | 'bungkus'`, `metode_bayar`: `'tunai' | 'qris'`, `uang_diterima`: int >= 0, `catatan` maks 300 karakter, `items`: array `{ menu_id, jumlah }`).
   - Memanggil RPC `buat_transaksi_pos` dan mengembalikan status `201` beserta detail struk POS lengkap.
4. **Toggle Cepat Menu "Habis" dari Layar POS:**
   - Menggunakan endpoint `PATCH /api/admin/menu/toggle` yang sudah ada dengan `tanggal = getJakartaTodayISO()` dan `tersedia = true/false`. Karena katering hanya mengizinkan `H+1 s/d H+30`, menandai menu habis untuk **hari ini** di POS tidak mengganggu jadwal katering besok dan seterusnya.
5. **Pemisahan Rekap Omzet POS & Katering:**
   - `GET /api/admin/recap` tetap mempertahankan field respons yang ada untuk kompatibilitas web, dan menambahkan objek opsional `pos_summary` (`jumlah_transaksi`, `total_item`, `omzet_tunai`, `omzet_qris`, `total_omzet`) untuk tanggal terpilih (atau layar Rekap Android memanggil `/api/admin/recap` + `/api/admin/pos/transactions`).

---

## 6. Arsitektur Aplikasi Native Android (`android-app/`)

### 6.1 Identitas Proyek & Struktur Modul
- **Lokasi:** `Project-RPL-Warteg-Catering/android-app/`
- **Application ID:** `com.wartegpaksanam.app`
- **Konfigurasi SDK:** `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, Java 17/21 target bytecode, Kotlin + Compose BOM + Material 3.
- **Konfigurasi Server:**
  - `BuildConfig.DEFAULT_BASE_URL = "https://project-rpl-warteg-catering.vercel.app"`
  - `network_security_config.xml`: varian `release` hanya mengizinkan HTTPS; varian `debug` (`src/debug/res/xml/network_security_config.xml`) mengizinkan cleartext HTTP agar pengujian terhadap emulator (`10.0.2.2:3000`) maupun IP LAN lokal di jaringan Wi-Fi berjalan tanpa kendala.
  - Base URL aktif disimpan di **DataStore** dan dapat diubah dari layar **Pengaturan Server** (dapat diakses dari layar Login Admin agar mudah beralih antara Vercel produksi dan `http://10.0.2.2:3000`).

### 6.2 Struktur Paket
```text
android-app/app/src/main/java/com/wartegpaksanam/app/
├── WartegApplication.kt              # Inisialisasi AppContainer (manual DI)
├── MainActivity.kt                   # Single-activity host + Compose NavHost
├── di/AppContainer.kt                # Retrofit, OkHttp, Json, DataStore, Repositories
├── core/
│   ├── designsystem/                 # Theme.kt, Color.kt, Type.kt, Components (WartegButton, WartegCard, StatusBadge, DashedDivider, QuantityStepper)
│   ├── network/                      # WartegApiService.kt, AuthInterceptor.kt, DynamicBaseUrlInterceptor.kt, ApiResult.kt
│   ├── datastore/                    # UserPreferencesDataStore.kt (cart draft, saved WA/codes, admin token, baseUrl)
│   ├── util/                         # BusinessRules.kt, Formatters.kt, WhatsAppHelper.kt, MediaHelper.kt
│   └── print/                        # ReceiptPdfPrinter.kt (PrintManager HTML-to-PDF untuk Struk POS & Invoice)
├── data/
│   ├── model/                        # DTO Kotlinx Serialization (Catalog, Order, Admin, Pos, Config)
│   └── repository/                   # CustomerRepository.kt, AdminRepository.kt, PosRepository.kt
└── feature/
    ├── customer/                     # KatalogScreen, CheckoutScreen, PembayaranScreen, InvoiceScreen, CekStatusScreen, PanduanScreen
    ├── admin/                        # AdminLoginScreen, DashboardScreen, VerifikasiScreen, PemesanScreen, RekapScreen, MenuHarianScreen, TambahMenuScreen, QrisSettingsScreen, AkunScreen, ProfilScreen
    └── pos/                          # FastPosScreen, PosStrukDialog, PosHistorySheet
```

### 6.3 Sistem Desain & Identitas Visual
Menyelaraskan tampilan mobile dengan `src/app/globals.css` dan `docs/designs/mobile-redesign.png`:
- **Palet Warna:**
  - `CreamBackground = #FAF7F2`, `SandSurface = #EFE7DC`, `PaperCard = #FFFFFF`
  - `EspressoInk = #231815`, `InkSoft = #5C4A41`, `RuleBorder = #E3D6C8`, `EdgeMuted = #8C7A6B`
  - `TerracottaAccent = #9E3700`, `TerracottaPressed = #7F2B00`
  - Status semantik: `OkGreen = #14633D` / `#E6F4EA`, `WarnAmber = #7A3B00` / `#FDF0D5`, `BadRed = #A4161A` / `#FDE7E5`
- **Bentuk & Tipografi:** sudut kontrol `6.dp`, kartu `10.dp` dengan border `1.dp` (`RuleBorder`) tanpa gaya kapsul berlebihan; font **Plus Jakarta Sans** (bundled di `res/font/` atau fallback sans-serif bersih); motif garis putus-putus (`DashedDivider`) untuk nota & rincian biaya; target sentuh tombol minimal `48.dp`.
- **Resolusi URL Gambar:** Jika `foto_url` atau `qris_gambar_url` dari API diawali `"/"` (misal `/uploads/menu/ayam_goreng.jpg`), helper media otomatis menggabungkannya dengan `baseUrl` aktif sebelum dimuat oleh Coil; URL `https://...` (Supabase Storage) dimuat langsung.

### 6.4 Peta Layar & Alur Pelanggan (Guest Mode — Tanpa Login)
Navigasi bawah utama (`BottomNavigationBar`) pelanggan berisi 3 tab: **Katalog**, **Cek Status**, dan **Panduan**.
- **Pintu Masuk Admin Tersembunyi:**
  - Tekan-tahan (`combinedClickable(onLongClick = ...)`) pada logo/judul **"WARTEG PAK SANAM"** di TopAppBar beranda pelanggan, ATAU ketuk 5 kali pada label versi di layar **Panduan** → membuka `AdminLoginScreen` (atau langsung ke `AdminDashboard` jika token sesi masih valid).

1. **`KatalogScreen` (Beranda Pelanggan):**
   - Header tanggal pengambilan (default besok / H+1, pemilih tanggal dibatasi H+1 s/d H+30 `Asia/Jakarta`) + indikator progres **Sisa Kuota Harian** (`120 - terpakai` box untuk tanggal pilihan).
   - Banner info aturan utama: *Ambil Mandiri di Jl. BDN 1 Cilandak Barat (09.00–19.00 WIB)*, *Min. 10 Box*, dan **Promo Voucher Diskon 5% otomatis untuk >= 80 Box**.
   - Chip filter kategori (`Semua`, `Paket Box`, `Nasi`, `Lauk`, `Sayur & Minuman`) + pencarian cepat menu.
   - Kartu menu menampilkan foto, nama, deskripsi, harga/satuan (`box` atau `porsi`), sisa stok tanggal terpilih, serta stepper `[-]` / angka / `[+]` dengan batas stok (dan batas sisa kuota 120 khusus untuk item `box` utama).
   - Bar bawah melayang (*sticky summary bar*): jumlah **box utama** terpilih + info item tambahan (`porsi`), indikator progres menuju min. 10 box atau voucher diskon 5% (>= 80 box utama), estimasi subtotal/diskon (dihitung dari subtotal seluruh item ketika box utama >= 80), dan tombol **Lanjut Checkout**.
   - Draf keranjang & tanggal pilihan disimpan otomatis di **DataStore**.
2. **`CheckoutScreen`:**
   - Ringkasan item keranjang, hitungan terpisah **Total Box Utama** vs **Tambahan (Porsi)**, rincian Subtotal, potongan Diskon 5% (jika **box utama >= 80 box**), dan Total Tagihan Bersih.
   - Form input tervalidasi client + server:
     - `Nama Pemesan` (min. 2 huruf, **ditolak jika mengandung angka**, sesuai TC-09).
     - `Nomor WhatsApp` (10–15 digit angka).
     - `Tanggal Ambil` (H+1 s/d H+30) dan `Jam Ambil` (time picker / slot dropdown `09:00` – `19:00` WIB).
     - `Catatan` (opsional, maks. 500 karakter).
   - Validasi menolak submit di awal jika jumlah **box utama** (`paket*` dan `nasi`) < 10 box atau melebihi sisa kuota tanggal terpilih, konsisten 100% dengan RPC `buat_pesanan_katering`.
   - Saat berhasil (`POST /api/orders`), menyimpan `(kode, token_nota, no_wa)` ke riwayat lokal DataStore, mengosongkan keranjang, lalu berpindah ke `PembayaranScreen`.
3. **`PembayaranScreen`:**
   - Menampilkan kode pesanan (`WRT-...`) + tombol Salin, badge status bayar & status dapur, batas waktu bayar, serta nominal bayar bersih + tombol **Salin Nominal**.
   - Menampilkan gambar **QRIS Statis Warteg Pak Sanam** (`config.qris_gambar_url`), nama merchant, NMID, instruksi pembayaran, dan tombol **Simpan QRIS ke Galeri** (`MediaStore` JPEG/PNG).
   - Bagian unggah bukti pembayaran (jika belum `berhasil`/`lunas`/`kedaluwarsa`/`dibatalkan`; jika `ditolak`, tampilkan banner alasan penolakan dengan jelas):
     - Pilih sumber foto: **Ambil Foto Kamera** (`FileProvider` + `TakePicture`) atau **Pilih dari Galeri** (`PickVisualMedia`).
     - Pratinjau gambar lokal, kompresi ringan di background bila melebihi batas/resolusi besar (maks. 5 MB), dan unggah `multipart/form-data` ke `POST /api/orders/{kode}/proof`.
   - Tombol **Konfirmasi via WhatsApp** membuka `https://wa.me/6285783423626?text=...` berisi kode pesanan, rincian menu, jadwal ambil, tagihan bersih, dan keterangan penyerahan nota fisik saat pengambilan.
   - Tombol **Lihat / Cetak Invoice** menuju `InvoiceScreen`.
4. **`InvoiceScreen`:**
   - Lembar nota/invoice resmi Warteg Pak Sanam berformat garis putus-putus, badge status (`LUNAS` / status saat ini), rincian item, subtotal, diskon, total bersih, dan catatan pengambilan nota fisik asli di lokasi.
   - Tombol **Cetak / Simpan PDF** menggunakan Android `PrintManager` (`WebView` offscreen HTML print adapter) + tombol **Bagikan Ringkasan**.
5. **`CekStatusScreen`:**
   - Secara otomatis mengisi Nomor WhatsApp terakhir dari DataStore (dan menampilkan kartu akses cepat riwayat pesanan terakhir di perangkat ini) agar pelanggan langsung melihat progres tanpa mengetik ulang, sekaligus tetap bisa mencari nomor WhatsApp lain (+ kode pesanan opsional) melalui `POST /api/orders/lookup`.
   - Menampilkan status bayar, status dapur, alasan penolakan (jika ada), serta tombol langsung ke `PembayaranScreen`, `InvoiceScreen`, dan konfirmasi WhatsApp.
6. **`PanduanScreen`:**
   - Panduan 4 langkah pemesanan, jam operasional & lokasi ambil mandiri (plus tombol buka koordinat/alamat di Google Maps), informasi aturan minimal 10 box, kuota 120 box, dan diskon 5% >= 80 box, serta info versi aplikasi (ketuk 5x untuk akses login pengelola).

### 6.5 Peta Layar & Alur Admin, Owner, dan Fast POS
Setelah login sukses (`POST /api/admin/auth/login` dengan header `X-Client-Platform: android`), token disimpan di DataStore dan seluruh request `/api/admin/*` otomatis menyisipkan `Authorization: Bearer <token>`. Jika server merespons `401`, sesi lokal dibersihkan dan pengguna diarahkan kembali ke `AdminLoginScreen`.

Navigasi utama Admin di Android (Bottom Bar 5 tab): **Beranda**, **Kasir POS**, **Verifikasi**, **Pemesan**, dan **Lainnya** (Bottom Sheet / Layar menu tambahan berisi **Kalender & Rekap**, **Menu Harian**, **Tambah Menu**, **Profil Saya**, serta khusus `owner`: **Pengaturan QRIS** dan **Kelola Akun Staf**, plus tombol **Kembali ke Mode Pelanggan** dan **Keluar**).

1. **`AdminDashboardScreen`:**
   - Ringkasan kuota katering tanggal terpilih (`box_dipesan / 120`, sisa kuota), jumlah pesanan menunggu verifikasi (klik langsung ke Verifikasi), stok menu aktif, serta **kartu ringkasan Fast POS Hari Ini** (jumlah transaksi & total omzet POS terpisah).
   - Daftar pesanan katering terbaru.
2. **`FastPosScreen` (Modul Kasir Harian Baru):**
   - Header status **Hari Ini (Terisolasi dari Kuota Katering 120 Box)** + tombol lihat **Riwayat POS Hari Ini**.
   - Pilihan tipe pesanan: **Makan di Tempat (`dine_in`)** atau **Bungkus (`bungkus`)** + filter kategori & pencarian menu.
   - Grid/daftar kartu menu:
     - Menu aktif & tersedia (`aktif && tersedia_hari_ini`): ketuk untuk tambah ke keranjang kasir, dengan stepper cepat `+/-`.
     - Menu aktif yang ditandai habis hari ini (`aktif && !tersedia_hari_ini`): tetap tampil di grid dengan tampilan **abu-abu nonaktif dan badge "Habis"** (sesuai `context.md` #9). Menu yang sudah di-soft-delete (`!aktif`) tidak ditampilkan di grid POS (*Keputusan implementasi*).
     - Mode sakelar cepat ("Atur Habis") atau tombol ikon pada item untuk memanggil `PATCH /api/admin/menu/toggle` pada tanggal **hari ini** (`todayISO`).
   - Bottom sheet / panel checkout kasir:
     - Rincian item & total tagihan.
     - Pilih metode bayar: **Tunai** (tombol nominal cepat pas/20rb/50rb/100rb + input uang diterima -> hitung **Kembalian** otomatis; tombol bayar nonaktif jika uang kurang) atau **QRIS Statis** (menampilkan thumbnail/dialog QRIS toko agar pembeli scan di kasir -> tombol "QRIS Terbayar & Simpan").
     - Submit ke `POST /api/admin/pos/transactions`.
   - Dialog **Struk Kasir POS** setelah sukses: kode struk (`POS-YYYYMMDD-XXX`), tipe, metode bayar, rincian item, total, uang diterima & kembalian, serta tombol **Cetak / Simpan PDF** (`PrintManager`), **Bagikan via WhatsApp**, dan **Transaksi Baru**.
3. **`VerifikasiScreen`:**
   - Daftar pesanan `menunggu_verifikasi` (plus filter tab riwayat).
   - Menampilkan **foto bukti transfer asli** dari `bukti_bayar_url` (zoomable preview saat diklik), **nominal bersih (`nominal_bayar`)** beserta rincian diskon jika ada, dan kode pesanan.
   - Jika `bukti_bayar_url == null`, tombol **Setujui Lunas** dinonaktifkan dan sistem menampilkan peringatan bahwa bukti belum diunggah.
   - Aksi: **Setujui Lunas** atau **Tolak (wajib isi alasan)** via `POST /api/admin/orders/{id}/verify`, dilanjutkan tombol **Kirim Notifikasi WA ke Pelanggan** (`https://wa.me/{no_wa}?text=...`).
4. **`PemesanScreen`:**
   - Filter tanggal ambil, status dapur, status bayar, dan pencarian teks (`kode`/`nama`/`no_wa`).
   - Kartu detail pesanan dengan tombol transisi status dapur yang valid sesuai RPC `admin_ubah_status_pesanan` & UI web (`Menunggu Konfirmasi` -> `Sedang Dimasak` -> `Siap Diambil` -> `Selesai`, atau `Dibatalkan`) via `PATCH /api/admin/orders/{id}/status` (*Keputusan implementasi: tidak memajang tombol manual status `'Dikonfirmasi'` karena ditolak oleh RPC `admin_ubah_status_pesanan` yang ada*).
   - Tombol **Kabari Pelanggan (WA)** sesuai status terkini & buka **Invoice**.
5. **`RekapScreen`:**
   - Pemilih tanggal & ringkasan bulan.
   - Tab/segmen jelas memisahkan **Rekap Katering (Kebutuhan Masak & Omzet Katering)** dan **Rekap Kasir POS (Transaksi & Omzet Tunai/QRIS)**.
6. **`MenuHarianScreen` & `TambahMenuScreen`:**
   - Mengatur status tersedia/nonaktif menu per tanggal tertentu (`PATCH /api/admin/menu/toggle`) dan mengedit stok/harga/detail menu atau menambah menu baru (`POST /api/admin/menu`, `DELETE /api/admin/menu?id=...`) lengkap dengan unggah foto dari Kamera/Galeri (`POST /api/admin/upload` kategori `menu`).
7. **`QrisSettingsScreen` & `AkunScreen` (Khusus Role `owner`) + `ProfilScreen`:**
   - `QrisSettingsScreen`: edit nama merchant, NMID, instruksi, batas bayar (jam), dan upload gambar QRIS baru (`POST /api/admin/upload` kategori `qris` + `POST /api/admin/qris`).
   - `AkunScreen`: lihat daftar staf, tambah akun admin/owner baru, dan hapus akun staf (`GET/POST/DELETE /api/admin/accounts`).
   - `ProfilScreen`: ubah profil & foto avatar (`PATCH /api/admin/profile`) dan ubah kata sandi (`POST /api/admin/profile`).

---

## 7. Keputusan Detail yang Diserahkan ke Implementer (*Builder's Calls*)

Beberapa detail kecil berikut diputuskan agar selaras dengan kode produksi yang ada dan tidak menghambat implementasi:
- **Status dapur pada `PemesanScreen`:** Mengikuti RPC `admin_ubah_status_pesanan` dan halaman web `pemesan/page.tsx` (`Menunggu Konfirmasi` -> `Sedang Dimasak` -> `Siap Diambil` -> `Selesai` / `Dibatalkan`), tanpa tombol `'Dikonfirmasi'`.
- **Menu "Habis" & isolasi stok pada Fast POS:** Grid Fast POS hanya memuat menu `aktif = true` (menyembunyikan menu yang sudah di-soft-delete), menampilkan kartu abu-abu **"Habis"** untuk menu dengan `tersedia_hari_ini = false`, dan tidak memakai/mengurangi `sisa_stok_hari_ini` milik katering.
- Penggunaan pustaka Gradle yang kompatibel dengan JDK 21 & AGP terbaru untuk Compile SDK 35 (misal AGP 8.7.x, Kotlin 2.0.x/2.1.x, Compose BOM 2024.12+, Retrofit 2.11, OkHttp 4.12, Coil 2.7/3.x).
- Detail tata letak responsif untuk layar HP kecil (~360dp) maupun tablet/landscape serta animasi transisi ringan antar-layar.
- Kompresi otomatis gambar bukti bayar/foto menu di perangkat sebelum upload bila ukuran file asli dari kamera melebihi 5 MB.
- Struktur helper template HTML untuk `ReceiptPdfPrinter` selama tetap memuat identitas Warteg Pak Sanam, seluruh rincian item, diskon, nominal bersih/kembalian, dan catatan nota fisik (untuk katering).

---

## 8. Rencana Verifikasi & Pengujian

1. **Backend & Database:**
   - Uji unit Vitest (`npm test`), typecheck (`npm run typecheck`), dan build (`npm run build`) pada `Project-RPL-Warteg-Catering`.
   - Pengujian API Bearer auth & Fast POS (validasi harga server, hitung kembalian tunai, isolasi kuota katering 120 box).
2. **Aplikasi Android:**
   - Unit test JUnit di Android untuk `BusinessRulesTest` (mencakup seluruh skenario TC-01 s/d TC-09, normalisasi WA, serta kalkulasi kembalian & status "Habis" Fast POS).
   - Verifikasi kompilasi penuh `./gradlew :app:testDebugUnitTest :app:assembleDebug` menghasilkan file APK Debug yang valid.
3. **Catatan Aktivasi Produksi:**
   - Menyediakan skrip migrasi `supabase/migrations/20261210_fast_pos.sql` yang siap ditempel/dijalankan di Supabase SQL Editor serta kesiapan deploy Next.js ke Vercel (`vercel --prod`) setelah disetujui.
