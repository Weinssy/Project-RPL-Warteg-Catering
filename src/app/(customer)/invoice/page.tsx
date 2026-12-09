"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useEffect, useState } from "react";
import { AlertCircle, ArrowLeft, Loader2, Printer } from "lucide-react";
import { WARTEG_CONFIG } from "@/lib/config";
import {
  formatDateTimeWib,
  formatJamWib,
  formatRupiah,
  formatTanggalIndo,
  getPaymentStatusMeta,
  isPaidStatus,
} from "@/lib/format";
import type { OrderWithDetails } from "@/lib/supabase/types";

function InvoiceContent() {
  const searchParams = useSearchParams();
  const kode = searchParams.get("kode")?.trim() || "";
  const token = searchParams.get("t")?.trim() || searchParams.get("token")?.trim() || "";

  const [order, setOrder] = useState<OrderWithDetails | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (!kode || !token) {
      setErrorMsg("Kode pesanan dan token invoice wajib disertakan.");
      setLoading(false);
      return;
    }

    fetch(`/api/orders/${encodeURIComponent(kode)}?t=${encodeURIComponent(token)}`)
      .then((r) => r.json())
      .then((json) => {
        if (!json.ok || !json.order) {
          setErrorMsg(json.pesan || "Invoice tidak ditemukan atau token tidak valid.");
          return;
        }
        setOrder(json.order);
      })
      .catch(() => setErrorMsg("Gagal memuat invoice dari server."))
      .finally(() => setLoading(false));
  }, [kode, token]);

  if (loading) {
    return (
      <div className="mx-auto flex max-w-2xl items-center justify-center gap-2 px-4 py-20 text-sm text-[#68544b]">
        <Loader2 className="h-5 w-5 animate-spin text-[#9e3700]" />
        <span>Memuat lembar invoice...</span>
      </div>
    );
  }

  if (errorMsg || !order) {
    return (
      <div className="mx-auto max-w-xl px-4 py-16 text-center">
        <div className="rounded-2xl border border-[#fecaca] bg-white p-8">
          <AlertCircle className="mx-auto h-10 w-10 text-[#ba1a1a]" />
          <h1 className="mt-3 text-xl font-extrabold text-[#231815]">Invoice Tidak Tersedia</h1>
          <p className="mt-2 text-sm text-[#68544b]">{errorMsg}</p>
          <Link
            href="/cek-status"
            className="mt-6 inline-flex rounded-xl bg-[#9e3700] px-5 py-2.5 text-sm font-bold text-white"
          >
            Kembali ke Cek Status
          </Link>
        </div>
      </div>
    );
  }

  const paid = isPaidStatus(order.status_bayar);

  return (
    <div className="mx-auto max-w-3xl px-4 py-8 sm:px-6">
      <div className="no-print mb-5 flex flex-wrap items-center justify-between gap-3">
        <Link
          href={`/pembayaran?kode=${encodeURIComponent(order.kode)}&t=${encodeURIComponent(token)}`}
          className="inline-flex items-center gap-1.5 text-sm font-bold text-[#9e3700] hover:underline"
        >
          <ArrowLeft className="h-4 w-4" />
          Kembali ke Detail Pembayaran
        </Link>
        <button
          type="button"
          onClick={() => window.print()}
          className="inline-flex items-center gap-2 rounded-xl bg-[#231815] px-4 py-2.5 text-sm font-bold text-white hover:bg-[#3a2a25]"
        >
          <Printer className="h-4 w-4" />
          Cetak / Simpan PDF
        </button>
      </div>

      <div className="print-sheet rounded-2xl border border-[#eadfd3] bg-white p-6 shadow-sm sm:p-10">
        {/* Header */}
        <div className="flex flex-wrap items-start justify-between gap-4 border-b-2 border-[#231815] pb-6">
          <div>
            <h1 className="text-2xl font-extrabold text-[#231815]">{WARTEG_CONFIG.NAMA_WARTEG}</h1>
            <p className="mt-1 text-xs text-[#68544b]">{WARTEG_CONFIG.ALAMAT}</p>
            <p className="text-xs text-[#68544b]">WhatsApp: {WARTEG_CONFIG.TELEPON_DISPLAY}</p>
          </div>
          <div className="text-left sm:text-right">
            <span className="text-xs font-bold uppercase tracking-widest text-[#68544b]">
              Invoice Pesanan Katering
            </span>
            <p className="mt-1 font-mono text-xl font-extrabold text-[#9e3700]">{order.kode}</p>
            <span
              className={`mt-2 inline-block rounded-lg border-2 px-3 py-1 text-xs font-extrabold uppercase tracking-wider ${
                paid
                  ? "border-[#1b6e44] text-[#1b6e44]"
                  : "border-[#92400e] text-[#92400e]"
              }`}
            >
              {getPaymentStatusMeta(order.status_bayar).label}
            </span>
          </div>
        </div>

        {/* Info Grid */}
        <div className="mt-6 grid gap-4 text-sm sm:grid-cols-2">
          <div>
            <p className="text-xs font-bold uppercase text-[#68544b]">Pemesan</p>
            <p className="mt-1 font-bold text-[#231815]">{order.nama_pelanggan}</p>
            <p className="text-xs text-[#68544b]">WA: {order.no_wa}</p>
          </div>
          <div className="sm:text-right">
            <p className="text-xs font-bold uppercase text-[#68544b]">Jadwal Ambil Mandiri</p>
            <p className="mt-1 font-bold text-[#231815]">{formatTanggalIndo(order.tanggal_ambil)}</p>
            <p className="text-xs text-[#68544b]">
              Pukul {formatJamWib(order.jam_ambil)} • Status Dapur: {order.status}
            </p>
          </div>
        </div>

        {/* Table */}
        <div className="mt-6 overflow-x-auto">
          <table className="w-full border-collapse text-sm">
            <thead>
              <tr className="border-y border-[#231815] text-left text-xs uppercase text-[#68544b]">
                <th className="py-2.5 pr-4">Menu</th>
                <th className="px-2 py-2.5 text-center">Jumlah</th>
                <th className="px-2 py-2.5 text-right">Harga Satuan</th>
                <th className="py-2.5 pl-4 text-right">Subtotal</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#eadfd3]">
              {order.items.map((item) => (
                <tr key={item.id}>
                  <td className="py-3 pr-4 font-semibold text-[#231815]">
                    {item.nama_menu || `Menu #${item.menu_id}`}
                  </td>
                  <td className="px-2 py-3 text-center tabular-nums">
                    {item.jumlah} {item.unit}
                  </td>
                  <td className="px-2 py-3 text-right tabular-nums">
                    {formatRupiah(item.harga_satuan)}
                  </td>
                  <td className="py-3 pl-4 text-right font-bold tabular-nums">
                    {formatRupiah(item.subtotal)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        {/* Totals */}
        <div className="mt-6 flex justify-end">
          <div className="w-full max-w-xs space-y-2 text-sm">
            <div className="flex justify-between text-[#68544b]">
              <span>Total Jumlah</span>
              <strong className="text-[#231815]">{order.total_box} box</strong>
            </div>
            <div className="flex justify-between text-[#68544b]">
              <span>Subtotal</span>
              <strong className="text-[#231815]">{formatRupiah(order.total_harga)}</strong>
            </div>
            <div className="flex justify-between text-[#1b6e44]">
              <span>Voucher Diskon 5% (≥ 80 box)</span>
              <strong>{order.diskon > 0 ? `-${formatRupiah(order.diskon)}` : "Rp 0"}</strong>
            </div>
            <div className="flex justify-between border-t-2 border-[#231815] pt-2.5 text-base font-extrabold text-[#231815]">
              <span>Total Bayar</span>
              <span>{formatRupiah(order.nominal_bayar)}</span>
            </div>
          </div>
        </div>

        {/* Footer Notes */}
        <div className="mt-8 rounded-xl border border-[#eadfd3] bg-[#faf7f2] p-4 text-xs leading-relaxed text-[#68544b]">
          <p className="font-bold text-[#231815]">Keterangan Pengambilan & Nota Fisik:</p>
          <p className="mt-1">
            Invoice digital ini merupakan bukti pemesanan opsional. Pesanan diambil langsung di{" "}
            <strong>{WARTEG_CONFIG.LOKASI_AMBIL}</strong> dengan menunjukkan kode{" "}
            <strong>{order.kode}</strong>. <strong>Nota fisik asli</strong> akan diserahkan pada
            saat pengambilan pesanan.
          </p>
          <p className="mt-2 text-[11px]">
            Dibuat pada: {formatDateTimeWib(order.dibuat_pada)}
            {order.dibayar_pada ? ` • Diverifikasi lunas: ${formatDateTimeWib(order.dibayar_pada)}` : ""}
          </p>
        </div>
      </div>
    </div>
  );
}

export default function InvoicePage() {
  return (
    <Suspense
      fallback={
        <div className="mx-auto max-w-2xl px-4 py-16 text-center text-sm text-[#68544b]">
          Memuat invoice...
        </div>
      }
    >
      <InvoiceContent />
    </Suspense>
  );
}
