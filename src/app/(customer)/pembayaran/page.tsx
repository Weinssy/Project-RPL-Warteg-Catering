"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useCallback, useEffect, useState } from "react";
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  Copy,
  FileText,
  Loader2,
  MessageCircle,
  Upload,
} from "lucide-react";
import { KitchenStatusBadge, PaymentStatusBadge } from "@/components/customer/StatusBadge";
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
      setErrorMsg("Parameter kode pesanan dan token akses tidak ditemukan di URL.");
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

      setUploadSuccess(json.pesan || "Bukti transfer berhasil diunggah!");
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
      <div className="mx-auto flex max-w-2xl items-center justify-center gap-2 px-4 py-20 text-sm text-[#68544b]">
        <Loader2 className="h-5 w-5 animate-spin text-[#9e3700]" />
        <span>Memuat detail pembayaran QRIS...</span>
      </div>
    );
  }

  if (errorMsg || !order) {
    return (
      <div className="mx-auto max-w-xl px-4 py-16 text-center">
        <div className="rounded-2xl border border-[#fecaca] bg-white p-8">
          <AlertCircle className="mx-auto h-10 w-10 text-[#ba1a1a]" />
          <h1 className="mt-3 text-xl font-extrabold text-[#231815]">Halaman Pembayaran Tidak Dapat Dibuka</h1>
          <p className="mt-2 text-sm text-[#68544b]">{errorMsg}</p>
          <div className="mt-6 flex justify-center gap-3">
            <Link
              href="/cek-status"
              className="rounded-xl bg-[#9e3700] px-5 py-2.5 text-sm font-bold text-white hover:bg-[#832600]"
            >
              Cek Status via WhatsApp
            </Link>
            <Link
              href="/"
              className="rounded-xl border border-[#eadfd3] px-5 py-2.5 text-sm font-bold text-[#231815] hover:bg-[#f4f3f1]"
            >
              Ke Beranda
            </Link>
          </div>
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
    <div className="mx-auto max-w-[1040px] px-4 py-8 sm:px-6">
      {/* Header Status */}
      <div className="flex flex-wrap items-start justify-between gap-4 rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-xs sm:p-6">
        <div>
          <p className="text-xs font-bold uppercase tracking-wider text-[#9e3700]">
            Pembayaran Katering QRIS Statis
          </p>
          <h1 className="mt-1 text-2xl font-extrabold tracking-tight text-[#231815]">
            Kode Pesanan: <span className="font-mono text-[#9e3700]">{order.kode}</span>
          </h1>
          <p className="mt-1 text-sm text-[#68544b]">
            Pemesan: <strong className="text-[#231815]">{order.nama_pelanggan}</strong> • Ambil:{" "}
            <strong className="text-[#231815]">
              {formatTanggalIndo(order.tanggal_ambil)}, {formatJamWib(order.jam_ambil)}
            </strong>
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <PaymentStatusBadge statusBayar={order.status_bayar} />
          <KitchenStatusBadge status={order.status} />
        </div>
      </div>

      {/* Rejection Alert */}
      {order.status_bayar === "ditolak" && (
        <div className="mt-4 flex items-start gap-3 rounded-2xl border border-[#fecaca] bg-[#ffdad6] p-4 text-sm text-[#ba1a1a]">
          <AlertCircle className="mt-0.5 h-5 w-5 shrink-0" />
          <div>
            <strong className="block">Bukti Pembayaran Ditolak oleh Admin</strong>
            <span>Alasan: {order.alasan_tolak || "Bukti tidak terbaca / nominal tidak sesuai."}</span>
            <span className="mt-1 block text-xs">Silakan unggah ulang tangkapan layar bukti transfer yang benar di bawah ini.</span>
          </div>
        </div>
      )}

      {/* Paid Banner */}
      {paid && (
        <div className="mt-4 flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-[#bbf7d0] bg-[#e8f5e9] p-5 text-[#1b6e44]">
          <div className="flex items-start gap-3">
            <CheckCircle2 className="mt-0.5 h-6 w-6 shrink-0" />
            <div>
              <strong className="block text-base">Pembayaran Terverifikasi LUNAS</strong>
              <span className="text-sm">
                Pesanan Anda sedang diproses dapur. Tunjukkan kode <strong>{order.kode}</strong>{" "}
                saat pengambilan untuk menerima <strong>nota fisik asli</strong> di warteg.
              </span>
            </div>
          </div>
          <Link
            href={`/invoice?kode=${encodeURIComponent(order.kode)}&t=${encodeURIComponent(token)}`}
            className="inline-flex items-center gap-2 rounded-xl bg-[#1b6e44] px-4 py-2.5 text-sm font-bold text-white hover:bg-[#145333]"
          >
            <FileText className="h-4 w-4" />
            Lihat / Cetak Invoice
          </Link>
        </div>
      )}

      <div className="mt-6 grid gap-6 lg:grid-cols-12">
        {/* LEFT: QRIS & UPLOAD */}
        <div className="space-y-6 lg:col-span-7">
          <div className="rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-xs sm:p-6">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-extrabold text-[#231815]">
                Total Tagihan Pembayaran
              </h2>
              {order.bayar_kedaluwarsa_pada && !paid && !cancelled && (
                <span className="inline-flex items-center gap-1 text-xs font-semibold text-[#92400e]">
                  <Clock className="h-3.5 w-3.5" />
                  Batas: {formatDateTimeWib(order.bayar_kedaluwarsa_pada)}
                </span>
              )}
            </div>

            <div className="mt-3 flex flex-wrap items-center justify-between gap-3 rounded-xl bg-[#fff8f5] p-4">
              <div>
                <span className="text-xs font-semibold text-[#68544b]">Nominal Transfer Tepat</span>
                <div className="text-3xl font-extrabold tabular-nums text-[#9e3700]">
                  {formatRupiah(order.nominal_bayar)}
                </div>
              </div>
              <button
                type="button"
                onClick={copyNominal}
                className="inline-flex items-center gap-1.5 rounded-xl border border-[#eadfd3] bg-white px-3.5 py-2 text-xs font-bold text-[#231815] hover:bg-[#f4f3f1]"
              >
                <Copy className="h-3.5 w-3.5" />
                {copied ? "Tersalin!" : "Salin Nominal"}
              </button>
            </div>

            {/* QRIS Image */}
            {!paid && !cancelled && config && (
              <div className="mt-5 text-center">
                <p className="text-sm font-extrabold text-[#231815]">{config.qris_nama_merchant}</p>
                <p className="text-xs text-[#68544b]">NMID: {config.qris_nmid}</p>
                <div className="mx-auto mt-3 max-w-[290px] overflow-hidden rounded-2xl border border-[#eadfd3] bg-white p-3 shadow-xs">
                  {/* eslint-disable-next-line @next/next/no-img-element */}
                  <img
                    src={config.qris_gambar_url}
                    alt={`QRIS ${config.qris_nama_merchant}`}
                    className="mx-auto h-auto w-full rounded-lg object-contain"
                  />
                </div>
                <p className="mt-3 text-left text-xs leading-relaxed text-[#68544b]">
                  {config.qris_instruksi}
                </p>
              </div>
            )}
          </div>

          {/* Upload Form */}
          {canUpload && (
            <form
              onSubmit={handleUpload}
              className="rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-xs sm:p-6"
            >
              <h2 className="text-base font-extrabold text-[#231815]">
                Unggah Bukti Pembayaran
              </h2>
              <p className="mt-1 text-xs text-[#68544b]">
                Format JPG, PNG, atau WebP (maksimal 5 MB). Bukti disimpan aman untuk diverifikasi
                admin.
              </p>

              {uploadError && (
                <div className="mt-3 rounded-xl bg-[#ffdad6] p-3 text-xs font-semibold text-[#ba1a1a]">
                  {uploadError}
                </div>
              )}
              {uploadSuccess && (
                <div className="mt-3 rounded-xl bg-[#e8f5e9] p-3 text-xs font-semibold text-[#1b6e44]">
                  {uploadSuccess}
                </div>
              )}

              <div className="mt-4">
                <label className="flex cursor-pointer flex-col items-center justify-center rounded-2xl border-2 border-dashed border-[#d6c8bc] bg-[#faf7f2] p-6 text-center transition-colors hover:border-[#9e3700] hover:bg-[#fff8f5]">
                  <Upload className="h-7 w-7 text-[#9e3700]" />
                  <span className="mt-2 text-sm font-bold text-[#231815]">
                    {selectedFile ? selectedFile.name : "Pilih Tangkapan Layar Bukti Transfer"}
                  </span>
                  <span className="mt-0.5 text-xs text-[#68544b]">
                    Klik untuk memilih file gambar dari perangkat Anda
                  </span>
                  <input
                    type="file"
                    accept="image/jpeg,image/png,image/webp"
                    onChange={handleFileChange}
                    className="hidden"
                  />
                </label>

                {localPreview && (
                  <div className="mt-4 overflow-hidden rounded-xl border border-[#eadfd3] bg-[#faf7f2] p-2">
                    {/* eslint-disable-next-line @next/next/no-img-element */}
                    <img
                      src={localPreview}
                      alt="Pratinjau bukti bayar"
                      className="mx-auto max-h-64 rounded-lg object-contain"
                    />
                  </div>
                )}
              </div>

              <button
                type="submit"
                disabled={!selectedFile || uploading}
                className="mt-4 flex w-full items-center justify-center gap-2 rounded-xl bg-[#9e3700] px-5 py-3 text-sm font-bold text-white hover:bg-[#832600] disabled:cursor-not-allowed disabled:bg-[#b8a9a1]"
              >
                {uploading ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Mengunggah Bukti...</span>
                  </>
                ) : (
                  <span>Kirim Bukti Pembayaran</span>
                )}
              </button>
            </form>
          )}

          {/* Existing Uploaded Proof */}
          {order.bukti_bayar_url && (
            <div className="rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-xs">
              <h3 className="text-sm font-extrabold text-[#231815]">Bukti Pembayaran Terunggah</h3>
              {order.bukti_bayar_pada && (
                <p className="mt-0.5 text-xs text-[#68544b]">
                  Diunggah pada {formatDateTimeWib(order.bukti_bayar_pada)}
                </p>
              )}
              <div className="mt-3 overflow-hidden rounded-xl border border-[#eadfd3] bg-[#faf7f2] p-2">
                {/* eslint-disable-next-line @next/next/no-img-element */}
                <img
                  src={order.bukti_bayar_url}
                  alt="Bukti pembayaran pelanggan"
                  className="mx-auto max-h-72 rounded-lg object-contain"
                />
              </div>
            </div>
          )}
        </div>

        {/* RIGHT: ORDER SUMMARY & WHATSAPP */}
        <aside className="space-y-5 lg:col-span-5">
          <div className="rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-xs sm:p-6">
            <h2 className="text-base font-extrabold text-[#231815]">Rincian Item Pesanan</h2>
            <ul className="mt-3 divide-y divide-[#f0e7de] text-sm">
              {order.items.map((it) => (
                <li key={it.id} className="flex justify-between gap-2 py-2.5">
                  <div>
                    <p className="font-bold text-[#231815]">{it.nama_menu || `Menu #${it.menu_id}`}</p>
                    <p className="text-xs text-[#68544b]">
                      {it.jumlah} {it.unit} × {formatRupiah(it.harga_satuan)}
                    </p>
                  </div>
                  <span className="font-bold text-[#231815]">{formatRupiah(it.subtotal)}</span>
                </li>
              ))}
            </ul>

            <div className="mt-4 space-y-1.5 border-t border-[#eadfd3] pt-3 text-sm">
              <div className="flex justify-between text-[#68544b]">
                <span>Total Box</span>
                <strong className="text-[#231815]">{order.total_box} box</strong>
              </div>
              <div className="flex justify-between text-[#68544b]">
                <span>Subtotal</span>
                <strong className="text-[#231815]">{formatRupiah(order.total_harga)}</strong>
              </div>
              {order.diskon > 0 && (
                <div className="flex justify-between text-[#1b6e44]">
                  <span>Voucher Diskon 5%</span>
                  <strong>-{formatRupiah(order.diskon)}</strong>
                </div>
              )}
              <div className="flex justify-between border-t border-[#eadfd3] pt-2.5 text-base font-extrabold text-[#231815]">
                <span>Total Tagihan</span>
                <span className="text-[#9e3700]">{formatRupiah(order.nominal_bayar)}</span>
              </div>
            </div>

            {order.catatan && (
              <div className="mt-4 rounded-xl bg-[#faf7f2] p-3 text-xs text-[#68544b]">
                <strong className="text-[#231815]">Catatan:</strong> {order.catatan}
              </div>
            )}
          </div>

          <div className="rounded-2xl border border-[#bbf7d0] bg-[#f4fbf6] p-5">
            <h3 className="text-sm font-extrabold text-[#1b6e44]">
              Konfirmasi Cepat via WhatsApp
            </h3>
            <p className="mt-1 text-xs leading-relaxed text-[#2d5a42]">
              Setelah mengunggah bukti pembayaran, Anda dapat langsung mengirim ringkasan pesanan ke
              WhatsApp resmi Warteg Pak Sanam agar segera dicek admin.
            </p>
            <a
              href={waConfirmUrl}
              target="_blank"
              rel="noopener noreferrer"
              className="mt-4 flex w-full items-center justify-center gap-2 rounded-xl bg-[#1b6e44] px-4 py-3 text-sm font-bold text-white hover:bg-[#145333]"
            >
              <MessageCircle className="h-4 w-4" />
              Kirim Konfirmasi ke WhatsApp Warteg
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
        <div className="mx-auto max-w-2xl px-4 py-16 text-center text-sm text-[#68544b]">
          Memuat halaman pembayaran...
        </div>
      }
    >
      <PembayaranContent />
    </Suspense>
  );
}
