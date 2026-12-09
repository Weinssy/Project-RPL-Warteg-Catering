"use client";

import { useCallback, useEffect, useState } from "react";
import { KitchenStatusBadge, PaymentStatusBadge } from "@/components/customer/StatusBadge";
import { Modal } from "@/components/ui/Modal";
import { Empty, Loading, Notice } from "@/components/ui/Notice";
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
      setActionMsg(`Pembayaran pesanan ${order.kode} berhasil diverifikasi lunas.`);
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
    <div className="space-y-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="h-page text-ink">Verifikasi Pembayaran QRIS</h1>
          <p className="mt-0.5 text-sm text-ink-soft">
            Cocokkan nominal bersih pada bukti transfer asli sebelum menyetujui lunas.
          </p>
        </div>

        <button
          type="button"
          onClick={() => loadOrders(filterBayar)}
          disabled={loading}
          className="btn btn-secondary w-full sm:w-auto"
        >
          {loading ? "Memuat..." : "Muat ulang"}
        </button>
      </div>

      {/* Tab filter yang dapat digulir horizontal di HP */}
      <div
        className="-mx-4 flex gap-2 overflow-x-auto px-4 pb-1 sm:mx-0 sm:flex-wrap sm:overflow-visible sm:px-0"
        role="tablist"
        aria-label="Filter status verifikasi pembayaran"
      >
        {TABS.map((tab) => (
          <button
            key={tab.key}
            type="button"
            role="tab"
            aria-selected={filterBayar === tab.key}
            onClick={() => setFilterBayar(tab.key)}
            className={`btn shrink-0 ${filterBayar === tab.key ? "btn-ink" : "btn-secondary"}`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {errorMsg && <Notice tone="bad">{errorMsg}</Notice>}
      {actionMsg && <Notice tone="ok">{actionMsg}</Notice>}

      {loading ? (
        <Loading>Memuat antrean verifikasi pembayaran...</Loading>
      ) : orders.length === 0 ? (
        <Empty>Tidak ada pesanan pada kategori verifikasi ini.</Empty>
      ) : (
        <div className="grid gap-4 lg:grid-cols-2">
          {orders.map((order) => {
            const paid = isPaidStatus(order.status_bayar);
            const hasProof = Boolean(order.bukti_bayar_url);

            return (
              <article key={order.id} className="card card-pad flex flex-col space-y-3">
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <h2 className="h-sec text-ink">{order.kode}</h2>
                    <p className="text-sm font-bold text-ink">{order.nama_pelanggan}</p>
                    <p className="text-xs text-ink-soft">
                      WA: {order.no_wa} | {order.total_box} box | Ambil{" "}
                      {formatTanggalSingkat(order.tanggal_ambil)}, {formatJamWib(order.jam_ambil)}
                    </p>
                  </div>
                  <div className="flex flex-wrap gap-1.5">
                    <PaymentStatusBadge statusBayar={order.status_bayar} />
                    <KitchenStatusBadge status={order.status} />
                  </div>
                </div>

                <div className="space-y-1.5 rounded-ctl bg-cream p-3 text-sm">
                  <div className="leader">
                    <span className="text-ink-soft">Subtotal</span>
                    <span className="leader-dots" aria-hidden="true" />
                    <span className="num font-semibold text-ink">
                      {formatRupiah(order.total_harga)}
                    </span>
                  </div>
                  {order.diskon > 0 && (
                    <div className="leader text-ok">
                      <span>Diskon 5%</span>
                      <span className="leader-dots" aria-hidden="true" />
                      <span className="num font-semibold">-{formatRupiah(order.diskon)}</span>
                    </div>
                  )}
                  <div className="leader pt-1 font-extrabold text-ink">
                    <span>Tagihan bersih</span>
                    <span className="leader-dots" aria-hidden="true" />
                    <span className="num">{formatRupiah(order.nominal_bayar)}</span>
                  </div>
                </div>

                <div>
                  <p className="mb-1.5 text-xs font-bold text-ink-soft">
                    Bukti transfer pelanggan
                    {order.bukti_bayar_pada ? ` (${formatDateTimeWib(order.bukti_bayar_pada)})` : ""}
                  </p>
                  {hasProof && order.bukti_bayar_url ? (
                    <a
                      href={order.bukti_bayar_url}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="block rounded-ctl border border-rule bg-cream p-2"
                    >
                      {/* eslint-disable-next-line @next/next/no-img-element */}
                      <img
                        src={order.bukti_bayar_url}
                        alt={`Bukti pembayaran ${order.kode}`}
                        width={400}
                        height={300}
                        className="mx-auto max-h-56 w-auto object-contain"
                      />
                      <span className="mt-1.5 block text-center text-xs font-bold text-accent underline underline-offset-4">
                        Buka gambar penuh di tab baru
                      </span>
                    </a>
                  ) : (
                    <p className="rounded-ctl border border-dashed border-edge bg-cream p-4 text-center text-sm text-ink-soft">
                      Pelanggan belum mengunggah bukti pembayaran. Persetujuan dinonaktifkan hingga
                      bukti asli tersedia.
                    </p>
                  )}
                </div>

                {order.alasan_tolak && (
                  <Notice tone="bad">Alasan tolak: {order.alasan_tolak}</Notice>
                )}

                <div className="mt-auto flex flex-col gap-2 pt-2 sm:flex-row">
                  {order.status_bayar === "menunggu_verifikasi" && (
                    <>
                      <button
                        type="button"
                        disabled={!hasProof || processingId === order.id}
                        onClick={() => handleApprove(order)}
                        className="btn btn-ok flex-1"
                      >
                        Setujui Lunas
                      </button>
                      <button
                        type="button"
                        disabled={processingId === order.id}
                        onClick={() => {
                          setRejectTarget(order);
                          setRejectReason("");
                        }}
                        className="btn btn-bad flex-1"
                      >
                        Tolak Bukti
                      </button>
                    </>
                  )}

                  {paid && (
                    <a
                      href={buildAdminNotifyWaUrl(order, "lunas")}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="btn btn-ok btn-block"
                    >
                      Kirim Info Lunas via WhatsApp
                    </a>
                  )}

                  {order.status_bayar === "ditolak" && (
                    <a
                      href={buildAdminNotifyWaUrl(order, "ditolak", order.alasan_tolak)}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="btn btn-secondary btn-block"
                    >
                      Hubungi Pelanggan via WhatsApp
                    </a>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}

      <Modal
        open={Boolean(rejectTarget)}
        onClose={() => setRejectTarget(null)}
        title={`Tolak Bukti (${rejectTarget?.kode || ""})`}
      >
        <form onSubmit={handleRejectSubmit} className="space-y-4">
          <p className="text-sm text-ink-soft">
            Tuliskan alasan penolakan yang jelas agar pelanggan dapat mengunggah ulang bukti yang
            sesuai.
          </p>
          <div>
            <label htmlFor="alasan-tolak" className="label">
              Alasan penolakan
            </label>
            <textarea
              id="alasan-tolak"
              required
              rows={3}
              value={rejectReason}
              onChange={(e) => setRejectReason(e.target.value)}
              placeholder="Contoh: Nominal transfer kurang dari tagihan atau gambar buram"
              className="field"
            />
          </div>
          <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <button
              type="button"
              onClick={() => setRejectTarget(null)}
              className="btn btn-secondary"
            >
              Batal
            </button>
            <button
              type="submit"
              disabled={!rejectTarget || processingId === rejectTarget.id || !rejectReason.trim()}
              className="btn btn-bad"
            >
              Tolak Bukti Pembayaran
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
