"use client";

import Link from "next/link";
import { useEffect, useMemo, useState } from "react";
import { Empty, Loading, Notice } from "@/components/ui/Notice";
import { useCart } from "@/context/CartContext";
import { getMaxPickupDateISO, getMinPickupDateISO } from "@/lib/business-rules";
import { WARTEG_CONFIG } from "@/lib/config";
import { formatRupiah, formatTanggalIndo, formatTanggalSingkat } from "@/lib/format";
import type { CatalogMenuItem, DailyQuotaInfo } from "@/lib/supabase/types";

interface HomeCatalogClientProps {
  initialTanggal: string;
  initialQuota: DailyQuotaInfo;
  initialMenus: CatalogMenuItem[];
}

export function HomeCatalogClient({
  initialTanggal,
  initialQuota,
  initialMenus,
}: HomeCatalogClientProps) {
  const {
    items,
    tanggalAmbil,
    pricing,
    hydrated,
    setTanggalAmbil,
    setItemQuantity,
    incrementItem,
    decrementItem,
    syncCatalogPrices,
  } = useCart();

  const [quota, setQuota] = useState<DailyQuotaInfo>(initialQuota);
  const [menus, setMenus] = useState<CatalogMenuItem[]>(initialMenus);
  const [activeCategory, setActiveCategory] = useState<string>("semua");
  const [loadingDate, setLoadingDate] = useState(false);
  const [fetchError, setFetchError] = useState<string | null>(null);

  const minDate = useMemo(() => getMinPickupDateISO(), []);
  const maxDate = useMemo(() => getMaxPickupDateISO(), []);

  useEffect(() => {
    if (!hydrated) return;
    if (tanggalAmbil === initialTanggal && menus.length > 0 && quota.tanggal === tanggalAmbil) {
      return;
    }

    let cancelled = false;
    setLoadingDate(true);
    setFetchError(null);

    fetch(`/api/catalog?tanggal=${encodeURIComponent(tanggalAmbil)}`)
      .then((r) => r.json())
      .then((json) => {
        if (cancelled) return;
        if (!json.ok) {
          setFetchError(json.pesan || "Gagal memuat kuota dan katalog untuk tanggal ini.");
          return;
        }
        setQuota(json.quota);
        setMenus(json.menus);
        syncCatalogPrices(json.menus);
      })
      .catch(() => {
        if (!cancelled) {
          setFetchError("Koneksi terputus saat memuat kuota harian.");
        }
      })
      .finally(() => {
        if (!cancelled) setLoadingDate(false);
      });

    return () => {
      cancelled = true;
    };
  }, [tanggalAmbil, hydrated, initialTanggal, menus.length, quota.tanggal, syncCatalogPrices]);

  const cartQtyMap = useMemo(() => {
    const map = new Map<number, number>();
    for (const it of items) {
      map.set(it.menu_id, it.jumlah);
    }
    return map;
  }, [items]);

  const visibleMenus = useMemo(() => {
    return menus.filter((m) => {
      if (!m.aktif || !m.tersedia_hari_ini) return false;
      if (activeCategory === "semua") return true;
      if (activeCategory === "paket") return m.kategori.toLowerCase().startsWith("paket");
      return m.kategori.toLowerCase() === activeCategory;
    });
  }, [menus, activeCategory]);

  const quotaAfterCart = Math.max(0, quota.sisa - pricing.totalBox);
  const isOverQuota = pricing.totalBox > quota.sisa;
  const isBelowMin = pricing.totalBox > 0 && pricing.totalBox < WARTEG_CONFIG.MINIMAL_BOX;

  const handleAdd = (m: CatalogMenuItem, step = 1) => {
    const current = cartQtyMap.get(m.id) ?? 0;
    const maxForItem = Math.min(m.sisa_stok_hari_ini, quota.sisa - (pricing.totalBox - current));
    if (maxForItem <= 0) return;
    const target = Math.min(current + step, maxForItem);
    setItemQuantity(
      {
        menu_id: m.id,
        nama: m.nama,
        harga: m.harga,
        kategori: m.kategori,
        unit: m.unit,
        foto_url: m.foto_url,
      },
      target
    );
  };

  return (
    <div>
      {/* Bagian pembuka: 1 kolom ringkas di HP, 2 kolom asimetris di desktop */}
      <section className="border-b border-rule bg-cream">
        <div className="wrap py-6 sm:py-9 lg:py-12">
          <div className="grid gap-6 lg:grid-cols-12 lg:items-start lg:gap-10">
            <div className="lg:col-span-7">
              <h1 className="h-display text-ink">
                Katering Nasi Box Khas Warteg, Siap Diambil Tepat Waktu.
              </h1>
              <p className="mt-3 max-w-xl text-base text-ink-soft">
                Masakan rumahan {WARTEG_CONFIG.NAMA_WARTEG} untuk rapat, syukuran, dan makan siang
                kantor. Minimal {WARTEG_CONFIG.MINIMAL_BOX} box, pesan paling lambat H-1 tanpa bikin
                akun, dan diskon {WARTEG_CONFIG.PERSEN_DISKON}% otomatis mulai{" "}
                {WARTEG_CONFIG.MIN_BOX_DISKON} box.
              </p>

              {/* Ringkasan ketentuan nyata (tanpa ikon dekoratif atau klaim fiktif) */}
              <dl className="mt-5 grid grid-cols-2 gap-3 border-y border-rule py-3.5 text-sm sm:grid-cols-3">
                <div>
                  <dt className="text-xs font-semibold text-ink-soft">Batas pesanan</dt>
                  <dd className="mt-0.5 font-extrabold text-ink">
                    {WARTEG_CONFIG.MINIMAL_BOX} s.d. {WARTEG_CONFIG.KAPASITAS_HARIAN} box/hari
                  </dd>
                </div>
                <div>
                  <dt className="text-xs font-semibold text-ink-soft">Pengambilan</dt>
                  <dd className="mt-0.5 font-extrabold text-ink">
                    Ambil mandiri ({WARTEG_CONFIG.JAM_BUKA} s.d. {WARTEG_CONFIG.JAM_TUTUP})
                  </dd>
                </div>
                <div className="col-span-2 sm:col-span-1">
                  <dt className="text-xs font-semibold text-ink-soft">Potongan rombongan</dt>
                  <dd className="mt-0.5 font-extrabold text-ok">
                    Diskon {WARTEG_CONFIG.PERSEN_DISKON}% mulai {WARTEG_CONFIG.MIN_BOX_DISKON} box
                  </dd>
                </div>
              </dl>

              <div className="mt-5 flex flex-wrap gap-2.5">
                <a href="#katalog" className="btn btn-primary w-full sm:w-auto">
                  Pilih Menu Katering
                </a>
                <Link href="/cek-status" className="btn btn-secondary w-full sm:w-auto">
                  Cek Status Pesanan
                </Link>
              </div>
            </div>

            {/* Fokus utama kanan/bawah: Cek kuota harian & pilih tanggal pengambilan */}
            <div className="card card-pad lg:col-span-5">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <h2 className="h-sec text-ink">Cek Kuota Dapur Harian</h2>
                  <p className="mt-0.5 text-sm text-ink-soft">
                    Tanggal terpilih terbawa otomatis ke checkout.
                  </p>
                </div>
                <span
                  className={`badge ${
                    quota.sisa >= WARTEG_CONFIG.MINIMAL_BOX ? "badge-ok" : "badge-bad"
                  }`}
                >
                  {quota.sisa >= WARTEG_CONFIG.MINIMAL_BOX ? "Tersedia" : "Hampir penuh"}
                </span>
              </div>

              <div className="mt-4">
                <label htmlFor="pickup-date-home" className="label">
                  Tanggal Pengambilan (H+1 s.d. H+{WARTEG_CONFIG.MAKS_HARI_KE})
                </label>
                <input
                  id="pickup-date-home"
                  type="date"
                  min={minDate}
                  max={maxDate}
                  value={tanggalAmbil}
                  onChange={(e) => setTanggalAmbil(e.target.value)}
                  className="field font-bold"
                />
                <p className="hint">{formatTanggalIndo(tanggalAmbil)}</p>
              </div>

              <hr className="nota-rule" />

              <div className="flex items-baseline justify-between gap-3">
                <div>
                  <span className="block text-xs font-semibold text-ink-soft">Sisa kuota</span>
                  <p className="num text-2xl font-extrabold text-ink sm:text-3xl">
                    {loadingDate ? "..." : quota.sisa}{" "}
                    <span className="text-sm font-semibold text-ink-soft">
                      dari {quota.kapasitas} box
                    </span>
                  </p>
                </div>
                <p className="num text-right text-sm font-semibold text-ink-soft">
                  Terpesan <strong className="text-ink">{quota.terpakai} box</strong>
                </p>
              </div>

              <div
                className="mt-2.5 h-2 w-full overflow-hidden rounded-ctl bg-sand"
                role="progressbar"
                aria-label="Persentase kuota terpakai"
                aria-valuenow={quota.terpakai}
                aria-valuemin={0}
                aria-valuemax={quota.kapasitas}
              >
                <div
                  className={`h-full transition-all duration-300 ${
                    quota.persen >= 90 ? "bg-bad" : "bg-ok"
                  }`}
                  style={{ width: `${Math.min(100, quota.persen)}%` }}
                />
              </div>

              {fetchError && (
                <div className="mt-3">
                  <Notice tone="bad">{fetchError}</Notice>
                </div>
              )}
            </div>
          </div>
        </div>
      </section>

      {/* Katalog menu & panel keranjang samping di desktop */}
      <section id="katalog" className="wrap py-7 sm:py-10">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <h2 className="h-page text-ink">Katalog Menu</h2>
            <p className="mt-1 text-sm text-ink-soft">
              Jadwal{" "}
              <strong className="text-ink">{formatTanggalSingkat(tanggalAmbil)}</strong>. Pilih
              menu minimal {WARTEG_CONFIG.MINIMAL_BOX} box.
            </p>
          </div>
        </div>

        {/* Tab kategori: gulir horizontal mulus di HP, tidak membungkus berantakan */}
        <div
          className="-mx-4 mt-4 flex gap-2 overflow-x-auto px-4 pb-1 sm:mx-0 sm:flex-wrap sm:overflow-visible sm:px-0"
          role="tablist"
          aria-label="Filter kategori menu"
        >
          {WARTEG_CONFIG.KATEGORI_LIST.map((cat) => {
            const active = activeCategory === cat.key;
            return (
              <button
                key={cat.key}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => setActiveCategory(cat.key)}
                className={`btn shrink-0 ${active ? "btn-ink" : "btn-secondary"}`}
              >
                {cat.label}
              </button>
            );
          })}
        </div>

        {/* Ringkasan keranjang cepat di HP saat sudah ada pesanan (tidak menumpuk dengan bar bawah) */}
        {pricing.totalBox > 0 && (
          <div className="mt-4 rounded-card border border-rule bg-sand p-3.5 lg:hidden">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <p className="num text-sm font-extrabold text-ink">
                  {pricing.totalBox} box dipilih, total {formatRupiah(pricing.nominalBayar)}
                </p>
                <p className="text-xs text-ink-soft">
                  {isOverQuota
                    ? `Melebihi sisa kuota (${quota.sisa} box). Kurangi jumlah pesanan.`
                    : isBelowMin
                    ? `Tambah ${WARTEG_CONFIG.MINIMAL_BOX - pricing.totalBox} box lagi untuk minimal 10 box.`
                    : pricing.diskon > 0
                    ? `Hemat ${formatRupiah(pricing.diskon)} (diskon 5%).`
                    : `Tambah ${pricing.boxNeededForDiscount} box lagi untuk diskon 5%.`}
                </p>
              </div>
              <Link href="/checkout" className="btn btn-primary w-full sm:w-auto">
                Lanjut Checkout
              </Link>
            </div>
          </div>
        )}

        <div className="mt-5 grid gap-6 lg:grid-cols-12">
          {/* Daftar menu: 1 kolom kompak di HP, 2 kolom di tablet & desktop */}
          <div className="lg:col-span-8">
            {loadingDate && menus.length === 0 ? (
              <Loading>Memuat daftar menu...</Loading>
            ) : visibleMenus.length === 0 ? (
              <Empty>
                Tidak ada menu tersedia pada kategori atau tanggal ini. Pilih kategori lain atau
                ubah tanggal pengambilan.
              </Empty>
            ) : (
              <div className="grid gap-3 sm:grid-cols-2 sm:gap-4">
                {visibleMenus.map((menu, index) => {
                  const qty = cartQtyMap.get(menu.id) ?? 0;
                  const soldOut = menu.sisa_stok_hari_ini <= 0 || quota.sisa <= 0;
                  const maxAllowed = Math.min(
                    menu.sisa_stok_hari_ini,
                    quota.sisa - (pricing.totalBox - qty)
                  );
                  const isFirst = index === 0;

                  return (
                    <article
                      key={menu.id}
                      className={`card flex flex-col overflow-hidden ${
                        qty > 0 ? "border-accent" : ""
                      }`}
                    >
                      {/* Di HP: baris horizontal (foto 96px kiri, info kanan) agar padat & hemat guliran;
                          mulai sm: foto lebar di atas */}
                      <div className="flex gap-3 p-3 sm:block sm:p-0">
                        <div className="h-24 w-24 shrink-0 overflow-hidden rounded-ctl bg-sand sm:aspect-[16/10] sm:h-auto sm:w-full sm:rounded-none">
                          {/* eslint-disable-next-line @next/next/no-img-element */}
                          <img
                            src={menu.foto_url}
                            alt={menu.nama}
                            width={480}
                            height={300}
                            loading={isFirst ? "eager" : "lazy"}
                            fetchPriority={isFirst ? "high" : undefined}
                            className="h-full w-full object-cover"
                          />
                        </div>

                        <div className="flex min-w-0 flex-1 flex-col sm:p-4 sm:pb-0">
                          <div className="flex items-start justify-between gap-2">
                            <h3 className="text-base font-extrabold leading-snug text-ink">
                              {menu.nama}
                            </h3>
                            <span className={`badge shrink-0 ${soldOut ? "badge-bad" : "badge-neutral"}`}>
                              {soldOut ? "Habis" : `Stok ${menu.sisa_stok_hari_ini}`}
                            </span>
                          </div>
                          {menu.deskripsi && (
                            <p className="mt-1 line-clamp-2 text-sm text-ink-soft">
                              {menu.deskripsi}
                            </p>
                          )}
                          <p className="num mt-2 text-base font-extrabold text-ink">
                            {formatRupiah(menu.harga)}{" "}
                            <span className="text-xs font-semibold text-ink-soft">
                              / {menu.unit}
                            </span>
                          </p>
                        </div>
                      </div>

                      {/* Kontrol kuantitas: target ketuk >= 44px, jarak antar tombol jelas */}
                      <div className="mt-auto border-t border-rule p-3 sm:p-4 sm:pt-3">
                        {qty === 0 ? (
                          <div className="flex gap-2">
                            <button
                              type="button"
                              disabled={soldOut || maxAllowed <= 0}
                              onClick={() => handleAdd(menu, Math.min(10, maxAllowed))}
                              className="btn btn-primary flex-1"
                            >
                              Tambah {Math.min(10, Math.max(1, maxAllowed))} {menu.unit}
                            </button>
                            <button
                              type="button"
                              disabled={soldOut || maxAllowed <= 0}
                              onClick={() => handleAdd(menu, 1)}
                              className="btn btn-secondary"
                              aria-label={`Tambah 1 ${menu.nama}`}
                            >
                              +1
                            </button>
                          </div>
                        ) : (
                          <div className="flex items-center justify-between gap-2">
                            <button
                              type="button"
                              onClick={() => decrementItem(menu.id, 1)}
                              className="btn btn-secondary"
                              aria-label={`Kurangi 1 ${menu.nama}`}
                            >
                              −
                            </button>
                            <label className="sr-only" htmlFor={`qty-${menu.id}`}>
                              Jumlah {menu.nama}
                            </label>
                            <input
                              id={`qty-${menu.id}`}
                              type="number"
                              inputMode="numeric"
                              min={0}
                              max={maxAllowed}
                              value={qty}
                              onChange={(e) => {
                                const val = parseInt(e.target.value || "0", 10);
                                setItemQuantity(
                                  {
                                    menu_id: menu.id,
                                    nama: menu.nama,
                                    harga: menu.harga,
                                    kategori: menu.kategori,
                                    unit: menu.unit,
                                    foto_url: menu.foto_url,
                                  },
                                  Math.min(isNaN(val) ? 0 : val, maxAllowed)
                                );
                              }}
                              className="field num max-w-24 text-center font-extrabold [appearance:textfield] [&::-webkit-inner-spin-button]:appearance-none [&::-webkit-outer-spin-button]:appearance-none"
                            />
                            <button
                              type="button"
                              disabled={qty >= maxAllowed}
                              onClick={() =>
                                incrementItem(
                                  {
                                    menu_id: menu.id,
                                    nama: menu.nama,
                                    harga: menu.harga,
                                    kategori: menu.kategori,
                                    unit: menu.unit,
                                    foto_url: menu.foto_url,
                                  },
                                  1
                                )
                              }
                              className="btn btn-primary"
                              aria-label={`Tambah 1 ${menu.nama}`}
                            >
                              +
                            </button>
                          </div>
                        )}
                      </div>
                    </article>
                  );
                })}
              </div>
            )}
          </div>

          {/* Panel Keranjang bergaya nota fisik di sisi kanan layar lebar (lg ke atas) */}
          <aside className="hidden lg:col-span-4 lg:block lg:self-start lg:sticky lg:top-20">
            <div className="card card-pad">
              <div className="flex items-center justify-between gap-2">
                <h2 className="h-sec text-ink">Keranjang Katering</h2>
                <span className="badge badge-neutral">Ambil Mandiri</span>
              </div>
              <p className="mt-1 text-xs font-semibold text-ink-soft">
                Jadwal: {formatTanggalSingkat(tanggalAmbil)} (sisa {quotaAfterCart} box)
              </p>

              <hr className="nota-rule" />

              {items.length === 0 ? (
                <p className="py-6 text-center text-sm text-ink-soft">
                  Belum ada menu dipilih. Pilih minimal {WARTEG_CONFIG.MINIMAL_BOX} box di sebelah
                  kiri.
                </p>
              ) : (
                <>
                  <ul className="space-y-2 text-sm">
                    {items.map((it) => (
                      <li key={it.menu_id} className="leader">
                        <span className="font-semibold text-ink">
                          {it.jumlah}x {it.nama}
                        </span>
                        <span className="leader-dots" aria-hidden="true" />
                        <span className="num shrink-0 font-bold text-ink">
                          {formatRupiah(it.harga * it.jumlah)}
                        </span>
                      </li>
                    ))}
                  </ul>

                  <hr className="nota-rule" />

                  <div className="space-y-1.5 text-sm">
                    <div className="flex justify-between text-ink-soft">
                      <span>Subtotal ({pricing.totalBox} box)</span>
                      <strong className="num text-ink">{formatRupiah(pricing.subtotal)}</strong>
                    </div>
                    <div className="flex justify-between text-ok">
                      <span>Diskon 5% (mulai 80 box)</span>
                      <strong className="num">
                        {pricing.diskon > 0 ? `-${formatRupiah(pricing.diskon)}` : "Rp 0"}
                      </strong>
                    </div>
                    <div className="flex justify-between pt-2 text-base font-extrabold text-ink">
                      <span>Total Tagihan</span>
                      <span className="num">{formatRupiah(pricing.nominalBayar)}</span>
                    </div>
                  </div>

                  {isOverQuota && (
                    <div className="mt-3">
                      <Notice tone="bad">
                        Pesanan melebihi sisa kuota ({quota.sisa} box).
                      </Notice>
                    </div>
                  )}
                  {isBelowMin && (
                    <div className="mt-3">
                      <Notice tone="warn">
                        Tambah {WARTEG_CONFIG.MINIMAL_BOX - pricing.totalBox} box lagi untuk
                        mencapai minimal {WARTEG_CONFIG.MINIMAL_BOX} box.
                      </Notice>
                    </div>
                  )}
                  {!isOverQuota && !isBelowMin && !pricing.isDiscountEligible && (
                    <p className="mt-3 text-xs text-ink-soft">
                      Tambah {pricing.boxNeededForDiscount} box lagi untuk potongan 5%.
                    </p>
                  )}

                  <Link
                    href="/checkout"
                    className={`btn btn-block mt-4 ${isOverQuota ? "btn-secondary" : "btn-primary"}`}
                  >
                    Lanjut ke Checkout
                  </Link>
                </>
              )}
            </div>
          </aside>
        </div>

        {/* Catatan operasional pengambilan di bagian bawah (ringkas, bukan 3 kartu template) */}
        <div className="mt-10 rounded-card border border-rule bg-sand p-4 sm:flex sm:items-center sm:justify-between sm:gap-6 sm:p-5">
          <div>
            <h2 className="h-sec text-ink">Pengambilan Mandiri di Warteg</h2>
            <p className="mt-1 text-sm text-ink-soft">
              Seluruh pesanan diambil langsung di {WARTEG_CONFIG.ALAMAT} pukul{" "}
              {WARTEG_CONFIG.JAM_BUKA} s.d. {WARTEG_CONFIG.JAM_TUTUP} WIB. Nota fisik asli
              diserahkan saat pengambilan.
            </p>
          </div>
          <Link href="/cara-pemesanan" className="btn btn-secondary mt-3 w-full shrink-0 sm:mt-0 sm:w-auto">
            Baca Panduan Pesan
          </Link>
        </div>
      </section>
    </div>
  );
}
