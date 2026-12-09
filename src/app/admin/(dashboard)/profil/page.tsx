"use client";

import { useEffect, useState } from "react";
import { Loading, Notice } from "@/components/ui/Notice";
import type { AdminUser } from "@/lib/supabase/types";

export default function AdminProfilPage() {
  const [admin, setAdmin] = useState<AdminUser | null>(null);
  const [nama, setNama] = useState("");
  const [username, setUsername] = useState("");
  const [jabatan, setJabatan] = useState("");
  const [email, setEmail] = useState("");
  const [noHp, setNoHp] = useState("");
  const [foto, setFoto] = useState<string | null>(null);
  const [fotoPreview, setFotoPreview] = useState("/uploads/1.jpeg");

  const [passwordLama, setPasswordLama] = useState("");
  const [passwordBaru, setPasswordBaru] = useState("");
  const [konfirmasiPassword, setKonfirmasiPassword] = useState("");

  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [savingProfile, setSavingProfile] = useState(false);
  const [savingPassword, setSavingPassword] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  useEffect(() => {
    fetch("/api/admin/auth/me")
      .then((r) => r.json())
      .then((json) => {
        if (!json.ok || !json.admin) return;
        const a = json.admin as AdminUser;
        setAdmin(a);
        setNama(a.nama);
        setUsername(a.username);
        setJabatan(a.jabatan || "");
        setEmail(a.email || "");
        setNoHp(a.no_hp || "");
        setFoto(a.foto || null);
        setFotoPreview(a.foto_url || "/uploads/1.jpeg");
      })
      .finally(() => setLoading(false));
  }, []);

  const handleAvatarUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploading(true);
    setErrorMsg(null);
    try {
      const fd = new FormData();
      fd.append("category", "avatar");
      fd.append("file", file);
      const res = await fetch("/api/admin/upload", { method: "POST", body: fd });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal mengunggah foto profil.");
        return;
      }
      setFoto(json.url);
      setFotoPreview(json.preview_url);
    } finally {
      setUploading(false);
    }
  };

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingProfile(true);
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await fetch("/api/admin/profile", {
        method: "PATCH",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          nama: nama.trim(),
          username: username.trim(),
          jabatan: jabatan.trim(),
          email: email.trim(),
          no_hp: noHp.trim(),
          foto,
        }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal memperbarui profil.");
        return;
      }
      setAdmin(json.admin);
      setSuccessMsg("Profil akun berhasil diperbarui.");
    } finally {
      setSavingProfile(false);
    }
  };

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setSuccessMsg(null);
    if (passwordBaru !== konfirmasiPassword) {
      setErrorMsg("Konfirmasi kata sandi baru tidak cocok.");
      return;
    }

    setSavingPassword(true);
    try {
      const res = await fetch("/api/admin/profile", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          password_lama: passwordLama,
          password_baru: passwordBaru,
        }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal mengubah kata sandi.");
        return;
      }
      setSuccessMsg(json.pesan || "Kata sandi berhasil diperbarui.");
      setPasswordLama("");
      setPasswordBaru("");
      setKonfirmasiPassword("");
    } finally {
      setSavingPassword(false);
    }
  };

  if (loading) {
    return <Loading>Memuat profil akun...</Loading>;
  }

  return (
    <div className="max-w-4xl space-y-5">
      <div>
        <h1 className="h-page text-ink">Profil Saya</h1>
        <p className="mt-0.5 text-sm text-ink-soft">
          Perbarui biodata akun dan kata sandi staf pengelola.
        </p>
      </div>

      {errorMsg && <Notice tone="bad">{errorMsg}</Notice>}
      {successMsg && <Notice tone="ok">{successMsg}</Notice>}

      <div className="grid gap-6 lg:grid-cols-12 lg:items-start">
        <form onSubmit={handleSaveProfile} className="card card-pad space-y-4 lg:col-span-7">
          <h2 className="h-sec text-ink">Biodata Akun</h2>

          <div className="flex flex-wrap items-center gap-4">
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img
              src={fotoPreview}
              alt={nama || "Foto profil admin"}
              width={64}
              height={64}
              className="h-16 w-16 shrink-0 rounded-ctl border border-rule object-cover"
            />
            <div className="min-w-0 flex-1">
              <p className="text-sm font-extrabold text-ink">{admin?.nama}</p>
              <p className="text-xs font-semibold uppercase text-ink-soft">{admin?.role}</p>
            </div>
          </div>

          <div>
            <label htmlFor="profil-avatar" className="label">
              Ganti Foto Profil (Opsional)
            </label>
            <input
              id="profil-avatar"
              type="file"
              accept="image/jpeg,image/png,image/webp"
              onChange={handleAvatarUpload}
              className="field"
            />
            {uploading && <p className="hint">Mengunggah foto profil...</p>}
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="profil-nama" className="label">
                Nama Lengkap
              </label>
              <input
                id="profil-nama"
                type="text"
                required
                value={nama}
                onChange={(e) => setNama(e.target.value)}
                className="field"
              />
            </div>
            <div>
              <label htmlFor="profil-user" className="label">
                Username
              </label>
              <input
                id="profil-user"
                type="text"
                required
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                className="field"
              />
            </div>
            <div>
              <label htmlFor="profil-jabatan" className="label">
                Jabatan
              </label>
              <input
                id="profil-jabatan"
                type="text"
                value={jabatan}
                onChange={(e) => setJabatan(e.target.value)}
                className="field"
              />
            </div>
            <div>
              <label htmlFor="profil-hp" className="label">
                Nomor HP / WhatsApp
              </label>
              <input
                id="profil-hp"
                type="tel"
                value={noHp}
                onChange={(e) => setNoHp(e.target.value)}
                className="field"
              />
            </div>
          </div>

          <div>
            <label htmlFor="profil-email" className="label">
              Email
            </label>
            <input
              id="profil-email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="field"
            />
          </div>

          <button
            type="submit"
            disabled={savingProfile || uploading}
            className="btn btn-primary w-full sm:w-auto"
          >
            {savingProfile ? "Menyimpan..." : "Simpan Perubahan Profil"}
          </button>
        </form>

        <form onSubmit={handleChangePassword} className="card card-pad space-y-4 lg:col-span-5">
          <h2 className="h-sec text-ink">Ubah Kata Sandi</h2>
          <div>
            <label htmlFor="pw-lama" className="label">
              Kata Sandi Saat Ini
            </label>
            <input
              id="pw-lama"
              type="password"
              required
              autoComplete="current-password"
              value={passwordLama}
              onChange={(e) => setPasswordLama(e.target.value)}
              className="field"
            />
          </div>
          <div>
            <label htmlFor="pw-baru" className="label">
              Kata Sandi Baru (Minimal 6 Karakter)
            </label>
            <input
              id="pw-baru"
              type="password"
              required
              minLength={6}
              autoComplete="new-password"
              value={passwordBaru}
              onChange={(e) => setPasswordBaru(e.target.value)}
              className="field"
            />
          </div>
          <div>
            <label htmlFor="pw-konfirm" className="label">
              Ulangi Kata Sandi Baru
            </label>
            <input
              id="pw-konfirm"
              type="password"
              required
              minLength={6}
              autoComplete="new-password"
              value={konfirmasiPassword}
              onChange={(e) => setKonfirmasiPassword(e.target.value)}
              className="field"
            />
          </div>
          <button
            type="submit"
            disabled={savingPassword}
            className="btn btn-ink btn-block"
          >
            {savingPassword ? "Memperbarui..." : "Perbarui Kata Sandi"}
          </button>
        </form>
      </div>
    </div>
  );
}
