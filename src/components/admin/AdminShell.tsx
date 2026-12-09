"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useState } from "react";
import {
  CalendarDays,
  CheckSquare,
  ClipboardList,
  ExternalLink,
  LayoutDashboard,
  LogOut,
  Menu,
  PlusCircle,
  QrCode,
  UserCircle,
  Users,
  UtensilsCrossed,
  X,
} from "lucide-react";
import { WARTEG_CONFIG } from "@/lib/config";
import type { AdminUser } from "@/lib/supabase/types";

interface AdminShellProps {
  admin: AdminUser;
  children: React.ReactNode;
}

export function AdminShell({ admin, children }: AdminShellProps) {
  const pathname = usePathname();
  const router = useRouter();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);

  const navItems = [
    { href: "/admin", label: "Dashboard", icon: LayoutDashboard, exact: true },
    { href: "/admin/verifikasi", label: "Verifikasi Bayar", icon: CheckSquare },
    { href: "/admin/pemesan", label: "Daftar Pemesan", icon: ClipboardList },
    { href: "/admin/rekap", label: "Kalender & Rekap", icon: CalendarDays },
    { href: "/admin/menu-harian", label: "Menu Harian", icon: UtensilsCrossed },
    { href: "/admin/tambah-menu", label: "Tambah Menu", icon: PlusCircle },
    ...(admin.role === "owner"
      ? [
          { href: "/admin/qris", label: "Pengaturan QRIS", icon: QrCode },
          { href: "/admin/akun", label: "Kelola Akun", icon: Users },
        ]
      : []),
    { href: "/admin/profil", label: "Profil Saya", icon: UserCircle },
  ];

  const handleLogout = async () => {
    setLoggingOut(true);
    try {
      await fetch("/api/admin/auth/logout", { method: "POST" });
    } finally {
      router.push("/admin/login");
      router.refresh();
    }
  };

  return (
    <div className="min-h-screen bg-[#faf9f6] text-[#1a1c1a]">
      {/* Mobile Header */}
      <header className="sticky top-0 z-30 flex h-14 items-center justify-between border-b border-[#e8e4df] bg-[#1a1c1a] px-4 text-white lg:hidden">
        <button
          type="button"
          onClick={() => setSidebarOpen(true)}
          className="inline-flex h-9 w-9 items-center justify-center rounded-lg hover:bg-white/10"
          aria-label="Buka menu sidebar"
        >
          <Menu className="h-5 w-5" />
        </button>
        <span className="text-sm font-extrabold">{WARTEG_CONFIG.NAMA_WARTEG} • Admin</span>
        <span className="rounded-md bg-[#a33900] px-2 py-0.5 text-[10px] font-bold uppercase">
          {admin.role}
        </span>
      </header>

      {/* Backdrop mobile */}
      {sidebarOpen && (
        <div
          className="fixed inset-0 z-40 bg-black/50 lg:hidden"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      {/* Sidebar */}
      <aside
        className={`fixed inset-y-0 left-0 z-50 flex w-[256px] flex-col bg-[#1a1c1a] text-[#e9e8e5] transition-transform duration-200 lg:translate-x-0 ${
          sidebarOpen ? "translate-x-0" : "-translate-x-full"
        }`}
      >
        <div className="flex items-center justify-between border-b border-white/10 px-5 py-4">
          <div className="flex items-center gap-2.5">
            <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-[#a33900] text-white">
              <UtensilsCrossed className="h-4 w-4" />
            </span>
            <div className="leading-tight">
              <span className="block text-sm font-extrabold text-white">
                {WARTEG_CONFIG.NAMA_WARTEG}
              </span>
              <span className="block text-[11px] text-[#b4b2ae]">Panel Pengelola</span>
            </div>
          </div>
          <button
            type="button"
            onClick={() => setSidebarOpen(false)}
            className="rounded-lg p-1 hover:bg-white/10 lg:hidden"
            aria-label="Tutup menu"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-4">
          {navItems.map((item) => {
            const active = item.exact
              ? pathname === item.href
              : pathname.startsWith(item.href);
            return (
              <Link
                key={item.href}
                href={item.href}
                onClick={() => setSidebarOpen(false)}
                className={`flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-semibold transition-colors ${
                  active
                    ? "bg-[#a33900] text-white shadow-xs"
                    : "text-[#e9e8e5] hover:bg-white/10 hover:text-white"
                }`}
              >
                <item.icon className="h-4 w-4 shrink-0" />
                <span>{item.label}</span>
              </Link>
            );
          })}
        </nav>

        <div className="border-t border-white/10 p-4">
          <div className="flex items-center gap-3">
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img
              src={admin.foto_url || "/uploads/1.jpeg"}
              alt={admin.nama}
              className="h-9 w-9 rounded-full border border-white/20 object-cover"
            />
            <div className="min-w-0 flex-1">
              <p className="truncate text-xs font-bold text-white">{admin.nama}</p>
              <p className="truncate text-[11px] uppercase tracking-wider text-[#fdba74]">
                {admin.role}
              </p>
            </div>
          </div>

          <div className="mt-3 flex gap-2">
            <Link
              href="/"
              target="_blank"
              className="flex flex-1 items-center justify-center gap-1.5 rounded-lg bg-white/10 px-2.5 py-2 text-xs font-semibold text-white hover:bg-white/20"
            >
              <ExternalLink className="h-3.5 w-3.5" />
              Situs Publik
            </Link>
            <button
              type="button"
              onClick={handleLogout}
              disabled={loggingOut}
              className="flex items-center justify-center gap-1.5 rounded-lg bg-[#ba1a1a]/90 px-3 py-2 text-xs font-bold text-white hover:bg-[#ba1a1a] disabled:opacity-50"
              title="Keluar"
            >
              <LogOut className="h-3.5 w-3.5" />
              Keluar
            </button>
          </div>
        </div>
      </aside>

      {/* Main Content */}
      <div className="lg:pl-[256px]">
        <main className="mx-auto max-w-6xl px-4 py-6 sm:px-6 lg:py-8">{children}</main>
      </div>
    </div>
  );
}
