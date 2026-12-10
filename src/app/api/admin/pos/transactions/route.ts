import { NextResponse, type NextRequest } from "next/server";
import { z } from "zod";
import { getVerifiedAdminSession } from "@/lib/auth";
import { getJakartaTodayISO } from "@/lib/business-rules";
import {
  getJakartaDayRangeISO,
  isValidIsoDate,
  summarizePosTransactions,
} from "@/lib/pos-rules";
import { createSupabaseServerClient } from "@/lib/supabase/server";
import type {
  PosTransactionItemRow,
  PosTransactionRow,
  PosTransactionWithItems,
} from "@/lib/supabase/types";

export const dynamic = "force-dynamic";

const PG_INT_MAX = 2_147_483_647;

const CreatePosTransactionSchema = z.object({
  tipe_pesanan: z.enum(["dine_in", "bungkus"]),
  metode_bayar: z.enum(["tunai", "qris"]),
  uang_diterima: z
    .number()
    .int()
    .min(0, "Uang diterima tidak boleh negatif.")
    .max(PG_INT_MAX, "Uang diterima melebihi batas maksimum.")
    .nullable()
    .optional()
    .transform((v) => v ?? 0),
  catatan: z
    .string()
    .trim()
    .max(300, "Catatan maksimal 300 karakter.")
    .nullable()
    .optional()
    .transform((v) => v ?? ""),
  items: z
    .array(
      z.object({
        menu_id: z
          .number()
          .int()
          .positive("ID menu tidak valid.")
          .max(PG_INT_MAX, "ID menu melebihi batas maksimum."),
        jumlah: z
          .number()
          .int()
          .positive("Jumlah item minimal 1.")
          .max(PG_INT_MAX, "Jumlah item melebihi batas maksimum."),
      })
    )
    .min(1, "Pilih minimal satu item menu POS."),
});

export async function GET(request: NextRequest) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    const tanggalParam = request.nextUrl.searchParams.get("tanggal")?.trim();
    const tanggal = tanggalParam || getJakartaTodayISO();
    if (!isValidIsoDate(tanggal)) {
      return NextResponse.json(
        { ok: false, pesan: "Format tanggal tidak valid (gunakan YYYY-MM-DD)." },
        { status: 400 }
      );
    }

    const { start, end } = getJakartaDayRangeISO(tanggal);
    const supabase = createSupabaseServerClient();

    const { data: txData, error: txError } = await supabase
      .from("transaksi_pos")
      .select("*")
      .gte("dibuat_pada", start)
      .lte("dibuat_pada", end)
      .order("dibuat_pada", { ascending: false });

    if (txError) {
      return NextResponse.json({ ok: false, pesan: txError.message }, { status: 500 });
    }

    const rows = (txData ?? []) as PosTransactionRow[];
    const itemMap = new Map<number, PosTransactionItemRow[]>();

    if (rows.length > 0) {
      const ids = rows.map((r) => r.id);
      const { data: detailData, error: detailError } = await supabase
        .from("detail_transaksi_pos")
        .select("*")
        .in("transaksi_id", ids)
        .order("id", { ascending: true });

      if (detailError) {
        return NextResponse.json({ ok: false, pesan: detailError.message }, { status: 500 });
      }

      for (const item of (detailData ?? []) as PosTransactionItemRow[]) {
        const list = itemMap.get(Number(item.transaksi_id)) ?? [];
        list.push(item);
        itemMap.set(Number(item.transaksi_id), list);
      }
    }

    const transactions: PosTransactionWithItems[] = rows.map((tx) => ({
      ...tx,
      items: itemMap.get(Number(tx.id)) ?? [],
    }));

    return NextResponse.json({
      ok: true,
      tanggal,
      summary: summarizePosTransactions(rows),
      transactions,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat transaksi Fast POS.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}

export async function POST(request: NextRequest) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Sesi tidak valid." }, { status: 401 });
  }

  try {
    let body: unknown;
    try {
      body = await request.json();
    } catch {
      return NextResponse.json({ ok: false, pesan: "Payload JSON tidak valid." }, { status: 400 });
    }

    const parsed = CreatePosTransactionSchema.safeParse(body);
    if (!parsed.success) {
      return NextResponse.json(
        { ok: false, pesan: parsed.error.issues[0]?.message || "Data transaksi POS tidak valid." },
        { status: 400 }
      );
    }

    const d = parsed.data;
    const supabase = createSupabaseServerClient();
    const { data, error } = await supabase.rpc("buat_transaksi_pos", {
      p_token: session.token,
      p_tipe_pesanan: d.tipe_pesanan,
      p_metode_bayar: d.metode_bayar,
      p_uang_diterima: d.uang_diterima,
      p_catatan: d.catatan || null,
      p_items: d.items,
    });

    if (error) {
      return NextResponse.json({ ok: false, pesan: error.message }, { status: 400 });
    }

    const res = data as {
      ok?: boolean;
      pesan?: string;
      auth_expired?: boolean;
      id?: number;
      transaction?: PosTransactionWithItems;
    };

    if (!res?.ok) {
      return NextResponse.json(
        { ok: false, pesan: res?.pesan || "Gagal memproses transaksi POS." },
        { status: res?.auth_expired ? 401 : 400 }
      );
    }

    let transaction = res.transaction;
    const txId = transaction?.id ?? res.id;

    if (!transaction && txId) {
      const { data: txRow, error: txErr } = await supabase
        .from("transaksi_pos")
        .select("*")
        .eq("id", txId)
        .maybeSingle();

      if (txErr || !txRow) {
        return NextResponse.json(
          {
            ok: false,
            pesan: txErr?.message || "Transaksi POS tersimpan tetapi gagal dimuat ulang.",
          },
          { status: 500 }
        );
      }

      transaction = txRow as PosTransactionWithItems;
    }

    if (transaction && !Array.isArray(transaction.items)) {
      const { data: detailRows, error: detailErr } = await supabase
        .from("detail_transaksi_pos")
        .select("*")
        .eq("transaksi_id", transaction.id)
        .order("id", { ascending: true });

      if (detailErr) {
        return NextResponse.json(
          { ok: false, pesan: detailErr.message || "Gagal memuat detail transaksi POS." },
          { status: 500 }
        );
      }

      transaction = {
        ...transaction,
        items: (detailRows ?? []) as PosTransactionItemRow[],
      };
    }

    if (!transaction) {
      return NextResponse.json(
        { ok: false, pesan: "Respons transaksi POS tidak lengkap." },
        { status: 500 }
      );
    }

    return NextResponse.json({ ok: true, transaction }, { status: 201 });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal mencatat transaksi Fast POS.";
    return NextResponse.json({ ok: false, pesan: message }, { status: 500 });
  }
}
