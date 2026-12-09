"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useMemo, useState } from "react";
import { Empty, Loading, Notice } from "@/components/ui/Notice";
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
        setErrorMsg(json.pesan || "Pesanan gagal dibuat. Periksa kembali isian Anda.");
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
      <div className="wrap py-10">
        <Loading>Memuat keranjang belanja...</Loading>
      </div>
    );
  }

  if (items.length === 0) {
    return (
      <div className="wrap max-w-xl py-10">
        <h1 className="h-page text-ink">Keranjang Belanja</h1>
        <div className="mt-4">
          <Empty>
            Keranjang masih kosong. Pilih minimal {WARTEG_CONFIG.MINIMAL_BOX} box menu katering dari
            katalog untuk mulai memesan.
          </Empty>
        </div>
        <div className="mt-4">
          <Link href="/" className="btn btn-primary w-full sm:w-auto">
            Kembali ke Katalog Menu
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="wrap py-6 sm:py-8">
      <Link href="/" className="link inline-flex min-h-11 items-center text-sm">
        Ubah pilihan menu
      </Link>

      <h1 className="h-page mt-1 text-ink">Checkout Pesanan Katering</h1>
      <p className="mt-1 text-sm text-ink-soft">
        Tanpa registrasi akun. Lengkapi data pemesan dan jadwal pengambilan mandiri di warteg.
      </p>

      {/* Di HP: ringkasan pesanan di atas agar pelanggan cek total dulu, lalu form; di lg: 2 kolom */}
      <div className="mt-6 grid gap-6 lg:grid-cols-12">
        <aside className="order-1 lg:order-2 lg:col-span-5 lg:self-start lg:sticky lg:top-20">
          <div className="card card-pad">
            <h2 className="h-sec text-ink">Ringkasan Pesanan</h2>
            <p className="mt-0.5 text-xs font-semibold text-ink-soft">
              Total {pricing.totalBox} box untuk {formatTanggalIndo(tanggalAmbil)}
            </p>

            <ul className="mt-3 divide-y divide-rule">
              {items.map((item) => (
                <li key={item.menu_id} className="py-3">
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <p className="text-sm font-bold text-ink">{item.nama}</p>
                      <p className="text-xs text-ink-soft">
                        {formatRupiah(item.harga)} x {item.jumlah} {item.unit}
                      </p>
                    </div>
                    <p className="num shrink-0 text-sm font-extrabold text-ink">
                      {formatRupiah(item.harga * item.jumlah)}
                    </p>
                  </div>

                  <div className="mt-2 flex items-center gap-2">
                    <button
                      type="button"
                      onClick={() => decrementItem(item.menu_id, 1)}
                      className="btn btn-secondary"
                      aria-label={`Kurangi 1 ${item.nama}`}
                    >
                      −
                    </button>
                    <span className="num min-w-10 text-center text-sm font-extrabold">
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
                      className="btn btn-secondary"
                      aria-label={`Tambah 1 ${item.nama}`}
                    >
                      +
                    </button>
                    <button
                      type="button"
                      onClick={() => removeItem(item.menu_id)}
                      className="btn btn-secondary ml-auto text-bad"
                    >
                      Hapus
                    </button>
                  </div>
                </li>
              ))}
            </ul>

            <hr className="nota-rule" />

            <div className="space-y-2 text-sm">
              <div className="leader">
                <span className="text-ink-soft">Subtotal ({pricing.totalBox} box)</span>
                <span className="leader-dots" aria-hidden="true" />
                <strong className="num text-ink">{formatRupiah(pricing.subtotal)}</strong>
              </div>
              <div className="leader text-ok">
                <span>Diskon 5% (mulai 80 box)</span>
                <span className="leader-dots" aria-hidden="true" />
                <strong className="num">
                  {pricing.diskon > 0 ? `-${formatRupiah(pricing.diskon)}` : "Rp 0"}
                </strong>
              </div>
              <div className="leader pt-2 text-base font-extrabold text-ink">
                <span>Total Tagihan Bersih</span>
                <span className="leader-dots" aria-hidden="true" />
                <span className="num">{formatRupiah(pricing.nominalBayar)}</span>
              </div>
            </div>

            {pricing.totalBox < WARTEG_CONFIG.MINIMAL_BOX && (
              <div className="mt-4">
                <Notice tone="warn">
                  Minimal pemesanan {WARTEG_CONFIG.MINIMAL_BOX} box (kurang{" "}
                  {WARTEG_CONFIG.MINIMAL_BOX - pricing.totalBox} box lagi).
                </Notice>
              </div>
            )}

            {pricing.isDiscountEligible && (
              <div className="mt-4">
                <Notice tone="ok">Potongan diskon 5% sudah diterapkan otomatis.</Notice>
              </div>
            )}
          </div>
        </aside>

        <form onSubmit={handleSubmit} className="order-2 space-y-5 lg:order-1 lg:col-span-7">
          {errorMsg && <Notice tone="bad">{errorMsg}</Notice>}

          <div className="card card-pad space-y-4">
            <h2 className="h-sec text-ink">1. Identitas Pemesan</h2>
            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label htmlFor="nama_pemesan" className="label">
                  Nama Lengkap Pemesan
                </label>
                <input
                  id="nama_pemesan"
                  type="text"
                  required
                  autoComplete="name"
                  placeholder="Contoh: Budi Santoso"
                  value={nama}
                  onChange={(e) => setNama(e.target.value)}
                  className="field"
                />
                <p className="hint">Hanya huruf dan spasi, tanpa angka.</p>
              </div>

              <div>
                <label htmlFor="no_wa" className="label">
                  Nomor WhatsApp Aktif
                </label>
                <input
                  id="no_wa"
                  type="tel"
                  inputMode="tel"
                  required
                  autoComplete="tel"
                  placeholder="Contoh: 081234567890"
                  value={noWa}
                  onChange={(e) => setNoWa(e.target.value)}
                  className="field"
                />
                <p className="hint">Dipakai untuk cek status pesanan dan konfirmasi WhatsApp.</p>
              </div>
            </div>
          </div>

          <div className="card card-pad space-y-4">
            <h2 className="h-sec text-ink">2. Jadwal dan Lokasi Pengambilan</h2>

            <div className="notice">
              <strong>Ambil Mandiri.</strong> Pesanan diambil langsung di{" "}
              {WARTEG_CONFIG.NAMA_WARTEG}, {WARTEG_CONFIG.ALAMAT}. Tidak tersedia layanan kurir.
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label htmlFor="tanggal_ambil" className="label">
                  Tanggal Pengambilan
                </label>
                <input
                  id="tanggal_ambil"
                  type="date"
                  required
                  min={minDate}
                  max={maxDate}
                  value={tanggalAmbil}
                  onChange={(e) => setTanggalAmbil(e.target.value)}
                  className="field font-bold"
                />
                <p className="hint">
                  {formatTanggalIndo(tanggalAmbil)}.{" "}
                  {checkingQuota
                    ? "Mengecek kuota..."
                    : quota
                    ? `Sisa kuota ${quota.sisa} dari ${quota.kapasitas} box.`
                    : ""}
                </p>
              </div>

              <div>
                <label htmlFor="jam_ambil" className="label">
                  Jam Pengambilan (WIB)
                </label>
                <input
                  id="jam_ambil"
                  type="time"
                  required
                  min={WARTEG_CONFIG.JAM_BUKA}
                  max={WARTEG_CONFIG.JAM_TUTUP}
                  value={jamAmbil}
                  onChange={(e) => setJamAmbil(e.target.value)}
                  className="field font-bold"
                />
                <p className="hint">
                  Jam operasional ambil: {WARTEG_CONFIG.JAM_BUKA} s.d. {WARTEG_CONFIG.JAM_TUTUP}{" "}
                  WIB.
                </p>
              </div>
            </div>

            <div>
              <label htmlFor="catatan" className="label">
                Catatan Tambahan (Opsional)
              </label>
              <textarea
                id="catatan"
                rows={3}
                maxLength={500}
                placeholder="Contoh: Sambal dipisah, sendok lengkap untuk semua box"
                value={catatan}
                onChange={(e) => setCatatan(e.target.value)}
                className="field"
              />
            </div>
          </div>

          <button
            type="submit"
            disabled={submitting || pricing.totalBox < WARTEG_CONFIG.MINIMAL_BOX}
            className="btn btn-primary btn-block py-3 text-base"
          >
            {submitting
              ? "Memproses pesanan dan mengunci kuota..."
              : `Buat Pesanan dan Bayar QRIS (${formatRupiah(pricing.nominalBayar)})`}
          </button>
        </form>
      </div>
    </div>
  );
}
