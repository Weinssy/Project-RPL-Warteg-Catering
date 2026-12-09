"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { KitchenStatusBadge, PaymentStatusBadge } from "@/components/customer/StatusBadge";
import { Modal } from "@/components/ui/Modal";
import { Empty, Loading, Notice } from "@/components/ui/Notice";
import {
  formatJamWib,
  formatRupiah,
  formatTanggalIndo,
  formatTanggalSingkat,
  isPaidStatus,
} from "@/lib/format";
import type { OrderWithDetails } from "@/lib/supabase/types";
import { buildAdminNotifyWaUrl } from "@/lib/whatsapp";

export default function AdminPemesanPage() {
  const [tanggal, setTanggal] = useState("");
  const [statusFilter, setStatusFilter] = useState("semua");
  const [q, setQ] = useState("");
  const [orders, setOrders] = useState<OrderWithDetails[]>([]);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [toast, setToast] = useState<string | null>(null);
  const [selectedOrder, setSelectedOrder] = useState<OrderWithDetails | null>(null);
  const [updatingId, setUpdatingId] = useState<number | null>(null);

  const loadOrders = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const params = new URLSearchParams();
      if (tanggal) params.set("tanggal", tanggal);
      if (statusFilter !== "semua") params.set("status", statusFilter);
      if (q.trim()) params.set("q", q.trim());

      const res = await fetch(`/api/admin/orders?${params.toString()}`);
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal memuat daftar pemesan.");
        return;
      }
      setOrders(json.orders ?? []);
    } catch {
      setErrorMsg("Gagal terhubung ke server.");
    } finally {
      setLoading(false);
    }
  }, [tanggal, statusFilter, q]);

  useEffect(() => {
    loadOrders();
  }, [loadOrders]);

  const updateKitchenStatus = async (order: OrderWithDetails, nextStatus: string) => {
    setUpdatingId(order.id);
    setErrorMsg(null);
    setToast(null);
    try {
      const res = await fetch(`/api/admin/orders/${order.id}/status`, {
        method: "PATCH",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ status: nextStatus }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal memperbarui status dapur.");
        return;
      }
      setToast(`Status pesanan ${order.kode} diperbarui menjadi "${nextStatus}".`);
      await loadOrders();
      if (selectedOrder?.id === order.id) {
        setSelectedOrder({ ...order, status: nextStatus });
      }
    } finally {
      setUpdatingId(null);
    }
  };

  return (
    <div className="space-y-5">
      <div>
        <h1 className="h-page text-ink">Daftar Pemesan</h1>
        <p className="mt-0.5 text-sm text-ink-soft">
          Kelola antrean masak dapur, ubah status siap diambil, dan kirim notifikasi WhatsApp.
        </p>
      </div>

      {/* Filter menumpuk rapi di HP, melebar mulai sm */}
      <div className="card card-pad grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <div className="sm:col-span-2">
          <label htmlFor="filter-q" className="label">
            Cari pesanan
          </label>
          <input
            id="filter-q"
            type="search"
            placeholder="Kode pesanan, nama, atau nomor WhatsApp"
            value={q}
            onChange={(e) => setQ(e.target.value)}
            className="field"
          />
        </div>
        <div>
          <label htmlFor="filter-tgl" className="label">
            Tanggal ambil
          </label>
          <input
            id="filter-tgl"
            type="date"
            value={tanggal}
            onChange={(e) => setTanggal(e.target.value)}
            className="field"
          />
        </div>
        <div>
          <label htmlFor="filter-status" className="label">
            Status dapur
          </label>
          <select
            id="filter-status"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="field"
          >
            <option value="semua">Semua status</option>
            <option value="Menunggu Konfirmasi">Menunggu Konfirmasi</option>
            <option value="Dikonfirmasi">Dikonfirmasi</option>
            <option value="Sedang Dimasak">Sedang Dimasak</option>
            <option value="Siap Diambil">Siap Diambil</option>
            <option value="Selesai">Selesai</option>
            <option value="Dibatalkan">Dibatalkan</option>
          </select>
        </div>
      </div>

      {errorMsg && <Notice tone="bad">{errorMsg}</Notice>}
      {toast && <Notice tone="ok">{toast}</Notice>}

      {loading ? (
        <Loading>Memuat daftar pemesan...</Loading>
      ) : orders.length === 0 ? (
        <Empty>Tidak ada pesanan yang cocok dengan filter saat ini.</Empty>
      ) : (
        <div className="space-y-3">
          {orders.map((order) => {
            const paid = isPaidStatus(order.status_bayar);
            return (
              <article key={order.id} className="card card-pad space-y-3">
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <h2 className="h-sec text-ink">{order.kode}</h2>
                    <p className="text-sm font-bold text-ink">
                      {order.nama_pelanggan} ({order.no_wa})
                    </p>
                    <p className="text-xs text-ink-soft">
                      Ambil {formatTanggalSingkat(order.tanggal_ambil)},{" "}
                      {formatJamWib(order.jam_ambil)}
                    </p>
                  </div>
                  <div className="text-left sm:text-right">
                    <p className="num text-base font-extrabold text-ink">
                      {formatRupiah(order.nominal_bayar)}
                    </p>
                    <p className="num text-xs font-semibold text-ink-soft">{order.total_box} box</p>
                  </div>
                </div>

                <div className="flex flex-wrap gap-1.5">
                  <PaymentStatusBadge statusBayar={order.status_bayar} />
                  <KitchenStatusBadge status={order.status} />
                </div>

                <div className="flex flex-col gap-2 pt-1 sm:flex-row sm:flex-wrap">
                  <button
                    type="button"
                    onClick={() => setSelectedOrder(order)}
                    className="btn btn-secondary w-full sm:w-auto"
                  >
                    Lihat Detail
                  </button>

                  {paid &&
                    order.status !== "Sedang Dimasak" &&
                    order.status !== "Siap Diambil" &&
                    order.status !== "Selesai" && (
                      <button
                        type="button"
                        disabled={updatingId === order.id}
                        onClick={() => updateKitchenStatus(order, "Sedang Dimasak")}
                        className="btn btn-primary w-full sm:w-auto"
                      >
                        Mulai Masak
                      </button>
                    )}

                  {paid && order.status === "Sedang Dimasak" && (
                    <button
                      type="button"
                      disabled={updatingId === order.id}
                      onClick={() => updateKitchenStatus(order, "Siap Diambil")}
                      className="btn btn-ok w-full sm:w-auto"
                    >
                      Tandai Siap Diambil
                    </button>
                  )}

                  {paid && order.status === "Siap Diambil" && (
                    <button
                      type="button"
                      disabled={updatingId === order.id}
                      onClick={() => updateKitchenStatus(order, "Selesai")}
                      className="btn btn-ink w-full sm:w-auto"
                    >
                      Tandai Selesai
                    </button>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}

      <Modal
        open={Boolean(selectedOrder)}
        onClose={() => setSelectedOrder(null)}
        title={`Detail Pesanan ${selectedOrder?.kode || ""}`}
      >
        {selectedOrder && (
          <div className="space-y-4">
            <div>
              <p className="text-base font-extrabold text-ink">{selectedOrder.nama_pelanggan}</p>
              <p className="text-sm text-ink-soft">
                WA: {selectedOrder.no_wa} | Ambil {formatTanggalIndo(selectedOrder.tanggal_ambil)},{" "}
                {formatJamWib(selectedOrder.jam_ambil)}
              </p>
              <div className="mt-2 flex flex-wrap gap-1.5">
                <PaymentStatusBadge statusBayar={selectedOrder.status_bayar} />
                <KitchenStatusBadge status={selectedOrder.status} />
              </div>
            </div>

            <hr className="nota-rule" />

            <ul className="space-y-2 text-sm">
              {selectedOrder.items.map((it) => (
                <li key={it.id} className="leader">
                  <span className="text-ink">
                    {it.nama_menu} x <strong>{it.jumlah}</strong> {it.unit}
                  </span>
                  <span className="leader-dots" aria-hidden="true" />
                  <span className="num shrink-0 font-bold text-ink">
                    {formatRupiah(it.subtotal)}
                  </span>
                </li>
              ))}
            </ul>

            <hr className="nota-rule" />

            <div className="space-y-1.5 text-sm">
              <div className="flex justify-between text-ink-soft">
                <span>Subtotal ({selectedOrder.total_box} box)</span>
                <strong className="num text-ink">{formatRupiah(selectedOrder.total_harga)}</strong>
              </div>
              {selectedOrder.diskon > 0 && (
                <div className="flex justify-between text-ok">
                  <span>Diskon 5%</span>
                  <strong className="num">-{formatRupiah(selectedOrder.diskon)}</strong>
                </div>
              )}
              <div className="flex justify-between pt-1 text-base font-extrabold text-ink">
                <span>Total Tagihan Bersih</span>
                <span className="num">{formatRupiah(selectedOrder.nominal_bayar)}</span>
              </div>
            </div>

            {selectedOrder.catatan && (
              <p className="rounded-ctl bg-cream p-3 text-sm text-ink-soft">
                <strong className="text-ink">Catatan:</strong> {selectedOrder.catatan}
              </p>
            )}

            <div className="flex flex-col gap-2 pt-1 sm:flex-row">
              {selectedOrder.token_nota && (
                <Link
                  href={`/invoice?kode=${encodeURIComponent(
                    selectedOrder.kode
                  )}&t=${encodeURIComponent(selectedOrder.token_nota)}`}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="btn btn-secondary flex-1"
                >
                  Buka Invoice
                </Link>
              )}
              <a
                href={buildAdminNotifyWaUrl(
                  selectedOrder,
                  selectedOrder.status === "Siap Diambil"
                    ? "siap_diambil"
                    : selectedOrder.status === "Sedang Dimasak"
                    ? "dimasak"
                    : selectedOrder.status === "Selesai"
                    ? "selesai"
                    : "lunas"
                )}
                target="_blank"
                rel="noopener noreferrer"
                className="btn btn-ok flex-1"
              >
                Kirim Notifikasi WhatsApp
              </a>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
