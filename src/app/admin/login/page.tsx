"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { AlertCircle, ArrowLeft, Loader2, Lock, UtensilsCrossed } from "lucide-react";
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
    <div className="flex min-h-screen flex-col items-center justify-center bg-[#faf7f2] px-4 py-12">
      <div className="w-full max-w-md">
        <div className="mb-6 text-center">
          <span className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-[#9e3700] text-white shadow-sm">
            <UtensilsCrossed className="h-6 w-6" />
          </span>
          <h1 className="mt-3 text-2xl font-extrabold tracking-tight text-[#231815]">
            Portal Pengelola {WARTEG_CONFIG.NAMA_WARTEG}
          </h1>
          <p className="mt-1 text-xs text-[#68544b]">
            Masuk menggunakan akun staf admin atau owner yang terdaftar.
          </p>
        </div>

        <form
          onSubmit={handleSubmit}
          className="rounded-2xl border border-[#eadfd3] bg-white p-6 shadow-sm sm:p-8"
        >
          {errorMsg && (
            <div className="mb-4 flex items-start gap-2 rounded-xl bg-[#ffdad6] p-3 text-xs font-semibold text-[#ba1a1a]">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{errorMsg}</span>
            </div>
          )}

          <div className="space-y-4">
            <div>
              <label htmlFor="admin-user" className="mb-1.5 block text-xs font-bold text-[#231815]">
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
                className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf7f2] px-3.5 py-2.5 text-sm font-medium text-[#231815] focus:border-[#9e3700] focus:bg-white focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="admin-pass" className="mb-1.5 block text-xs font-bold text-[#231815]">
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
                className="w-full rounded-xl border border-[#d6c8bc] bg-[#faf7f2] px-3.5 py-2.5 text-sm font-medium text-[#231815] focus:border-[#9e3700] focus:bg-white focus:outline-none"
              />
            </div>
          </div>

          <button
            type="submit"
            disabled={loading}
            className="mt-6 flex w-full items-center justify-center gap-2 rounded-xl bg-[#9e3700] px-5 py-3 text-sm font-bold text-white transition-colors hover:bg-[#832600] disabled:opacity-60"
          >
            {loading ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" />
                <span>Memverifikasi...</span>
              </>
            ) : (
              <>
                <Lock className="h-4 w-4" />
                <span>Masuk ke Dashboard</span>
              </>
            )}
          </button>

          <p className="mt-4 text-center text-[11px] text-[#68544b]">
            Sesi login diamankan dengan cookie HttpOnly dan otomatis berakhir dalam 8 jam.
          </p>
        </form>

        <div className="mt-5 text-center">
          <Link
            href="/"
            className="inline-flex items-center gap-1.5 text-xs font-bold text-[#68544b] hover:text-[#9e3700]"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Kembali ke Halaman Pelanggan
          </Link>
        </div>
      </div>
    </div>
  );
}

export default function AdminLoginPage() {
  return (
    <Suspense
      fallback={
        <div className="flex min-h-screen items-center justify-center text-sm text-[#68544b]">
          Memuat halaman login...
        </div>
      }
    >
      <AdminLoginForm />
    </Suspense>
  );
}
