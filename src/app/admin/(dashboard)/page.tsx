"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import {
  AlertCircle,
  ArrowRight,
  Calendar,
  CheckSquare,
  Loader2,
  Package,
  RefreshCw,
  UtensilsCrossed,
} from "lucide-react";
import { KitchenStatusBadge, PaymentStatusBadge } from "@/components/customer/StatusBadge";
import { getMinPickupDateISO } from "@/lib/business-rules";
import { formatJamWib, formatRupiah, formatTanggalIndo, formatTanggalSingkat } from "@/lib/format";
import type { OrderWithDetails } from "@/lib/supabase/types";

interface DashboardResponse {
  ok: boolean;
  tanggal: string;
  stats: {
    kapasitas_harian: number;
    box_dipesan: number;
    sisa_kuota: number;
    persen_kuota: number;
    total_stok_aktif: number;
    menu_aktif_count: number;
    menunggu_verifikasi: number;
  };
  recent_orders: OrderWithDetails[];
  pesan?: string;
}

export default function AdminDashboardPage() {
  const [tanggal, setTanggal] = useState(() => getMinPickupDateISO());
  const [data, setData] = useState<DashboardResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadData = useCallback(async (tgl: string) => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await fetch(`/api/admin/dashboard?tanggal=${encodeURIComponent(tgl)}`);
      const json = (await res.json()) as DashboardResponse;
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal memuat ringkasan dashboard.");
        return;
      }
      setData(json);
    } catch {
      setErrorMsg("Koneksi terputus saat memuat dashboard.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData(tanggal);
  }, [tanggal, loadData]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-[#1a1c1a]">
            Dashboard Operasional Dapur
          </h1>
          <p className="mt-0.5 text-sm text-[#5a4138]">
            Ringkasan kuota katering harian (120 box) dan antrean verifikasi pembayaran.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <div className="flex items-center gap-2 rounded-xl border border-[#e8e4df] bg-white px-3 py-2">
            <Calendar className="h-4 w-4 text-[#a33900]" />
            <input
              type="date"
              value={tanggal}
              onChange={(e) => setTanggal(e.target.value)}
              className="text-sm font-bold text-[#1a1c1a] focus:outline-none"
            />
          </div>
          <button
            type="button"
            onClick={() => loadData(tanggal)}
            className="inline-flex h-10 w-10 items-center justify-center rounded-xl border border-[#e8e4df] bg-white text-[#1a1c1a] hover:bg-[#f4f3f1]"
            title="Muat ulang"
          >
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          </button>
        </div>
      </div>

      {errorMsg && (
        <div className="flex items-center gap-2 rounded-2xl bg-[#ffdad6] p-4 text-sm font-semibold text-[#ba1a1a]">
          <AlertCircle className="h-5 w-5 shrink-0" />
          <span>{errorMsg}</span>
        </div>
      )}

      {loading && !data ? (
        <div className="flex items-center gap-2 py-12 text-sm text-[#5a4138]">
          <Loader2 className="h-5 w-5 animate-spin text-[#a33900]" />
          <span>Memuat data operasional...</span>
        </div>
      ) : (
        data && (
          <>
            {/* Stat Cards */}
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <div className="rounded-2xl border border-[#e8e4df] bg-white p-5 shadow-xs">
                <div className="flex items-center justify-between text-xs font-bold text-[#5a4138]">
                  <span>Box Dipesan</span>
                  <Package className="h-4 w-4 text-[#a33900]" />
                </div>
                <p className="mt-2 text-3xl font-extrabold tabular-nums text-[#1a1c1a]">
                  {data.stats.box_dipesan}
                  <span className="text-sm font-semibold text-[#5a4138]">
                    {" "}
                    / {data.stats.kapasitas_harian}
                  </span>
                </p>
                <div className="mt-2.5 h-2 w-full overflow-hidden rounded-full bg-[#e8e4df]">
                  <div
                    className={`h-full rounded-full ${
                      data.stats.persen_kuota >= 90 ? "bg-[#ba1a1a]" : "bg-[#a33900]"
                    }`}
                    style={{ width: `${Math.min(100, data.stats.persen_kuota)}%` }}
                  />
                </div>
              </div>

              <div className="rounded-2xl border border-[#e8e4df] bg-white p-5 shadow-xs">
                <div className="flex items-center justify-between text-xs font-bold text-[#5a4138]">
                  <span>Sisa Kuota Harian</span>
                  <Calendar className="h-4 w-4 text-[#006947]" />
                </div>
                <p className="mt-2 text-3xl font-extrabold tabular-nums text-[#006947]">
                  {data.stats.sisa_kuota} <span className="text-sm font-semibold">box</span>
                </p>
                <p className="mt-1 text-xs text-[#5a4138]">{formatTanggalIndo(data.tanggal)}</p>
              </div>

              <Link
                href="/admin/verifikasi"
                className="rounded-2xl border border-[#e8e4df] bg-white p-5 shadow-xs transition-colors hover:border-[#a33900]"
              >
                <div className="flex items-center justify-between text-xs font-bold text-[#5a4138]">
                  <span>Menunggu Verifikasi</span>
                  <CheckSquare className="h-4 w-4 text-[#1e40af]" />
                </div>
                <p className="mt-2 text-3xl font-extrabold tabular-nums text-[#1e40af]">
                  {data.stats.menunggu_verifikasi}
                </p>
                <p className="mt-1 inline-flex items-center gap-1 text-xs font-bold text-[#a33900]">
                  Buka antrean verifikasi <ArrowRight className="h-3.5 w-3.5" />
                </p>
              </Link>

              <Link
                href="/admin/menu-harian"
                className="rounded-2xl border border-[#e8e4df] bg-white p-5 shadow-xs transition-colors hover:border-[#a33900]"
              >
                <div className="flex items-center justify-between text-xs font-bold text-[#5a4138]">
                  <span>Menu Tersedia</span>
                  <UtensilsCrossed className="h-4 w-4 text-[#a33900]" />
                </div>
                <p className="mt-2 text-3xl font-extrabold tabular-nums text-[#1a1c1a]">
                  {data.stats.menu_aktif_count}
                </p>
                <p className="mt-1 text-xs text-[#5a4138]">
                  Total sisa stok: {data.stats.total_stok_aktif} porsi/box
                </p>
              </Link>
            </div>

            {/* Recent Orders */}
            <div className="rounded-2xl border border-[#e8e4df] bg-white p-5 shadow-xs">
              <div className="flex items-center justify-between">
                <h2 className="text-base font-extrabold text-[#1a1c1a]">Pesanan Terbaru</h2>
                <Link
                  href="/admin/pemesan"
                  className="inline-flex items-center gap-1 text-xs font-bold text-[#a33900] hover:underline"
                >
                  Lihat Semua <ArrowRight className="h-3.5 w-3.5" />
                </Link>
              </div>

              {data.recent_orders.length === 0 ? (
                <p className="py-10 text-center text-sm text-[#5a4138]">
                  Belum ada pesanan katering masuk.
                </p>
              ) : (
                <div className="mt-4 overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead>
                      <tr className="border-b border-[#e8e4df] text-xs uppercase text-[#5a4138]">
                        <th className="py-2.5 pr-4">Kode</th>
                        <th className="px-3 py-2.5">Pemesan</th>
                        <th className="px-3 py-2.5">Jadwal Ambil</th>
                        <th className="px-3 py-2.5 text-right">Total</th>
                        <th className="px-3 py-2.5">Pembayaran</th>
                        <th className="py-2.5 pl-3">Dapur</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-[#f1ece6]">
                      {data.recent_orders.map((order) => (
                        <tr key={order.id} className="hover:bg-[#faf9f6]">
                          <td className="py-3 pr-4 font-mono text-xs font-extrabold text-[#a33900]">
                            {order.kode}
                          </td>
                          <td className="px-3 py-3">
                            <p className="font-bold text-[#1a1c1a]">{order.nama_pelanggan}</p>
                            <p className="text-xs text-[#5a4138]">
                              {order.total_box} box • {order.no_wa}
                            </p>
                          </td>
                          <td className="px-3 py-3 text-xs text-[#5a4138]">
                            {formatTanggalSingkat(order.tanggal_ambil)} •{" "}
                            {formatJamWib(order.jam_ambil)}
                          </td>
                          <td className="px-3 py-3 text-right font-bold tabular-nums">
                            {formatRupiah(order.nominal_bayar)}
                          </td>
                          <td className="px-3 py-3">
                            <PaymentStatusBadge statusBayar={order.status_bayar} />
                          </td>
                          <td className="py-3 pl-3">
                            <KitchenStatusBadge status={order.status} />
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </>
        )
      )}
    </div>
  );
}
