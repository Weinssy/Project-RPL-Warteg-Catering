"use client";

import Link from "next/link";
import { useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  ArrowRight,
  Calendar,
  CheckCircle2,
  Clock,
  MapPin,
  Minus,
  Plus,
  ShoppingBag,
  Sparkles,
  Tag,
} from "lucide-react";
import { useCart } from "@/context/CartContext";
import { getMaxPickupDateISO, getMinPickupDateISO } from "@/lib/business-rules";
import { WARTEG_CONFIG } from "@/lib/config";
import { formatRupiah, formatTanggalIndo } from "@/lib/format";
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

  // Sinkronkan katalog ketika tanggal di CartContext berubah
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
          setFetchError(json.pesan || "Gagal memuat kuota & katalog untuk tanggal ini.");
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

  // Menu aktif & tersedia pada tanggal terpilih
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
    <div className="pb-28">
      {/* HERO SECTION */}
      <section className="border-b border-[#eadfd3] bg-gradient-to-b from-[#fff8f5] to-[#faf7f2]">
        <div className="mx-auto grid max-w-[1180px] items-center gap-8 px-4 py-10 sm:px-6 lg:grid-cols-12 lg:py-14">
          <div className="lg:col-span-7">
            <div className="inline-flex items-center gap-2 rounded-full border border-[#f5d0bf] bg-white px-3.5 py-1.5 text-xs font-bold text-[#9e3700] shadow-xs">
              <Sparkles className="h-3.5 w-3.5" />
              <span>Voucher Diskon 5% Otomatis untuk Pesanan ≥ {WARTEG_CONFIG.MIN_BOX_DISKON} Box</span>
            </div>

            <h1 className="mt-4 text-3xl font-extrabold tracking-tight text-[#231815] sm:text-4xl lg:text-[44px] lg:leading-[1.15]">
              Katering Nasi Box Rumahan,{" "}
              <span className="text-[#9e3700]">Siap Ambil Tepat Waktu.</span>
            </h1>

            <p className="mt-4 max-w-2xl text-base leading-relaxed text-[#68544b]">
              Pre-order katering harian langsung dari dapur{" "}
              <strong className="text-[#231815]">{WARTEG_CONFIG.NAMA_WARTEG}</strong> tanpa perlu
              bikin akun. Kapasitas dapur transparan{" "}
              <strong className="text-[#231815]">{WARTEG_CONFIG.KAPASITAS_HARIAN} box/hari</strong>,
              minimal {WARTEG_CONFIG.MINIMAL_BOX} box, pesan minimal H-1, dan ambil mandiri di
              lokasi warteg.
            </p>

            <div className="mt-6 flex flex-wrap items-center gap-3">
              <a
                href="#katalog"
                className="inline-flex items-center gap-2 rounded-xl bg-[#9e3700] px-5 py-3 text-sm font-bold text-white shadow-sm transition-colors hover:bg-[#832600]"
              >
                <span>Pilih Menu & Cek Kuota</span>
                <ArrowRight className="h-4 w-4" />
              </a>
              <Link
                href="/cek-status"
                className="inline-flex items-center gap-2 rounded-xl border border-[#eadfd3] bg-white px-5 py-3 text-sm font-bold text-[#231815] transition-colors hover:bg-[#f4f3f1]"
              >
                Cek Status Pesanan
              </Link>
            </div>

            <div className="mt-6 flex flex-wrap gap-x-6 gap-y-2 text-xs font-medium text-[#68544b]">
              <span className="inline-flex items-center gap-1.5">
                <MapPin className="h-4 w-4 text-[#9e3700]" />
                Self-Pickup: Cilandak Barat, Jaksel
              </span>
              <span className="inline-flex items-center gap-1.5">
                <Clock className="h-4 w-4 text-[#9e3700]" />
                Jam Ambil {WARTEG_CONFIG.JAM_BUKA} – {WARTEG_CONFIG.JAM_TUTUP} WIB
              </span>
              <span className="inline-flex items-center gap-1.5">
                <Tag className="h-4 w-4 text-[#9e3700]" />
                Minimal {WARTEG_CONFIG.MINIMAL_BOX} Box • Tanpa Login
              </span>
            </div>
          </div>

          {/* LIVE QUOTA WIDGET CARD */}
          <div className="lg:col-span-5">
            <div className="rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-[0_12px_36px_rgba(158,55,0,0.08)] sm:p-6">
              <div className="flex items-center justify-between gap-2">
                <div>
                  <p className="text-xs font-bold uppercase tracking-wider text-[#9e3700]">
                    Cek Kuota Dapur Real-Time
                  </p>
                  <h2 className="mt-0.5 text-lg font-extrabold text-[#231815]">
                    Kapasitas {WARTEG_CONFIG.KAPASITAS_HARIAN} Box / Hari
                  </h2>
                </div>
                <span
                  className={`rounded-full px-3 py-1 text-xs font-extrabold ${
                    quota.sisa >= WARTEG_CONFIG.MINIMAL_BOX
                      ? "bg-[#e8f5e9] text-[#1b6e44]"
                      : "bg-[#ffdad6] text-[#ba1a1a]"
                  }`}
                >
                  {quota.sisa >= WARTEG_CONFIG.MINIMAL_BOX ? "Tersedia" : "Hampir Penuh / Penuh"}
                </span>
              </div>

              <div className="mt-4">
                <label
                  htmlFor="pickup-date-home"
                  className="mb-1.5 flex items-center gap-1.5 text-xs font-bold text-[#68544b]"
                >
                  <Calendar className="h-3.5 w-3.5 text-[#9e3700]" />
                  Pilih Tanggal Pengambilan (H+1 s/d H+30)
                </label>
                <input
                  id="pickup-date-home"
                  type="date"
                  min={minDate}
                  max={maxDate}
                  value={tanggalAmbil}
                  onChange={(e) => setTanggalAmbil(e.target.value)}
                  className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf7f2] px-3.5 py-2.5 text-sm font-bold text-[#231815] focus:border-[#9e3700] focus:bg-white focus:outline-none"
                />
                <p className="mt-1 text-xs text-[#68544b]">{formatTanggalIndo(tanggalAmbil)}</p>
              </div>

              <div className="mt-4 rounded-xl bg-[#faf7f2] p-4">
                <div className="flex items-end justify-between">
                  <div>
                    <span className="text-xs font-semibold text-[#68544b]">Sisa Kuota Tersedia</span>
                    <div className="text-3xl font-extrabold tabular-nums text-[#231815]">
                      {loadingDate ? "..." : quota.sisa}{" "}
                      <span className="text-sm font-bold text-[#68544b]">
                        / {quota.kapasitas} box
                      </span>
                    </div>
                  </div>
                  <div className="text-right text-xs font-semibold text-[#68544b]">
                    Terpesan: <strong className="text-[#231815]">{quota.terpakai} box</strong>
                  </div>
                </div>

                <div className="mt-3 h-2.5 w-full overflow-hidden rounded-full bg-[#eadfd3]">
                  <div
                    className={`h-full rounded-full transition-all duration-300 ${
                      quota.persen >= 90 ? "bg-[#ba1a1a]" : "bg-[#9e3700]"
                    }`}
                    style={{ width: `${Math.min(100, quota.persen)}%` }}
                  />
                </div>
              </div>

              {fetchError && (
                <div className="mt-3 flex items-center gap-2 rounded-xl bg-[#ffdad6] px-3 py-2 text-xs font-semibold text-[#ba1a1a]">
                  <AlertCircle className="h-4 w-4 shrink-0" />
                  <span>{fetchError}</span>
                </div>
              )}

              <p className="mt-3 text-xs leading-relaxed text-[#68544b]">
                Tanggal yang Anda pilih di sini otomatis tersimpan saat menuju halaman{" "}
                <strong className="text-[#231815]">Checkout</strong>.
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* CATALOG / MEAL BUILDER SECTION */}
      <section id="katalog" className="mx-auto max-w-[1180px] px-4 pt-10 sm:px-6">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
          <div>
            <h2 className="text-2xl font-extrabold tracking-tight text-[#231815]">
              Katalog Menu Katering
            </h2>
            <p className="mt-1 text-sm text-[#68544b]">
              Menampilkan menu tersedia untuk{" "}
              <strong className="text-[#231815]">{formatTanggalIndo(tanggalAmbil)}</strong>. Pilih
              kombinasi menu minimal {WARTEG_CONFIG.MINIMAL_BOX} box.
            </p>
          </div>

          {/* Category Tabs */}
          <div className="flex flex-wrap gap-1.5" role="tablist" aria-label="Filter kategori menu">
            {WARTEG_CONFIG.KATEGORI_LIST.map((cat) => {
              const active = activeCategory === cat.key;
              return (
                <button
                  key={cat.key}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => setActiveCategory(cat.key)}
                  className={`rounded-xl px-3.5 py-2 text-xs font-bold transition-colors ${
                    active
                      ? "bg-[#9e3700] text-white shadow-xs"
                      : "border border-[#eadfd3] bg-white text-[#68544b] hover:bg-[#f4f3f1] hover:text-[#231815]"
                  }`}
                >
                  {cat.label}
                </button>
              );
            })}
          </div>
        </div>

        {/* Discount progress banner */}
        <div className="mt-5 rounded-2xl border border-[#f5d0bf] bg-[#fff8f5] px-4 py-3 text-sm">
          {pricing.isDiscountEligible ? (
            <div className="flex items-center gap-2 font-bold text-[#1b6e44]">
              <CheckCircle2 className="h-5 w-5 shrink-0" />
              <span>
                Selamat! Pesanan Anda ({pricing.totalBox} box) mendapatkan Voucher Diskon 5% sebesar{" "}
                <strong>{formatRupiah(pricing.diskon)}</strong>.
              </span>
            </div>
          ) : (
            <div className="flex flex-wrap items-center justify-between gap-2 text-[#7f2b00]">
              <span className="font-semibold">
                Pesan minimal <strong>{WARTEG_CONFIG.MIN_BOX_DISKON} box</strong> dalam 1 transaksi
                untuk potongan otomatis <strong>5%</strong>!
              </span>
              <span className="rounded-lg bg-white px-2.5 py-1 text-xs font-extrabold text-[#9e3700]">
                Kurang {pricing.boxNeededForDiscount} box lagi
              </span>
            </div>
          )}
        </div>

        {/* Menu Grid */}
        {visibleMenus.length === 0 ? (
          <div className="mt-8 rounded-2xl border border-[#eadfd3] bg-white p-10 text-center">
            <p className="text-base font-bold text-[#231815]">
              Tidak ada menu tersedia pada kategori atau tanggal ini.
            </p>
            <p className="mt-1 text-sm text-[#68544b]">
              Silakan pilih kategori lain atau ubah tanggal pengambilan.
            </p>
          </div>
        ) : (
          <div className="mt-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {visibleMenus.map((menu) => {
              const qty = cartQtyMap.get(menu.id) ?? 0;
              const soldOut = menu.sisa_stok_hari_ini <= 0 || quota.sisa <= 0;
              const maxAllowed = Math.min(
                menu.sisa_stok_hari_ini,
                quota.sisa - (pricing.totalBox - qty)
              );

              return (
                <article
                  key={menu.id}
                  className={`flex flex-col overflow-hidden rounded-2xl border bg-white transition-shadow ${
                    qty > 0
                      ? "border-[#9e3700] shadow-[0_8px_24px_rgba(158,55,0,0.12)]"
                      : "border-[#eadfd3] shadow-xs hover:shadow-md"
                  }`}
                >
                  <div className="relative aspect-[16/10] w-full overflow-hidden bg-[#f4f3f1]">
                    {/* eslint-disable-next-line @next/next/no-img-element */}
                    <img
                      src={menu.foto_url}
                      alt={menu.nama}
                      className="h-full w-full object-cover"
                      loading="lazy"
                    />
                    <span className="absolute left-3 top-3 rounded-lg bg-[#231815]/80 px-2.5 py-1 text-[11px] font-bold uppercase tracking-wide text-white backdrop-blur-xs">
                      {menu.kategori}
                    </span>
                    <span
                      className={`absolute right-3 top-3 rounded-lg px-2.5 py-1 text-[11px] font-bold ${
                        soldOut
                          ? "bg-[#ba1a1a] text-white"
                          : "bg-white/95 text-[#231815] shadow-xs"
                      }`}
                    >
                      {soldOut ? "Habis" : `Stok: ${menu.sisa_stok_hari_ini}`}
                    </span>
                  </div>

                  <div className="flex flex-1 flex-col p-4">
                    <h3 className="text-base font-extrabold text-[#231815]">{menu.nama}</h3>
                    {menu.deskripsi && (
                      <p className="mt-1 line-clamp-2 text-xs leading-relaxed text-[#68544b]">
                        {menu.deskripsi}
                      </p>
                    )}

                    <div className="mt-auto pt-4">
                      <div className="flex items-baseline justify-between">
                        <span className="text-lg font-extrabold text-[#9e3700]">
                          {formatRupiah(menu.harga)}
                        </span>
                        <span className="text-xs font-medium text-[#68544b]">/ {menu.unit}</span>
                      </div>

                      <div className="mt-3 flex items-center justify-between gap-2">
                        {qty === 0 ? (
                          <div className="flex w-full gap-2">
                            <button
                              type="button"
                              disabled={soldOut || maxAllowed <= 0}
                              onClick={() => handleAdd(menu, Math.min(10, maxAllowed))}
                              className="flex-1 rounded-xl bg-[#9e3700] px-3 py-2.5 text-xs font-bold text-white transition-colors hover:bg-[#832600] disabled:cursor-not-allowed disabled:bg-[#d6c8bc]"
                            >
                              + Tambah {Math.min(10, Math.max(1, maxAllowed))} {menu.unit}
                            </button>
                            <button
                              type="button"
                              disabled={soldOut || maxAllowed <= 0}
                              onClick={() => handleAdd(menu, 1)}
                              className="rounded-xl border border-[#eadfd3] bg-[#faf7f2] px-3 py-2.5 text-xs font-bold text-[#231815] hover:bg-[#efeeeb] disabled:cursor-not-allowed disabled:opacity-50"
                              aria-label={`Tambah 1 ${menu.nama}`}
                            >
                              +1
                            </button>
                          </div>
                        ) : (
                          <div className="flex w-full items-center justify-between gap-2 rounded-xl border border-[#9e3700]/30 bg-[#fff8f5] p-1">
                            <button
                              type="button"
                              onClick={() => decrementItem(menu.id, 1)}
                              className="flex h-9 w-9 items-center justify-center rounded-lg bg-white text-[#9e3700] shadow-xs hover:bg-[#f4f3f1]"
                              aria-label={`Kurangi ${menu.nama}`}
                            >
                              <Minus className="h-4 w-4" />
                            </button>
                            <input
                              type="number"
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
                              aria-label={`Jumlah ${menu.nama}`}
                              className="w-16 bg-transparent text-center text-sm font-extrabold tabular-nums text-[#231815] focus:outline-none"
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
                              className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#9e3700] text-white shadow-xs hover:bg-[#832600] disabled:cursor-not-allowed disabled:opacity-40"
                              aria-label={`Tambah ${menu.nama}`}
                            >
                              <Plus className="h-4 w-4" />
                            </button>
                          </div>
                        )}
                      </div>
                    </div>
                  </div>
                </article>
              );
            })}
          </div>
        )}

        {/* SELF-PICKUP INFO STRIP */}
        <div className="mt-14 grid gap-4 md:grid-cols-3">
          {[
            {
              step: "01",
              title: "Pilih Tanggal & Menu",
              desc: "Pesan minimal H-1 (10 s/d 120 box per hari) langsung tanpa registrasi akun.",
            },
            {
              step: "02",
              title: "Bayar via QRIS Statis",
              desc: "Transfer sesuai total bersih (diskon 5% otomatis untuk ≥ 80 box) lalu unggah bukti bayar.",
            },
            {
              step: "03",
              title: "Ambil Mandiri di Warteg",
              desc: "Tunjukkan kode pesanan saat pengambilan di Jl. BDN 1 Cilandak Barat. Nota fisik diserahkan di tempat.",
            },
          ].map((card) => (
            <div
              key={card.step}
              className="rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-xs"
            >
              <span className="inline-flex h-8 w-8 items-center justify-center rounded-lg bg-[#fff8f5] text-xs font-extrabold text-[#9e3700]">
                {card.step}
              </span>
              <h3 className="mt-3 text-base font-extrabold text-[#231815]">{card.title}</h3>
              <p className="mt-1 text-xs leading-relaxed text-[#68544b]">{card.desc}</p>
            </div>
          ))}
        </div>
      </section>

      {/* FLOATING CART SUMMARY BAR */}
      {pricing.totalBox > 0 && (
        <div className="fixed bottom-0 left-0 right-0 z-30 border-t border-[#eadfd3] bg-white/95 shadow-[0_-8px_28px_rgba(35,24,21,0.1)] backdrop-blur-md">
          <div className="mx-auto flex max-w-[1180px] flex-wrap items-center justify-between gap-3 px-4 py-3 sm:px-6">
            <div className="flex items-center gap-3">
              <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-[#fff8f5] text-[#9e3700]">
                <ShoppingBag className="h-5 w-5" />
              </div>
              <div>
                <div className="flex flex-wrap items-center gap-2">
                  <span className="text-sm font-extrabold text-[#231815]">
                    {pricing.totalBox} Box Dipilih
                  </span>
                  <span className="text-sm font-extrabold text-[#9e3700]">
                    {formatRupiah(pricing.nominalBayar)}
                  </span>
                  {pricing.diskon > 0 && (
                    <span className="rounded-md bg-[#e8f5e9] px-2 py-0.5 text-[11px] font-bold text-[#1b6e44]">
                      Hemat {formatRupiah(pricing.diskon)} (5%)
                    </span>
                  )}
                </div>
                <p className="text-xs text-[#68544b]">
                  {isOverQuota ? (
                    <span className="font-bold text-[#ba1a1a]">
                      Melebihi sisa kuota ({quota.sisa} box)! Kurangi jumlah pesanan.
                    </span>
                  ) : isBelowMin ? (
                    <span className="font-semibold text-[#92400e]">
                      Tambah {WARTEG_CONFIG.MINIMAL_BOX - pricing.totalBox} box lagi untuk mencapai
                      minimum {WARTEG_CONFIG.MINIMAL_BOX} box.
                    </span>
                  ) : (
                    <span>
                      Sisa kuota setelah pesanan ini: <strong>{quotaAfterCart} box</strong> • Ambil{" "}
                      {formatTanggalIndo(tanggalAmbil)}
                    </span>
                  )}
                </p>
              </div>
            </div>

            <Link
              href="/checkout"
              className={`inline-flex items-center gap-2 rounded-xl px-5 py-3 text-sm font-bold text-white transition-colors ${
                isOverQuota
                  ? "bg-[#8c7a6b]"
                  : "bg-[#9e3700] hover:bg-[#832600]"
              }`}
            >
              <span>Lanjut Checkout</span>
              <ArrowRight className="h-4 w-4" />
            </Link>
          </div>
        </div>
      )}
    </div>
  );
}
