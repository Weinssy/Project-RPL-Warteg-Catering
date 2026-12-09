"use client";

import Link from "next/link";
import { useState } from "react";
import {
  AlertCircle,
  CreditCard,
  FileText,
  Loader2,
  MessageCircle,
  Search,
} from "lucide-react";
import { KitchenStatusBadge, PaymentStatusBadge } from "@/components/customer/StatusBadge";
import {
  formatJamWib,
  formatRupiah,
  formatTanggalIndo,
  isPaidStatus,
} from "@/lib/format";
import type { OrderWithDetails } from "@/lib/supabase/types";
import { buildCustomerConfirmWaUrl } from "@/lib/whatsapp";

export default function CekStatusPage() {
  const [noWa, setNoWa] = useState("");
  const [kode, setKode] = useState("");
  const [loading, setLoading] = useState(false);
  const [searched, setSearched] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [orders, setOrders] = useState<OrderWithDetails[]>([]);

  const handleSearch = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setLoading(true);

    try {
      const res = await fetch("/api/orders/lookup", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ no_wa: noWa.trim(), kode: kode.trim() }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal mencari pesanan.");
        setOrders([]);
      } else {
        setOrders(json.orders ?? []);
      }
      setSearched(true);
    } catch {
      setErrorMsg("Gagal terhubung ke server. Coba beberapa saat lagi.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
      <div className="text-center">
        <span className="inline-block rounded-full bg-[#fff8f5] px-3.5 py-1 text-xs font-bold text-[#9e3700]">
          Lacak Pesanan Mandiri
        </span>
        <h1 className="mt-2 text-2xl font-extrabold tracking-tight text-[#231815] sm:text-3xl">
          Cek Status Pesanan Katering
        </h1>
        <p className="mt-2 text-sm text-[#68544b]">
          Masukkan nomor WhatsApp yang Anda gunakan saat checkout untuk melihat status pembayaran
          dan progres dapur.
        </p>
      </div>

      <form
        onSubmit={handleSearch}
        className="mt-6 rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-xs sm:p-6"
      >
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="lookup-wa" className="mb-1.5 block text-xs font-bold text-[#231815]">
              Nomor WhatsApp Pemesan <span className="text-[#9e3700]">*</span>
            </label>
            <input
              id="lookup-wa"
              type="tel"
              required
              placeholder="Contoh: 081234567890"
              value={noWa}
              onChange={(e) => setNoWa(e.target.value)}
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf7f2] px-3.5 py-2.5 text-sm font-medium text-[#231815] focus:border-[#9e3700] focus:bg-white focus:outline-none"
            />
          </div>

          <div>
            <label htmlFor="lookup-kode" className="mb-1.5 block text-xs font-bold text-[#231815]">
              Kode Pesanan (Opsional)
            </label>
            <input
              id="lookup-kode"
              type="text"
              placeholder="Contoh: WRT-20261210-001"
              value={kode}
              onChange={(e) => setKode(e.target.value)}
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf7f2] px-3.5 py-2.5 text-sm font-medium text-[#231815] focus:border-[#9e3700] focus:bg-white focus:outline-none"
            />
          </div>
        </div>

        {errorMsg && (
          <div className="mt-4 flex items-center gap-2 rounded-xl bg-[#ffdad6] px-3.5 py-2.5 text-xs font-semibold text-[#ba1a1a]">
            <AlertCircle className="h-4 w-4 shrink-0" />
            <span>{errorMsg}</span>
          </div>
        )}

        <button
          type="submit"
          disabled={loading}
          className="mt-4 flex w-full items-center justify-center gap-2 rounded-xl bg-[#9e3700] px-5 py-3 text-sm font-bold text-white hover:bg-[#832600] disabled:opacity-60"
        >
          {loading ? (
            <>
              <Loader2 className="h-4 w-4 animate-spin" />
              <span>Mencari Pesanan...</span>
            </>
          ) : (
            <>
              <Search className="h-4 w-4" />
              <span>Cek Status Sekarang</span>
            </>
          )}
        </button>
      </form>

      {/* Results */}
      {searched && !loading && !errorMsg && (
        <div className="mt-8 space-y-4">
          {orders.length === 0 ? (
            <div className="rounded-2xl border border-[#eadfd3] bg-white p-8 text-center">
              <p className="text-base font-bold text-[#231815]">Pesanan Tidak Ditemukan</p>
              <p className="mt-1 text-sm text-[#68544b]">
                Pastikan nomor WhatsApp sama persis dengan yang dimasukkan saat checkout.
              </p>
            </div>
          ) : (
            orders.map((order) => {
              const paid = isPaidStatus(order.status_bayar);
              const payHref = `/pembayaran?kode=${encodeURIComponent(order.kode)}&t=${encodeURIComponent(
                order.token_nota || ""
              )}`;
              const invHref = `/invoice?kode=${encodeURIComponent(order.kode)}&t=${encodeURIComponent(
                order.token_nota || ""
              )}`;

              return (
                <article
                  key={order.id}
                  className="rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-xs"
                >
                  <div className="flex flex-wrap items-start justify-between gap-3 border-b border-[#f0e7de] pb-4">
                    <div>
                      <span className="font-mono text-base font-extrabold text-[#9e3700]">
                        {order.kode}
                      </span>
                      <p className="mt-0.5 text-sm font-bold text-[#231815]">
                        {order.nama_pelanggan} • {order.total_box} box
                      </p>
                      <p className="text-xs text-[#68544b]">
                        Ambil: {formatTanggalIndo(order.tanggal_ambil)},{" "}
                        {formatJamWib(order.jam_ambil)}
                      </p>
                    </div>
                    <div className="flex flex-wrap gap-1.5">
                      <PaymentStatusBadge statusBayar={order.status_bayar} />
                      <KitchenStatusBadge status={order.status} />
                    </div>
                  </div>

                  {order.status_bayar === "ditolak" && order.alasan_tolak && (
                    <div className="mt-3 rounded-xl bg-[#ffdad6] px-3 py-2 text-xs font-semibold text-[#ba1a1a]">
                      Bukti ditolak: {order.alasan_tolak}
                    </div>
                  )}

                  <ul className="mt-3 space-y-1 text-xs text-[#68544b]">
                    {order.items.map((it) => (
                      <li key={it.id} className="flex justify-between">
                        <span>
                          {it.nama_menu} × {it.jumlah} {it.unit}
                        </span>
                        <span className="font-semibold text-[#231815]">
                          {formatRupiah(it.subtotal)}
                        </span>
                      </li>
                    ))}
                  </ul>

                  <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-[#f0e7de] pt-3">
                    <div>
                      {order.diskon > 0 && (
                        <span className="mr-2 rounded-md bg-[#e8f5e9] px-2 py-0.5 text-[11px] font-bold text-[#1b6e44]">
                          Diskon 5%: -{formatRupiah(order.diskon)}
                        </span>
                      )}
                      <span className="text-base font-extrabold text-[#231815]">
                        Total: {formatRupiah(order.nominal_bayar)}
                      </span>
                    </div>

                    <div className="flex flex-wrap gap-2">
                      {!paid && order.token_nota && (
                        <Link
                          href={payHref}
                          className="inline-flex items-center gap-1.5 rounded-xl bg-[#9e3700] px-3.5 py-2 text-xs font-bold text-white hover:bg-[#832600]"
                        >
                          <CreditCard className="h-3.5 w-3.5" />
                          Bayar / Unggah Bukti
                        </Link>
                      )}
                      {paid && order.token_nota && (
                        <Link
                          href={invHref}
                          className="inline-flex items-center gap-1.5 rounded-xl bg-[#1b6e44] px-3.5 py-2 text-xs font-bold text-white hover:bg-[#145333]"
                        >
                          <FileText className="h-3.5 w-3.5" />
                          Cetak Invoice
                        </Link>
                      )}
                      <a
                        href={buildCustomerConfirmWaUrl(order)}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="inline-flex items-center gap-1.5 rounded-xl border border-[#eadfd3] bg-[#faf7f2] px-3.5 py-2 text-xs font-bold text-[#231815] hover:bg-[#efeeeb]"
                      >
                        <MessageCircle className="h-3.5 w-3.5 text-[#1b6e44]" />
                        WhatsApp Warteg
                      </a>
                    </div>
                  </div>
                </article>
              );
            })
          )}
        </div>
      )}
    </div>
  );
}
