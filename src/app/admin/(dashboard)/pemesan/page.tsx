"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import {
  AlertCircle,
  CheckCircle2,
  ChefHat,
  Eye,
  FileText,
  Loader2,
  MessageCircle,
  PackageCheck,
  Search,
  X,
} from "lucide-react";
import { KitchenStatusBadge, PaymentStatusBadge } from "@/components/customer/StatusBadge";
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
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-extrabold tracking-tight text-[#1a1c1a]">Daftar Pemesan</h1>
        <p className="mt-0.5 text-sm text-[#5a4138]">
          Kelola antrean masak dapur, perbarui status siap diambil, dan kirim notifikasi WhatsApp
          pelanggan.
        </p>
      </div>

      {/* Filters */}
      <div className="grid gap-3 rounded-2xl border border-[#e8e4df] bg-white p-4 sm:grid-cols-4">
        <div className="relative sm:col-span-2">
          <Search className="pointer-events-none absolute left-3 top-3 h-4 w-4 text-[#5a4138]" />
          <input
            type="text"
            placeholder="Cari kode pesanan, nama, atau No. WA..."
            value={q}
            onChange={(e) => setQ(e.target.value)}
            className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] py-2 pl-9 pr-3 text-sm focus:border-[#a33900] focus:bg-white focus:outline-none"
          />
        </div>
        <input
          type="date"
          value={tanggal}
          onChange={(e) => setTanggal(e.target.value)}
          className="rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm font-semibold focus:border-[#a33900] focus:bg-white focus:outline-none"
        />
        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
          className="rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm font-semibold focus:border-[#a33900] focus:bg-white focus:outline-none"
        >
          <option value="semua">Semua Status Dapur</option>
          <option value="Menunggu Konfirmasi">Menunggu Konfirmasi</option>
          <option value="Dikonfirmasi">Dikonfirmasi</option>
          <option value="Sedang Dimasak">Sedang Dimasak</option>
          <option value="Siap Diambil">Siap Diambil</option>
          <option value="Selesai">Selesai</option>
          <option value="Dibatalkan">Dibatalkan</option>
        </select>
      </div>

      {errorMsg && (
        <div className="flex items-center gap-2 rounded-2xl bg-[#ffdad6] p-4 text-sm font-semibold text-[#ba1a1a]">
          <AlertCircle className="h-5 w-5 shrink-0" />
          <span>{errorMsg}</span>
        </div>
      )}

      {toast && (
        <div className="flex items-center gap-2 rounded-2xl bg-[#e8f5e9] p-4 text-sm font-semibold text-[#006947]">
          <CheckCircle2 className="h-5 w-5 shrink-0" />
          <span>{toast}</span>
        </div>
      )}

      {loading ? (
        <div className="flex items-center gap-2 py-12 text-sm text-[#5a4138]">
          <Loader2 className="h-5 w-5 animate-spin text-[#a33900]" />
          <span>Memuat daftar pemesan...</span>
        </div>
      ) : orders.length === 0 ? (
        <div className="rounded-2xl border border-[#e8e4df] bg-white p-10 text-center text-sm text-[#5a4138]">
          Tidak ada pesanan yang cocok dengan filter.
        </div>
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-[#e8e4df] bg-white shadow-xs">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-[#e8e4df] bg-[#faf9f6] text-xs uppercase text-[#5a4138]">
                <th className="px-4 py-3">Kode & Pemesan</th>
                <th className="px-3 py-3">Jadwal Ambil</th>
                <th className="px-3 py-3 text-right">Box & Total</th>
                <th className="px-3 py-3">Status</th>
                <th className="px-4 py-3 text-right">Aksi Dapur</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#f1ece6]">
              {orders.map((order) => {
                const paid = isPaidStatus(order.status_bayar);
                return (
                  <tr key={order.id} className="hover:bg-[#faf9f6]">
                    <td className="px-4 py-3">
                      <span className="font-mono text-xs font-extrabold text-[#a33900]">
                        {order.kode}
                      </span>
                      <p className="font-bold text-[#1a1c1a]">{order.nama_pelanggan}</p>
                      <p className="text-xs text-[#5a4138]">{order.no_wa}</p>
                    </td>
                    <td className="px-3 py-3 text-xs text-[#5a4138]">
                      <strong className="block text-[#1a1c1a]">
                        {formatTanggalSingkat(order.tanggal_ambil)}
                      </strong>
                      <span>{formatJamWib(order.jam_ambil)}</span>
                    </td>
                    <td className="px-3 py-3 text-right">
                      <strong className="block tabular-nums text-[#1a1c1a]">
                        {order.total_box} box
                      </strong>
                      <span className="text-xs font-bold text-[#a33900]">
                        {formatRupiah(order.nominal_bayar)}
                      </span>
                    </td>
                    <td className="px-3 py-3">
                      <div className="flex flex-col items-start gap-1">
                        <PaymentStatusBadge statusBayar={order.status_bayar} />
                        <KitchenStatusBadge status={order.status} />
                      </div>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex flex-wrap justify-end gap-1.5">
                        <button
                          type="button"
                          onClick={() => setSelectedOrder(order)}
                          className="inline-flex items-center gap-1 rounded-lg border border-[#e8e4df] bg-white px-2.5 py-1.5 text-xs font-bold text-[#1a1c1a] hover:bg-[#f4f3f1]"
                        >
                          <Eye className="h-3.5 w-3.5" />
                          Detail
                        </button>

                        {paid &&
                          order.status !== "Sedang Dimasak" &&
                          order.status !== "Siap Diambil" &&
                          order.status !== "Selesai" && (
                            <button
                              type="button"
                              disabled={updatingId === order.id}
                              onClick={() => updateKitchenStatus(order, "Sedang Dimasak")}
                              className="inline-flex items-center gap-1 rounded-lg bg-[#1e40af] px-2.5 py-1.5 text-xs font-bold text-white hover:bg-[#1e3a8a] disabled:opacity-50"
                            >
                              <ChefHat className="h-3.5 w-3.5" />
                              Mulai Masak
                            </button>
                          )}

                        {paid && order.status === "Sedang Dimasak" && (
                          <button
                            type="button"
                            disabled={updatingId === order.id}
                            onClick={() => updateKitchenStatus(order, "Siap Diambil")}
                            className="inline-flex items-center gap-1 rounded-lg bg-[#006947] px-2.5 py-1.5 text-xs font-bold text-white hover:bg-[#005237] disabled:opacity-50"
                          >
                            <PackageCheck className="h-3.5 w-3.5" />
                            Siap Diambil
                          </button>
                        )}

                        {paid && order.status === "Siap Diambil" && (
                          <button
                            type="button"
                            disabled={updatingId === order.id}
                            onClick={() => updateKitchenStatus(order, "Selesai")}
                            className="inline-flex items-center gap-1 rounded-lg bg-[#1a1c1a] px-2.5 py-1.5 text-xs font-bold text-white hover:bg-[#333] disabled:opacity-50"
                          >
                            <CheckCircle2 className="h-3.5 w-3.5" />
                            Selesai
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      {/* Detail Modal */}
      {selectedOrder && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
          <div className="max-h-[90vh] w-full max-w-lg overflow-y-auto rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-start justify-between gap-3 border-b border-[#e8e4df] pb-3">
              <div>
                <span className="font-mono text-xs font-extrabold text-[#a33900]">
                  {selectedOrder.kode}
                </span>
                <h2 className="text-lg font-extrabold text-[#1a1c1a]">
                  {selectedOrder.nama_pelanggan}
                </h2>
                <p className="text-xs text-[#5a4138]">
                  WA: {selectedOrder.no_wa} • Ambil {formatTanggalIndo(selectedOrder.tanggal_ambil)}{" "}
                  pukul {formatJamWib(selectedOrder.jam_ambil)}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setSelectedOrder(null)}
                className="rounded-lg p-1.5 hover:bg-[#f4f3f1]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="mt-4 flex flex-wrap gap-2">
              <PaymentStatusBadge statusBayar={selectedOrder.status_bayar} />
              <KitchenStatusBadge status={selectedOrder.status} />
            </div>

            <ul className="mt-4 divide-y divide-[#f1ece6] text-sm">
              {selectedOrder.items.map((it) => (
                <li key={it.id} className="flex justify-between py-2">
                  <span>
                    {it.nama_menu} × <strong>{it.jumlah}</strong> {it.unit}
                  </span>
                  <span className="font-bold">{formatRupiah(it.subtotal)}</span>
                </li>
              ))}
            </ul>

            <div className="mt-3 space-y-1 rounded-xl bg-[#faf9f6] p-3 text-xs">
              <div className="flex justify-between">
                <span>Subtotal ({selectedOrder.total_box} box)</span>
                <strong>{formatRupiah(selectedOrder.total_harga)}</strong>
              </div>
              {selectedOrder.diskon > 0 && (
                <div className="flex justify-between text-[#006947]">
                  <span>Voucher Diskon 5%</span>
                  <strong>-{formatRupiah(selectedOrder.diskon)}</strong>
                </div>
              )}
              <div className="flex justify-between border-t border-[#e8e4df] pt-1.5 text-sm font-extrabold">
                <span>Total Tagihan Bersih</span>
                <span className="text-[#a33900]">{formatRupiah(selectedOrder.nominal_bayar)}</span>
              </div>
            </div>

            {selectedOrder.catatan && (
              <p className="mt-3 rounded-xl bg-[#fff8f5] p-3 text-xs text-[#5a4138]">
                <strong className="text-[#1a1c1a]">Catatan:</strong> {selectedOrder.catatan}
              </p>
            )}

            <div className="mt-5 flex flex-wrap gap-2">
              {selectedOrder.token_nota && (
                <Link
                  href={`/invoice?kode=${encodeURIComponent(selectedOrder.kode)}&t=${encodeURIComponent(
                    selectedOrder.token_nota
                  )}`}
                  target="_blank"
                  className="inline-flex items-center gap-1.5 rounded-xl border border-[#e8e4df] px-3.5 py-2 text-xs font-bold text-[#1a1c1a] hover:bg-[#f4f3f1]"
                >
                  <FileText className="h-3.5 w-3.5" />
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
                className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-xl bg-[#006947] px-3.5 py-2 text-xs font-bold text-white hover:bg-[#005237]"
              >
                <MessageCircle className="h-3.5 w-3.5" />
                Kirim Notifikasi WhatsApp
              </a>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
