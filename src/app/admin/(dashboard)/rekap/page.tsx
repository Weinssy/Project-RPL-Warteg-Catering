"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { KitchenStatusBadge, PaymentStatusBadge } from "@/components/customer/StatusBadge";
import { Empty, Loading, Notice } from "@/components/ui/Notice";
import { getJakartaTodayISO, getMinPickupDateISO } from "@/lib/business-rules";
import { formatJamWib, formatRupiah, formatTanggalIndo } from "@/lib/format";
import type { OrderWithDetails } from "@/lib/supabase/types";
import { buildAdminNotifyWaUrl } from "@/lib/whatsapp";

interface RecapResponse {
  ok: boolean;
  bulan: string;
  tanggal: string;
  kapasitas_harian: number;
  calendar: Record<string, { total_box: number; jumlah_pesanan: number }>;
  summary: {
    total_box: number;
    sisa_kuota: number;
    jumlah_pesanan: number;
    total_omzet: number;
  };
  menu_recap: Array<{
    menu_id: number;
    nama_menu: string;
    unit: string;
    total_jumlah: number;
    total_nominal: number;
  }>;
  orders: OrderWithDetails[];
  pesan?: string;
}

const MONTH_NAMES = [
  "Januari",
  "Februari",
  "Maret",
  "April",
  "Mei",
  "Juni",
  "Juli",
  "Agustus",
  "September",
  "Oktober",
  "November",
  "Desember",
];

export default function AdminRekapPage() {
  const initialDate = useMemo(() => getMinPickupDateISO(), []);
  const [bulan, setBulan] = useState(() => initialDate.slice(0, 7));
  const [tanggal, setTanggal] = useState(initialDate);
  const [data, setData] = useState<RecapResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadRecap = useCallback(async (b: string, t: string) => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await fetch(
        `/api/admin/recap?bulan=${encodeURIComponent(b)}&tanggal=${encodeURIComponent(t)}`
      );
      const json = (await res.json()) as RecapResponse;
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal memuat kalender dan rekap pesanan.");
        return;
      }
      setData(json);
    } catch {
      setErrorMsg("Gagal terhubung ke server.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadRecap(bulan, tanggal);
  }, [bulan, tanggal, loadRecap]);

  const [year, month] = bulan.split("-").map(Number);
  const todayIso = useMemo(() => getJakartaTodayISO(), []);

  const shiftMonth = (delta: number) => {
    const d = new Date(Date.UTC(year, month - 1 + delta, 1));
    const nextB = `${d.getUTCFullYear()}-${String(d.getUTCMonth() + 1).padStart(2, "0")}`;
    setBulan(nextB);
  };

  const calendarCells = useMemo(() => {
    const firstWeekday = new Date(Date.UTC(year, month - 1, 1)).getUTCDay();
    const daysInMonth = new Date(Date.UTC(year, month, 0)).getUTCDate();
    const cells: Array<{ iso: string | null; day: number | null }> = [];
    for (let i = 0; i < firstWeekday; i++) cells.push({ iso: null, day: null });
    for (let d = 1; d <= daysInMonth; d++) {
      cells.push({
        iso: `${year}-${String(month).padStart(2, "0")}-${String(d).padStart(2, "0")}`,
        day: d,
      });
    }
    return cells;
  }, [year, month]);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="h-page text-ink">Kalender Kuota dan Rekap Dapur</h1>
        <p className="mt-0.5 text-sm text-ink-soft">
          Pilih tanggal pada kalender untuk melihat total beban produksi dapur (maksimal 120 box).
        </p>
      </div>

      {errorMsg && <Notice tone="bad">{errorMsg}</Notice>}

      <div className="grid gap-6 lg:grid-cols-12 lg:items-start">
        {/* Kalender bulanan */}
        <section className="card card-pad lg:col-span-7">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="h-sec text-ink">
              {MONTH_NAMES[(month - 1) % 12]} {year}
            </h2>
            <div className="flex gap-2">
              <button type="button" onClick={() => shiftMonth(-1)} className="btn btn-secondary">
                Bulan lalu
              </button>
              <button type="button" onClick={() => shiftMonth(1)} className="btn btn-secondary">
                Bulan depan
              </button>
            </div>
          </div>

          <div className="mt-4 grid grid-cols-7 gap-1 text-center text-xs font-bold text-ink-soft">
            {["Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab"].map((d) => (
              <div key={d} className="py-1">
                {d}
              </div>
            ))}
          </div>

          <div className="mt-1 grid grid-cols-7 gap-1">
            {calendarCells.map((cell, idx) => {
              if (!cell.iso || !cell.day) {
                return <div key={`empty-${idx}`} className="min-h-12" aria-hidden="true" />;
              }
              const info = data?.calendar[cell.iso];
              const boxes = info?.total_box ?? 0;
              const selected = cell.iso === tanggal;
              const isToday = cell.iso === todayIso;
              const ratio = boxes / (data?.kapasitas_harian || 120);

              return (
                <button
                  key={cell.iso}
                  type="button"
                  onClick={() => setTanggal(cell.iso!)}
                  aria-pressed={selected}
                  aria-label={`${formatTanggalIndo(cell.iso)}${isToday ? ", hari ini" : ""}, ${boxes} box`}
                  className={`flex min-h-13 flex-col items-center justify-between rounded-ctl border p-1 text-center transition-colors ${
                    selected
                      ? "border-2 border-ink bg-sand font-extrabold"
                      : "border-rule bg-paper hover:bg-cream"
                  }`}
                >
                  <span className={`num text-xs font-extrabold text-ink ${isToday ? "underline underline-offset-2" : ""}`}>
                    {cell.day}
                  </span>
                  {boxes > 0 ? (
                    <span
                      className={`num rounded-ctl px-1 text-xs font-bold ${
                        ratio >= 0.9
                          ? "bg-bad-bg text-bad"
                          : ratio >= 0.5
                          ? "bg-warn-bg text-warn"
                          : "bg-ok-bg text-ok"
                      }`}
                    >
                      {boxes}
                    </span>
                  ) : (
                    <span className="num text-xs text-ink-soft">0</span>
                  )}
                </button>
              );
            })}
          </div>
          <p className="hint mt-3">Angka di bawah tanggal menunjukkan jumlah box terpesan.</p>
        </section>

        {/* Rekap produksi tanggal terpilih */}
        <section className="card card-pad lg:col-span-5">
          <p className="text-xs font-bold text-ink-soft">Rekap Produksi Dapur</p>
          <h2 className="h-sec mt-0.5 text-ink">{formatTanggalIndo(tanggal)}</h2>

          {loading && !data ? (
            <Loading>Memuat rekap tanggal terpilih...</Loading>
          ) : (
            data && (
              <>
                <dl className="mt-4 grid grid-cols-2 gap-3 rounded-ctl bg-cream p-3 text-sm">
                  <div>
                    <dt className="text-xs font-semibold text-ink-soft">Total box</dt>
                    <dd className="num text-xl font-extrabold text-ink">
                      {data.summary.total_box} / {data.kapasitas_harian}
                    </dd>
                  </div>
                  <div>
                    <dt className="text-xs font-semibold text-ink-soft">Omzet bersih</dt>
                    <dd className="num text-base font-extrabold text-ok">
                      {formatRupiah(data.summary.total_omzet)}
                    </dd>
                  </div>
                </dl>

                <hr className="nota-rule my-4" />

                <h3 className="text-sm font-extrabold text-ink">Kebutuhan Masak per Menu</h3>

                {data.menu_recap.length === 0 ? (
                  <p className="mt-3 text-sm text-ink-soft">
                    Belum ada jadwal produksi pada tanggal ini.
                  </p>
                ) : (
                  <ul className="mt-3 space-y-2.5 text-sm">
                    {data.menu_recap.map((m) => (
                      <li key={`${m.menu_id}-${m.nama_menu}`} className="leader">
                        <span className="font-bold text-ink">{m.nama_menu}</span>
                        <span className="leader-dots" aria-hidden="true" />
                        <span className="num shrink-0 font-extrabold text-ink">
                          {m.total_jumlah} {m.unit}
                        </span>
                      </li>
                    ))}
                  </ul>
                )}
              </>
            )
          )}
        </section>
      </div>

      {/* Daftar pesanan pada tanggal terpilih */}
      {data && (
        <section className="card card-pad">
          <h2 className="h-sec text-ink">
            Pesanan pada {formatTanggalIndo(tanggal)} ({data.orders.length})
          </h2>

          {data.orders.length === 0 ? (
            <div className="mt-3">
              <Empty>Tidak ada pesanan aktif pada tanggal ini.</Empty>
            </div>
          ) : (
            <ul className="mt-4 divide-y divide-rule">
              {data.orders.map((order) => (
                <li
                  key={order.id}
                  className="flex flex-col gap-3 py-3 sm:flex-row sm:items-center sm:justify-between"
                >
                  <div>
                    <p className="text-sm font-extrabold text-ink">
                      {order.kode} ({order.nama_pelanggan})
                    </p>
                    <p className="text-xs text-ink-soft">
                      {order.total_box} box | Ambil {formatJamWib(order.jam_ambil)}
                    </p>
                    <p className="mt-1 text-xs text-ink-soft">
                      {order.items.map((it) => `${it.nama_menu} (${it.jumlah})`).join(", ")}
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    <PaymentStatusBadge statusBayar={order.status_bayar} />
                    <KitchenStatusBadge status={order.status} />
                    <a
                      href={buildAdminNotifyWaUrl(order, "siap_diambil")}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="btn btn-ok w-full sm:w-auto"
                    >
                      WhatsApp Pelanggan
                    </a>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </section>
      )}
    </div>
  );
}
