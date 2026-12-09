"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { Modal } from "@/components/ui/Modal";
import { Empty, Loading, Notice } from "@/components/ui/Notice";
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
        `${menu.nama} pada ${tanggal} diubah menjadi ${
          json.tersedia ? "Tersedia" : "Tidak Tersedia"
        }.`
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
      setToast(`Menu "${editNama.trim()}" berhasil diperbarui.`);
      setEditMenu(null);
      await loadMenus(tanggal);
    } finally {
      setSavingEdit(false);
    }
  };

  const handleDelete = async (m: CatalogMenuItem) => {
    if (!window.confirm(`Hapus atau nonaktifkan menu "${m.nama}"?`)) return;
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
    <div className="space-y-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="h-page text-ink">Kelola Menu Harian</h1>
          <p className="mt-0.5 text-sm text-ink-soft">
            Atur ketersediaan, harga, dan stok untuk{" "}
            <strong className="text-ink">{formatTanggalIndo(tanggal)}</strong>.
          </p>
        </div>

        <div className="flex flex-col gap-2 sm:flex-row sm:items-end">
          <div>
            <label htmlFor="menu-tgl" className="label">
              Tanggal jadwal
            </label>
            <input
              id="menu-tgl"
              type="date"
              value={tanggal}
              onChange={(e) => setTanggal(e.target.value)}
              className="field font-bold"
            />
          </div>
          <Link href="/admin/tambah-menu" className="btn btn-primary">
            Tambah Menu Baru
          </Link>
        </div>
      </div>

      {errorMsg && <Notice tone="bad">{errorMsg}</Notice>}
      {toast && <Notice tone="ok">{toast}</Notice>}

      {loading ? (
        <Loading>Memuat daftar menu...</Loading>
      ) : menus.length === 0 ? (
        <Empty>Belum ada menu terdaftar di katalog.</Empty>
      ) : (
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
          {menus.map((m) => (
            <article key={m.id} className="card card-pad flex flex-col gap-3">
              <div className="flex gap-3">
                {/* eslint-disable-next-line @next/next/no-img-element */}
                <img
                  src={m.foto_url}
                  alt={m.nama}
                  width={80}
                  height={80}
                  className="h-20 w-20 shrink-0 rounded-ctl border border-rule object-cover"
                />
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <span className={`badge ${m.tersedia_hari_ini ? "badge-ok" : "badge-bad"}`}>
                      {m.tersedia_hari_ini ? "Tersedia" : "Nonaktif"}
                    </span>
                    <span className="badge badge-neutral uppercase">{m.kategori}</span>
                  </div>
                  <h2 className="mt-1 text-base font-extrabold text-ink">{m.nama}</h2>
                  <p className="num text-sm font-extrabold text-ink">{formatRupiah(m.harga)}</p>
                  <p className="num text-xs text-ink-soft">
                    Stok {m.stok_hari_ini} | Terpesan {m.terpesan_hari_ini} | Sisa{" "}
                    {m.sisa_stok_hari_ini}
                  </p>
                </div>
              </div>

              <div className="mt-auto flex flex-wrap gap-2 border-t border-rule pt-3">
                <button
                  type="button"
                  disabled={busyId === m.id}
                  onClick={() => handleToggle(m)}
                  className={`btn flex-1 ${m.tersedia_hari_ini ? "btn-secondary" : "btn-ok"}`}
                >
                  {m.tersedia_hari_ini ? "Nonaktifkan" : "Aktifkan"}
                </button>
                <button
                  type="button"
                  onClick={() => openEdit(m)}
                  className="btn btn-secondary"
                >
                  Ubah
                </button>
                <button
                  type="button"
                  disabled={busyId === m.id}
                  onClick={() => handleDelete(m)}
                  className="btn btn-secondary text-bad"
                >
                  Hapus
                </button>
              </div>
            </article>
          ))}
        </div>
      )}

      <Modal
        open={Boolean(editMenu)}
        onClose={() => setEditMenu(null)}
        title={`Ubah Menu: ${editMenu?.nama || ""}`}
      >
        <form onSubmit={handleSaveEdit} className="space-y-4">
          <div>
            <label htmlFor="edit-nama" className="label">
              Nama Menu
            </label>
            <input
              id="edit-nama"
              type="text"
              required
              value={editNama}
              onChange={(e) => setEditNama(e.target.value)}
              className="field"
            />
          </div>
          <div>
            <label htmlFor="edit-desc" className="label">
              Deskripsi
            </label>
            <textarea
              id="edit-desc"
              rows={2}
              value={editDeskripsi}
              onChange={(e) => setEditDeskripsi(e.target.value)}
              className="field"
            />
          </div>
          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label htmlFor="edit-harga" className="label">
                Harga (Rp)
              </label>
              <input
                id="edit-harga"
                type="number"
                required
                min={500}
                value={editHarga}
                onChange={(e) => setEditHarga(e.target.value)}
                className="field"
              />
            </div>
            <div>
              <label htmlFor="edit-stok" className="label">
                Stok ({tanggal})
              </label>
              <input
                id="edit-stok"
                type="number"
                required
                min={0}
                max={120}
                value={editStok}
                onChange={(e) => setEditStok(e.target.value)}
                className="field"
              />
            </div>
          </div>
          <div>
            <label htmlFor="edit-kategori" className="label">
              Kategori
            </label>
            <select
              id="edit-kategori"
              value={editKategori}
              onChange={(e) => setEditKategori(e.target.value)}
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
            <label htmlFor="edit-foto" className="label">
              Ganti Foto Menu (Opsional)
            </label>
            <input
              id="edit-foto"
              type="file"
              accept="image/jpeg,image/png,image/webp"
              onChange={handlePhotoUpload}
              className="field"
            />
            {uploadingPhoto && <p className="hint">Mengunggah foto...</p>}
          </div>
          <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <button
              type="button"
              onClick={() => setEditMenu(null)}
              className="btn btn-secondary"
            >
              Batal
            </button>
            <button
              type="submit"
              disabled={savingEdit || uploadingPhoto}
              className="btn btn-primary"
            >
              {savingEdit ? "Menyimpan..." : "Simpan Perubahan"}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
