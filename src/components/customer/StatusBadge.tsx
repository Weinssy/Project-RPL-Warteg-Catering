import { getKitchenStatusMeta, getPaymentStatusMeta, type BadgeMeta } from "@/lib/format";

const TONE_CLASS: Record<BadgeMeta["tone"], string> = {
  success: "badge-ok",
  warning: "badge-warn",
  danger: "badge-bad",
  info: "badge-neutral",
  neutral: "badge-neutral",
};

/* Dua badge ini menandai status nyata dari database, jadi dipakai sebagai label, bukan hiasan. */
export function PaymentStatusBadge({ statusBayar }: { statusBayar: string }) {
  const meta = getPaymentStatusMeta(statusBayar);
  return <span className={`badge ${TONE_CLASS[meta.tone]}`}>{meta.label}</span>;
}

export function KitchenStatusBadge({ status }: { status: string }) {
  const meta = getKitchenStatusMeta(status);
  return <span className={`badge ${TONE_CLASS[meta.tone]}`}>{meta.label}</span>;
}
