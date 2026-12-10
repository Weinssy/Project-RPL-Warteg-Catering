# Warteg Pak Sanam Native Android & Fast POS Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Membangun aplikasi Native Android terpadu (Pelanggan Katering, Admin/Owner, dan Kasir Harian Fast POS) di `android-app/` yang terhubung aman ke backend Next.js (`/api/*`) dan Supabase dengan penambahan dukungan Bearer token serta modul Fast POS yang terisolasi total dari kuota katering 120 box.

**Architecture:** Backend Next.js 15 dipertahankan sebagai satu-satunya gerbang otoritatif ke Supabase (`SUPABASE_SERVICE_ROLE_KEY`), diperluas dengan autentikasi `Authorization: Bearer <token>` untuk klien mobile, endpoint `/api/admin/pos/*`, serta migrasi SQL `transaksi_pos`. Di sisi Android, aplikasi single-module `:app` (`com.wartegpaksanam.app`) menerapkan Clean MVVM modular per fitur (`core/*`, `data/*`, `feature/*`) dengan manual `AppContainer` DI, Retrofit + OkHttp + Kotlinx Serialization, Coil, DataStore Preferences, dan Android `PrintManager`.

**Tech Stack:** Next.js 15, TypeScript, Zod, Vitest, Supabase PostgreSQL; Kotlin, Jetpack Compose (Material 3), Navigation Compose, Retrofit 2, OkHttp 4, Kotlinx Serialization, Coil, DataStore Preferences, JUnit4 + MockWebServer, Gradle 8.13 (JDK 21, Android SDK 35).

**Spec:** `docs/superpowers/specs/2026-12-10-android-warteg-pos-catering-design.md`

---

## Global Constraints

- Lokasi proyek Android: `Project-RPL-Warteg-Catering/android-app/`, `applicationId = "com.wartegpaksanam.app"`, `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`.
- Default server URL: `BuildConfig.DEFAULT_BASE_URL = "https://project-rpl-warteg-catering.vercel.app"`, dapat diubah melalui DataStore (`http://10.0.2.2:3000` / IP LAN). Varian `release` hanya mengizinkan HTTPS; `src/debug/res/xml/network_security_config.xml` mengizinkan cleartext HTTP lokal untuk pengujian.
- Keamanan: APK dilarang menyimpan `SUPABASE_SERVICE_ROLE_KEY`. Browser web tetap memakai `HttpOnly` cookie; `/api/admin/auth/login` hanya menyertakan `token` di JSON bila header `X-Client-Platform: android` dikirim.
- Akses tersembunyi: mode Pelanggan tampil langsung tanpa login dan tanpa tombol/tab Admin terbuka; login Admin dibuka via long-press judul/logo header Pelanggan atau ketuk 5x info versi di `PanduanScreen`.
- Aturan bisnis katering mutlak: `MINIMAL_BOX = 10`, `KAPASITAS_HARIAN = 120`, `MIN_BOX_DISKON = 80`, `PERSEN_DISKON = 5`, `MINIMAL_H_MINUS = 1`, `MAKS_HARI_KE = 30` (`Asia/Jakarta`), `JAM_BUKA = "09:00"`, `JAM_TUTUP = "19:00"`, nama bebas angka (`!/\d/`), WA 10–15 digit, dan hanya item `box` (`paket*` dan `nasi`) yang dihitung ke ambang 10/80/120 box.
- Isolasi Fast POS: transaksi kasir harian (`dine_in`/`bungkus`, `tunai`/`qris`) tidak pernah membaca atau mengubah `pesanan`, `detail_pesanan`, maupun `kuota_harian`, dan mengabaikan `sisa_stok_hari_ini` milik katering. Grid POS hanya memuat `menu.aktif = true` serta menampilkan `tersedia_hari_ini = false` sebagai kartu abu-abu nonaktif `"Habis"`.
- Sistem desain Warteg Pak Sanam: latar `#FAF7F2`, sand `#EFE7DC`, kartu `#FFFFFF`, teks utama `#231815`, teks sekunder `#5C4A41`, garis `#E3D6C8`, aksen terakota `#9E3700` (`#7F2B00` tekan), status ok `#14633D`/`#E6F4EA`, warn `#7A3B00`/`#FDF0D5`, bad `#A4161A`/`#FDE7E5`; radius `6.dp` kontrol dan `10.dp` kartu; target sentuh min. `48.dp`; output struk/invoice layar + `PrintManager` PDF + share WhatsApp.
- Integritas verifikasi: Admin dilarang menyetujui pesanan bila `bukti_bayar_url == null`.

## Review Focus

- **Keranjang campuran `box` + `porsi`:** 60 `paket` + 25 `lauk`/`sayur` harus memiliki `totalBox = 60` (`diskon = 0`), sedangkan 80 `paket` + 10 `lauk` harus menerapkan diskon 5% terhadap subtotal gabungan keduanya dan `POST /api/orders` harus meloloskan 120 box + tambahan `porsi` — dipin pada Task 2 (Vitest) dan Task 5 (JUnit).
- **Resolusi URL media & bukti bayar kosong:** URL relatif (`/uploads/...`), URL penuh (`https://...`), dan `null`/string kosong pada `bukti_bayar_url` harus diproses tanpa double-slash dan memastikan tombol setujui verifikasi nonaktif saat bukti kosong — dipin pada Task 5 & Task 8.
- **Preseden Bearer token vs cookie & isolasi login web:** Request admin dengan header `Authorization: Bearer` harus lolos tanpa cookie, login tanpa `X-Client-Platform: android` tidak boleh membocorkan `token` di JSON, dan respons `401` harus membersihkan sesi DataStore — dipin pada Task 1 & Task 6.
- **Batas bayar Fast POS & status menu `"Habis"`:** `tunai` dengan `uang_diterima < total_harga` wajib ditolak, `qris` selalu menghasilkan `kembalian = 0`, harga dihitung dari master `menu`, item `!aktif` disembunyikan dari grid POS, dan item `aktif && !tersedia_hari_ini` tampil `"Habis"` serta ditolak bila dikirim ke transaksi — dipin pada Task 3 & Task 9.
- **Perubahan Base URL dinamis di runtime:** Mengganti URL server antara Vercel (`https://...`) dan emulator (`http://10.0.2.2:3000/`) dengan atau tanpa trailing slash harus langsung mengarahkan panggilan Retrofit dan `MediaHelper` tanpa restart aplikasi — dipin pada Task 6.

---

### Task 1: Dukungan Bearer Token Admin di Backend Next.js

**Files:**
- Modify: `src/lib/auth.ts:1-115`
- Modify: `src/app/api/admin/auth/login/route.ts:1-58`
- Modify: `src/app/api/admin/auth/logout/route.ts:1-18`
- Test: `tests/admin-bearer-auth.test.ts`

**Interfaces:**
- Produces in `src/lib/auth.ts`:
  - `extractBearerToken(authorizationHeader: string | null | undefined): string | null`
  - `getAdminTokenFromCookie(): Promise<string | null>` (tetap mempertahankan nama ekspor agar seluruh route `/api/admin/*` eksisting tidak berubah; memeriksa header `Authorization: Bearer ...` terlebih dahulu sebelum fallback cookie `warteg_admin_session`)
  - `isAndroidClient(request: Request): boolean` (memeriksa `request.headers.get("x-client-platform")?.toLowerCase() === "android"`)

- [ ] **Step 1: Tulis unit test gagal untuk parsing Bearer token & deteksi platform Android**

```ts
// tests/admin-bearer-auth.test.ts
import { describe, expect, it } from "vitest";
import { extractBearerToken, isAndroidClient } from "@/lib/auth";

describe("Bearer token & client platform detection", () => {
  it("mengekstrak token dari header Authorization Bearer secara case-insensitive", () => {
    expect(extractBearerToken("Bearer abc123")).toBe("abc123");
    expect(extractBearerToken("bearer  tok_xyz  ")).toBe("tok_xyz");
    expect(extractBearerToken("Basic abc")).toBeNull();
    expect(extractBearerToken("Bearer   ")).toBeNull();
    expect(extractBearerToken(null)).toBeNull();
  });

  it("mengenali header X-Client-Platform android tanpa membocorkan untuk browser biasa", () => {
    const androidReq = new Request("http://localhost/api/admin/auth/login", {
      headers: { "X-Client-Platform": "android" },
    });
    const webReq = new Request("http://localhost/api/admin/auth/login");
    expect(isAndroidClient(androidReq)).toBe(true);
    expect(isAndroidClient(webReq)).toBe(false);
  });
});
```

- [ ] **Step 2: Jalankan Vitest untuk memastikan test gagal**

Run: `npx vitest run tests/admin-bearer-auth.test.ts` (di dalam `Project-RPL-Warteg-Catering/`)
Expected: FAIL (`extractBearerToken` / `isAndroidClient` is not a function).

- [ ] **Step 3: Implementasikan `extractBearerToken`, `isAndroidClient`, dan pembaruan `getAdminTokenFromCookie` di `src/lib/auth.ts`**

Tambahkan `headers` dari `next/headers`. Implementasikan `extractBearerToken` dan `isAndroidClient`. Di `getAdminTokenFromCookie()`, periksa `extractBearerToken((await headers()).get("authorization"))` terlebih dahulu; jika `null`, fallback membaca cookie `ADMIN_COOKIE_NAME`.

- [ ] **Step 4: Perbarui `src/app/api/admin/auth/login/route.ts` dan `logout/route.ts`**

Di `login/route.ts`, tetap panggil `await setAdminSessionCookie(res.token)` dan kembalikan `{ ok: true, ...(isAndroidClient(request) ? { token: res.token } : {}), admin: ... }`. Di `logout/route.ts`, `getAdminTokenFromCookie()` otomatis mencabut token Bearer atau cookie dari `logout_admin_session`.

- [ ] **Step 5: Jalankan test dan typecheck**

Run: `npx vitest run tests/admin-bearer-auth.test.ts && npm run typecheck`
Expected: PASS (semua test hijau, 0 error TypeScript).

- [ ] **Step 6: Commit**

```bash
git add src/lib/auth.ts src/app/api/admin/auth/login/route.ts src/app/api/admin/auth/logout/route.ts tests/admin-bearer-auth.test.ts
git commit -m "feat(auth): dukung Bearer token admin untuk klien Android"
```

---

### Task 2: Penyelarasan Aturan Box Utama (`box` vs `porsi`) di Server & Test

**Files:**
- Modify: `src/lib/business-rules.ts:122-162`
- Modify: `src/app/api/orders/route.ts:55-76`
- Modify: `tests/business-rules.test.ts:50-95`

**Interfaces:**
- Consumes: `getMenuUnit(kategori: string): "box" | "porsi"` di `src/lib/business-rules.ts`
- Produces in `src/lib/business-rules.ts`:
  - `PricingSummary` ditambah `totalItems: number` dan `totalPorsi: number`
  - `calculateOrderPricing(items: Array<{ harga: number; jumlah: number; kategori?: string; unit?: "box" | "porsi" }>): PricingSummary` (default `"box"` jika `kategori` dan `unit` kosong agar panggilan uji lama tetap kompatibel; item berunit `"porsi"` masuk ke `subtotal`, `totalPorsi`, dan `totalItems`, tetapi tidak masuk ke `totalBox`)
  - `countPrimaryBoxes(items: Array<{ jumlah: number; kategori?: string; unit?: "box" | "porsi" }>): number` (menghitung total box utama saja sehingga `120 box + 5 porsi` bernilai `120` dan lolos kuota 120 box)

- [ ] **Step 1: Tambahkan test keranjang campuran `box` + `porsi` di `tests/business-rules.test.ts`**

```ts
  it("hanya menghitung paket/nasi sebagai totalBox dan tetap mendiskon total subtotal jika box >= 80", () => {
    const under80 = calculateOrderPricing([
      { harga: 23000, jumlah: 60, kategori: "paket a" },
      { harga: 5000, jumlah: 25, kategori: "lauk" },
    ]);
    expect(under80.totalBox).toBe(60);
    expect(under80.totalPorsi).toBe(25);
    expect(under80.isDiscountEligible).toBe(false);
    expect(under80.diskon).toBe(0);
    expect(under80.nominalBayar).toBe(60 * 23000 + 25 * 5000);

    const at80 = calculateOrderPricing([
      { harga: 23000, jumlah: 80, kategori: "paket a" },
      { harga: 5000, jumlah: 10, kategori: "sayur" },
    ]);
    expect(at80.totalBox).toBe(80);
    expect(at80.isDiscountEligible).toBe(true);
    expect(at80.subtotal).toBe(1890000);
    expect(at80.diskon).toBe(94500);
    expect(at80.nominalBayar).toBe(1795500);

    const at120PlusSides = countPrimaryBoxes([
      { jumlah: 120, kategori: "paket a" },
      { jumlah: 5, kategori: "sayur" },
    ]);
    expect(at120PlusSides).toBe(120);
    expect(validateOrderQuantityAndQuota(at120PlusSides, 0).valid).toBe(true);
  });
```

- [ ] **Step 2: Jalankan Vitest untuk memastikan test baru gagal**

Run: `npx vitest run tests/business-rules.test.ts`
Expected: FAIL (`under80.totalBox` masih 85 dan `under80.totalPorsi` undefined).

- [ ] **Step 3: Perbarui `calculateOrderPricing` di `src/lib/business-rules.ts` dan pra-validasi `POST /api/orders`**

Di `calculateOrderPricing`, tentukan unit via `item.unit ?? (item.kategori ? getMenuUnit(item.kategori) : "box")`. Hitung `totalBox` hanya untuk `"box"`, `totalPorsi` untuk `"porsi"`, `totalItems = totalBox + totalPorsi`, dan `subtotal` dari seluruh item.
Di `src/app/api/orders/route.ts`, ambil `id, kategori` dari tabel `menu` untuk `menu_id` yang dikirim; hitung `totalBox` hanya dari item berunit `"box"`, lalu jalankan `validateOrderQuantityAndQuota(totalBox, 0)` sebelum memanggil `buat_pesanan_katering` (sehingga `120 box + tambahan porsi` lolos pra-validasi dan sesuai RPC database).

- [ ] **Step 4: Jalankan Vitest dan typecheck**

Run: `npx vitest run tests/business-rules.test.ts && npm run typecheck`
Expected: PASS (semua skenario TC-01..TC-09 dan test campuran lulus).

- [ ] **Step 5: Commit**

```bash
git add src/lib/business-rules.ts src/app/api/orders/route.ts tests/business-rules.test.ts
git commit -m "fix(orders): selaraskan perhitungan box utama dan tambahan porsi dengan RPC"
```

---

### Task 3: Skema Migrasi Fast POS & API Backend (`/api/admin/pos/*` & `/api/admin/recap`)

**Files:**
- Create: `supabase/migrations/20261210_fast_pos.sql`
- Create: `src/lib/pos-rules.ts`
- Create: `src/app/api/admin/pos/catalog/route.ts`
- Create: `src/app/api/admin/pos/transactions/route.ts`
- Modify: `src/lib/supabase/types.ts:99-105`
- Modify: `src/app/api/admin/recap/route.ts:35-115`
- Test: `tests/pos-rules.test.ts`

**Interfaces:**
- Produces in `src/lib/pos-rules.ts`:
  - `PosPaymentMethod = "tunai" | "qris"`
  - `PosOrderType = "dine_in" | "bungkus"`
  - `validatePosPayment(metode: PosPaymentMethod, totalHarga: number, uangDiterima: number): { valid: boolean; uangDiterima: number; kembalian: number; message?: string }`
  - `summarizePosTransactions(rows: Array<{ metode_bayar: string; total_item: number; total_harga: number }>): { jumlah_transaksi: number; total_item: number; omzet_tunai: number; omzet_qris: number; total_omzet: number }`
  - `filterPosCatalogMenus<T extends { aktif: boolean }>(menus: T[]): T[]`
- Produces in `src/lib/supabase/types.ts`:
  - `PosTransactionItemRow`, `PosTransactionRow`, `PosSummary`
- Produces HTTP API:
  - `GET /api/admin/pos/catalog` -> `{ ok: true, tanggal, menus, config }` (hanya `aktif == true`, tetap menyertakan `tersedia_hari_ini == false` untuk badge `"Habis"`)
  - `GET /api/admin/pos/transactions?tanggal=YYYY-MM-DD` -> `{ ok: true, tanggal, summary, transactions }`
  - `POST /api/admin/pos/transactions` -> `{ ok: true, transaction }` (status `201`)
  - `GET /api/admin/recap` -> menambahkan field `pos_summary: PosSummary` tanpa mengubah field katering yang ada.

- [ ] **Step 1: Tulis unit test gagal untuk aturan pembayaran, ringkasan, dan filter katalog Fast POS**

```ts
// tests/pos-rules.test.ts
import { describe, expect, it } from "vitest";
import {
  filterPosCatalogMenus,
  summarizePosTransactions,
  validatePosPayment,
} from "@/lib/pos-rules";

describe("Aturan bisnis Kasir Harian (Fast POS)", () => {
  it("menolak pembayaran tunai jika uang diterima kurang dari total harga dan menghitung kembalian", () => {
    const kurang = validatePosPayment("tunai", 45000, 40000);
    expect(kurang.valid).toBe(false);

    const pas = validatePosPayment("tunai", 45000, 50000);
    expect(pas.valid).toBe(true);
    expect(pas.uangDiterima).toBe(50000);
    expect(pas.kembalian).toBe(5000);
  });

  it("menyetel uang diterima sama dengan total dan kembalian 0 untuk QRIS", () => {
    const qris = validatePosPayment("qris", 45000, 0);
    expect(qris.valid).toBe(true);
    expect(qris.uangDiterima).toBe(45000);
    expect(qris.kembalian).toBe(0);
  });

  it("hanya meloloskan menu aktif dan memisahkan omzet tunai vs qris", () => {
    const menus = filterPosCatalogMenus([
      { id: 1, aktif: true, tersedia_hari_ini: false },
      { id: 2, aktif: false, tersedia_hari_ini: false },
    ]);
    expect(menus.map((m) => m.id)).toEqual([1]);

    const summary = summarizePosTransactions([
      { metode_bayar: "tunai", total_item: 3, total_harga: 50000 },
      { metode_bayar: "qris", total_item: 2, total_harga: 35000 },
    ]);
    expect(summary).toEqual({
      jumlah_transaksi: 2,
      total_item: 5,
      omzet_tunai: 50000,
      omzet_qris: 35000,
      total_omzet: 85000,
    });
  });
});
```

- [ ] **Step 2: Jalankan Vitest untuk memastikan test gagal**

Run: `npx vitest run tests/pos-rules.test.ts`
Expected: FAIL (`Cannot find module '@/lib/pos-rules'`).

- [ ] **Step 3: Buat `src/lib/pos-rules.ts`, perbarui `src/lib/supabase/types.ts`, dan tulis `supabase/migrations/20261210_fast_pos.sql`**

Implementasikan fungsi di `src/lib/pos-rules.ts` dan tipe DTO di `src/lib/supabase/types.ts`.
Di `supabase/migrations/20261210_fast_pos.sql`, buat tabel `transaksi_pos` dan `detail_transaksi_pos` (sesuai Section 5.2 pada Spec), aktifkan RLS `deny_all` untuk kedua tabel, dan buat RPC `SECURITY DEFINER` `public.buat_transaksi_pos(p_token TEXT, p_tipe_pesanan TEXT, p_metode_bayar TEXT, p_uang_diterima INTEGER, p_catatan TEXT, p_items JSONB)` yang memvalidasi `_verify_admin_session`, mengecek `menu.aktif = TRUE` dan `menu_harian.tersedia != FALSE` untuk hari ini `(NOW() AT TIME ZONE 'Asia/Jakarta')::date`, menghitung subtotal dari `menu.harga`, membuat `kode_struk` format `POS-YYYYMMDD-XXX`, menyimpan header + detail, mencatat `aktivitas_admin`, tanpa membaca/mengubah `pesanan` atau `kuota_harian`.

- [ ] **Step 4: Buat route `src/app/api/admin/pos/catalog/route.ts`, `transactions/route.ts`, dan perbarui `recap/route.ts`**

- `catalog/route.ts`: validasi sesi via `getVerifiedAdminSession()`, panggil `fetchCatalogAndQuota(supabase, getJakartaTodayISO(), false)` & `fetchStoreConfig(supabase)`, lalu kembalikan `{ ok: true, tanggal, menus: filterPosCatalogMenus(catalog.menus), config }`.
- `transactions/route.ts`: `GET` memfilter `transaksi_pos` rentang tanggal `Asia/Jakarta` (`YYYY-MM-DDT00:00:00+07:00` s/d `23:59:59.999+07:00`), melampirkan `items` dari `detail_transaksi_pos`, dan mengembalikan `summary` via `summarizePosTransactions`. `POST` memvalidasi schema Zod (`tipe_pesanan`, `metode_bayar`, `uang_diterima`, `catatan`, `items`) dan memanggil RPC `buat_transaksi_pos`, mengembalikan HTTP `201` dengan objek `transaction` lengkap (`items` termasuk).
- `recap/route.ts`: query tambahan ke `transaksi_pos` pada `tanggalParam` dan sertakan `pos_summary: summarizePosTransactions(...)` di respons JSON (mengembalikan nol bila tabel belum ada agar tidak mematahkan kompatibilitas sementara sebelum migrasi dijalankan).

- [ ] **Step 5: Jalankan seluruh suite test, typecheck, dan production build Next.js**

Run: `npm test && npm run typecheck && npm run build`
Expected: PASS (seluruh test Vitest hijau, `tsc --noEmit` bersih, `next build` sukses).

- [ ] **Step 6: Commit**

```bash
git add supabase/migrations/20261210_fast_pos.sql src/lib/pos-rules.ts src/lib/supabase/types.ts src/app/api/admin/pos/catalog/route.ts src/app/api/admin/pos/transactions/route.ts src/app/api/admin/recap/route.ts tests/pos-rules.test.ts
git commit -m "feat(pos): tambah migrasi Fast POS dan endpoint backend Next.js"
```

---

### Task 4: Scaffolding Proyek Android & Sistem Desain Warteg Pak Sanam

**Files:**
- Create: `android-app/settings.gradle.kts`
- Create: `android-app/build.gradle.kts`
- Create: `android-app/gradle.properties`
- Create: `android-app/local.properties` (tidak di-commit / di-gitignore bila lokal SDK path)
- Create: `android-app/gradle/libs.versions.toml`
- Create: `android-app/gradle/wrapper/gradle-wrapper.properties` (+ `gradlew`, `gradlew.bat`, `gradle-wrapper.jar` di-generate dari Gradle 8.13 cache lokal)
- Create: `android-app/app/build.gradle.kts`
- Create: `android-app/app/src/main/AndroidManifest.xml`
- Create: `android-app/app/src/main/res/xml/network_security_config.xml`
- Create: `android-app/app/src/debug/res/xml/network_security_config.xml`
- Create: `android-app/app/src/main/res/xml/file_paths.xml`
- Create: `android-app/app/src/main/res/values/strings.xml`
- Create: `android-app/app/src/main/res/values/themes.xml`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/designsystem/Color.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/designsystem/Type.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/designsystem/Theme.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/designsystem/Components.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/MainActivity.kt`

**Interfaces:**
- Produces in `core/designsystem/Theme.kt`: `WartegTheme(content: @Composable () -> Unit)` dan `WartegColors` (token warna `#FAF7F2`, `#EFE7DC`, `#FFFFFF`, `#231815`, `#5C4A41`, `#E3D6C8`, `#9E3700`, `#7F2B00`, `#14633D`/`#E6F4EA`, `#7A3B00`/`#FDF0D5`, `#A4161A`/`#FDE7E5`).
- Produces in `core/designsystem/Components.kt`:
  - `WartegCard`, `WartegPrimaryButton`, `WartegSecondaryButton`, `WartegDangerButton`, `StatusBadge(label, tone)`, `DashedDivider()`, `LeaderLine(label, value)`, `QuantityStepper(qty, onDecrement, onIncrement, min = 0, max = Int.MAX_VALUE)`, `NoticeBanner(tone, message)`, `EmptyStateView(message)`, `LoadingView(message)`.
- Produces `BuildConfig.DEFAULT_BASE_URL` = `"https://project-rpl-warteg-catering.vercel.app"`.

- [ ] **Step 1: Inisialisasi proyek Gradle + Wrapper dari Gradle 8.13 lokal dan konfigurasikan `libs.versions.toml` & `build.gradle.kts`**

Gunakan `gradle.bat` dari cache `~/.gradle/wrapper/dists/gradle-8.13-bin/.../bin/gradle.bat wrapper --gradle-version 8.13` di dalam `android-app/`. Konfigurasikan `app/build.gradle.kts` (`applicationId = "com.wartegpaksanam.app"`, `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, `buildFeatures { compose = true; buildConfig = true }`, dependensi Compose Material 3, Navigation Compose, Retrofit 2, OkHttp 4, Kotlinx Serialization, Coil, DataStore Preferences, JUnit4, MockWebServer). Tambahkan `.gitignore` di `android-app/` agar `.gradle/`, `build/`, dan `local.properties` tidak masuk git.

- [ ] **Step 2: Buat Manifest, Network Security Config (release HTTPS / debug cleartext lokal), `file_paths.xml`, dan Design System**

Implementasikan palet warna, tipografi, radius (`6.dp` kontrol, `10.dp` kartu), target sentuh `48.dp`, komponen reusable di `Components.kt`, dan `MainActivity` placeholder minimal yang menampilkan `WartegTheme`.

- [ ] **Step 3: Verifikasi proyek Android berhasil dikompilasi dan di-test**

Run di `Project-RPL-Warteg-Catering/android-app/`:
`.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest`
Expected: `BUILD SUCCESSFUL` tanpa error kompilasi Gradle/Compose.

- [ ] **Step 4: Commit**

```bash
git add android-app/.gitignore android-app/settings.gradle.kts android-app/build.gradle.kts android-app/gradle.properties android-app/gradle android-app/gradlew android-app/gradlew.bat android-app/app
git commit -m "chore(android): scaffold proyek Jetpack Compose dan sistem desain Warteg Pak Sanam"
```

---

### Task 5: Aturan Bisnis, Formatters, WhatsApp, Media & Print/PDF Helpers (`core/util` & `core/print`)

**Files:**
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/util/BusinessRules.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/util/Formatters.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/util/WhatsAppHelper.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/util/MediaHelper.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/print/ReceiptPdfPrinter.kt`
- Test: `android-app/app/src/test/java/com/wartegpaksanam/app/core/util/BusinessRulesTest.kt`
- Test: `android-app/app/src/test/java/com/wartegpaksanam/app/core/util/WhatsAppAndMediaTest.kt`

**Interfaces:**
- Produces in `BusinessRules.kt`:
  - `WartegConstants`: `KAPASITAS_HARIAN = 120`, `MINIMAL_BOX = 10`, `STOK_MAKS = 120`, `MIN_BOX_DISKON = 80`, `PERSEN_DISKON = 5`, `JAM_BUKA = "09:00"`, `JAM_TUTUP = "19:00"`, `MIN_H_MINUS = 1L`, `MAX_HARI_KE = 30L`, `WHATSAPP_NUMBER = "6285783423626"`, `NAMA_WARTEG = "Warteg Pak Sanam"`, `ALAMAT = "Jalan BDN 1 Cilandak Barat, Jakarta Selatan"`.
  - `jakartaToday(clock: Clock = Clock.system(ZoneId.of("Asia/Jakarta"))): LocalDate`
  - `validatePickupDate(date: LocalDate, clock: Clock = ...): ValidationResult`
  - `validatePickupTime(jam: String): ValidationResult`
  - `validateCustomerName(nama: String): ValidationResult`
  - `validateWhatsApp(input: String): ValidationResult` & `normalizeWhatsAppDigits(input: String): String`
  - `getMenuUnit(kategori: String): String` (`"box"` untuk `paket*`/`nasi`, `"porsi"` lainnya)
  - `calculateOrderPricing(items: List<PricingLine>): PricingSummary` (`totalBox`, `totalPorsi`, `totalItems`, `subtotal`, `diskon`, `nominalBayar`, `isDiscountEligible`, `boxNeededForDiscount`)
  - `validateOrderQuantityAndQuota(requestedBox: Int, kuotaTerpakai: Int): QuotaValidationResult`
  - `calculatePosChange(metode: String, totalHarga: Int, uangDiterima: Int): PosPaymentCalcResult`
- Produces in `MediaHelper.kt`:
  - `resolveMediaUrl(rawPath: String?, bucket: String?, baseUrl: String): String?` (mengembalikan `null` jika kosong atau `storage:bukti-bayar/...`, langsung jika `http(s)://`, gabung ke `baseUrl` jika diawali `/`, atau `/uploads/<bucket>/<rawPath>`)
  - `prepareUploadImage(context: Context, uri: Uri, maxBytes: Int = 5 * 1024 * 1024): Result<File>` (kompresi JPEG otomatis bila melebihi `maxBytes`)
  - `saveImageUrlToGallery(context: Context, imageUrl: String, displayName: String): Result<Uri>`
  - `createTempCameraUri(context: Context): Uri`
- Produces in `WhatsAppHelper.kt`:
  - `buildCustomerConfirmWaUrl(...)`, `buildAdminNotifyWaUrl(...)`, `buildPosShareText(...)`
- Produces in `ReceiptPdfPrinter.kt`:
  - `buildCateringInvoiceHtml(order: OrderWithDetails): String`
  - `buildPosReceiptHtml(tx: PosTransactionDto): String`
  - `printHtmlDocument(context: Context, jobName: String, htmlContent: String)` (menggunakan offscreen `WebView` + `PrintManager` pada Main thread).

- [ ] **Step 1: Tulis JUnit tests gagal `BusinessRulesTest.kt` & `WhatsAppAndMediaTest.kt`**

Uji seluruh kasus TC-01 s/d TC-09 (termasuk keranjang campuran `box` + `porsi`, kalkulasi kembalian Fast POS Tunai vs QRIS, `resolveMediaUrl` dengan variasi trailing slash `baseUrl` & bukti kosong `null`, serta URL `wa.me` konfirmasi dan notifikasi admin).

- [ ] **Step 2: Jalankan unit test untuk memastikan gagal**

Run di `android-app/`: `.\gradlew.bat :app:testDebugUnitTest --tests "com.wartegpaksanam.app.core.util.*"`
Expected: FAIL (`Unresolved reference`).

- [ ] **Step 3: Implementasikan `BusinessRules.kt`, `Formatters.kt`, `WhatsAppHelper.kt`, `MediaHelper.kt`, dan `ReceiptPdfPrinter.kt`**

Pastikan semua fungsi murni memakai `java.time.ZoneId.of("Asia/Jakarta")` dan menerima parameter `Clock` agar deterministik saat pengujian.

- [ ] **Step 4: Jalankan seluruh unit test**

Run di `android-app/`: `.\gradlew.bat :app:testDebugUnitTest`
Expected: `BUILD SUCCESSFUL` (seluruh test di `BusinessRulesTest` & `WhatsAppAndMediaTest` lulus).

- [ ] **Step 5: Commit**

```bash
git add android-app/app/src/main/java/com/wartegpaksanam/app/core android-app/app/src/test
git commit -m "feat(android): implementasi aturan bisnis, WhatsApp, media, dan cetak PDF"
```

---

### Task 6: Lapisan Jaringan, DataStore, DTO & Repositories (`core/network`, `core/datastore`, `data/`)

**Files:**
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/datastore/UserPreferencesDataStore.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/network/DynamicBaseUrlInterceptor.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/network/AuthInterceptor.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/network/WartegApiService.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/core/network/ApiResult.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/data/model/ApiDtos.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/data/repository/CustomerRepository.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/data/repository/AdminRepository.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/data/repository/PosRepository.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/di/AppContainer.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/WartegApplication.kt`
- Modify: `android-app/app/src/main/AndroidManifest.xml` (daftarkan `android:name=".WartegApplication"` dan `FileProvider`)
- Test: `android-app/app/src/test/java/com/wartegpaksanam/app/core/network/NetworkLayerTest.kt`

**Interfaces:**
- Produces in `UserPreferencesDataStore.kt`:
  - `baseUrlFlow: Flow<String>`, `setBaseUrl(url: String)`
  - `adminSessionFlow: Flow<StoredAdminSession?>`, `saveAdminSession(token: String, admin: AdminUserDto)`, `clearAdminSession()`
  - `cartDraftFlow: Flow<CartDraftState>`, `saveCartDraft(draft: CartDraftState)`, `clearCart()`
  - `savedOrdersFlow: Flow<SavedCustomerHistory>`, `recordCustomerOrder(noWa: String, kode: String, tokenNota: String)`
- Produces in `WartegApiService.kt`: semua endpoint pelanggan (`/api/catalog`, `/api/config`, `/api/orders`, `/api/orders/lookup`, `/api/orders/{kode}`, `/api/orders/{kode}/proof`), admin (`/api/admin/auth/login` dengan header `X-Client-Platform: android`, `logout`, `me`, `dashboard`, `orders`, `orders/{id}/verify`, `orders/{id}/status`, `recap`, `menu`, `menu/toggle`, `upload`, `qris`, `accounts`, `profile`), dan Fast POS (`/api/admin/pos/catalog`, `/api/admin/pos/transactions`).
- Produces `onUnauthorizedFlow: SharedFlow<Unit>` pada `AppContainer` yang terpicu ketika endpoint `/api/admin/*` mengembalikan HTTP `401`, otomatis memanggil `clearAdminSession()`.

- [ ] **Step 1: Tulis `NetworkLayerTest.kt` (MockWebServer) untuk menguji dynamic base URL, Bearer header, dan respons 401**

```kotlin
// Uji bahwa DynamicBaseUrlInterceptor mengganti host/port secara runtime tanpa restart OkHttpClient,
// AuthInterceptor menyisipkan Authorization: Bearer <token> pada /api/admin/* (tidak pada /api/orders),
// dan HTTP 401 memicu callback unauthorized.
```

- [ ] **Step 2: Jalankan test untuk memastikan gagal**

Run di `android-app/`: `.\gradlew.bat :app:testDebugUnitTest --tests "com.wartegpaksanam.app.core.network.NetworkLayerTest"`
Expected: FAIL.

- [ ] **Step 3: Implementasikan DTO (`ApiDtos.kt`), DataStore, Interceptors, `WartegApiService`, Repositories, `AppContainer`, dan `WartegApplication`**

Daftarkan `android:name=".WartegApplication"` dan `FileProvider` pada `AndroidManifest.xml`. Pastikan JSON parser menggunakan `Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }`.

- [ ] **Step 4: Jalankan seluruh unit test**

Run di `android-app/`: `.\gradlew.bat :app:testDebugUnitTest`
Expected: `BUILD SUCCESSFUL` (seluruh test jaringan & parsing lulus).

- [ ] **Step 5: Commit**

```bash
git add android-app/app/src
git commit -m "feat(android): implementasi Retrofit API, DataStore, interceptors, dan repositories"
```

---

### Task 7: Fitur Pelanggan & Pintu Masuk Admin Tersembunyi (`feature/customer/*`)

**Files:**
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/customer/CustomerViewModels.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/customer/KatalogScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/customer/CheckoutScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/customer/PembayaranScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/customer/InvoiceScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/customer/CekStatusScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/customer/PanduanScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/navigation/WartegNavGraph.kt`
- Modify: `android-app/app/src/main/java/com/wartegpaksanam/app/MainActivity.kt`

**Interfaces:**
- Consumes: `CustomerRepository`, `UserPreferencesDataStore`, `BusinessRules`, `MediaHelper`, `WhatsAppHelper`, `ReceiptPdfPrinter`.
- Produces routes di `WartegNavGraph`: `"customer/katalog"`, `"customer/checkout"`, `"customer/pembayaran/{kode}/{token}"`, `"customer/invoice/{kode}/{token}"`, `"customer/cek-status"`, `"customer/panduan"`, dan callback masuk ke `"admin/login"` (atau `"admin/dashboard"` jika sesi valid) yang hanya terpicu oleh long-press logo/judul header Pelanggan atau ketuk 5x label versi di `PanduanScreen`.

- [ ] **Step 1: Implementasikan `CustomerViewModels.kt` (StateFlow untuk Katalog, Checkout, Pembayaran, Invoice, Cek Status)**

Pastikan keranjang menyimpan tanggal/jam pengambilan dan item di `UserPreferencesDataStore`, menyinkronkan harga terbaru saat tanggal/katalog dimuat, menghitung `totalBox` hanya dari `paket*`/`nasi` dan `totalPorsi` untuk lauk/sayur, serta memvalidasi batas stok item + sisa kuota 120 box.

- [ ] **Step 2: Implementasikan `KatalogScreen.kt` & `CheckoutScreen.kt`**

Tampilkan tanggal H+1..H+30, bar kuota 120 box, banner diskon 5% >= 80 box, filter kategori + pencarian, stepper `+/-` + input jumlah, sticky bar bawah Checkout, serta form Checkout (nama tanpa angka, WA 10–15 digit, tanggal H+1..H+30, jam 09.00–19.00 WIB, catatan).

- [ ] **Step 3: Implementasikan `PembayaranScreen.kt`, `InvoiceScreen.kt`, `CekStatusScreen.kt`, & `PanduanScreen.kt`**

- `PembayaranScreen`: salin kode & nominal, tampilkan QRIS + tombol **Simpan QRIS ke Galeri**, unggah bukti via **Kamera (`TakePicture`) atau Galeri (`PickVisualMedia`)** dengan kompresi <= 5 MB, tampilkan alasan penolakan jika `ditolak`, tombol konfirmasi WA, dan ke Invoice.
- `InvoiceScreen`: format nota garis putus-putus + tombol **Cetak / Simpan PDF** (`ReceiptPdfPrinter`) + Share.
- `CekStatusScreen`: otomatis memuat daftar pesanan dari No. WA terakhir yang tersimpan di DataStore + kartu akses cepat pesanan tersimpan lokal, serta form pencarian manual.
- `PanduanScreen` & TopAppBar Pelanggan: lengkapi alur 4 langkah, tombol buka Google Maps untuk Jl. BDN 1 Cilandak Barat, dan pintu masuk Admin tersembunyi (long-press logo/judul header atau ketuk 5x info versi).

- [ ] **Step 4: Sambungkan `WartegNavGraph.kt` & `MainActivity.kt` lalu uji kompilasi**

Run di `android-app/`: `.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```bash
git add android-app/app/src
git commit -m "feat(android): implementasi alur pelanggan katering dan akses admin tersembunyi"
```

---

### Task 8: Panel Admin Core (Login + Pengaturan Server, Dashboard, Verifikasi, Daftar Pemesan, Rekap)

**Files:**
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/AdminCoreViewModels.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/AdminShellScaffold.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/AdminLoginScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/DashboardScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/VerifikasiScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/PemesanScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/RekapScreen.kt`
- Modify: `android-app/app/src/main/java/com/wartegpaksanam/app/navigation/WartegNavGraph.kt`
- Test: `android-app/app/src/test/java/com/wartegpaksanam/app/feature/admin/AdminRulesTest.kt`

**Interfaces:**
- Consumes: `AdminRepository`, `PosRepository`, `UserPreferencesDataStore`, `WhatsAppHelper`.
- Produces in `AdminCoreViewModels.kt`: `canApprovePayment(order: OrderWithDetails): Boolean` (mengembalikan `true` hanya bila `order.buktiBayarUrl` non-null dan non-blank), serta `validNextKitchenStatuses(currentStatus: String, isPaid: Boolean): List<String>` (hanya status valid RPC: `"Sedang Dimasak"`, `"Siap Diambil"`, `"Selesai"`, `"Dibatalkan"`).

- [ ] **Step 1: Tulis unit test gagal `AdminRulesTest.kt` untuk pengaman verifikasi bukti kosong & transisi status dapur**

Uji `canApprovePayment` bernilai `false` bila `buktiBayarUrl` `null`/kosong dan `true` bila ada URL; uji `validNextKitchenStatuses` menolak `"Sedang Dimasak"` jika belum lunas dan tidak pernah memunculkan `"Dikonfirmasi"`.

- [ ] **Step 2: Jalankan test untuk memastikan gagal**

Run di `android-app/`: `.\gradlew.bat :app:testDebugUnitTest --tests "com.wartegpaksanam.app.feature.admin.AdminRulesTest"`
Expected: FAIL.

- [ ] **Step 3: Implementasikan `AdminCoreViewModels.kt`, `AdminLoginScreen.kt` (dengan dialog ubah URL Server Vercel/lokal), dan `AdminShellScaffold.kt`**

`AdminShellScaffold` menyediakan Bottom Bar 5 tab (**Beranda**, **Kasir POS**, **Verifikasi**, **Pemesan**, **Lainnya**) dan Bottom Sheet menu tambahan (Rekap, Menu Harian, Tambah Menu, Profil Saya, khusus `owner`: Pengaturan QRIS & Kelola Akun, serta tombol kembali ke Mode Pelanggan & Keluar).

- [ ] **Step 4: Implementasikan `DashboardScreen.kt`, `VerifikasiScreen.kt`, `PemesanScreen.kt`, dan `RekapScreen.kt`**

- `DashboardScreen`: tampilkan kuota katering, antrean menunggu verifikasi, stok aktif, **ringkasan omzet Fast POS hari ini**, dan pesanan terbaru.
- `VerifikasiScreen`: preview foto bukti asli (tap untuk zoom modal), nominal bersih + rincian diskon, tombol Setujui Lunas (disabled jika `!canApprovePayment(order)`), Tolak (wajib alasan), dan tombol WA notifikasi pelanggan.
- `PemesanScreen`: filter tanggal/status/cari, aksi status dapur valid, buka Invoice, dan WA notifikasi.
- `RekapScreen`: pemilih tanggal/bulan dengan segmen terpisah **Rekap Katering (Kebutuhan Masak & Omzet Katering)** dan **Rekap Kasir POS (Transaksi & Omzet Tunai/QRIS)**.

- [ ] **Step 5: Sambungkan ke `WartegNavGraph.kt` dan jalankan unit test + kompilasi**

Run di `android-app/`: `.\gradlew.bat :app:testDebugUnitTest :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```bash
git add android-app/app/src
git commit -m "feat(android): implementasi admin login, dashboard, verifikasi, pemesan, dan rekap"
```

---

### Task 9: Modul Kasir Harian Fast POS (`feature/pos/*`)

**Files:**
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/pos/FastPosViewModel.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/pos/FastPosScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/pos/PosStrukDialog.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/pos/PosHistorySheet.kt`
- Modify: `android-app/app/src/main/java/com/wartegpaksanam/app/navigation/WartegNavGraph.kt`
- Test: `android-app/app/src/test/java/com/wartegpaksanam/app/feature/pos/FastPosViewModelTest.kt`

**Interfaces:**
- Consumes: `PosRepository` (`getPosCatalog`, `createPosTransaction`, `getPosTransactions`), `AdminRepository` (`toggleMenuHarian`), `BusinessRules.calculatePosChange`, `ReceiptPdfPrinter`, `WhatsAppHelper`.
- Produces di `FastPosScreen`: grid menu dengan `tersedia_hari_ini == false` tampil abu-abu nonaktif + label `"Habis"`, mode sakelar cepat `"Atur Habis"` (memanggil `toggleMenuHarian` untuk `jakartaToday()`), pilihan `dine_in`/`bungkus`, modal pembayaran `tunai` (tombol nominal cepat + hitung kembalian) & `qris` (tampilkan QRIS merchant + konfirmasi lunas), dialog struk (`Cetak / Simpan PDF`, `Bagikan WhatsApp`, `Transaksi Baru`), serta sheet riwayat POS hari ini.

- [ ] **Step 1: Tulis unit test gagal `FastPosViewModelTest.kt`**

Uji aturan bahwa item `tersedia_hari_ini == false` tidak bisa ditambahkan ke keranjang kasir, `totalHarga` keranjang kasir dihitung murni dari item terpilih, pembayaran `tunai` memvalidasi uang kurang, dan pembayaran `qris` mengunci `kembalian = 0`.

- [ ] **Step 2: Jalankan test untuk memastikan gagal**

Run di `android-app/`: `.\gradlew.bat :app:testDebugUnitTest --tests "com.wartegpaksanam.app.feature.pos.FastPosViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implementasikan `FastPosViewModel.kt`, `FastPosScreen.kt`, `PosStrukDialog.kt`, dan `PosHistorySheet.kt`**

Pastikan saat sukses transaksi, keranjang POS dikosongkan, daftar riwayat hari ini diperbarui, dan `PosStrukDialog` langsung muncul dengan tombol cetak PDF (`ReceiptPdfPrinter.buildPosReceiptHtml`) & share WhatsApp.

- [ ] **Step 4: Sambungkan rute POS ke `WartegNavGraph.kt` lalu jalankan test & kompilasi**

Run di `android-app/`: `.\gradlew.bat :app:testDebugUnitTest :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```bash
git add android-app/app/src
git commit -m "feat(android): implementasi modul Kasir Harian Fast POS dan cetak struk"
```

---

### Task 10: Manajemen Menu, Pengaturan Owner, Profil, dan Verifikasi Akhir Build APK

**Files:**
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/AdminManageViewModels.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/MenuHarianScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/TambahMenuScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/QrisSettingsScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/AkunScreen.kt`
- Create: `android-app/app/src/main/java/com/wartegpaksanam/app/feature/admin/ProfilScreen.kt`
- Modify: `android-app/app/src/main/java/com/wartegpaksanam/app/navigation/WartegNavGraph.kt`

**Interfaces:**
- Consumes: `AdminRepository`, `MediaHelper` (Kamera/Galeri upload foto menu, QRIS, & avatar).
- Produces rute admin lanjutan di `WartegNavGraph.kt`: `"admin/menu-harian"`, `"admin/tambah-menu"`, `"admin/qris"` (Owner-only guard di UI + server 403), `"admin/akun"` (Owner-only guard di UI + server 403), `"admin/profil"`.

- [ ] **Step 1: Implementasikan `AdminManageViewModels.kt` beserta 5 layar manajemen (`MenuHarianScreen`, `TambahMenuScreen`, `QrisSettingsScreen`, `AkunScreen`, `ProfilScreen`)**

Pastikan unggah gambar di `TambahMenuScreen`, `QrisSettingsScreen`, dan `ProfilScreen` mendukung pilih dari Kamera atau Galeri, memvalidasi role `"owner"` pada navigasi menuju `QrisSettingsScreen` & `AkunScreen`, dan memperbarui state sesi profil di DataStore setelah `PATCH /api/admin/profile`.

- [ ] **Step 2: Sambungkan seluruh rute ke `WartegNavGraph.kt` dan verifikasi tidak ada rute placeholder/kosong**

Periksa seluruh item navigasi di `AdminShellScaffold` dan `CustomerNavbar` mengarah ke layar nyata.

- [ ] **Step 3: Jalankan verifikasi penuh Backend Next.js + Android Unit Tests + Build Debug APK**

Run di `Project-RPL-Warteg-Catering/`:
`npm test && npm run typecheck && npm run build`
Expected: Semua unit test Vitest lulus, typecheck 0 error, `next build` sukses.

Run di `Project-RPL-Warteg-Catering/android-app/`:
`.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`
Expected: `BUILD SUCCESSFUL` dan file `android-app/app/build/outputs/apk/debug/app-debug.apk` terbentuk.

- [ ] **Step 4: Commit akhir**

```bash
git add android-app/app/src
git commit -m "feat(android): lengkapi manajemen menu, pengaturan owner, profil, dan verifikasi Debug APK"
```

---

## Catatan Aktivasi Setelah Implementasi Selesai

1. Jalankan skrip SQL `supabase/migrations/20261210_fast_pos.sql` di **Supabase SQL Editor** agar tabel `transaksi_pos`, `detail_transaksi_pos`, dan RPC `buat_transaksi_pos` aktif di database.
2. Deploy pembaruan Next.js ke **Vercel** (`vercel --prod`) agar dukungan Bearer token dan endpoint `/api/admin/pos/*` tersedia pada URL produksi `https://project-rpl-warteg-catering.vercel.app`.
3. Instal `android-app/app/build/outputs/apk/debug/app-debug.apk` ke HP Android atau Android Emulator (atau ubah Server URL di dialog pengaturan login ke `http://10.0.2.2:3000` saat menguji terhadap `npm run dev` lokal).
