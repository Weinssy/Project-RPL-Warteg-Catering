import Link from "next/link";
import { ArrowRight, CheckCircle2, Clock, MapPin, ShieldCheck, Tag } from "lucide-react";
import { WARTEG_CONFIG } from "@/lib/config";

export const metadata = {
  title: "Cara Pemesanan & Ketentuan",
};

const STEPS = [
  {
    num: "1",
    title: "Pilih Tanggal Pengambilan & Cek Kuota",
    desc: `Tentukan tanggal pengambilan (minimal H-1 hingga maksimal H+${WARTEG_CONFIG.MAKS_HARI_KE}) di halaman utama. Sistem menampilkan sisa kuota dari total kapasitas dapur ${WARTEG_CONFIG.KAPASITAS_HARIAN} box per hari secara real-time.`,
  },
  {
    num: "2",
    title: "Pilih Menu Katering",
    desc: `Tambahkan paket nasi box, lauk, sayur, atau minuman ke keranjang belanja. Total minimal pemesanan adalah ${WARTEG_CONFIG.MINIMAL_BOX} box dalam satu transaksi.`,
  },
  {
    num: "3",
    title: "Isi Formulir Guest Checkout (Tanpa Akun)",
    desc: "Masukkan Nama Lengkap (tanpa angka), Nomor WhatsApp aktif, tanggal serta jam pengambilan (09.00 – 19.00 WIB), dan catatan tambahan bila diperlukan.",
  },
  {
    num: "4",
    title: "Dapatkan Diskon 5% Otomatis (≥ 80 Box)",
    desc: `Pemesanan ${WARTEG_CONFIG.MIN_BOX_DISKON} box atau lebih dalam satu transaksi otomatis memperoleh potongan voucher diskon ${WARTEG_CONFIG.PERSEN_DISKON}% dari subtotal.`,
  },
  {
    num: "5",
    title: "Bayar via QRIS Statis & Unggah Bukti",
    desc: `Scan QRIS resmi ${WARTEG_CONFIG.NAMA_WARTEG}, masukkan nominal sesuai total tagihan bersih, lalu unggah tangkapan layar bukti transfer pada halaman pembayaran.`,
  },
  {
    num: "6",
    title: "Verifikasi Admin & Konfirmasi WhatsApp",
    desc: "Admin memverifikasi bukti pembayaran Anda. Anda dapat mengirim konfirmasi cepat via WhatsApp dan memantau status kapan saja di menu Cek Status cukup dengan nomor WhatsApp.",
  },
  {
    num: "7",
    title: "Ambil Mandiri di Warteg (Self-Pickup)",
    desc: `Ambil pesanan langsung di ${WARTEG_CONFIG.ALAMAT} sesuai jadwal dengan menunjukkan kode pesanan. Nota fisik asli diserahkan langsung saat pengambilan.`,
  },
];

export default function CaraPemesananPage() {
  return (
    <div className="mx-auto max-w-4xl px-4 py-10 sm:px-6">
      <div className="text-center">
        <span className="inline-block rounded-full bg-[#fff8f5] px-3.5 py-1 text-xs font-bold text-[#9e3700]">
          Panduan Pelanggan
        </span>
        <h1 className="mt-2 text-3xl font-extrabold tracking-tight text-[#231815]">
          Cara Pemesanan Katering {WARTEG_CONFIG.NAMA_WARTEG}
        </h1>
        <p className="mx-auto mt-2 max-w-2xl text-sm text-[#68544b]">
          7 langkah mudah memesan katering nasi box rumahan tanpa perlu membuat akun.
        </p>
      </div>

      {/* Ketentuan Utama */}
      <div className="mt-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {[
          {
            icon: Tag,
            title: `Min. ${WARTEG_CONFIG.MINIMAL_BOX} Box`,
            desc: `Kapasitas maksimal ${WARTEG_CONFIG.KAPASITAS_HARIAN} box/hari.`,
          },
          {
            icon: Clock,
            title: "Minimal H-1",
            desc: `Ambil pukul ${WARTEG_CONFIG.JAM_BUKA}–${WARTEG_CONFIG.JAM_TUTUP} WIB.`,
          },
          {
            icon: CheckCircle2,
            title: "Diskon 5%",
            desc: `Otomatis untuk pesanan ≥ ${WARTEG_CONFIG.MIN_BOX_DISKON} box.`,
          },
          {
            icon: MapPin,
            title: "Self-Pickup",
            desc: "Ambil langsung di lokasi warteg.",
          },
        ].map((item) => (
          <div
            key={item.title}
            className="rounded-2xl border border-[#eadfd3] bg-white p-4 shadow-xs"
          >
            <item.icon className="h-5 w-5 text-[#9e3700]" />
            <h2 className="mt-2.5 text-sm font-extrabold text-[#231815]">{item.title}</h2>
            <p className="mt-1 text-xs text-[#68544b]">{item.desc}</p>
          </div>
        ))}
      </div>

      {/* 7 Steps */}
      <ol className="mt-8 space-y-4">
        {STEPS.map((s) => (
          <li
            key={s.num}
            className="flex gap-4 rounded-2xl border border-[#eadfd3] bg-white p-5 shadow-xs"
          >
            <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[#9e3700] text-sm font-extrabold text-white">
              {s.num}
            </span>
            <div>
              <h3 className="text-base font-extrabold text-[#231815]">{s.title}</h3>
              <p className="mt-1 text-sm leading-relaxed text-[#68544b]">{s.desc}</p>
            </div>
          </li>
        ))}
      </ol>

      <div className="mt-8 flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-[#f5d0bf] bg-[#fff8f5] p-6">
        <div className="flex items-start gap-3">
          <ShieldCheck className="mt-0.5 h-6 w-6 shrink-0 text-[#9e3700]" />
          <div>
            <h3 className="text-base font-extrabold text-[#231815]">Siap Memesan Katering?</h3>
            <p className="text-xs text-[#68544b]">
              Cek kuota dapur untuk tanggal acara Anda dan pilih menu sekarang.
            </p>
          </div>
        </div>
        <Link
          href="/"
          className="inline-flex items-center gap-2 rounded-xl bg-[#9e3700] px-5 py-3 text-sm font-bold text-white hover:bg-[#832600]"
        >
          <span>Mulai Pilih Menu</span>
          <ArrowRight className="h-4 w-4" />
        </Link>
      </div>
    </div>
  );
}
