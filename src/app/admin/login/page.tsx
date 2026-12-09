"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { Loading, Notice } from "@/components/ui/Notice";
import { WARTEG_CONFIG } from "@/lib/config";

function AdminLoginForm() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const nextUrl = searchParams.get("next") || "/admin";

  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setLoading(true);

    try {
      const res = await fetch("/api/admin/auth/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ username: username.trim(), password }),
      });
      const json = await res.json();
      if (!res.ok || !json.ok) {
        setErrorMsg(json.pesan || "Username atau kata sandi tidak valid.");
        return;
      }

      const safeNext = nextUrl.startsWith("/admin") ? nextUrl : "/admin";
      router.push(safeNext);
      router.refresh();
    } catch {
      setErrorMsg("Gagal terhubung ke server autentikasi.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <main id="konten" className="flex min-h-dvh flex-col justify-center bg-cream px-4 py-10">
      <div className="mx-auto w-full max-w-md space-y-5">
        <div>
          <p className="text-sm font-extrabold text-accent">{WARTEG_CONFIG.NAMA_WARTEG}</p>
          <h1 className="h-page mt-1 text-ink">Masuk ke Panel Pengelola</h1>
          <p className="mt-1 text-sm text-ink-soft">
            Gunakan akun staf admin atau owner yang terdaftar.
          </p>
        </div>

        <form onSubmit={handleSubmit} className="card card-pad space-y-4">
          {errorMsg && <Notice tone="bad">{errorMsg}</Notice>}

          <div>
            <label htmlFor="admin-user" className="label">
              Username
            </label>
            <input
              id="admin-user"
              type="text"
              required
              autoComplete="username"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="Masukkan username"
              className="field"
            />
          </div>

          <div>
            <label htmlFor="admin-pass" className="label">
              Kata Sandi
            </label>
            <input
              id="admin-pass"
              type="password"
              required
              autoComplete="current-password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Masukkan kata sandi"
              className="field"
            />
          </div>

          <button type="submit" disabled={loading} className="btn btn-primary btn-block">
            {loading ? "Memverifikasi akun..." : "Masuk ke Dashboard"}
          </button>
        </form>

        <div>
          <Link href="/" className="link inline-flex min-h-11 items-center text-sm">
            Kembali ke situs pelanggan
          </Link>
        </div>
      </div>
    </main>
  );
}

export default function AdminLoginPage() {
  return (
    <Suspense
      fallback={
        <main className="flex min-h-dvh items-center justify-center px-4">
          <Loading>Memuat halaman login...</Loading>
        </main>
      }
    >
      <AdminLoginForm />
    </Suspense>
  );
}
