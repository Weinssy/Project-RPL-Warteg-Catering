"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { Notice } from "@/components/ui/Notice";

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
      setSuccessMsg(`Menu "${nama.trim()}" berhasil ditambahkan ke katalog.`);
      setTimeout(() => router.push("/admin/menu-harian"), 1000);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="max-w-2xl space-y-5">
      <div>
        <h1 className="h-page text-ink">Tambah Menu Katering Baru</h1>
        <p className="mt-0.5 text-sm text-ink-soft">
          Menu baru langsung tersimpan di database dan muncul pada katalog pelanggan.
        </p>
      </div>

      {errorMsg && <Notice tone="bad">{errorMsg}</Notice>}
      {successMsg && <Notice tone="ok">{successMsg}</Notice>}

      <form onSubmit={handleSubmit} className="card card-pad space-y-4">
        <div>
          <label htmlFor="m-nama" className="label">
            Nama Menu
          </label>
          <input
            id="m-nama"
            type="text"
            required
            placeholder="Contoh: Paket Rendang Sapi Komplit"
            value={nama}
            onChange={(e) => setNama(e.target.value)}
            className="field"
          />
        </div>

        <div>
          <label htmlFor="m-desc" className="label">
            Deskripsi Singkat
          </label>
          <textarea
            id="m-desc"
            rows={3}
            placeholder="Contoh: Nasi Putih, Rendang Daging, Daun Singkong, dan Sambal Hijau"
            value={deskripsi}
            onChange={(e) => setDeskripsi(e.target.value)}
            className="field"
          />
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="m-harga" className="label">
              Harga (Rp)
            </label>
            <input
              id="m-harga"
              type="number"
              required
              min={500}
              placeholder="25000"
              value={harga}
              onChange={(e) => setHarga(e.target.value)}
              className="field"
            />
          </div>

          <div>
            <label htmlFor="m-stok" className="label">
              Stok Default (Maksimal 120)
            </label>
            <input
              id="m-stok"
              type="number"
              required
              min={1}
              max={120}
              value={stok}
              onChange={(e) => setStok(e.target.value)}
              className="field"
            />
          </div>
        </div>

        <div>
          <label htmlFor="m-kat" className="label">
            Kategori
          </label>
          <select
            id="m-kat"
            value={kategori}
            onChange={(e) => setKategori(e.target.value)}
            className="field"
          >
            <option value="paket a">Paket A</option>
            <option value="paket b">Paket B</option>
            <option value="paket c">Paket C</option>
            <option value="nasi">Nasi</option>
            <option value="lauk">Lauk</option>
            <option value="sayur">Sayur dan Minuman</option>
          </select>
        </div>

        <div>
          <label htmlFor="m-foto" className="label">
            Foto Menu (JPG, PNG, atau WebP, maks. 5 MB)
          </label>
          <input
            id="m-foto"
            type="file"
            accept="image/jpeg,image/png,image/webp"
            onChange={handlePhotoUpload}
            className="field"
          />
          {uploading && <p className="hint">Mengunggah foto ke penyimpanan...</p>}
          {previewUrl && (
            <div className="mt-3 rounded-ctl border border-rule bg-cream p-2">
              {/* eslint-disable-next-line @next/next/no-img-element */}
              <img
                src={previewUrl}
                alt="Pratinjau foto menu baru"
                width={320}
                height={200}
                className="mx-auto max-h-48 w-auto object-cover"
              />
            </div>
          )}
        </div>

        <button
          type="submit"
          disabled={saving || uploading}
          className="btn btn-primary w-full sm:w-auto"
        >
          {saving ? "Menyimpan menu..." : "Simpan Menu Baru"}
        </button>
      </form>
    </div>
  );
}
