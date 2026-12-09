interface NoticeProps {
  tone: "ok" | "bad" | "warn" | "info";
  children: React.ReactNode;
}

const LABEL: Record<NoticeProps["tone"], string> = {
  ok: "Berhasil.",
  bad: "Gagal.",
  warn: "Perhatian.",
  info: "Info.",
};

const TONE_CLASS: Record<NoticeProps["tone"], string> = {
  ok: "notice-ok",
  bad: "notice-bad",
  warn: "notice-warn",
  info: "",
};

/** Pesan status. Selalu berawalan teks agar tidak bergantung pada warna saja. */
export function Notice({ tone, children }: NoticeProps) {
  return (
    <p role={tone === "bad" ? "alert" : "status"} className={`notice ${TONE_CLASS[tone]}`}>
      <strong>{LABEL[tone]}</strong> {children}
    </p>
  );
}

/** Keadaan memuat dengan teks, bukan spinner tanpa konteks. */
export function Loading({ children = "Memuat data..." }: { children?: React.ReactNode }) {
  return (
    <p role="status" className="muted py-10 text-center">
      {children}
    </p>
  );
}

export function Empty({ children }: { children: React.ReactNode }) {
  return <p className="card card-pad muted text-center">{children}</p>;
}
