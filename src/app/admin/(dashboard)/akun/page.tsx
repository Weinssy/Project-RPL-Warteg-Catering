"use client";

import { useCallback, useEffect, useState } from "react";
import { Empty, Loading, Notice } from "@/components/ui/Notice";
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
    <div className="space-y-5">
      <div>
        <h1 className="h-page text-ink">Manajemen Akun Staf dan Owner</h1>
        <p className="mt-0.5 text-sm text-ink-soft">
          Khusus Owner. Kata sandi dienkripsi dengan bcrypt langsung di database.
        </p>
      </div>

      {errorMsg && <Notice tone="bad">{errorMsg}</Notice>}
      {successMsg && <Notice tone="ok">{successMsg}</Notice>}

      {/* Di HP: daftar akun tampil dulu di atas, diikuti form tambah akun */}
      <div className="grid gap-6 lg:grid-cols-12 lg:items-start">
        <section className="card card-pad lg:col-span-7">
          <h2 className="h-sec text-ink">Daftar Akun Terdaftar ({accounts.length})</h2>

          {loading ? (
            <Loading>Memuat daftar akun...</Loading>
          ) : accounts.length === 0 ? (
            <div className="mt-3">
              <Empty>Belum ada akun staf terdaftar.</Empty>
            </div>
          ) : (
            <ul className="mt-4 divide-y divide-rule">
              {accounts.map((acc) => (
                <li
                  key={acc.id}
                  className="flex flex-col gap-2 py-3 sm:flex-row sm:items-center sm:justify-between"
                >
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="text-sm font-extrabold text-ink">{acc.nama}</span>
                      <span
                        className={`badge uppercase ${
                          acc.role === "owner" ? "badge-warn" : "badge-neutral"
                        }`}
                      >
                        {acc.role}
                      </span>
                    </div>
                    <p className="text-xs text-ink-soft">
                      @{acc.username} | Login terakhir:{" "}
                      {acc.terakhir_login ? formatDateTimeWib(acc.terakhir_login) : "Belum pernah"}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => handleDelete(acc)}
                    className="btn btn-secondary w-full text-bad sm:w-auto"
                  >
                    Hapus Akun
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>

        <form onSubmit={handleCreate} className="card card-pad space-y-4 lg:col-span-5">
          <h2 className="h-sec text-ink">Tambah Akun Baru</h2>
          <div>
            <label htmlFor="akun-user" className="label">
              Username
            </label>
            <input
              id="akun-user"
              type="text"
              required
              minLength={3}
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="Contoh: staf_dapur"
              className="field"
            />
          </div>
          <div>
            <label htmlFor="akun-nama" className="label">
              Nama Lengkap
            </label>
            <input
              id="akun-nama"
              type="text"
              required
              value={nama}
              onChange={(e) => setNama(e.target.value)}
              placeholder="Contoh: Siti Rahmawati"
              className="field"
            />
          </div>
          <div>
            <label htmlFor="akun-pass" className="label">
              Kata Sandi (Minimal 6 Karakter)
            </label>
            <input
              id="akun-pass"
              type="password"
              required
              minLength={6}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="field"
            />
          </div>
          <div>
            <label htmlFor="akun-role" className="label">
              Peran Akun
            </label>
            <select
              id="akun-role"
              value={role}
              onChange={(e) => setRole(e.target.value === "owner" ? "owner" : "admin")}
              className="field"
            >
              <option value="admin">Admin Operasional</option>
              <option value="owner">Owner (Akses Penuh)</option>
            </select>
          </div>
          <button type="submit" disabled={creating} className="btn btn-primary btn-block">
            {creating ? "Menyimpan..." : "Buat Akun Staf"}
          </button>
        </form>
      </div>
    </div>
  );
}
