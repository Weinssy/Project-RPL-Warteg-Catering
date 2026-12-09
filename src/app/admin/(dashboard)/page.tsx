"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { KitchenStatusBadge, PaymentStatusBadge } from "@/components/customer/StatusBadge";
import { Empty, Loading, Notice } from "@/components/ui/Notice";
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
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="h-page text-ink">Dashboard Operasional</h1>
          <p className="mt-0.5 text-sm text-ink-soft">
            Ringkasan kuota harian 120 box dan antrean verifikasi.
          </p>
        </div>

        <div className="flex flex-col gap-2 sm:flex-row sm:items-end">
          <div>
            <label htmlFor="dash-tanggal" className="label">
              Tanggal pantauan
            </label>
            <input
              id="dash-tanggal"
              type="date"
              value={tanggal}
              onChange={(e) => setTanggal(e.target.value)}
              className="field font-bold"
            />
          </div>
          <button
            type="button"
            onClick={() => loadData(tanggal)}
            disabled={loading}
            className="btn btn-secondary"
          >
            {loading ? "Memuat..." : "Muat ulang"}
          </button>
        </div>
      </div>

      {errorMsg && <Notice tone="bad">{errorMsg}</Notice>}

      {loading && !data ? (
        <Loading>Memuat data operasional...</Loading>
      ) : (
        data && (
          <>
            {/* Fokus utama: kapasitas kuota tanggal terpilih */}
            <section className="card card-pad">
              <div className="flex flex-wrap items-baseline justify-between gap-2">
                <div>
                  <h2 className="text-sm font-bold text-ink-soft">
                    Kuota Dapur, {formatTanggalIndo(data.tanggal)}
                  </h2>
                  <p className="num mt-1 text-3xl font-extrabold text-ink">
                    {data.stats.box_dipesan}{" "}
                    <span className="text-base font-semibold text-ink-soft">
                      box dipesan dari {data.stats.kapasitas_harian}
                    </span>
                  </p>
                </div>
                <p className="num text-base font-extrabold text-ok">
                  Sisa {data.stats.sisa_kuota} box
                </p>
              </div>

              <div
                className="mt-3 h-2.5 w-full overflow-hidden rounded-ctl bg-sand"
                role="progressbar"
                aria-label="Kapasitas kuota terpakai"
                aria-valuenow={data.stats.box_dipesan}
                aria-valuemin={0}
                aria-valuemax={data.stats.kapasitas_harian}
              >
                <div
                  className={`h-full ${
                    data.stats.persen_kuota >= 90 ? "bg-bad" : "bg-accent"
                  }`}
                  style={{ width: `${Math.min(100, data.stats.persen_kuota)}%` }}
                />
              </div>
            </section>

            {/* Dua ringkasan sekunder yang bervariasi dengan tautan langsung */}
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="card card-pad flex items-center justify-between gap-4">
                <div>
                  <p className="text-xs font-bold text-ink-soft">Menunggu Verifikasi Bayar</p>
                  <p className="num mt-1 text-2xl font-extrabold text-ink">
                    {data.stats.menunggu_verifikasi} pesanan
                  </p>
                </div>
                <Link href="/admin/verifikasi" className="btn btn-primary shrink-0">
                  Buka Antrean
                </Link>
              </div>

              <div className="card card-pad flex items-center justify-between gap-4">
                <div>
                  <p className="text-xs font-bold text-ink-soft">Menu Tersedia Hari Ini</p>
                  <p className="num mt-1 text-2xl font-extrabold text-ink">
                    {data.stats.menu_aktif_count} menu
                  </p>
                  <p className="text-xs text-ink-soft">
                    Total sisa stok: {data.stats.total_stok_aktif} porsi/box
                  </p>
                </div>
                <Link href="/admin/menu-harian" className="btn btn-secondary shrink-0">
                  Kelola Menu
                </Link>
              </div>
            </div>

            {/* Pesanan terbaru sebagai daftar baris (tanpa tabel agar rapi di 360px) */}
            <section className="card card-pad">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="h-sec text-ink">Pesanan Terbaru</h2>
                <Link href="/admin/pemesan" className="link text-sm">
                  Lihat semua pemesan
                </Link>
              </div>

              {data.recent_orders.length === 0 ? (
                <div className="mt-4">
                  <Empty>Belum ada pesanan katering masuk.</Empty>
                </div>
              ) : (
                <ul className="mt-4 divide-y divide-rule">
                  {data.recent_orders.map((order) => (
                    <li
                      key={order.id}
                      className="flex flex-col gap-2 py-3 sm:flex-row sm:items-center sm:justify-between"
                    >
                      <div className="min-w-0">
                        <p className="text-sm font-extrabold text-ink">
                          {order.kode} ({order.nama_pelanggan})
                        </p>
                        <p className="text-xs text-ink-soft">
                          {order.total_box} box | Ambil {formatTanggalSingkat(order.tanggal_ambil)},{" "}
                          {formatJamWib(order.jam_ambil)}
                        </p>
                      </div>

                      <div className="flex flex-wrap items-center gap-2 sm:justify-end">
                        <span className="num text-sm font-extrabold text-ink">
                          {formatRupiah(order.nominal_bayar)}
                        </span>
                        <PaymentStatusBadge statusBayar={order.status_bayar} />
                        <KitchenStatusBadge status={order.status} />
                      </div>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </>
        )
      )}
    </div>
  );
}
