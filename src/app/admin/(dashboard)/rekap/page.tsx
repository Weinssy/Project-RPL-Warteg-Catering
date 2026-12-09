"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  Loader2,
  MessageCircle,
  Utensils,
} from "lucide-react";
import { KitchenStatusBadge, PaymentStatusBadge } from "@/components/customer/StatusBadge";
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
        setErrorMsg(json.pesan || "Gagal memuat kalender & rekap pesanan.");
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
    const firstWeekday = new Date(Date.UTC(year, month - 1, 1)).getUTCDay(); // 0=Min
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
        <h1 className="text-2xl font-extrabold tracking-tight text-[#1a1c1a]">
          Kalender Kuota & Rekap Dapur
        </h1>
        <p className="mt-0.5 text-sm text-[#5a4138]">
          Pantau beban produksi harian (maks 120 box) dan total kebutuhan setiap menu per tanggal.
        </p>
      </div>

      {errorMsg && (
        <div className="flex items-center gap-2 rounded-2xl bg-[#ffdad6] p-4 text-sm font-semibold text-[#ba1a1a]">
          <AlertCircle className="h-5 w-5 shrink-0" />
          <span>{errorMsg}</span>
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-12">
        {/* Calendar */}
        <div className="rounded-2xl border border-[#e8e4df] bg-white p-5 shadow-xs lg:col-span-7">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-extrabold text-[#1a1c1a]">
              {MONTH_NAMES[(month - 1) % 12]} {year}
            </h2>
            <div className="flex gap-1.5">
              <button
                type="button"
                onClick={() => shiftMonth(-1)}
                className="flex h-8 w-8 items-center justify-center rounded-lg border border-[#e8e4df] hover:bg-[#f4f3f1]"
                aria-label="Bulan sebelumnya"
              >
                <ChevronLeft className="h-4 w-4" />
              </button>
              <button
                type="button"
                onClick={() => shiftMonth(1)}
                className="flex h-8 w-8 items-center justify-center rounded-lg border border-[#e8e4df] hover:bg-[#f4f3f1]"
                aria-label="Bulan berikutnya"
              >
                <ChevronRight className="h-4 w-4" />
              </button>
            </div>
          </div>

          <div className="mt-4 grid grid-cols-7 gap-1.5 text-center text-[11px] font-bold uppercase text-[#5a4138]">
            {["Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab"].map((d) => (
              <div key={d} className="py-1">
                {d}
              </div>
            ))}
          </div>

          <div className="mt-1 grid grid-cols-7 gap-1.5">
            {calendarCells.map((cell, idx) => {
              if (!cell.iso || !cell.day) {
                return <div key={`empty-${idx}`} className="h-16 rounded-xl bg-transparent" />;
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
                  className={`flex h-16 flex-col items-center justify-between rounded-xl border p-1.5 text-center transition-colors ${
                    selected
                      ? "border-[#a33900] bg-[#fff8f5] ring-2 ring-[#a33900]/30"
                      : isToday
                      ? "border-[#1a1c1a] bg-white"
                      : "border-[#e8e4df] bg-white hover:bg-[#faf9f6]"
                  }`}
                >
                  <span className="text-xs font-extrabold text-[#1a1c1a]">{cell.day}</span>
                  {boxes > 0 ? (
                    <span
                      className={`rounded-md px-1.5 py-0.5 text-[10px] font-extrabold tabular-nums ${
                        ratio >= 0.9
                          ? "bg-[#ffdad6] text-[#ba1a1a]"
                          : ratio >= 0.5
                          ? "bg-[#fef3c7] text-[#92400e]"
                          : "bg-[#e8f5e9] text-[#006947]"
                      }`}
                    >
                      {boxes} box
                    </span>
                  ) : (
                    <span className="text-[10px] text-[#b8a9a1]">0</span>
                  )}
                </button>
              );
            })}
          </div>
        </div>

        {/* Selected Date Production Recap */}
        <div className="space-y-5 lg:col-span-5">
          <div className="rounded-2xl border border-[#e8e4df] bg-white p-5 shadow-xs">
            <p className="text-xs font-bold uppercase tracking-wider text-[#a33900]">
              Rekap Produksi Dapur
            </p>
            <h2 className="mt-0.5 text-lg font-extrabold text-[#1a1c1a]">
              {formatTanggalIndo(tanggal)}
            </h2>

            {loading && !data ? (
              <div className="flex items-center gap-2 py-8 text-xs text-[#5a4138]">
                <Loader2 className="h-4 w-4 animate-spin text-[#a33900]" />
                <span>Memuat rekap...</span>
              </div>
            ) : (
              data && (
                <>
                  <div className="mt-4 grid grid-cols-2 gap-3">
                    <div className="rounded-xl bg-[#faf9f6] p-3">
                      <span className="text-[11px] font-semibold text-[#5a4138]">Total Box</span>
                      <p className="text-xl font-extrabold text-[#1a1c1a]">
                        {data.summary.total_box} / {data.kapasitas_harian}
                      </p>
                    </div>
                    <div className="rounded-xl bg-[#faf9f6] p-3">
                      <span className="text-[11px] font-semibold text-[#5a4138]">Omzet Bersih</span>
                      <p className="text-base font-extrabold text-[#006947]">
                        {formatRupiah(data.summary.total_omzet)}
                      </p>
                    </div>
                  </div>

                  <h3 className="mt-5 flex items-center gap-1.5 text-xs font-extrabold uppercase tracking-wider text-[#5a4138]">
                    <Utensils className="h-3.5 w-3.5 text-[#a33900]" />
                    Kebutuhan Masak per Menu
                  </h3>

                  {data.menu_recap.length === 0 ? (
                    <p className="mt-3 rounded-xl bg-[#faf9f6] p-4 text-center text-xs text-[#5a4138]">
                      Tidak ada jadwal produksi pada tanggal ini.
                    </p>
                  ) : (
                    <ul className="mt-2 divide-y divide-[#f1ece6] text-sm">
                      {data.menu_recap.map((m) => (
                        <li
                          key={`${m.menu_id}-${m.nama_menu}`}
                          className="flex items-center justify-between py-2.5"
                        >
                          <span className="font-bold text-[#1a1c1a]">{m.nama_menu}</span>
                          <span className="rounded-lg bg-[#fff8f5] px-2.5 py-1 text-xs font-extrabold text-[#a33900]">
                            {m.total_jumlah} {m.unit}
                          </span>
                        </li>
                      ))}
                    </ul>
                  )}
                </>
              )
            )}
          </div>
        </div>
      </div>

      {/* Orders scheduled on selected date */}
      {data && data.orders.length > 0 && (
        <div className="rounded-2xl border border-[#e8e4df] bg-white p-5 shadow-xs">
          <h2 className="text-base font-extrabold text-[#1a1c1a]">
            Daftar Pesanan ({data.orders.length}) — {formatTanggalIndo(tanggal)}
          </h2>
          <div className="mt-4 divide-y divide-[#f1ece6]">
            {data.orders.map((order) => (
              <div
                key={order.id}
                className="flex flex-wrap items-center justify-between gap-3 py-3"
              >
                <div>
                  <span className="font-mono text-xs font-extrabold text-[#a33900]">
                    {order.kode}
                  </span>
                  <p className="text-sm font-bold text-[#1a1c1a]">
                    {order.nama_pelanggan} • {order.total_box} box • Ambil{" "}
                    {formatJamWib(order.jam_ambil)}
                  </p>
                  <p className="text-xs text-[#5a4138]">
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
                    className="inline-flex items-center gap-1 rounded-lg bg-[#006947] px-2.5 py-1.5 text-xs font-bold text-white hover:bg-[#005237]"
                  >
                    <MessageCircle className="h-3.5 w-3.5" />
                    WA Pelanggan
                  </a>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
