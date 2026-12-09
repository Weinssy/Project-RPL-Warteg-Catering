"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  ArrowLeft,
  Calendar,
  CheckCircle2,
  Clock,
  Loader2,
  MapPin,
  Minus,
  Plus,
  ShoppingBag,
  Trash2,
} from "lucide-react";
import { useCart } from "@/context/CartContext";
import {
  getMaxPickupDateISO,
  getMinPickupDateISO,
  validateCustomerName,
  validateOrderQuantityAndQuota,
  validatePickupDate,
  validatePickupTime,
  validateWhatsApp,
} from "@/lib/business-rules";
import { WARTEG_CONFIG } from "@/lib/config";
import { formatRupiah, formatTanggalIndo } from "@/lib/format";
import type { DailyQuotaInfo } from "@/lib/supabase/types";

export default function CheckoutPage() {
  const router = useRouter();
  const {
    items,
    tanggalAmbil,
    jamAmbil,
    pricing,
    hydrated,
    setTanggalAmbil,
    setJamAmbil,
    incrementItem,
    decrementItem,
    removeItem,
    syncCatalogPrices,
    clearCart,
  } = useCart();

  const [nama, setNama] = useState("");
  const [noWa, setNoWa] = useState("");
  const [catatan, setCatatan] = useState("");
  const [quota, setQuota] = useState<DailyQuotaInfo | null>(null);
  const [checkingQuota, setCheckingQuota] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const minDate = useMemo(() => getMinPickupDateISO(), []);
  const maxDate = useMemo(() => getMaxPickupDateISO(), []);

  useEffect(() => {
    if (!hydrated) return;
    let cancelled = false;
    setCheckingQuota(true);

    fetch(`/api/catalog?tanggal=${encodeURIComponent(tanggalAmbil)}`)
      .then((r) => r.json())
      .then((json) => {
        if (cancelled || !json.ok) return;
        setQuota(json.quota);
        if (Array.isArray(json.menus)) {
          syncCatalogPrices(json.menus);
        }
      })
      .catch(() => {})
      .finally(() => {
        if (!cancelled) setCheckingQuota(false);
      });

    return () => {
      cancelled = true;
    };
  }, [tanggalAmbil, hydrated, syncCatalogPrices]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    const nameCheck = validateCustomerName(nama);
    if (!nameCheck.valid) {
      setErrorMsg(nameCheck.message || "Nama pemesan tidak valid.");
      return;
    }

    const waCheck = validateWhatsApp(noWa);
    if (!waCheck.valid) {
      setErrorMsg(waCheck.message || "Nomor WhatsApp tidak valid.");
      return;
    }

    const dateCheck = validatePickupDate(tanggalAmbil);
    if (!dateCheck.valid) {
      setErrorMsg(dateCheck.message || "Tanggal pengambilan tidak valid.");
      return;
    }

    const timeCheck = validatePickupTime(jamAmbil);
    if (!timeCheck.valid) {
      setErrorMsg(timeCheck.message || "Jam pengambilan tidak valid.");
      return;
    }

    const qtyCheck = validateOrderQuantityAndQuota(pricing.totalBox, quota?.terpakai ?? 0);
    if (!qtyCheck.valid) {
      setErrorMsg(qtyCheck.message || "Jumlah box tidak memenuhi syarat.");
      return;
    }

    setSubmitting(true);
    try {
      const res = await fetch("/api/orders", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          nama_pelanggan: nama.trim(),
          no_wa: noWa.trim(),
          tanggal_ambil: tanggalAmbil,
          jam_ambil: jamAmbil,
          catatan: catatan.trim(),
          items: items.map((it) => ({ menu_id: it.menu_id, jumlah: it.jumlah })),
        }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Pesanan gagal dibuat. Silakan periksa kembali input Anda.");
        return;
      }

      clearCart();
      router.push(
        `/pembayaran?kode=${encodeURIComponent(json.kode)}&t=${encodeURIComponent(json.token_nota)}`
      );
    } catch {
      setErrorMsg("Gagal terhubung ke server. Periksa koneksi internet Anda lalu coba lagi.");
    } finally {
      setSubmitting(false);
    }
  };

  if (!hydrated) {
    return (
      <div className="mx-auto max-w-[1180px] px-4 py-16 text-center text-sm text-[#68544b]">
        Memuat keranjang belanja...
      </div>
    );
  }

  if (items.length === 0) {
    return (
      <div className="mx-auto max-w-xl px-4 py-16 text-center">
        <div className="rounded-2xl border border-[#eadfd3] bg-white p-8 shadow-xs">
          <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-[#fff8f5] text-[#9e3700]">
            <ShoppingBag className="h-7 w-7" />
          </div>
          <h1 className="mt-4 text-xl font-extrabold text-[#231815]">Keranjang Masih Kosong</h1>
          <p className="mt-2 text-sm text-[#68544b]">
            Pilih minimal {WARTEG_CONFIG.MINIMAL_BOX} box menu katering dari katalog untuk mulai
            memesan.
          </p>
          <Link
            href="/"
            className="mt-6 inline-flex items-center gap-2 rounded-xl bg-[#9e3700] px-5 py-3 text-sm font-bold text-white hover:bg-[#832600]"
          >
            <ArrowLeft className="h-4 w-4" />
            Kembali ke Katalog Menu
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-[1180px] px-4 py-8 sm:px-6">
      <Link
        href="/"
        className="inline-flex items-center gap-1.5 text-sm font-bold text-[#9e3700] hover:underline"
      >
        <ArrowLeft className="h-4 w-4" />
        Ubah Pilihan Menu
      </Link>

      <h1 className="mt-3 text-2xl font-extrabold tracking-tight text-[#231815] sm:text-3xl">
        Checkout Pesanan Katering
      </h1>
      <p className="mt-1 text-sm text-[#68544b]">
        Tanpa registrasi akun. Lengkapi data pemesan dan jadwal pengambilan mandiri (self-pickup).
      </p>

      <div className="mt-6 grid gap-8 lg:grid-cols-12">
        {/* FORM DATA PEMESAN */}
        <form onSubmit={handleSubmit} className="space-y-5 lg:col-span-7">
          {errorMsg && (
            <div className="flex items-start gap-2.5 rounded-2xl border border-[#fecaca] bg-[#ffdad6] p-4 text-sm font-semibold text-[#ba1a1a]">
              <AlertCircle className="mt-0.5 h-5 w-5 shrink-0" />
              <span>{errorMsg}</span>
            </div>
          )}

          <div className="rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-xs sm:p-6">
            <h2 className="text-base font-extrabold text-[#231815]">1. Identitas Pemesan</h2>
            <div className="mt-4 grid gap-4 sm:grid-cols-2">
              <div>
                <label htmlFor="nama_pemesan" className="mb-1.5 block text-xs font-bold text-[#231815]">
                  Nama Lengkap Pemesan <span className="text-[#9e3700]">*</span>
                </label>
                <input
                  id="nama_pemesan"
                  type="text"
                  required
                  placeholder="Contoh: Budi Santoso"
                  value={nama}
                  onChange={(e) => setNama(e.target.value)}
                  className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf7f2] px-3.5 py-2.5 text-sm font-medium text-[#231815] focus:border-[#9e3700] focus:bg-white focus:outline-none"
                />
                <p className="mt-1 text-[11px] text-[#68544b]">
                  Hanya huruf dan spasi (tidak boleh mengandung angka).
                </p>
              </div>

              <div>
                <label htmlFor="no_wa" className="mb-1.5 block text-xs font-bold text-[#231815]">
                  Nomor WhatsApp Aktif <span className="text-[#9e3700]">*</span>
                </label>
                <input
                  id="no_wa"
                  type="tel"
                  required
                  placeholder="Contoh: 081234567890"
                  value={noWa}
                  onChange={(e) => setNoWa(e.target.value)}
                  className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf7f2] px-3.5 py-2.5 text-sm font-medium text-[#231815] focus:border-[#9e3700] focus:bg-white focus:outline-none"
                />
                <p className="mt-1 text-[11px] text-[#68544b]">
                  Digunakan untuk cek status pesanan & konfirmasi WhatsApp.
                </p>
              </div>
            </div>
          </div>

          <div className="rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-xs sm:p-6">
            <h2 className="text-base font-extrabold text-[#231815]">
              2. Jadwal & Lokasi Pengambilan (Self-Pickup)
            </h2>

            <div className="mt-3 flex items-start gap-2.5 rounded-xl bg-[#fff8f5] p-3.5 text-xs text-[#7f2b00]">
              <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-[#9e3700]" />
              <div>
                <strong className="block text-[#231815]">{WARTEG_CONFIG.NAMA_WARTEG}</strong>
                <span>
                  {WARTEG_CONFIG.ALAMAT}. Layanan hanya melayani ambil mandiri di warteg (tidak
                  menyediakan pengiriman kurir).
                </span>
              </div>
            </div>

            <div className="mt-4 grid gap-4 sm:grid-cols-2">
              <div>
                <label
                  htmlFor="tanggal_ambil"
                  className="mb-1.5 flex items-center gap-1.5 text-xs font-bold text-[#231815]"
                >
                  <Calendar className="h-3.5 w-3.5 text-[#9e3700]" />
                  Tanggal Pengambilan <span className="text-[#9e3700]">*</span>
                </label>
                <input
                  id="tanggal_ambil"
                  type="date"
                  required
                  min={minDate}
                  max={maxDate}
                  value={tanggalAmbil}
                  onChange={(e) => setTanggalAmbil(e.target.value)}
                  className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf7f2] px-3.5 py-2.5 text-sm font-bold text-[#231815] focus:border-[#9e3700] focus:bg-white focus:outline-none"
                />
                <p className="mt-1 text-[11px] text-[#68544b]">
                  {formatTanggalIndo(tanggalAmbil)} •{" "}
                  {checkingQuota
                    ? "Mengecek kuota..."
                    : quota
                    ? `Sisa kuota: ${quota.sisa} / ${quota.kapasitas} box`
                    : ""}
                </p>
              </div>

              <div>
                <label
                  htmlFor="jam_ambil"
                  className="mb-1.5 flex items-center gap-1.5 text-xs font-bold text-[#231815]"
                >
                  <Clock className="h-3.5 w-3.5 text-[#9e3700]" />
                  Jam Pengambilan (WIB) <span className="text-[#9e3700]">*</span>
                </label>
                <input
                  id="jam_ambil"
                  type="time"
                  required
                  min={WARTEG_CONFIG.JAM_BUKA}
                  max={WARTEG_CONFIG.JAM_TUTUP}
                  value={jamAmbil}
                  onChange={(e) => setJamAmbil(e.target.value)}
                  className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf7f2] px-3.5 py-2.5 text-sm font-bold text-[#231815] focus:border-[#9e3700] focus:bg-white focus:outline-none"
                />
                <p className="mt-1 text-[11px] text-[#68544b]">
                  Jam operasional ambil: {WARTEG_CONFIG.JAM_BUKA} – {WARTEG_CONFIG.JAM_TUTUP} WIB.
                </p>
              </div>
            </div>

            <div className="mt-4">
              <label htmlFor="catatan" className="mb-1.5 block text-xs font-bold text-[#231815]">
                Catatan Tambahan (Opsional)
              </label>
              <textarea
                id="catatan"
                rows={3}
                maxLength={500}
                placeholder="Contoh: Sambal dipisah, sendok lengkap untuk semua box..."
                value={catatan}
                onChange={(e) => setCatatan(e.target.value)}
                className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf7f2] px-3.5 py-2.5 text-sm text-[#231815] focus:border-[#9e3700] focus:bg-white focus:outline-none"
              />
            </div>
          </div>

          <button
            type="submit"
            disabled={submitting || pricing.totalBox < WARTEG_CONFIG.MINIMAL_BOX}
            className="flex w-full items-center justify-center gap-2 rounded-2xl bg-[#9e3700] px-6 py-4 text-base font-extrabold text-white shadow-sm transition-colors hover:bg-[#832600] disabled:cursor-not-allowed disabled:bg-[#b8a9a1]"
          >
            {submitting ? (
              <>
                <Loader2 className="h-5 w-5 animate-spin" />
                <span>Memproses Pesanan & Mengunci Kuota...</span>
              </>
            ) : (
              <span>Buat Pesanan & Lanjut Bayar QRIS ({formatRupiah(pricing.nominalBayar)})</span>
            )}
          </button>
        </form>

        {/* RINGKASAN KERANJANG */}
        <aside className="lg:col-span-5">
          <div className="sticky top-20 rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-xs sm:p-6">
            <h2 className="text-base font-extrabold text-[#231815]">Ringkasan Pesanan</h2>

            <ul className="mt-4 divide-y divide-[#f0e7de]">
              {items.map((item) => (
                <li key={item.menu_id} className="flex items-center gap-3 py-3">
                  {/* eslint-disable-next-line @next/next/no-img-element */}
                  <img
                    src={item.foto_url}
                    alt={item.nama}
                    className="h-14 w-14 shrink-0 rounded-xl object-cover"
                  />
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-sm font-bold text-[#231815]">{item.nama}</p>
                    <p className="text-xs text-[#68544b]">
                      {formatRupiah(item.harga)} × {item.jumlah} {item.unit}
                    </p>
                    <div className="mt-1.5 flex items-center gap-1.5">
                      <button
                        type="button"
                        onClick={() => decrementItem(item.menu_id, 1)}
                        className="flex h-7 w-7 items-center justify-center rounded-lg border border-[#eadfd3] text-[#231815] hover:bg-[#f4f3f1]"
                        aria-label={`Kurangi ${item.nama}`}
                      >
                        <Minus className="h-3.5 w-3.5" />
                      </button>
                      <span className="w-8 text-center text-xs font-extrabold tabular-nums">
                        {item.jumlah}
                      </span>
                      <button
                        type="button"
                        onClick={() =>
                          incrementItem(
                            {
                              menu_id: item.menu_id,
                              nama: item.nama,
                              harga: item.harga,
                              kategori: item.kategori,
                              unit: item.unit,
                              foto_url: item.foto_url,
                            },
                            1
                          )
                        }
                        className="flex h-7 w-7 items-center justify-center rounded-lg border border-[#eadfd3] text-[#231815] hover:bg-[#f4f3f1]"
                        aria-label={`Tambah ${item.nama}`}
                      >
                        <Plus className="h-3.5 w-3.5" />
                      </button>
                      <button
                        type="button"
                        onClick={() => removeItem(item.menu_id)}
                        className="ml-auto flex h-7 w-7 items-center justify-center rounded-lg text-[#ba1a1a] hover:bg-[#ffdad6]"
                        aria-label={`Hapus ${item.nama}`}
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </div>
                  <div className="text-right text-sm font-extrabold text-[#231815]">
                    {formatRupiah(item.harga * item.jumlah)}
                  </div>
                </li>
              ))}
            </ul>

            <div className="mt-4 space-y-2 border-t border-[#eadfd3] pt-4 text-sm">
              <div className="flex justify-between text-[#68544b]">
                <span>Total Jumlah</span>
                <strong className="text-[#231815]">{pricing.totalBox} box</strong>
              </div>
              <div className="flex justify-between text-[#68544b]">
                <span>Subtotal</span>
                <strong className="text-[#231815]">{formatRupiah(pricing.subtotal)}</strong>
              </div>
              <div className="flex justify-between text-[#1b6e44]">
                <span>Voucher Diskon 5% (≥ 80 box)</span>
                <strong>
                  {pricing.diskon > 0 ? `-${formatRupiah(pricing.diskon)}` : "Rp 0"}
                </strong>
              </div>
              <div className="flex justify-between border-t border-[#eadfd3] pt-3 text-base font-extrabold text-[#231815]">
                <span>Total Tagihan Bersih</span>
                <span className="text-[#9e3700]">{formatRupiah(pricing.nominalBayar)}</span>
              </div>
            </div>

            {pricing.totalBox < WARTEG_CONFIG.MINIMAL_BOX && (
              <div className="mt-4 rounded-xl bg-[#fff8ed] p-3 text-xs font-semibold text-[#92400e]">
                Minimal pemesanan adalah {WARTEG_CONFIG.MINIMAL_BOX} box (kurang{" "}
                {WARTEG_CONFIG.MINIMAL_BOX - pricing.totalBox} box lagi).
              </div>
            )}

            {pricing.isDiscountEligible && (
              <div className="mt-4 flex items-center gap-2 rounded-xl bg-[#e8f5e9] p-3 text-xs font-bold text-[#1b6e44]">
                <CheckCircle2 className="h-4 w-4 shrink-0" />
                <span>Voucher diskon 5% otomatis diterapkan!</span>
              </div>
            )}
          </div>
        </aside>
      </div>
    </div>
  );
}
