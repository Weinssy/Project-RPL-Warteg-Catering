"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { AlertCircle, CheckCircle2, Loader2, PlusCircle, Upload } from "lucide-react";

export default function AdminTambahMenuPage() {
  const router = useRouter();
  const [nama, setNama] = useState("");
  const [deskripsi, setDeskripsi] = useState("");
  const [harga, setHarga] = useState("");
  const [kategori, setKategori] = useState("lauk");
  const [stok, setStok] = useState("60");
  const [fotoUrl, setFotoUrl] = useState<string | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [uploading, setUploading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const handlePhotoUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploading(true);
    setErrorMsg(null);
    try {
      const fd = new FormData();
      fd.append("category", "menu");
      fd.append("file", file);
      const res = await fetch("/api/admin/upload", { method: "POST", body: fd });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal mengunggah foto menu.");
        return;
      }
      setFotoUrl(json.url);
      setPreviewUrl(json.preview_url);
    } finally {
      setUploading(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await fetch("/api/admin/menu", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          nama: nama.trim(),
          deskripsi: deskripsi.trim(),
          harga: Number(harga),
          kategori,
          stok: Number(stok),
          foto: fotoUrl,
        }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal menambahkan menu baru.");
        return;
      }
      setSuccessMsg(`Menu "${nama.trim()}" berhasil ditambahkan ke katalog!`);
      setTimeout(() => router.push("/admin/menu-harian"), 1000);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      <div>
        <h1 className="text-2xl font-extrabold tracking-tight text-[#1a1c1a]">
          Tambah Menu Katering Baru
        </h1>
        <p className="mt-0.5 text-sm text-[#5a4138]">
          Menu baru otomatis tersimpan di Supabase PostgreSQL dan langsung tampil pada katalog
          pelanggan.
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

      <form
        onSubmit={handleSubmit}
        className="space-y-4 rounded-2xl border border-[#e8e4df] bg-white p-6 shadow-xs"
      >
        <div>
          <label htmlFor="m-nama" className="mb-1.5 block text-xs font-bold text-[#1a1c1a]">
            Nama Menu <span className="text-[#a33900]">*</span>
          </label>
          <input
            id="m-nama"
            type="text"
            required
            placeholder="Contoh: Paket Rendang Sapi Komplit"
            value={nama}
            onChange={(e) => setNama(e.target.value)}
            className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3.5 py-2.5 text-sm focus:border-[#a33900] focus:bg-white focus:outline-none"
          />
        </div>

        <div>
          <label htmlFor="m-desc" className="mb-1.5 block text-xs font-bold text-[#1a1c1a]">
            Deskripsi Singkat
          </label>
          <textarea
            id="m-desc"
            rows={3}
            placeholder="Contoh: Nasi Putih + Rendang Daging Empuk + Daun Singkong + Sambal Hijau"
            value={deskripsi}
            onChange={(e) => setDeskripsi(e.target.value)}
            className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3.5 py-2.5 text-sm focus:border-[#a33900] focus:bg-white focus:outline-none"
          />
        </div>

        <div className="grid gap-4 sm:grid-cols-3">
          <div>
            <label htmlFor="m-harga" className="mb-1.5 block text-xs font-bold text-[#1a1c1a]">
              Harga (Rp) <span className="text-[#a33900]">*</span>
            </label>
            <input
              id="m-harga"
              type="number"
              required
              min={500}
              placeholder="25000"
              value={harga}
              onChange={(e) => setHarga(e.target.value)}
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3.5 py-2.5 text-sm focus:border-[#a33900] focus:bg-white focus:outline-none"
            />
          </div>

          <div>
            <label htmlFor="m-kat" className="mb-1.5 block text-xs font-bold text-[#1a1c1a]">
              Kategori <span className="text-[#a33900]">*</span>
            </label>
            <select
              id="m-kat"
              value={kategori}
              onChange={(e) => setKategori(e.target.value)}
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3.5 py-2.5 text-sm focus:border-[#a33900] focus:bg-white focus:outline-none"
            >
              <option value="paket a">Paket A</option>
              <option value="paket b">Paket B</option>
              <option value="paket c">Paket C</option>
              <option value="nasi">Nasi</option>
              <option value="lauk">Lauk</option>
              <option value="sayur">Sayur & Minuman</option>
            </select>
          </div>

          <div>
            <label htmlFor="m-stok" className="mb-1.5 block text-xs font-bold text-[#1a1c1a]">
              Stok Default (Maks 120)
            </label>
            <input
              id="m-stok"
              type="number"
              required
              min={1}
              max={120}
              value={stok}
              onChange={(e) => setStok(e.target.value)}
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3.5 py-2.5 text-sm focus:border-[#a33900] focus:bg-white focus:outline-none"
            />
          </div>
        </div>

        <div>
          <label className="mb-1.5 block text-xs font-bold text-[#1a1c1a]">
            Foto Menu (Supabase Storage)
          </label>
          <label className="flex cursor-pointer flex-col items-center justify-center rounded-2xl border-2 border-dashed border-[#d6c8bc] bg-[#faf9f6] p-5 text-center hover:border-[#a33900]">
            <Upload className="h-6 w-6 text-[#a33900]" />
            <span className="mt-1.5 text-xs font-bold text-[#1a1c1a]">
              {uploading ? "Mengunggah foto..." : "Klik untuk memilih foto (JPG/PNG/WebP, maks 5 MB)"}
            </span>
            <input
              type="file"
              accept="image/jpeg,image/png,image/webp"
              onChange={handlePhotoUpload}
              className="hidden"
            />
          </label>
          {previewUrl && (
            <div className="mt-3 overflow-hidden rounded-xl border border-[#e8e4df] p-2">
              {/* eslint-disable-next-line @next/next/no-img-element */}
              <img
                src={previewUrl}
                alt="Preview foto menu"
                className="mx-auto max-h-48 rounded-lg object-cover"
              />
            </div>
          )}
        </div>

        <button
          type="submit"
          disabled={saving || uploading}
          className="flex w-full items-center justify-center gap-2 rounded-xl bg-[#a33900] px-5 py-3 text-sm font-bold text-white hover:bg-[#7f2b00] disabled:opacity-50"
        >
          {saving ? (
            <>
              <Loader2 className="h-4 w-4 animate-spin" />
              <span>Menyimpan Menu...</span>
            </>
          ) : (
            <>
              <PlusCircle className="h-4 w-4" />
              <span>Simpan Menu Baru</span>
            </>
          )}
        </button>
      </form>
    </div>
  );
}
