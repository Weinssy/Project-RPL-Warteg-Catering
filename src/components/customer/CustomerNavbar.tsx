"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Menu, ShoppingBag, UtensilsCrossed, X } from "lucide-react";
import { useState } from "react";
import { useCart } from "@/context/CartContext";
import { WARTEG_CONFIG } from "@/lib/config";

const NAV_LINKS = [
  { href: "/", label: "Katalog Menu" },
  { href: "/cara-pemesanan", label: "Cara Pesan" },
  { href: "/cek-status", label: "Cek Status" },
];

export function CustomerNavbar() {
  const pathname = usePathname();
  const { pricing } = useCart();
  const [mobileOpen, setMobileOpen] = useState(false);

  return (
    <header className="no-print sticky top-0 z-40 border-b border-[#eadfd3] bg-[#faf7f2]/95 backdrop-blur-md">
      <div className="mx-auto flex h-16 max-w-[1180px] items-center justify-between px-4 sm:px-6">
        <Link href="/" className="flex items-center gap-2.5 group">
          <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#9e3700] text-white shadow-sm transition-transform group-hover:scale-105">
            <UtensilsCrossed className="h-5 w-5" />
          </span>
          <div className="leading-tight">
            <span className="block text-base font-extrabold tracking-tight text-[#231815]">
              {WARTEG_CONFIG.NAMA_WARTEG}
            </span>
            <span className="block text-[11px] font-medium text-[#68544b]">
              Katering Nasi Box • Cilandak Barat
            </span>
          </div>
        </Link>

        {/* Desktop Nav */}
        <nav className="hidden items-center gap-1 md:flex" aria-label="Navigasi utama">
          {NAV_LINKS.map((link) => {
            const active =
              link.href === "/" ? pathname === "/" : pathname.startsWith(link.href);
            return (
              <Link
                key={link.href}
                href={link.href}
                className={`rounded-xl px-4 py-2 text-sm font-semibold transition-colors ${
                  active
                    ? "bg-[#fff8f5] text-[#9e3700]"
                    : "text-[#68544b] hover:bg-[#f4f3f1] hover:text-[#231815]"
                }`}
              >
                {link.label}
              </Link>
            );
          })}
        </nav>

        <div className="flex items-center gap-2">
          <Link
            href="/checkout"
            className="inline-flex items-center gap-2 rounded-xl bg-[#9e3700] px-3.5 py-2 text-sm font-bold text-white shadow-sm transition-colors hover:bg-[#832600]"
          >
            <ShoppingBag className="h-4 w-4" />
            <span className="hidden sm:inline">Keranjang</span>
            <span className="rounded-lg bg-white/20 px-2 py-0.5 text-xs font-extrabold tabular-nums">
              {pricing.totalBox} box
            </span>
          </Link>

          <button
            type="button"
            onClick={() => setMobileOpen((v) => !v)}
            className="inline-flex h-10 w-10 items-center justify-center rounded-xl border border-[#eadfd3] bg-white text-[#231815] md:hidden"
            aria-label="Buka menu navigasi"
            aria-expanded={mobileOpen}
          >
            {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>
      </div>

      {/* Mobile Nav */}
      {mobileOpen && (
        <div className="border-t border-[#eadfd3] bg-white px-4 py-3 md:hidden">
          <nav className="flex flex-col gap-1">
            {NAV_LINKS.map((link) => {
              const active =
                link.href === "/" ? pathname === "/" : pathname.startsWith(link.href);
              return (
                <Link
                  key={link.href}
                  href={link.href}
                  onClick={() => setMobileOpen(false)}
                  className={`rounded-xl px-4 py-2.5 text-sm font-semibold ${
                    active
                      ? "bg-[#fff8f5] text-[#9e3700]"
                      : "text-[#231815] hover:bg-[#f4f3f1]"
                  }`}
                >
                  {link.label}
                </Link>
              );
            })}
          </nav>
        </div>
      )}
    </header>
  );
}
