"use client";

import { useCallback, useEffect, useState } from "react";
import {
  AlertCircle,
  CheckCircle2,
  Loader2,
  MessageCircle,
  RefreshCw,
  XCircle,
} from "lucide-react";
import { KitchenStatusBadge, PaymentStatusBadge } from "@/components/customer/StatusBadge";
import {
  formatDateTimeWib,
  formatJamWib,
  formatRupiah,
  formatTanggalSingkat,
  isPaidStatus,
} from "@/lib/format";
import type { OrderWithDetails } from "@/lib/supabase/types";
import { buildAdminNotifyWaUrl } from "@/lib/whatsapp";

const TABS = [
  { key: "menunggu_verifikasi", label: "Menunggu Verifikasi" },
  { key: "berhasil", label: "Lunas" },
  { key: "ditolak", label: "Ditolak" },
  { key: "semua", label: "Semua" },
];

export default function AdminVerifikasiPage() {
  const [filterBayar, setFilterBayar] = useState("menunggu_verifikasi");
  const [orders, setOrders] = useState<OrderWithDetails[]>([]);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [actionMsg, setActionMsg] = useState<string | null>(null);
  const [processingId, setProcessingId] = useState<number | null>(null);
  const [rejectTarget, setRejectTarget] = useState<OrderWithDetails | null>(null);
  const [rejectReason, setRejectReason] = useState("");

  const loadOrders = useCallback(async (statusBayar: string) => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const qs =
        statusBayar !== "semua" ? `?status_bayar=${encodeURIComponent(statusBayar)}` : "";
      const res = await fetch(`/api/admin/orders${qs}`);
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal memuat antrean verifikasi.");
        return;
      }
      setOrders(json.orders ?? []);
    } catch {
      setErrorMsg("Gagal terhubung ke server.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadOrders(filterBayar);
  }, [filterBayar, loadOrders]);

  const handleApprove = async (order: OrderWithDetails) => {
    if (!order.bukti_bayar_url) {
      setErrorMsg("Tidak dapat menyetujui pesanan yang belum memiliki bukti pembayaran asli.");
      return;
    }
    setProcessingId(order.id);
    setErrorMsg(null);
    setActionMsg(null);
    try {
      const res = await fetch(`/api/admin/orders/${order.id}/verify`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ aksi: "terima" }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal menyetujui pembayaran.");
        return;
      }
      setActionMsg(`Pembayaran pesanan ${order.kode} berhasil diverifikasi LUNAS.`);
      await loadOrders(filterBayar);
    } finally {
      setProcessingId(null);
    }
  };

  const handleRejectSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!rejectTarget || !rejectReason.trim()) return;

    setProcessingId(rejectTarget.id);
    setErrorMsg(null);
    setActionMsg(null);
    try {
      const res = await fetch(`/api/admin/orders/${rejectTarget.id}/verify`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ aksi: "tolak", alasan: rejectReason.trim() }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal menolak bukti pembayaran.");
        return;
      }
      setActionMsg(`Bukti pembayaran ${rejectTarget.kode} ditolak.`);
      setRejectTarget(null);
      setRejectReason("");
      await loadOrders(filterBayar);
    } finally {
      setProcessingId(null);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-[#1a1c1a]">
            Verifikasi Pembayaran QRIS
          </h1>
          <p className="mt-0.5 text-sm text-[#5a4138]">
            Cocokkan nominal bersih pada bukti transfer asli dari pelanggan sebelum menyetujui
            LUNAS.
          </p>
        </div>

        <button
          type="button"
          onClick={() => loadOrders(filterBayar)}
          className="inline-flex items-center gap-2 rounded-xl border border-[#e8e4df] bg-white px-3.5 py-2 text-xs font-bold text-[#1a1c1a] hover:bg-[#f4f3f1]"
        >
          <RefreshCw className={`h-3.5 w-3.5 ${loading ? "animate-spin" : ""}`} />
          Muat Ulang
        </button>
      </div>

      {/* Filter Tabs */}
      <div className="flex flex-wrap gap-2">
        {TABS.map((tab) => (
          <button
            key={tab.key}
            type="button"
            onClick={() => setFilterBayar(tab.key)}
            className={`rounded-xl px-4 py-2 text-xs font-bold transition-colors ${
              filterBayar === tab.key
                ? "bg-[#a33900] text-white"
                : "border border-[#e8e4df] bg-white text-[#5a4138] hover:bg-[#f4f3f1]"
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {errorMsg && (
        <div className="flex items-center gap-2 rounded-2xl bg-[#ffdad6] p-4 text-sm font-semibold text-[#ba1a1a]">
          <AlertCircle className="h-5 w-5 shrink-0" />
          <span>{errorMsg}</span>
        </div>
      )}

      {actionMsg && (
        <div className="flex items-center gap-2 rounded-2xl bg-[#e8f5e9] p-4 text-sm font-semibold text-[#1b6e44]">
          <CheckCircle2 className="h-5 w-5 shrink-0" />
          <span>{actionMsg}</span>
        </div>
      )}

      {loading ? (
        <div className="flex items-center gap-2 py-12 text-sm text-[#5a4138]">
          <Loader2 className="h-5 w-5 animate-spin text-[#a33900]" />
          <span>Memuat data pembayaran...</span>
        </div>
      ) : orders.length === 0 ? (
        <div className="rounded-2xl border border-[#e8e4df] bg-white p-10 text-center text-sm text-[#5a4138]">
          Tidak ada pesanan pada kategori ini.
        </div>
      ) : (
        <div className="grid gap-5 md:grid-cols-2">
          {orders.map((order) => {
            const paid = isPaidStatus(order.status_bayar);
            const hasProof = Boolean(order.bukti_bayar_url);

            return (
              <article
                key={order.id}
                className="flex flex-col rounded-2xl border border-[#e8e4df] bg-white p-5 shadow-xs"
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <span className="font-mono text-sm font-extrabold text-[#a33900]">
                      {order.kode}
                    </span>
                    <h2 className="text-base font-extrabold text-[#1a1c1a]">
                      {order.nama_pelanggan}
                    </h2>
                    <p className="text-xs text-[#5a4138]">
                      WA: {order.no_wa} • {order.total_box} box • Ambil{" "}
                      {formatTanggalSingkat(order.tanggal_ambil)} {formatJamWib(order.jam_ambil)}
                    </p>
                  </div>
                  <div className="flex flex-col items-end gap-1">
                    <PaymentStatusBadge statusBayar={order.status_bayar} />
                    <KitchenStatusBadge status={order.status} />
                  </div>
                </div>

                {/* Financial breakdown */}
                <div className="mt-3 rounded-xl bg-[#faf9f6] p-3 text-xs">
                  <div className="flex justify-between text-[#5a4138]">
                    <span>Subtotal</span>
                    <span>{formatRupiah(order.total_harga)}</span>
                  </div>
                  {order.diskon > 0 && (
                    <div className="flex justify-between font-semibold text-[#006947]">
                      <span>Voucher Diskon 5%</span>
                      <span>-{formatRupiah(order.diskon)}</span>
                    </div>
                  )}
                  <div className="mt-1 flex justify-between border-t border-[#e8e4df] pt-1.5 text-sm font-extrabold text-[#1a1c1a]">
                    <span>Tagihan Bersih</span>
                    <span className="text-[#a33900]">{formatRupiah(order.nominal_bayar)}</span>
                  </div>
                </div>

                {/* Proof image — NO fake sample image fallback */}
                <div className="mt-3">
                  <p className="mb-1.5 text-xs font-bold text-[#5a4138]">
                    Bukti Transfer Pelanggan{" "}
                    {order.bukti_bayar_pada ? `(${formatDateTimeWib(order.bukti_bayar_pada)})` : ""}
                  </p>
                  {hasProof && order.bukti_bayar_url ? (
                    <a
                      href={order.bukti_bayar_url}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="block overflow-hidden rounded-xl border border-[#e8e4df] bg-[#faf9f6] p-2"
                    >
                      {/* eslint-disable-next-line @next/next/no-img-element */}
                      <img
                        src={order.bukti_bayar_url}
                        alt={`Bukti bayar ${order.kode}`}
                        className="mx-auto max-h-56 rounded-lg object-contain"
                      />
                    </a>
                  ) : (
                    <div className="rounded-xl border border-dashed border-[#d6c8bc] bg-[#faf9f6] p-6 text-center text-xs font-semibold text-[#5a4138]">
                      Pelanggan belum mengunggah bukti pembayaran. Persetujuan dinonaktifkan hingga
                      bukti asli tersedia.
                    </div>
                  )}
                </div>

                {order.alasan_tolak && (
                  <p className="mt-2 rounded-lg bg-[#ffdad6] px-3 py-1.5 text-xs font-semibold text-[#ba1a1a]">
                    Alasan tolak: {order.alasan_tolak}
                  </p>
                )}

                {/* Actions */}
                <div className="mt-auto flex flex-wrap gap-2 pt-4">
                  {order.status_bayar === "menunggu_verifikasi" && (
                    <>
                      <button
                        type="button"
                        disabled={!hasProof || processingId === order.id}
                        onClick={() => handleApprove(order)}
                        className="flex flex-1 items-center justify-center gap-1.5 rounded-xl bg-[#006947] px-3.5 py-2.5 text-xs font-bold text-white hover:bg-[#005237] disabled:cursor-not-allowed disabled:opacity-40"
                      >
                        <CheckCircle2 className="h-4 w-4" />
                        Setujui Lunas
                      </button>
                      <button
                        type="button"
                        disabled={processingId === order.id}
                        onClick={() => {
                          setRejectTarget(order);
                          setRejectReason("");
                        }}
                        className="flex flex-1 items-center justify-center gap-1.5 rounded-xl bg-[#ba1a1a] px-3.5 py-2.5 text-xs font-bold text-white hover:bg-[#93000a] disabled:opacity-40"
                      >
                        <XCircle className="h-4 w-4" />
                        Tolak Bukti
                      </button>
                    </>
                  )}

                  {paid && (
                    <a
                      href={buildAdminNotifyWaUrl(order, "lunas")}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="flex w-full items-center justify-center gap-1.5 rounded-xl bg-[#006947] px-3.5 py-2.5 text-xs font-bold text-white hover:bg-[#005237]"
                    >
                      <MessageCircle className="h-4 w-4" />
                      Kirim Info LUNAS ke WhatsApp Pelanggan
                    </a>
                  )}

                  {order.status_bayar === "ditolak" && (
                    <a
                      href={buildAdminNotifyWaUrl(order, "ditolak", order.alasan_tolak)}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="flex w-full items-center justify-center gap-1.5 rounded-xl border border-[#e8e4df] bg-[#faf9f6] px-3.5 py-2.5 text-xs font-bold text-[#1a1c1a] hover:bg-[#efeeeb]"
                    >
                      <MessageCircle className="h-4 w-4 text-[#ba1a1a]" />
                      Hubungi Pelanggan via WhatsApp
                    </a>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}

      {/* Reject Reason Modal */}
      {rejectTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
          <form
            onSubmit={handleRejectSubmit}
            className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl"
          >
            <h2 className="text-lg font-extrabold text-[#1a1c1a]">
              Tolak Bukti Pembayaran ({rejectTarget.kode})
            </h2>
            <p className="mt-1 text-xs text-[#5a4138]">
              Masukkan alasan penolakan yang jelas agar pelanggan dapat mengunggah ulang bukti yang
              sesuai.
            </p>
            <textarea
              required
              rows={3}
              value={rejectReason}
              onChange={(e) => setRejectReason(e.target.value)}
              placeholder="Contoh: Nominal transfer kurang dari tagihan / gambar buram tidak terbaca."
              className="mt-3 w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] p-3 text-sm focus:border-[#a33900] focus:bg-white focus:outline-none"
            />
            <div className="mt-4 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setRejectTarget(null)}
                className="rounded-xl border border-[#e8e4df] px-4 py-2 text-xs font-bold text-[#1a1c1a]"
              >
                Batal
              </button>
              <button
                type="submit"
                disabled={processingId === rejectTarget.id || !rejectReason.trim()}
                className="rounded-xl bg-[#ba1a1a] px-4 py-2 text-xs font-bold text-white hover:bg-[#93000a] disabled:opacity-50"
              >
                Konfirmasi Tolak
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
