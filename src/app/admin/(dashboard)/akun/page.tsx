"use client";

import { useCallback, useEffect, useState } from "react";
import { AlertCircle, CheckCircle2, Loader2, Trash2, UserPlus } from "lucide-react";
import { formatDateTimeWib } from "@/lib/format";

interface StaffItem {
  id: number;
  username: string;
  nama: string;
  role: "owner" | "admin";
  terakhir_login: string | null;
  dibuat_pada: string | null;
}

export default function AdminAkunPage() {
  const [accounts, setAccounts] = useState<StaffItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const [username, setUsername] = useState("");
  const [nama, setNama] = useState("");
  const [password, setPassword] = useState("");
  const [role, setRole] = useState<"admin" | "owner">("admin");
  const [creating, setCreating] = useState(false);

  const loadAccounts = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await fetch("/api/admin/accounts");
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Akses khusus Owner.");
        return;
      }
      setAccounts(json.items ?? []);
    } catch {
      setErrorMsg("Gagal memuat daftar akun staf.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadAccounts();
  }, [loadAccounts]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setCreating(true);
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await fetch("/api/admin/accounts", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          username: username.trim(),
          nama: nama.trim(),
          password,
          role,
        }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Gagal menambahkan akun staf.");
        return;
      }
      setSuccessMsg(`Akun "${username.trim()}" berhasil dibuat.`);
      setUsername("");
      setNama("");
      setPassword("");
      setRole("admin");
      await loadAccounts();
    } finally {
      setCreating(false);
    }
  };

  const handleDelete = async (acc: StaffItem) => {
    if (!window.confirm(`Hapus akun staf "${acc.username}" (${acc.nama})?`)) return;
    setErrorMsg(null);
    setSuccessMsg(null);
    const res = await fetch(`/api/admin/accounts?id=${acc.id}`, { method: "DELETE" });
    const json = await res.json();
    if (!res.ok || !json.ok) {
      setErrorMsg(json.pesan || "Gagal menghapus akun.");
      return;
    }
    setSuccessMsg(`Akun "${acc.username}" berhasil dihapus.`);
    await loadAccounts();
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-extrabold tracking-tight text-[#1a1c1a]">
          Manajemen Akun Staf & Owner
        </h1>
        <p className="mt-0.5 text-sm text-[#5a4138]">
          Khusus Owner. Kata sandi dienkripsi menggunakan bcrypt (`pgcrypto`) langsung di PostgreSQL.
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
        {/* Create Form */}
        <form
          onSubmit={handleCreate}
          className="space-y-4 rounded-2xl border border-[#e8e4df] bg-white p-5 shadow-xs lg:col-span-5"
        >
          <h2 className="text-base font-extrabold text-[#1a1c1a]">Tambah Akun Baru</h2>
          <div>
            <label className="mb-1 block text-xs font-bold">Username</label>
            <input
              type="text"
              required
              minLength={3}
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="staf_dapur"
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-bold">Nama Lengkap</label>
            <input
              type="text"
              required
              value={nama}
              onChange={(e) => setNama(e.target.value)}
              placeholder="Siti Rahmawati"
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-bold">Kata Sandi (Min. 6 Karakter)</label>
            <input
              type="password"
              required
              minLength={6}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-bold">Peran (Role)</label>
            <select
              value={role}
              onChange={(e) => setRole(e.target.value === "owner" ? "owner" : "admin")}
              className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf9f6] px-3 py-2 text-sm"
            >
              <option value="admin">Admin Operasional</option>
              <option value="owner">Owner (Akses Penuh)</option>
            </select>
          </div>
          <button
            type="submit"
            disabled={creating}
            className="flex w-full items-center justify-center gap-2 rounded-xl bg-[#a33900] px-4 py-2.5 text-sm font-bold text-white hover:bg-[#7f2b00] disabled:opacity-50"
          >
            <UserPlus className="h-4 w-4" />
            {creating ? "Menyimpan..." : "Buat Akun Staf"}
          </button>
        </form>

        {/* List */}
        <div className="rounded-2xl border border-[#e8e4df] bg-white p-5 shadow-xs lg:col-span-7">
          <h2 className="text-base font-extrabold text-[#1a1c1a]">
            Daftar Akun Terdaftar ({accounts.length})
          </h2>

          {loading ? (
            <div className="flex items-center gap-2 py-8 text-sm text-[#5a4138]">
              <Loader2 className="h-4 w-4 animate-spin text-[#a33900]" />
              <span>Memuat akun...</span>
            </div>
          ) : (
            <div className="mt-4 divide-y divide-[#f1ece6]">
              {accounts.map((acc) => (
                <div
                  key={acc.id}
                  className="flex items-center justify-between gap-3 py-3"
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="font-bold text-[#1a1c1a]">{acc.nama}</span>
                      <span
                        className={`rounded-md px-2 py-0.5 text-[10px] font-extrabold uppercase ${
                          acc.role === "owner"
                            ? "bg-[#fff8f5] text-[#a33900]"
                            : "bg-[#eff6ff] text-[#1e40af]"
                        }`}
                      >
                        {acc.role}
                      </span>
                    </div>
                    <p className="text-xs text-[#5a4138]">
                      @{acc.username} • Login terakhir:{" "}
                      {acc.terakhir_login ? formatDateTimeWib(acc.terakhir_login) : "Belum pernah"}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => handleDelete(acc)}
                    className="rounded-lg border border-[#fecaca] p-2 text-[#ba1a1a] hover:bg-[#ffdad6]"
                    title="Hapus akun"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
