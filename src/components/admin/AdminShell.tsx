"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useState } from "react";
import { Modal } from "@/components/ui/Modal";
import { WARTEG_CONFIG } from "@/lib/config";
import type { AdminUser } from "@/lib/supabase/types";

interface AdminShellProps {
  admin: AdminUser;
  children: React.ReactNode;
}

export function AdminShell({ admin, children }: AdminShellProps) {
  const pathname = usePathname();
  const router = useRouter();
  const [moreOpen, setMoreOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);

  const allNavItems = [
    { href: "/admin", label: "Dashboard", exact: true },
    { href: "/admin/verifikasi", label: "Verifikasi Bayar" },
    { href: "/admin/pemesan", label: "Daftar Pemesan" },
    { href: "/admin/rekap", label: "Kalender dan Rekap" },
    { href: "/admin/menu-harian", label: "Menu Harian" },
    { href: "/admin/tambah-menu", label: "Tambah Menu" },
    ...(admin.role === "owner"
      ? [
          { href: "/admin/qris", label: "Pengaturan QRIS" },
          { href: "/admin/akun", label: "Kelola Akun" },
        ]
      : []),
    { href: "/admin/profil", label: "Profil Saya" },
  ];

  const mobilePrimary = [
    { href: "/admin", label: "Beranda", exact: true },
    { href: "/admin/verifikasi", label: "Verifikasi" },
    { href: "/admin/pemesan", label: "Pemesan" },
    { href: "/admin/rekap", label: "Rekap" },
  ];

  const mobileMoreItems = allNavItems.filter(
    (item) => !mobilePrimary.some((p) => p.href === item.href)
  );

  const isActive = (href: string, exact?: boolean) =>
    exact ? pathname === href : pathname.startsWith(href);

  const moreActive = mobileMoreItems.some((item) => isActive(item.href, item.exact));

  const handleLogout = async () => {
    setLoggingOut(true);
    try {
      await fetch("/api/admin/auth/logout", { method: "POST" });
    } finally {
      setMoreOpen(false);
      router.push("/admin/login");
      router.refresh();
    }
  };

  return (
    <div className="min-h-dvh bg-cream text-ink">
      <a
        href="#konten"
        className="sr-only focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-50 btn btn-ink"
      >
        Lewati ke konten
      </a>

      {/* Header tipis khusus mobile/tablet (< lg) */}
      <header className="sticky top-0 z-30 flex h-12 items-center justify-between border-b border-rule bg-paper px-4 lg:hidden">
        <Link href="/admin" className="truncate text-sm font-extrabold text-ink">
          {WARTEG_CONFIG.NAMA_WARTEG}
        </Link>
        <span className="badge badge-neutral uppercase">{admin.role}</span>
      </header>

      {/* Sidebar kiri khusus layar lebar (lg ke atas) */}
      <aside className="fixed inset-y-0 left-0 z-40 hidden w-60 flex-col border-r border-rule bg-paper lg:flex">
        <div className="border-b border-rule px-5 py-4">
          <p className="text-base font-extrabold tracking-tight text-ink">
            {WARTEG_CONFIG.NAMA_WARTEG}
          </p>
          <p className="text-xs font-semibold text-ink-soft">Panel Pengelola</p>
        </div>

        <nav aria-label="Navigasi panel pengelola" className="flex-1 space-y-1 overflow-y-auto p-3">
          {allNavItems.map((item) => {
            const active = isActive(item.href, item.exact);
            return (
              <Link
                key={item.href}
                href={item.href}
                aria-current={active ? "page" : undefined}
                className={`flex min-h-11 items-center rounded-ctl px-3 text-sm transition-colors ${
                  active
                    ? "bg-sand font-extrabold text-ink"
                    : "font-semibold text-ink-soft hover:bg-cream hover:text-ink"
                }`}
              >
                {item.label}
              </Link>
            );
          })}
        </nav>

        <div className="border-t border-rule p-4">
          <div className="flex items-center gap-3">
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img
              src={admin.foto_url || "/uploads/1.jpeg"}
              alt={admin.nama}
              width={40}
              height={40}
              className="h-10 w-10 shrink-0 rounded-ctl border border-rule object-cover"
            />
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-bold text-ink">{admin.nama}</p>
              <p className="text-xs font-semibold uppercase text-ink-soft">{admin.role}</p>
            </div>
          </div>

          <div className="mt-3 flex flex-col gap-2">
            <Link
              href="/"
              target="_blank"
              rel="noopener noreferrer"
              className="btn btn-secondary btn-block text-xs"
            >
              Buka Situs Pelanggan
            </Link>
            <button
              type="button"
              onClick={handleLogout}
              disabled={loggingOut}
              className="btn btn-bad btn-block text-xs"
            >
              {loggingOut ? "Keluar..." : "Keluar"}
            </button>
          </div>
        </div>
      </aside>

      {/* Konten utama */}
      <div className="lg:pl-60">
        <main id="konten" className="pad-for-bar mx-auto max-w-5xl px-4 py-5 sm:px-6 lg:py-8 lg:pb-10">
          {children}
        </main>
      </div>

      {/* Bar navigasi bawah tetap khusus HP/tablet (< lg) */}
      <nav aria-label="Navigasi bawah pengelola" className="bar-bottom lg:hidden">
        <div className="grid grid-cols-5">
          {mobilePrimary.map((item) => {
            const active = isActive(item.href, item.exact);
            return (
              <Link
                key={item.href}
                href={item.href}
                aria-current={active ? "page" : undefined}
                className={`flex min-h-14 items-center justify-center border-t-2 px-1 text-center text-xs font-bold ${
                  active
                    ? "border-accent bg-sand text-ink"
                    : "border-transparent text-ink-soft hover:text-ink"
                }`}
              >
                {item.label}
              </Link>
            );
          })}
          <button
            type="button"
            onClick={() => setMoreOpen(true)}
            aria-expanded={moreOpen}
            className={`flex min-h-14 items-center justify-center border-t-2 px-1 text-center text-xs font-bold ${
              moreActive || moreOpen
                ? "border-accent bg-sand text-ink"
                : "border-transparent text-ink-soft hover:text-ink"
            }`}
          >
            Lainnya
          </button>
        </div>
      </nav>

      {/* Lembar bawah menu lainnya untuk HP/tablet */}
      <Modal open={moreOpen} onClose={() => setMoreOpen(false)} title="Menu Pengelola Lainnya">
        <div className="space-y-3">
          <div className="flex items-center gap-3 rounded-ctl bg-cream p-3">
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img
              src={admin.foto_url || "/uploads/1.jpeg"}
              alt={admin.nama}
              width={40}
              height={40}
              className="h-10 w-10 shrink-0 rounded-ctl border border-rule object-cover"
            />
            <div className="min-w-0">
              <p className="truncate text-sm font-extrabold text-ink">{admin.nama}</p>
              <p className="text-xs font-semibold uppercase text-ink-soft">{admin.role}</p>
            </div>
          </div>

          <ul className="space-y-2">
            {mobileMoreItems.map((item) => {
              const active = isActive(item.href, item.exact);
              return (
                <li key={item.href}>
                  <Link
                    href={item.href}
                    onClick={() => setMoreOpen(false)}
                    aria-current={active ? "page" : undefined}
                    className={`btn btn-block justify-start ${
                      active ? "btn-ink" : "btn-secondary"
                    }`}
                  >
                    {item.label}
                  </Link>
                </li>
              );
            })}
          </ul>

          <hr className="nota-rule" />

          <div className="flex flex-col gap-2">
            <Link
              href="/"
              target="_blank"
              rel="noopener noreferrer"
              onClick={() => setMoreOpen(false)}
              className="btn btn-secondary btn-block"
            >
              Buka Situs Pelanggan
            </Link>
            <button
              type="button"
              onClick={handleLogout}
              disabled={loggingOut}
              className="btn btn-bad btn-block"
            >
              {loggingOut ? "Keluar..." : "Keluar dari Akun"}
            </button>
          </div>
        </div>
      </Modal>
    </div>
  );
}
