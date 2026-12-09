"use client";

import { useEffect, useState } from "react";
import { AlertCircle, CheckCircle2, Loader2, Save, Upload } from "lucide-react";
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
      setSuccessMsg("Pengaturan QRIS toko berhasil diperbarui dan langsung aktif di halaman pelanggan.");
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return (
      <div className="flex items-center gap-2 py-12 text-sm text-[#5a4138]">
        <Loader2 className="h-5 w-5 animate-spin text-[#a33900]" />
        <span>Memuat pengaturan QRIS...</span>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div>
        <h1 className="text-2xl font-extrabold tracking-tight text-[#1a1c1a]">
          Pengaturan QRIS Statis & Merchant
        </h1>
        <p className="mt-0.5 text-sm text-[#5a4138]">
          Khusus Owner. Gambar QRIS disimpan di Supabase Storage agar selalu tampil konsisten di
          halaman pembayaran pelanggan.
        </p>
      </div>

      {errorMsg && (
        <div className="flex items-center gap-2 rounded-2xl bg-[#ffdad6] p-4 text-sm font-semibold text-[#ba1a1a]">
          <AlertCircle className="h-5 w-5 shrink-0" />
          <span>{errorMsg}</span>
        </div>
      )}
      {successMsg && (
        <div className="flex items-center gap-2 rounded-2xl bg-[#e8f5e9] p-4 text-sm font-semibold text-[#006947]">
          <CheckCircle2 className="h-5 w-5 shrink-0" />
          <span>{successMsg}</span>
        </div>
      )}

      {config && (
        <form
          onSubmit={handleSave}
          className="grid gap-6 rounded-2xl border border-[#e8e4df] bg-white p-6 shadow-xs md:grid-cols-12"
        >
          <div className="space-y-3 md:col-span-5">
            <p className="text-xs font-bold uppercase text-[#5a4138]">Pratinjau QRIS Aktif</p>
            <div className="overflow-hidden rounded-2xl border border-[#e8e4df] bg-[#faf9f6] p-3">
              {/* eslint-disable-next-line @next/next/no-img-element */}
              <img
                src={previewUrl || config.qris_gambar_url}
                alt="QRIS Merchant"
                className="mx-auto max-h-64 rounded-lg object-contain"
              />
            </div>
            <label className="flex cursor-pointer items-center justify-center gap-2 rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2.5 text-xs font-bold hover:bg-[#efeeeb]">
              <Upload className="h-4 w-4 text-[#a33900]" />
              <span>{uploading ? "Mengunggah..." : "Unggah Gambar QRIS Baru"}</span>
              <input
                type="file"
                accept="image/jpeg,image/png,image/webp,image/svg+xml"
                onChange={handleUploadQris}
                className="hidden"
              />
            </label>
          </div>

          <div className="space-y-4 md:col-span-7">
            <div>
              <label className="mb-1 block text-xs font-bold">Nama Merchant</label>
              <input
                type="text"
                required
                value={namaMerchant}
                onChange={(e) => setNamaMerchant(e.target.value)}
                className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3.5 py-2.5 text-sm focus:border-[#a33900] focus:bg-white focus:outline-none"
              />
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-bold">NMID</label>
                <input
                  type="text"
                  required
                  value={nmid}
                  onChange={(e) => setNmid(e.target.value)}
                  className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3.5 py-2.5 text-sm focus:border-[#a33900] focus:bg-white focus:outline-none"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-bold">Batas Waktu Bayar (Jam)</label>
                <input
                  type="number"
                  required
                  min={1}
                  max={72}
                  value={batasJam}
                  onChange={(e) => setBatasJam(e.target.value)}
                  className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3.5 py-2.5 text-sm focus:border-[#a33900] focus:bg-white focus:outline-none"
                />
              </div>
            </div>

            <div>
              <label className="mb-1 block text-xs font-bold">Instruksi Pembayaran</label>
              <textarea
                rows={4}
                required
                value={instruksi}
                onChange={(e) => setInstruksi(e.target.value)}
                className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3.5 py-2.5 text-sm focus:border-[#a33900] focus:bg-white focus:outline-none"
              />
            </div>

            <button
              type="submit"
              disabled={saving || uploading}
              className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-[#a33900] px-5 py-3 text-sm font-bold text-white hover:bg-[#7f2b00] disabled:opacity-50"
            >
              <Save className="h-4 w-4" />
              {saving ? "Menyimpan..." : "Simpan Pengaturan QRIS"}
            </button>
          </div>
        </form>
      )}
    </div>
  );
}
