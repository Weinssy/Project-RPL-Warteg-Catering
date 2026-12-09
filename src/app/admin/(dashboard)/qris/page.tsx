"use client";

import { useEffect, useState } from "react";
import { Loading, Notice } from "@/components/ui/Notice";
import type { StoreConfig } from "@/lib/supabase/types";

export default function AdminQrisPage() {
  const [config, setConfig] = useState<StoreConfig | null>(null);
  const [namaMerchant, setNamaMerchant] = useState("");
  const [nmid, setNmid] = useState("");
  const [instruksi, setInstruksi] = useState("");
  const [batasJam, setBatasJam] = useState("24");
  const [qrisGambar, setQrisGambar] = useState("");
  const [previewUrl, setPreviewUrl] = useState("");
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  useEffect(() => {
    fetch("/api/admin/qris")
      .then((r) => r.json())
      .then((json) => {
        if (!json.ok) {
          setErrorMsg(json.pesan || "Akses khusus Owner.");
          return;
        }
        const c = json.config as StoreConfig;
        setConfig(c);
        setNamaMerchant(c.qris_nama_merchant);
        setNmid(c.qris_nmid);
        setInstruksi(c.qris_instruksi);
        setBatasJam(String(c.batas_bayar_jam));
        setQrisGambar(c.qris_gambar);
        setPreviewUrl(c.qris_gambar_url);
      })
      .catch(() => setErrorMsg("Gagal memuat konfigurasi QRIS."))
      .finally(() => setLoading(false));
  }, []);

  const handleUploadQris = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploading(true);
    setErrorMsg(null);
    try {
      const fd = new FormData();
      fd.append("category", "qris");
      fd.append("file", file);
      const res = await fetch("/api/admin/upload", { method: "POST", body: fd });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal mengunggah gambar QRIS.");
        return;
      }
      setQrisGambar(json.url);
      setPreviewUrl(json.preview_url);
    } finally {
      setUploading(false);
    }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await fetch("/api/admin/qris", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          qris_nama_merchant: namaMerchant.trim(),
          qris_nmid: nmid.trim(),
          qris_instruksi: instruksi.trim(),
          batas_bayar_jam: Number(batasJam),
          qris_gambar: qrisGambar || undefined,
        }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal menyimpan pengaturan QRIS.");
        return;
      }
      setConfig(json.config);
      setPreviewUrl(json.config.qris_gambar_url);
      setSuccessMsg("Pengaturan QRIS berhasil diperbarui dan aktif di halaman pelanggan.");
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return <Loading>Memuat pengaturan QRIS...</Loading>;
  }

  return (
    <div className="max-w-4xl space-y-5">
      <div>
        <h1 className="h-page text-ink">Pengaturan QRIS Statis dan Merchant</h1>
        <p className="mt-0.5 text-sm text-ink-soft">
          Khusus Owner. Gambar QRIS disimpan di penyimpanan cloud agar selalu sama di semua
          perangkat pelanggan.
        </p>
      </div>

      {errorMsg && <Notice tone="bad">{errorMsg}</Notice>}
      {successMsg && <Notice tone="ok">{successMsg}</Notice>}

      {config && (
        <form onSubmit={handleSave} className="card card-pad grid gap-6 lg:grid-cols-12">
          <div className="space-y-3 lg:col-span-5">
            <h2 className="h-sec text-ink">Pratinjau QRIS Aktif</h2>
            <div className="mx-auto max-w-72 rounded-card border border-rule bg-cream p-3 lg:mx-0">
              {/* eslint-disable-next-line @next/next/no-img-element */}
              <img
                src={previewUrl || config.qris_gambar_url}
                alt="Gambar QRIS merchant aktif"
                width={320}
                height={320}
                className="mx-auto h-auto max-h-64 w-full object-contain"
              />
            </div>
            <div>
              <label htmlFor="qris-file" className="label">
                Unggah gambar QRIS baru
              </label>
              <input
                id="qris-file"
                type="file"
                accept="image/jpeg,image/png,image/webp,image/svg+xml"
                onChange={handleUploadQris}
                className="field"
              />
              {uploading && <p className="hint">Mengunggah gambar QRIS...</p>}
            </div>
          </div>

          <div className="space-y-4 lg:col-span-7">
            <div>
              <label htmlFor="qris-merchant" className="label">
                Nama Merchant
              </label>
              <input
                id="qris-merchant"
                type="text"
                required
                value={namaMerchant}
                onChange={(e) => setNamaMerchant(e.target.value)}
                className="field"
              />
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label htmlFor="qris-nmid" className="label">
                  NMID
                </label>
                <input
                  id="qris-nmid"
                  type="text"
                  required
                  value={nmid}
                  onChange={(e) => setNmid(e.target.value)}
                  className="field"
                />
              </div>
              <div>
                <label htmlFor="qris-batas" className="label">
                  Batas Waktu Bayar (Jam)
                </label>
                <input
                  id="qris-batas"
                  type="number"
                  required
                  min={1}
                  max={72}
                  value={batasJam}
                  onChange={(e) => setBatasJam(e.target.value)}
                  className="field"
                />
              </div>
            </div>

            <div>
              <label htmlFor="qris-instruksi" className="label">
                Instruksi Pembayaran
              </label>
              <textarea
                id="qris-instruksi"
                rows={4}
                required
                value={instruksi}
                onChange={(e) => setInstruksi(e.target.value)}
                className="field"
              />
            </div>

            <button
              type="submit"
              disabled={saving || uploading}
              className="btn btn-primary w-full sm:w-auto"
            >
              {saving ? "Menyimpan..." : "Simpan Pengaturan QRIS"}
            </button>
          </div>
        </form>
      )}
    </div>
  );
}
