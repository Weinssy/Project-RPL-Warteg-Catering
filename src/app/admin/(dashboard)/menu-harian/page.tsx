"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import {
  AlertCircle,
  Calendar,
  CheckCircle2,
  Loader2,
  Pencil,
  PlusCircle,
  Trash2,
  Upload,
  X,
} from "lucide-react";
import { getMinPickupDateISO } from "@/lib/business-rules";
import { formatRupiah, formatTanggalIndo } from "@/lib/format";
import type { CatalogMenuItem } from "@/lib/supabase/types";

export default function AdminMenuHarianPage() {
  const [tanggal, setTanggal] = useState(() => getMinPickupDateISO());
  const [menus, setMenus] = useState<CatalogMenuItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [toast, setToast] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);

  // Edit modal state
  const [editMenu, setEditMenu] = useState<CatalogMenuItem | null>(null);
  const [editNama, setEditNama] = useState("");
  const [editDeskripsi, setEditDeskripsi] = useState("");
  const [editHarga, setEditHarga] = useState("");
  const [editKategori, setEditKategori] = useState("lauk");
  const [editStok, setEditStok] = useState("");
  const [editFoto, setEditFoto] = useState<string | null>(null);
  const [uploadingPhoto, setUploadingPhoto] = useState(false);
  const [savingEdit, setSavingEdit] = useState(false);

  const loadMenus = useCallback(async (tgl: string) => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await fetch(`/api/admin/menu?tanggal=${encodeURIComponent(tgl)}`);
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal memuat menu harian.");
        return;
      }
      setMenus(json.menus ?? []);
    } catch {
      setErrorMsg("Gagal terhubung ke server.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadMenus(tanggal);
  }, [tanggal, loadMenus]);

  const handleToggle = async (menu: CatalogMenuItem) => {
    setBusyId(menu.id);
    setErrorMsg(null);
    setToast(null);
    try {
      const res = await fetch("/api/admin/menu/toggle", {
        method: "PATCH",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          tanggal,
          menu_id: menu.id,
          tersedia: !menu.tersedia_hari_ini,
        }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal mengubah ketersediaan menu.");
        return;
      }
      setToast(
        `${menu.nama} pada ${tanggal} diubah menjadi ${json.tersedia ? "Tersedia" : "Tidak Tersedia"}.`
      );
      await loadMenus(tanggal);
    } finally {
      setBusyId(null);
    }
  };

  const openEdit = (m: CatalogMenuItem) => {
    setEditMenu(m);
    setEditNama(m.nama);
    setEditDeskripsi(m.deskripsi || "");
    setEditHarga(String(m.harga));
    setEditKategori(m.kategori);
    setEditStok(String(m.stok_hari_ini));
    setEditFoto(m.foto);
  };

  const handlePhotoUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploadingPhoto(true);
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
      setEditFoto(json.url);
    } finally {
      setUploadingPhoto(false);
    }
  };

  const handleSaveEdit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editMenu) return;
    setSavingEdit(true);
    setErrorMsg(null);
    setToast(null);
    try {
      const res = await fetch("/api/admin/menu", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          id: editMenu.id,
          nama: editNama.trim(),
          deskripsi: editDeskripsi.trim(),
          harga: Number(editHarga),
          kategori: editKategori,
          stok: Number(editStok),
          foto: editFoto,
          tanggal,
        }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal menyimpan perubahan menu.");
        return;
      }
      setToast(`Menu "${editNama.trim()}" berhasil diperbarui di database.`);
      setEditMenu(null);
      await loadMenus(tanggal);
    } finally {
      setSavingEdit(false);
    }
  };

  const handleDelete = async (m: CatalogMenuItem) => {
    if (!window.confirm(`Hapus / nonaktifkan menu "${m.nama}"?`)) return;
    setBusyId(m.id);
    setErrorMsg(null);
    setToast(null);
    try {
      const res = await fetch(`/api/admin/menu?id=${m.id}`, { method: "DELETE" });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal menghapus menu.");
        return;
      }
      setToast(`Menu "${m.nama}" berhasil dihapus.`);
      await loadMenus(tanggal);
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-[#1a1c1a]">
            Kelola Menu Harian
          </h1>
          <p className="mt-0.5 text-sm text-[#5a4138]">
            Atur ketersediaan, harga, dan stok menu untuk{" "}
            <strong className="text-[#1a1c1a]">{formatTanggalIndo(tanggal)}</strong>.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="flex items-center gap-2 rounded-xl border border-[#e8e4df] bg-white px-3 py-2">
            <Calendar className="h-4 w-4 text-[#a33900]" />
            <input
              type="date"
              value={tanggal}
              onChange={(e) => setTanggal(e.target.value)}
              className="text-sm font-bold text-[#1a1c1a] focus:outline-none"
            />
          </div>
          <Link
            href="/admin/tambah-menu"
            className="inline-flex items-center gap-1.5 rounded-xl bg-[#a33900] px-4 py-2.5 text-xs font-bold text-white hover:bg-[#7f2b00]"
          >
            <PlusCircle className="h-4 w-4" />
            Tambah Menu Baru
          </Link>
        </div>
      </div>

      {errorMsg && (
        <div className="flex items-center gap-2 rounded-2xl bg-[#ffdad6] p-4 text-sm font-semibold text-[#ba1a1a]">
          <AlertCircle className="h-5 w-5 shrink-0" />
          <span>{errorMsg}</span>
        </div>
      )}
      {toast && (
        <div className="flex items-center gap-2 rounded-2xl bg-[#e8f5e9] p-4 text-sm font-semibold text-[#006947]">
          <CheckCircle2 className="h-5 w-5 shrink-0" />
          <span>{toast}</span>
        </div>
      )}

      {loading ? (
        <div className="flex items-center gap-2 py-12 text-sm text-[#5a4138]">
          <Loader2 className="h-5 w-5 animate-spin text-[#a33900]" />
          <span>Memuat daftar menu...</span>
        </div>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {menus.map((m) => (
            <article
              key={m.id}
              className={`flex flex-col overflow-hidden rounded-2xl border bg-white shadow-xs ${
                m.tersedia_hari_ini ? "border-[#e8e4df]" : "border-[#e8e4df] opacity-75"
              }`}
            >
              <div className="relative aspect-[16/9] bg-[#f4f3f1]">
                {/* eslint-disable-next-line @next/next/no-img-element */}
                <img src={m.foto_url} alt={m.nama} className="h-full w-full object-cover" />
                <span className="absolute left-3 top-3 rounded-lg bg-[#1a1c1a]/80 px-2.5 py-0.5 text-[10px] font-bold uppercase text-white">
                  {m.kategori}
                </span>
                <span
                  className={`absolute right-3 top-3 rounded-lg px-2.5 py-0.5 text-[10px] font-extrabold ${
                    m.tersedia_hari_ini
                      ? "bg-[#e8f5e9] text-[#006947]"
                      : "bg-[#ffdad6] text-[#ba1a1a]"
                  }`}
                >
                  {m.tersedia_hari_ini ? "Tersedia" : "Nonaktif"}
                </span>
              </div>

              <div className="flex flex-1 flex-col p-4">
                <h2 className="text-sm font-extrabold text-[#1a1c1a]">{m.nama}</h2>
                <p className="mt-1 text-base font-extrabold text-[#a33900]">
                  {formatRupiah(m.harga)}
                </p>
                <p className="mt-0.5 text-xs text-[#5a4138]">
                  Stok harian: <strong>{m.stok_hari_ini}</strong> • Terpesan:{" "}
                  <strong>{m.terpesan_hari_ini}</strong> • Sisa:{" "}
                  <strong>{m.sisa_stok_hari_ini}</strong>
                </p>

                <div className="mt-auto flex flex-wrap gap-1.5 pt-4">
                  <button
                    type="button"
                    disabled={busyId === m.id}
                    onClick={() => handleToggle(m)}
                    className={`flex-1 rounded-xl px-3 py-2 text-xs font-bold transition-colors ${
                      m.tersedia_hari_ini
                        ? "border border-[#e8e4df] bg-[#faf9f6] text-[#1a1c1a] hover:bg-[#efeeeb]"
                        : "bg-[#006947] text-white hover:bg-[#005237]"
                    }`}
                  >
                    {m.tersedia_hari_ini ? "Nonaktifkan" : "Aktifkan"}
                  </button>
                  <button
                    type="button"
                    onClick={() => openEdit(m)}
                    className="inline-flex items-center justify-center rounded-xl border border-[#e8e4df] px-3 py-2 text-xs font-bold text-[#1a1c1a] hover:bg-[#f4f3f1]"
                    title="Edit Menu"
                  >
                    <Pencil className="h-3.5 w-3.5" />
                  </button>
                  <button
                    type="button"
                    disabled={busyId === m.id}
                    onClick={() => handleDelete(m)}
                    className="inline-flex items-center justify-center rounded-xl border border-[#fecaca] px-3 py-2 text-xs font-bold text-[#ba1a1a] hover:bg-[#ffdad6]"
                    title="Hapus Menu"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            </article>
          ))}
        </div>
      )}

      {/* Edit Modal */}
      {editMenu && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
          <form
            onSubmit={handleSaveEdit}
            className="max-h-[90vh] w-full max-w-lg overflow-y-auto rounded-2xl bg-white p-6 shadow-xl"
          >
            <div className="flex items-center justify-between border-b border-[#e8e4df] pb-3">
              <h2 className="text-lg font-extrabold text-[#1a1c1a]">Edit Menu</h2>
              <button
                type="button"
                onClick={() => setEditMenu(null)}
                className="rounded-lg p-1 hover:bg-[#f4f3f1]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="mt-4 space-y-3">
              <div>
                <label className="mb-1 block text-xs font-bold">Nama Menu</label>
                <input
                  type="text"
                  required
                  value={editNama}
                  onChange={(e) => setEditNama(e.target.value)}
                  className="w-full rounded-xl border border-[#d6c8bc] px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-bold">Deskripsi</label>
                <textarea
                  rows={2}
                  value={editDeskripsi}
                  onChange={(e) => setEditDeskripsi(e.target.value)}
                  className="w-full rounded-xl border border-[#d6c8bc] px-3 py-2 text-sm"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs font-bold">Harga (Rp)</label>
                  <input
                    type="number"
                    required
                    min={500}
                    value={editHarga}
                    onChange={(e) => setEditHarga(e.target.value)}
                    className="w-full rounded-xl border border-[#d6c8bc] px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-bold">Stok ({tanggal})</label>
                  <input
                    type="number"
                    required
                    min={0}
                    max={120}
                    value={editStok}
                    onChange={(e) => setEditStok(e.target.value)}
                    className="w-full rounded-xl border border-[#d6c8bc] px-3 py-2 text-sm"
                  />
                </div>
              </div>
              <div>
                <label className="mb-1 block text-xs font-bold">Kategori</label>
                <select
                  value={editKategori}
                  onChange={(e) => setEditKategori(e.target.value)}
                  className="w-full rounded-xl border border-[#d6c8bc] px-3 py-2 text-sm"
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
                <label className="mb-1 block text-xs font-bold">Ganti Foto (Opsional)</label>
                <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3.5 py-2 text-xs font-bold hover:bg-[#efeeeb]">
                  <Upload className="h-3.5 w-3.5 text-[#a33900]" />
                  <span>{uploadingPhoto ? "Mengunggah..." : "Unggah Foto Baru"}</span>
                  <input
                    type="file"
                    accept="image/jpeg,image/png,image/webp"
                    onChange={handlePhotoUpload}
                    className="hidden"
                  />
                </label>
              </div>
            </div>

            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setEditMenu(null)}
                className="rounded-xl border border-[#e8e4df] px-4 py-2 text-xs font-bold"
              >
                Batal
              </button>
              <button
                type="submit"
                disabled={savingEdit || uploadingPhoto}
                className="rounded-xl bg-[#a33900] px-4 py-2 text-xs font-bold text-white hover:bg-[#7f2b00] disabled:opacity-50"
              >
                {savingEdit ? "Menyimpan..." : "Simpan Perubahan"}
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
