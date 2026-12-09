import { WARTEG_CONFIG } from "./config";

export function formatRupiah(amount: number | null | undefined): string {
  const num = Number(amount ?? 0);
  return new Intl.NumberFormat("id-ID", {
    style: "currency",
    currency: "IDR",
    maximumFractionDigits: 0,
  }).format(Number.isFinite(num) ? num : 0);
}

export function formatTanggalIndo(isoDate: string | null | undefined): string {
  if (!isoDate) return "-";
  const clean = isoDate.slice(0, 10);
  const [y, m, d] = clean.split("-").map(Number);
  if (!y || !m || !d) return isoDate;
  const date = new Date(Date.UTC(y, m - 1, d, 12, 0, 0));
  return new Intl.DateTimeFormat("id-ID", {
    weekday: "long",
    day: "numeric",
    month: "long",
    year: "numeric",
    timeZone: "UTC",
  }).format(date);
}

export function formatTanggalSingkat(isoDate: string | null | undefined): string {
  if (!isoDate) return "-";
  const clean = isoDate.slice(0, 10);
  const [y, m, d] = clean.split("-").map(Number);
  if (!y || !m || !d) return isoDate;
  const date = new Date(Date.UTC(y, m - 1, d, 12, 0, 0));
  return new Intl.DateTimeFormat("id-ID", {
    day: "numeric",
    month: "short",
    year: "numeric",
    timeZone: "UTC",
  }).format(date);
}

export function formatDateTimeWib(isoTimestamp: string | null | undefined): string {
  if (!isoTimestamp) return "-";
  const date = new Date(isoTimestamp);
  if (Number.isNaN(date.getTime())) return isoTimestamp;
  return (
    new Intl.DateTimeFormat("id-ID", {
      day: "numeric",
      month: "short",
      year: "numeric",
      hour: "2-digit",
      minute: "2-digit",
      timeZone: WARTEG_CONFIG.TIMEZONE,
    }).format(date) + " WIB"
  );
}

export function formatJamWib(jam: string | null | undefined): string {
  if (!jam) return "-";
  return `${jam.slice(0, 5)} WIB`;
}

export interface BadgeMeta {
  label: string;
  tone: "neutral" | "warning" | "info" | "success" | "danger";
}

export function getPaymentStatusMeta(statusBayar: string): BadgeMeta {
  switch (statusBayar) {
    case "berhasil":
    case "lunas":
      return { label: "LUNAS", tone: "success" };
    case "menunggu_verifikasi":
      return { label: "Menunggu Verifikasi", tone: "info" };
    case "ditolak":
      return { label: "Bukti Ditolak", tone: "danger" };
    case "kedaluwarsa":
      return { label: "Kedaluwarsa", tone: "danger" };
    case "dibatalkan":
    case "gagal":
      return { label: "Dibatalkan", tone: "danger" };
    case "belum_bayar":
    case "menunggu":
    default:
      return { label: "Belum Dibayar", tone: "warning" };
  }
}

export function getKitchenStatusMeta(status: string): BadgeMeta {
  switch (status) {
    case "Sedang Dimasak":
      return { label: "Sedang Dimasak", tone: "info" };
    case "Siap Diambil":
      return { label: "Siap Diambil", tone: "success" };
    case "Selesai":
      return { label: "Selesai", tone: "success" };
    case "Dibatalkan":
      return { label: "Dibatalkan", tone: "danger" };
    case "Dikonfirmasi":
      return { label: "Dikonfirmasi", tone: "info" };
    case "Menunggu Pembayaran":
    case "Menunggu Verifikasi":
    case "Menunggu Konfirmasi":
    default:
      return { label: status || "Menunggu Konfirmasi", tone: "warning" };
  }
}

export function isPaidStatus(statusBayar: string): boolean {
  return statusBayar === "berhasil" || statusBayar === "lunas";
}

export function getBadgeClasses(tone: BadgeMeta["tone"]): string {
  switch (tone) {
    case "success":
      return "bg-[#e8f5e9] text-[#1b6e44] border-[#bbf7d0]";
    case "info":
      return "bg-[#eff6ff] text-[#1e40af] border-[#bfdbfe]";
    case "warning":
      return "bg-[#fff8ed] text-[#92400e] border-[#fde68a]";
    case "danger":
      return "bg-[#ffdad6] text-[#ba1a1a] border-[#fecaca]";
    default:
      return "bg-[#f4f3f1] text-[#68544b] border-[#eadfd3]";
  }
}
