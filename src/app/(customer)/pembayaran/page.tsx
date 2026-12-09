"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useCallback, useEffect, useState } from "react";
import { KitchenStatusBadge, PaymentStatusBadge } from "@/components/customer/StatusBadge";
import { Loading, Notice } from "@/components/ui/Notice";
import {
  formatDateTimeWib,
  formatJamWib,
  formatRupiah,
  formatTanggalIndo,
  isPaidStatus,
} from "@/lib/format";
import type { OrderWithDetails, StoreConfig } from "@/lib/supabase/types";
import { buildCustomerConfirmWaUrl } from "@/lib/whatsapp";

function PembayaranContent() {
  const searchParams = useSearchParams();
  const kode = searchParams.get("kode")?.trim() || "";
  const token = searchParams.get("t")?.trim() || searchParams.get("token")?.trim() || "";

  const [order, setOrder] = useState<OrderWithDetails | null>(null);
  const [config, setConfig] = useState<StoreConfig | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [localPreview, setLocalPreview] = useState<string | null>(null);
  const [uploading, setUploading] = useState(false);
  const [uploadSuccess, setUploadSuccess] = useState<string | null>(null);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);

  const loadOrder = useCallback(async () => {
    if (!kode || !token) {
      setErrorMsg("Parameter kode pesanan dan token akses tidak ditemukan di tautan.");
      setLoading(false);
      return;
    }

    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await fetch(
        `/api/orders/${encodeURIComponent(kode)}?t=${encodeURIComponent(token)}`
      );
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Pesanan tidak ditemukan atau token tidak valid.");
        return;
      }
      setOrder(json.order);
      setConfig(json.config);
    } catch {
      setErrorMsg("Gagal memuat data pembayaran dari server.");
    } finally {
      setLoading(false);
    }
  }, [kode, token]);

  useEffect(() => {
    loadOrder();
  }, [loadOrder]);

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const f = e.target.files?.[0] || null;
    setUploadError(null);
    setUploadSuccess(null);
    setSelectedFile(f);
    if (f) {
      setLocalPreview(URL.createObjectURL(f));
    } else {
      setLocalPreview(null);
    }
  };

  const handleUpload = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedFile || !order) return;

    setUploading(true);
    setUploadError(null);
    setUploadSuccess(null);

    try {
      const fd = new FormData();
      fd.append("token", token);
      fd.append("file", selectedFile);

      const res = await fetch(`/api/orders/${encodeURIComponent(order.kode)}/proof`, {
        method: "POST",
        body: fd,
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setUploadError(json.pesan || "Gagal mengunggah bukti transfer.");
        return;
      }

      setUploadSuccess(json.pesan || "Bukti transfer berhasil diunggah.");
      setSelectedFile(null);
      setLocalPreview(null);
      await loadOrder();
    } catch {
      setUploadError("Terjadi gangguan jaringan saat mengunggah file.");
    } finally {
      setUploading(false);
    }
  };

  const copyNominal = () => {
    if (!order) return;
    navigator.clipboard?.writeText(String(order.nominal_bayar));
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  if (loading) {
    return (
      <div className="wrap py-10">
        <Loading>Memuat detail pembayaran QRIS...</Loading>
      </div>
    );
  }

  if (errorMsg || !order) {
    return (
      <div className="wrap max-w-xl py-10 space-y-4">
        <h1 className="h-page text-ink">Halaman Pembayaran Tidak Dapat Dibuka</h1>
        <Notice tone="bad">{errorMsg || "Data pesanan tidak tersedia."}</Notice>
        <div className="flex flex-wrap gap-2.5">
          <Link href="/cek-status" className="btn btn-primary w-full sm:w-auto">
            Cek Status via WhatsApp
          </Link>
          <Link href="/" className="btn btn-secondary w-full sm:w-auto">
            Kembali ke Beranda
          </Link>
        </div>
      </div>
    );
  }

  const paid = isPaidStatus(order.status_bayar);
  const cancelled =
    order.status === "Dibatalkan" ||
    order.status_bayar === "kedaluwarsa" ||
    order.status_bayar === "dibatalkan";
  const canUpload = !paid && !cancelled;
  const waConfirmUrl = buildCustomerConfirmWaUrl(order);

  return (
    <div className="wrap max-w-5xl py-6 sm:py-8 space-y-5">
      {/* Header status pesanan */}
      <div className="card card-pad">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <p className="text-xs font-bold text-ink-soft">Pembayaran QRIS Statis</p>
            <h1 className="h-page mt-0.5 text-ink">Pesanan {order.kode}</h1>
            <p className="mt-1 text-sm text-ink-soft">
              Pemesan: <strong className="text-ink">{order.nama_pelanggan}</strong>. Ambil{" "}
              <strong className="text-ink">
                {formatTanggalIndo(order.tanggal_ambil)}, {formatJamWib(order.jam_ambil)}
              </strong>
              .
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <PaymentStatusBadge statusBayar={order.status_bayar} />
            <KitchenStatusBadge status={order.status} />
          </div>
        </div>
      </div>

      {order.status_bayar === "ditolak" && (
        <Notice tone="bad">
          Bukti pembayaran ditolak admin. Alasan:{" "}
          {order.alasan_tolak || "Bukti tidak terbaca atau nominal belum sesuai."} Silakan unggah
          ulang tangkapan layar yang benar di bawah ini.
        </Notice>
      )}

      {paid && (
        <div className="notice notice-ok flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <strong>Pembayaran Terverifikasi Lunas.</strong> Tunjukkan kode{" "}
            <strong>{order.kode}</strong> saat pengambilan di warteg untuk menerima nota fisik asli.
          </div>
          <Link
            href={`/invoice?kode=${encodeURIComponent(order.kode)}&t=${encodeURIComponent(token)}`}
            className="btn btn-ok shrink-0"
          >
            Lihat dan Cetak Invoice
          </Link>
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-12 lg:items-start">
        <div className="space-y-5 lg:col-span-7">
          {/* Nominal + QRIS */}
          <div className="card card-pad">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="h-sec text-ink">Total Tagihan Pembayaran</h2>
              {order.bayar_kedaluwarsa_pada && !paid && !cancelled && (
                <span className="badge badge-warn">
                  Batas: {formatDateTimeWib(order.bayar_kedaluwarsa_pada)}
                </span>
              )}
            </div>

            <div className="mt-3 flex flex-wrap items-center justify-between gap-3 rounded-ctl bg-sand p-4">
              <div>
                <span className="block text-xs font-semibold text-ink-soft">
                  Nominal transfer tepat
                </span>
                <p className="num text-2xl font-extrabold text-ink sm:text-3xl">
                  {formatRupiah(order.nominal_bayar)}
                </p>
              </div>
              <button type="button" onClick={copyNominal} className="btn btn-secondary">
                {copied ? "Nominal tersalin" : "Salin nominal"}
              </button>
            </div>

            {!paid && !cancelled && config && (
              <div className="mt-5">
                <p className="text-center text-sm font-extrabold text-ink">
                  {config.qris_nama_merchant}
                </p>
                <p className="text-center text-xs text-ink-soft">NMID: {config.qris_nmid}</p>
                <div className="mx-auto mt-3 max-w-72 rounded-card border border-rule bg-paper p-3">
                  {/* eslint-disable-next-line @next/next/no-img-element */}
                  <img
                    src={config.qris_gambar_url}
                    alt={`QRIS ${config.qris_nama_merchant}`}
                    width={320}
                    height={320}
                    fetchPriority="high"
                    className="mx-auto h-auto w-full object-contain"
                  />
                </div>
                <p className="mt-3 text-sm text-ink-soft">{config.qris_instruksi}</p>
              </div>
            )}
          </div>

          {/* Form unggah bukti */}
          {canUpload && (
            <form onSubmit={handleUpload} className="card card-pad space-y-4">
              <div>
                <h2 className="h-sec text-ink">Unggah Bukti Pembayaran</h2>
                <p className="mt-1 text-sm text-ink-soft">
                  Format JPG, PNG, atau WebP, ukuran maksimal 5 MB.
                </p>
              </div>

              {uploadError && <Notice tone="bad">{uploadError}</Notice>}
              {uploadSuccess && <Notice tone="ok">{uploadSuccess}</Notice>}

              <div>
                <label htmlFor="bukti-file" className="label">
                  Pilih file gambar bukti transfer
                </label>
                <input
                  id="bukti-file"
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  onChange={handleFileChange}
                  className="field"
                />
                {selectedFile && (
                  <p className="hint">File terpilih: {selectedFile.name}</p>
                )}
              </div>

              {localPreview && (
                <div className="rounded-ctl border border-rule bg-cream p-2">
                  {/* eslint-disable-next-line @next/next/no-img-element */}
                  <img
                    src={localPreview}
                    alt="Pratinjau bukti bayar yang akan diunggah"
                    width={360}
                    height={360}
                    className="mx-auto max-h-64 w-auto object-contain"
                  />
                </div>
              )}

              <button
                type="submit"
                disabled={!selectedFile || uploading}
                className="btn btn-primary btn-block"
              >
                {uploading ? "Mengunggah bukti pembayaran..." : "Kirim Bukti Pembayaran"}
              </button>
            </form>
          )}

          {order.bukti_bayar_url && (
            <div className="card card-pad space-y-2">
              <h2 className="h-sec text-ink">Bukti Pembayaran Terunggah</h2>
              {order.bukti_bayar_pada && (
                <p className="text-xs text-ink-soft">
                  Diunggah pada {formatDateTimeWib(order.bukti_bayar_pada)}
                </p>
              )}
              <div className="rounded-ctl border border-rule bg-cream p-2">
                {/* eslint-disable-next-line @next/next/no-img-element */}
                <img
                  src={order.bukti_bayar_url}
                  alt={`Bukti pembayaran pesanan ${order.kode}`}
                  width={400}
                  height={400}
                  className="mx-auto max-h-72 w-auto object-contain"
                />
              </div>
            </div>
          )}
        </div>

        {/* Rincian nota & konfirmasi WA */}
        <aside className="space-y-5 lg:col-span-5">
          <div className="card card-pad">
            <h2 className="h-sec text-ink">Rincian Item Pesanan</h2>
            <ul className="mt-3 space-y-2.5 text-sm">
              {order.items.map((it) => (
                <li key={it.id}>
                  <div className="leader">
                    <span className="font-bold text-ink">
                      {it.nama_menu || `Menu #${it.menu_id}`}
                    </span>
                    <span className="leader-dots" aria-hidden="true" />
                    <span className="num shrink-0 font-bold text-ink">
                      {formatRupiah(it.subtotal)}
                    </span>
                  </div>
                  <p className="text-xs text-ink-soft">
                    {it.jumlah} {it.unit} x {formatRupiah(it.harga_satuan)}
                  </p>
                </li>
              ))}
            </ul>

            <hr className="nota-rule" />

            <div className="space-y-1.5 text-sm">
              <div className="flex justify-between text-ink-soft">
                <span>Total jumlah</span>
                <strong className="num text-ink">{order.total_box} box</strong>
              </div>
              <div className="flex justify-between text-ink-soft">
                <span>Subtotal</span>
                <strong className="num text-ink">{formatRupiah(order.total_harga)}</strong>
              </div>
              {order.diskon > 0 && (
                <div className="flex justify-between text-ok">
                  <span>Diskon 5%</span>
                  <strong className="num">-{formatRupiah(order.diskon)}</strong>
                </div>
              )}
              <div className="flex justify-between pt-2 text-base font-extrabold text-ink">
                <span>Total Tagihan</span>
                <span className="num">{formatRupiah(order.nominal_bayar)}</span>
              </div>
            </div>

            {order.catatan && (
              <p className="mt-3 rounded-ctl bg-cream p-3 text-sm text-ink-soft">
                <strong className="text-ink">Catatan:</strong> {order.catatan}
              </p>
            )}
          </div>

          <div className="card card-pad bg-ok-bg">
            <h2 className="h-sec text-ok">Konfirmasi ke WhatsApp Warteg</h2>
            <p className="mt-1 text-sm text-ink">
              Setelah mengunggah bukti transfer, kirim ringkasan pesanan ke WhatsApp resmi Warteg
              Pak Sanam agar segera diperiksa admin.
            </p>
            <a
              href={waConfirmUrl}
              target="_blank"
              rel="noopener noreferrer"
              className="btn btn-ok btn-block mt-4"
            >
              Kirim Konfirmasi via WhatsApp
            </a>
          </div>
        </aside>
      </div>
    </div>
  );
}

export default function PembayaranPage() {
  return (
    <Suspense
      fallback={
        <div className="wrap py-10">
          <Loading>Memuat halaman pembayaran...</Loading>
        </div>
      }
    >
      <PembayaranContent />
    </Suspense>
  );
}
