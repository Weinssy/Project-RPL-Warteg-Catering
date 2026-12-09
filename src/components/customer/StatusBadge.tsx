import {
  getBadgeClasses,
  getKitchenStatusMeta,
  getPaymentStatusMeta,
} from "@/lib/format";

export function PaymentStatusBadge({ statusBayar }: { statusBayar: string }) {
  const meta = getPaymentStatusMeta(statusBayar);
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-bold ${getBadgeClasses(
        meta.tone
      )}`}
    >
      {meta.label}
    </span>
  );
}

export function KitchenStatusBadge({ status }: { status: string }) {
  const meta = getKitchenStatusMeta(status);
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-bold ${getBadgeClasses(
        meta.tone
      )}`}
    >
      {meta.label}
    </span>
  );
}
