"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useEffect, useState } from "react";
import { Loading, Notice } from "@/components/ui/Notice";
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
      <div className="wrap py-10">
        <Loading>Memuat lembar invoice...</Loading>
      </div>
    );
  }

  if (errorMsg || !order) {
    return (
      <div className="wrap max-w-xl py-10 space-y-4">
        <h1 className="h-page text-ink">Invoice Tidak Tersedia</h1>
        <Notice tone="bad">{errorMsg || "Data invoice tidak ditemukan."}</Notice>
        <Link href="/cek-status" className="btn btn-primary w-full sm:w-auto">
          Kembali ke Cek Status
        </Link>
      </div>
    );
  }

  const paid = isPaidStatus(order.status_bayar);

  return (
    <div className="wrap max-w-3xl py-6 sm:py-8">
      <div className="no-print mb-5 flex flex-col gap-2.5 sm:flex-row sm:items-center sm:justify-between">
        <Link
          href={`/pembayaran?kode=${encodeURIComponent(order.kode)}&t=${encodeURIComponent(token)}`}
          className="link inline-flex min-h-11 items-center text-sm"
        >
          Kembali ke detail pembayaran
        </Link>
        <button
          type="button"
          onClick={() => window.print()}
          className="btn btn-ink w-full sm:w-auto"
        >
          Cetak atau Simpan PDF
        </button>
      </div>

      {/* Lembar invoice bergaya nota: daftar baris bertitik, bebas tabel agar tidak meluber di 360px */}
      <article className="print-sheet card p-5 sm:p-8">
        <div className="flex flex-wrap items-start justify-between gap-4 border-b-2 border-ink pb-5">
          <div>
            <h1 className="h-page text-ink">{WARTEG_CONFIG.NAMA_WARTEG}</h1>
            <p className="mt-1 text-sm text-ink-soft">{WARTEG_CONFIG.ALAMAT}</p>
            <p className="text-sm text-ink-soft">WhatsApp: {WARTEG_CONFIG.TELEPON_DISPLAY}</p>
          </div>
          <div className="sm:text-right">
            <p className="text-xs font-bold text-ink-soft">Invoice Pesanan Katering</p>
            <p className="mt-0.5 text-xl font-extrabold text-ink">{order.kode}</p>
            <span className={`badge mt-1.5 ${paid ? "badge-ok" : "badge-warn"}`}>
              {getPaymentStatusMeta(order.status_bayar).label}
            </span>
          </div>
        </div>

        <dl className="mt-5 grid gap-4 text-sm sm:grid-cols-2">
          <div>
            <dt className="text-xs font-bold text-ink-soft">Pemesan</dt>
            <dd className="mt-0.5 font-bold text-ink">{order.nama_pelanggan}</dd>
            <dd className="text-ink-soft">WhatsApp: {order.no_wa}</dd>
          </div>
          <div className="sm:text-right">
            <dt className="text-xs font-bold text-ink-soft">Jadwal Ambil Mandiri</dt>
            <dd className="mt-0.5 font-bold text-ink">{formatTanggalIndo(order.tanggal_ambil)}</dd>
            <dd className="text-ink-soft">
              Pukul {formatJamWib(order.jam_ambil)} (Status dapur: {order.status})
            </dd>
          </div>
        </dl>

        <hr className="nota-rule my-5" />

        <h2 className="text-sm font-extrabold text-ink">Rincian Item</h2>
        <ul className="mt-3 space-y-3 text-sm">
          {order.items.map((item) => (
            <li key={item.id}>
              <div className="leader">
                <span className="font-bold text-ink">
                  {item.nama_menu || `Menu #${item.menu_id}`}
                </span>
                <span className="leader-dots" aria-hidden="true" />
                <span className="num shrink-0 font-extrabold text-ink">
                  {formatRupiah(item.subtotal)}
                </span>
              </div>
              <p className="text-xs text-ink-soft">
                {item.jumlah} {item.unit} x {formatRupiah(item.harga_satuan)}
              </p>
            </li>
          ))}
        </ul>

        <hr className="nota-rule my-5" />

        <div className="ml-auto max-w-sm space-y-2 text-sm">
          <div className="flex justify-between text-ink-soft">
            <span>Total jumlah</span>
            <strong className="num text-ink">{order.total_box} box</strong>
          </div>
          <div className="flex justify-between text-ink-soft">
            <span>Subtotal</span>
            <strong className="num text-ink">{formatRupiah(order.total_harga)}</strong>
          </div>
          <div className="flex justify-between text-ok">
            <span>Diskon 5% (mulai 80 box)</span>
            <strong className="num">
              {order.diskon > 0 ? `-${formatRupiah(order.diskon)}` : "Rp 0"}
            </strong>
          </div>
          <div className="flex justify-between border-t-2 border-ink pt-2.5 text-base font-extrabold text-ink">
            <span>Total Bayar</span>
            <span className="num">{formatRupiah(order.nominal_bayar)}</span>
          </div>
        </div>

        <div className="mt-6 rounded-ctl border border-rule bg-cream p-4 text-sm text-ink-soft">
          <p className="font-bold text-ink">Keterangan Pengambilan dan Nota Fisik</p>
          <p className="mt-1">
            Invoice digital ini bersifat opsional. Pesanan diambil langsung di{" "}
            <strong className="text-ink">{WARTEG_CONFIG.LOKASI_AMBIL}</strong> dengan menunjukkan
            kode <strong className="text-ink">{order.kode}</strong>. Nota fisik asli diserahkan
            langsung saat pengambilan pesanan.
          </p>
          <p className="mt-2 text-xs">
            Dibuat: {formatDateTimeWib(order.dibuat_pada)}
            {order.dibayar_pada
              ? ` | Diverifikasi lunas: ${formatDateTimeWib(order.dibayar_pada)}`
              : ""}
          </p>
        </div>
      </article>
    </div>
  );
}

export default function InvoicePage() {
  return (
    <Suspense
      fallback={
        <div className="wrap py-10">
          <Loading>Memuat invoice...</Loading>
        </div>
      }
    >
      <InvoiceContent />
    </Suspense>
  );
}
