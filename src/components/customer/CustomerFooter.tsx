import Link from "next/link";
import { Clock, MapPin, Phone, UtensilsCrossed } from "lucide-react";
import { WARTEG_CONFIG } from "@/lib/config";

export function CustomerFooter() {
  return (
    <footer className="no-print mt-16 border-t border-[#eadfd3] bg-[#231815] text-[#faf7f2]">
      <div className="mx-auto grid max-w-[1180px] gap-8 px-4 py-12 sm:px-6 md:grid-cols-3">
        <div>
          <div className="flex items-center gap-2.5">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#9e3700] text-white">
              <UtensilsCrossed className="h-5 w-5" />
            </span>
            <span className="text-lg font-extrabold tracking-tight">
              {WARTEG_CONFIG.NAMA_WARTEG}
            </span>
          </div>
          <p className="mt-3 text-sm leading-relaxed text-[#d7ccc8]">
            Layanan pre-order katering nasi box rumahan dengan kapasitas dapur{" "}
            <strong className="text-white">{WARTEG_CONFIG.KAPASITAS_HARIAN} box/hari</strong>.
            Seluruh pesanan diambil langsung di warteg (<em>self-pickup</em>) dan disertai nota fisik
            asli saat pengambilan.
          </p>
        </div>

        <div>
          <h3 className="text-sm font-bold uppercase tracking-wider text-[#fdba74]">
            Lokasi & Operasional
          </h3>
          <ul className="mt-3 space-y-2.5 text-sm text-[#e7ddd5]">
            <li className="flex items-start gap-2.5">
              <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-[#fd6b36]" />
              <span>{WARTEG_CONFIG.ALAMAT}</span>
            </li>
            <li className="flex items-center gap-2.5">
              <Clock className="h-4 w-4 shrink-0 text-[#fd6b36]" />
              <span>
                Pengambilan: Setiap hari, {WARTEG_CONFIG.JAM_BUKA} – {WARTEG_CONFIG.JAM_TUTUP} WIB
              </span>
            </li>
            <li className="flex items-center gap-2.5">
              <Phone className="h-4 w-4 shrink-0 text-[#fd6b36]" />
              <a
                href={`https://wa.me/${WARTEG_CONFIG.WHATSAPP_NUMBER}`}
                target="_blank"
                rel="noopener noreferrer"
                className="underline decoration-[#fd6b36]/60 underline-offset-4 hover:text-white"
              >
                WhatsApp {WARTEG_CONFIG.TELEPON_DISPLAY}
              </a>
            </li>
          </ul>
        </div>

        <div>
          <h3 className="text-sm font-bold uppercase tracking-wider text-[#fdba74]">
            Tautan Pelanggan
          </h3>
          <ul className="mt-3 space-y-2 text-sm text-[#e7ddd5]">
            <li>
              <Link href="/" className="hover:text-white">
                Katalog & Cek Kuota Harian
              </Link>
            </li>
            <li>
              <Link href="/checkout" className="hover:text-white">
                Keranjang & Checkout
              </Link>
            </li>
            <li>
              <Link href="/cara-pemesanan" className="hover:text-white">
                Panduan & Ketentuan Pemesanan
              </Link>
            </li>
            <li>
              <Link href="/cek-status" className="hover:text-white">
                Cek Status Pesanan via WhatsApp
              </Link>
            </li>
          </ul>
        </div>
      </div>

      <div className="border-t border-white/10 py-4 text-center text-xs text-[#b8a9a1]">
        © {new Date().getFullYear()} {WARTEG_CONFIG.NAMA_WARTEG} • Sistem Informasi Katering Berbasis Web
      </div>
    </footer>
  );
}
