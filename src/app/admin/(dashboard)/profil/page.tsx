"use client";

import { useEffect, useState } from "react";
import { AlertCircle, CheckCircle2, KeyRound, Loader2, Save, Upload } from "lucide-react";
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
      setSuccessMsg("Profil akun berhasil diperbarui di database.");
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
    return (
      <div className="flex items-center gap-2 py-12 text-sm text-[#5a4138]">
        <Loader2 className="h-5 w-5 animate-spin text-[#a33900]" />
        <span>Memuat profil...</span>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div>
        <h1 className="text-2xl font-extrabold tracking-tight text-[#1a1c1a]">Profil Saya</h1>
        <p className="mt-0.5 text-sm text-[#5a4138]">
          Perubahan profil dan kata sandi langsung tersinkronisasi ke database Supabase.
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

      <div className="grid gap-6 lg:grid-cols-12">
        {/* Profile Details */}
        <form
          onSubmit={handleSaveProfile}
          className="space-y-4 rounded-2xl border border-[#e8e4df] bg-white p-6 shadow-xs lg:col-span-7"
        >
          <div className="flex items-center gap-4">
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img
              src={fotoPreview}
              alt={nama}
              className="h-16 w-16 rounded-full border border-[#e8e4df] object-cover"
            />
            <div>
              <p className="text-sm font-extrabold text-[#1a1c1a]">{admin?.nama}</p>
              <p className="text-xs uppercase text-[#a33900]">{admin?.role}</p>
              <label className="mt-1.5 inline-flex cursor-pointer items-center gap-1.5 rounded-lg border border-[#d6c8bc] bg-[#faf9f6] px-3 py-1 text-xs font-bold hover:bg-[#efeeeb]">
                <Upload className="h-3 w-3 text-[#a33900]" />
                <span>{uploading ? "Mengunggah..." : "Ganti Foto"}</span>
                <input
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  onChange={handleAvatarUpload}
                  className="hidden"
                />
              </label>
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-bold">Nama Lengkap</label>
              <input
                type="text"
                required
                value={nama}
                onChange={(e) => setNama(e.target.value)}
                className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-bold">Username</label>
              <input
                type="text"
                required
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-bold">Jabatan</label>
              <input
                type="text"
                value={jabatan}
                onChange={(e) => setJabatan(e.target.value)}
                className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-bold">No. HP / WhatsApp</label>
              <input
                type="text"
                value={noHp}
                onChange={(e) => setNoHp(e.target.value)}
                className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm"
              />
            </div>
          </div>

          <div>
            <label className="mb-1 block text-xs font-bold">Email</label>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm"
            />
          </div>

          <button
            type="submit"
            disabled={savingProfile || uploading}
            className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-[#a33900] px-4 py-2.5 text-sm font-bold text-white hover:bg-[#7f2b00] disabled:opacity-50"
          >
            <Save className="h-4 w-4" />
            {savingProfile ? "Menyimpan..." : "Simpan Perubahan Profil"}
          </button>
        </form>

        {/* Change Password */}
        <form
          onSubmit={handleChangePassword}
          className="space-y-4 rounded-2xl border border-[#e8e4df] bg-white p-6 shadow-xs lg:col-span-5"
        >
          <h2 className="flex items-center gap-2 text-base font-extrabold text-[#1a1c1a]">
            <KeyRound className="h-4 w-4 text-[#a33900]" />
            Ubah Kata Sandi
          </h2>
          <div>
            <label className="mb-1 block text-xs font-bold">Kata Sandi Saat Ini</label>
            <input
              type="password"
              required
              value={passwordLama}
              onChange={(e) => setPasswordLama(e.target.value)}
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-bold">Kata Sandi Baru (Min. 6 Karakter)</label>
            <input
              type="password"
              required
              minLength={6}
              value={passwordBaru}
              onChange={(e) => setPasswordBaru(e.target.value)}
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-bold">Ulangi Kata Sandi Baru</label>
            <input
              type="password"
              required
              minLength={6}
              value={konfirmasiPassword}
              onChange={(e) => setKonfirmasiPassword(e.target.value)}
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm"
            />
          </div>
          <button
            type="submit"
            disabled={savingPassword}
            className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-[#1a1c1a] px-4 py-2.5 text-sm font-bold text-white hover:bg-[#333] disabled:opacity-50"
          >
            {savingPassword ? "Memperbarui..." : "Perbarui Kata Sandi"}
          </button>
        </form>
      </div>
    </div>
  );
}
