"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useCart } from "@/context/CartContext";
import { WARTEG_CONFIG } from "@/lib/config";

const DESKTOP_LINKS = [
  { href: "/", label: "Katalog Menu" },
  { href: "/cara-pemesanan", label: "Cara Pesan" },
  { href: "/cek-status", label: "Cek Status" },
];

export function CustomerNavbar() {
  const pathname = usePathname();
  const { pricing } = useCart();

  const isActive = (href: string) =>
    href === "/" ? pathname === "/" : pathname.startsWith(href);

  return (
    <>
      <a
        href="#konten"
        className="sr-only focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-50 btn btn-ink"
      >
        Lewati ke konten
      </a>

      {/* Strip info operasional tipis, khusus layar sm ke atas agar header HP tetap ringkas */}
      <div className="no-print hidden bg-ink text-cream text-xs sm:block">
        <div className="wrap flex items-center justify-between gap-4 py-1.5">
          <span>
            {WARTEG_CONFIG.ALAMAT} | Ambil mandiri pukul {WARTEG_CONFIG.JAM_BUKA} s.d.{" "}
            {WARTEG_CONFIG.JAM_TUTUP} WIB
          </span>
          <a
            href={`https://wa.me/${WARTEG_CONFIG.WHATSAPP_NUMBER}`}
            target="_blank"
            rel="noopener noreferrer"
            className="font-bold underline underline-offset-4 hover:text-sand"
          >
            WhatsApp {WARTEG_CONFIG.TELEPON_DISPLAY}
          </a>
        </div>
      </div>

      {/* Bar atas solid tanpa blur, kompak di HP (56px) agar konten mendominasi layar */}
      <header className="no-print sticky top-0 z-40 border-b border-rule bg-paper">
        <div className="wrap flex h-14 items-center justify-between gap-3 md:h-16">
          <Link href="/" className="inline-flex min-h-11 min-w-0 flex-col justify-center">
            <span className="block truncate text-base font-extrabold tracking-tight text-ink md:text-lg">
              {WARTEG_CONFIG.NAMA_WARTEG}
            </span>
            <span className="hidden text-xs font-medium text-ink-soft sm:block">
              Katering Nasi Box, Cilandak Barat
            </span>
          </Link>

          {/* Navigasi desktop */}
          <nav className="hidden items-center gap-1 md:flex" aria-label="Navigasi utama">
            {DESKTOP_LINKS.map((link) => {
              const active = isActive(link.href);
              return (
                <Link
                  key={link.href}
                  href={link.href}
                  aria-current={active ? "page" : undefined}
                  className={`inline-flex min-h-11 items-center rounded-ctl px-3.5 text-sm font-bold transition-colors ${
                    active
                      ? "bg-sand text-ink"
                      : "text-ink-soft hover:bg-cream hover:text-ink"
                  }`}
                >
                  {link.label}
                </Link>
              );
            })}
            <Link
              href="/checkout"
              aria-current={isActive("/checkout") ? "page" : undefined}
              className="btn btn-primary ml-2"
            >
              <span>Keranjang</span>
              <span className="num">({pricing.totalBox})</span>
            </Link>
          </nav>

          {/* Info singkat operasional di kanan header HP */}
          <span className="shrink-0 text-xs font-semibold text-ink-soft md:hidden">
            Ambil {WARTEG_CONFIG.JAM_BUKA} s.d. {WARTEG_CONFIG.JAM_TUTUP}
          </span>
        </div>
      </header>

      {/* Navigasi bawah tetap khusus HP: 4 tujuan utama selalu 1 ketuk, tanpa hamburger tersembunyi */}
      <nav
        aria-label="Navigasi bawah pelanggan"
        className="no-print bar-bottom md:hidden"
      >
        <div className="grid grid-cols-4">
          <Link
            href="/"
            aria-current={isActive("/") ? "page" : undefined}
            className={`flex min-h-14 flex-col items-center justify-center border-t-2 px-1 text-xs font-bold transition-colors ${
              isActive("/")
                ? "border-accent bg-sand text-ink"
                : "border-transparent text-ink-soft hover:text-ink"
            }`}
          >
            Menu
          </Link>
          <Link
            href="/cara-pemesanan"
            aria-current={isActive("/cara-pemesanan") ? "page" : undefined}
            className={`flex min-h-14 flex-col items-center justify-center border-t-2 px-1 text-xs font-bold transition-colors ${
              isActive("/cara-pemesanan")
                ? "border-accent bg-sand text-ink"
                : "border-transparent text-ink-soft hover:text-ink"
            }`}
          >
            Cara Pesan
          </Link>
          <Link
            href="/cek-status"
            aria-current={isActive("/cek-status") ? "page" : undefined}
            className={`flex min-h-14 flex-col items-center justify-center border-t-2 px-1 text-xs font-bold transition-colors ${
              isActive("/cek-status")
                ? "border-accent bg-sand text-ink"
                : "border-transparent text-ink-soft hover:text-ink"
            }`}
          >
            Cek Status
          </Link>
          <Link
            href="/checkout"
            aria-current={isActive("/checkout") ? "page" : undefined}
            className={`flex min-h-14 flex-col items-center justify-center border-t-2 px-1 text-xs font-bold transition-colors ${
              pricing.totalBox > 0 && !isActive("/checkout")
                ? "border-accent-deep bg-accent text-white"
                : isActive("/checkout")
                ? "border-accent bg-sand text-ink"
                : "border-transparent text-ink-soft hover:text-ink"
            }`}
          >
            <span>{pricing.totalBox > 0 ? "Checkout" : "Keranjang"}</span>
            {pricing.totalBox > 0 && (
              <span className="num text-[11px] font-extrabold">{pricing.totalBox} box</span>
            )}
          </Link>
        </div>
      </nav>
    </>
  );
}
