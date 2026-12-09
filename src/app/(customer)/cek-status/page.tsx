"use client";

import Link from "next/link";
import { useState } from "react";
import { KitchenStatusBadge, PaymentStatusBadge } from "@/components/customer/StatusBadge";
import { Empty, Loading, Notice } from "@/components/ui/Notice";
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
    <div className="wrap max-w-3xl py-6 sm:py-10">
      <h1 className="h-page text-ink">Cek Status Pesanan Katering</h1>
      <p className="mt-1 text-sm text-ink-soft">
        Masukkan nomor WhatsApp yang dipakai saat checkout untuk melihat status pembayaran dan
        progres dapur.
      </p>

      <form onSubmit={handleSearch} className="card card-pad mt-5 space-y-4">
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="lookup-wa" className="label">
              Nomor WhatsApp Pemesan
            </label>
            <input
              id="lookup-wa"
              type="tel"
              inputMode="tel"
              required
              placeholder="Contoh: 081234567890"
              value={noWa}
              onChange={(e) => setNoWa(e.target.value)}
              className="field"
            />
          </div>

          <div>
            <label htmlFor="lookup-kode" className="label">
              Kode Pesanan (Opsional)
            </label>
            <input
              id="lookup-kode"
              type="text"
              placeholder="Contoh: WRT-20261210-001"
              value={kode}
              onChange={(e) => setKode(e.target.value)}
              className="field"
            />
          </div>
        </div>

        {errorMsg && <Notice tone="bad">{errorMsg}</Notice>}

        <button type="submit" disabled={loading} className="btn btn-primary w-full sm:w-auto">
          {loading ? "Mencari pesanan..." : "Cek Status Pesanan"}
        </button>
      </form>

      {loading && <Loading>Mencari pesanan berdasarkan nomor WhatsApp...</Loading>}

      {searched && !loading && !errorMsg && (
        <div className="mt-6 space-y-4">
          {orders.length === 0 ? (
            <Empty>
              Pesanan tidak ditemukan. Pastikan nomor WhatsApp sama dengan yang dimasukkan saat
              checkout.
            </Empty>
          ) : (
            orders.map((order) => {
              const paid = isPaidStatus(order.status_bayar);
              const payHref = `/pembayaran?kode=${encodeURIComponent(
                order.kode
              )}&t=${encodeURIComponent(order.token_nota || "")}`;
              const invHref = `/invoice?kode=${encodeURIComponent(
                order.kode
              )}&t=${encodeURIComponent(order.token_nota || "")}`;

              return (
                <article key={order.id} className="card card-pad space-y-3">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <h2 className="h-sec text-ink">{order.kode}</h2>
                      <p className="text-sm font-semibold text-ink">
                        {order.nama_pelanggan}, {order.total_box} box
                      </p>
                      <p className="text-xs text-ink-soft">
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
                    <Notice tone="bad">Bukti ditolak: {order.alasan_tolak}</Notice>
                  )}

                  <hr className="nota-rule" />

                  <ul className="space-y-1.5 text-sm">
                    {order.items.map((it) => (
                      <li key={it.id} className="leader">
                        <span className="text-ink-soft">
                          {it.nama_menu} x {it.jumlah} {it.unit}
                        </span>
                        <span className="leader-dots" aria-hidden="true" />
                        <span className="num shrink-0 font-bold text-ink">
                          {formatRupiah(it.subtotal)}
                        </span>
                      </li>
                    ))}
                  </ul>

                  <div className="flex flex-wrap items-baseline justify-between gap-2 pt-1">
                    <span className="text-sm font-semibold text-ink-soft">
                      {order.diskon > 0 ? `Termasuk diskon 5% (-${formatRupiah(order.diskon)})` : "Total tagihan"}
                    </span>
                    <span className="num text-lg font-extrabold text-ink">
                      {formatRupiah(order.nominal_bayar)}
                    </span>
                  </div>

                  <div className="flex flex-col gap-2 pt-1 sm:flex-row sm:flex-wrap">
                    {!paid && order.token_nota && (
                      <Link href={payHref} className="btn btn-primary w-full sm:w-auto">
                        Bayar atau Unggah Bukti
                      </Link>
                    )}
                    {paid && order.token_nota && (
                      <Link href={invHref} className="btn btn-ok w-full sm:w-auto">
                        Cetak Invoice
                      </Link>
                    )}
                    <a
                      href={buildCustomerConfirmWaUrl(order)}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="btn btn-secondary w-full sm:w-auto"
                    >
                      Hubungi WhatsApp Warteg
                    </a>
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
