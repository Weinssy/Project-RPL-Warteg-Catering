import Link from "next/link";
import { WARTEG_CONFIG } from "@/lib/config";

export function CustomerFooter() {
  return (
    <footer className="no-print mt-12 border-t border-rule bg-ink text-cream on-dark">
      <div className="wrap py-8 sm:py-10">
        <div className="grid gap-6 md:grid-cols-12 md:items-start">
          <div className="md:col-span-7">
            <p className="text-lg font-extrabold tracking-tight">{WARTEG_CONFIG.NAMA_WARTEG}</p>
            <p className="mt-2 max-w-prose text-sm text-sand">
              Layanan pre-order katering nasi box rumahan dengan kapasitas dapur{" "}
              {WARTEG_CONFIG.KAPASITAS_HARIAN} box per hari. Pesanan diambil mandiri di lokasi
              warteg beserta nota fisik asli.
            </p>
            <p className="mt-3 text-sm text-sand">
              {WARTEG_CONFIG.ALAMAT}. Pengambilan pukul {WARTEG_CONFIG.JAM_BUKA} s.d.{" "}
              {WARTEG_CONFIG.JAM_TUTUP} WIB.{" "}
              <a
                href={`https://wa.me/${WARTEG_CONFIG.WHATSAPP_NUMBER}`}
                target="_blank"
                rel="noopener noreferrer"
                className="font-bold text-cream underline underline-offset-4"
              >
                WhatsApp {WARTEG_CONFIG.TELEPON_DISPLAY}
              </a>
            </p>
          </div>

          <nav aria-label="Tautan footer" className="md:col-span-5 md:text-right">
            <ul className="flex flex-wrap gap-x-5 gap-y-2 text-sm font-semibold text-sand md:justify-end">
              <li>
                <Link href="/" className="inline-flex min-h-11 items-center hover:text-cream">
                  Katalog Menu
                </Link>
              </li>
              <li>
                <Link
                  href="/checkout"
                  className="inline-flex min-h-11 items-center hover:text-cream"
                >
                  Keranjang
                </Link>
              </li>
              <li>
                <Link
                  href="/cara-pemesanan"
                  className="inline-flex min-h-11 items-center hover:text-cream"
                >
                  Cara Pesan
                </Link>
              </li>
              <li>
                <Link
                  href="/cek-status"
                  className="inline-flex min-h-11 items-center hover:text-cream"
                >
                  Cek Status
                </Link>
              </li>
            </ul>
          </nav>
        </div>

        <hr className="my-5 border-white/15" />
        <p className="text-xs text-sand">
          {WARTEG_CONFIG.NAMA_WARTEG}, Cilandak Barat, Jakarta Selatan. Semua harga dalam Rupiah.
        </p>
      </div>
    </footer>
  );
}
