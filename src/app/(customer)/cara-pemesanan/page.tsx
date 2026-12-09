import Link from "next/link";
import { WARTEG_CONFIG } from "@/lib/config";

export const metadata = {
  title: "Cara Pemesanan dan Ketentuan",
};

const STEPS = [
  {
    num: "1",
    title: "Pilih tanggal pengambilan dan cek kuota",
    desc: `Tentukan tanggal pengambilan (minimal H-1 hingga maksimal H+${WARTEG_CONFIG.MAKS_HARI_KE}) di halaman katalog. Sisa kuota dari kapasitas dapur ${WARTEG_CONFIG.KAPASITAS_HARIAN} box per hari tampil langsung.`,
  },
  {
    num: "2",
    title: "Pilih menu katering minimal 10 box",
    desc: `Tambahkan paket nasi box, lauk, sayur, atau minuman ke keranjang belanja. Minimal pemesanan dalam satu transaksi adalah ${WARTEG_CONFIG.MINIMAL_BOX} box.`,
  },
  {
    num: "3",
    title: "Isi formulir checkout tanpa membuat akun",
    desc: "Masukkan nama lengkap (tanpa angka), nomor WhatsApp aktif, tanggal dan jam pengambilan (09.00 s.d. 19.00 WIB), serta catatan tambahan bila perlu.",
  },
  {
    num: "4",
    title: "Potongan diskon 5% otomatis mulai 80 box",
    desc: `Pesanan ${WARTEG_CONFIG.MIN_BOX_DISKON} box atau lebih dalam satu transaksi otomatis memperoleh potongan ${WARTEG_CONFIG.PERSEN_DISKON}% dari subtotal.`,
  },
  {
    num: "5",
    title: "Bayar lewat QRIS statis dan unggah bukti",
    desc: `Scan QRIS resmi ${WARTEG_CONFIG.NAMA_WARTEG}, masukkan nominal sesuai total tagihan bersih, lalu unggah tangkapan layar bukti transfer di halaman pembayaran.`,
  },
  {
    num: "6",
    title: "Verifikasi admin dan pantau status",
    desc: "Admin memeriksa bukti pembayaran Anda. Gunakan menu Cek Status cukup dengan nomor WhatsApp untuk melihat status bayar dan progres dapur.",
  },
  {
    num: "7",
    title: "Ambil mandiri di warteg bersama nota fisik",
    desc: `Ambil pesanan di ${WARTEG_CONFIG.ALAMAT} sesuai jadwal dengan menunjukkan kode pesanan. Nota fisik asli diserahkan langsung saat pengambilan.`,
  },
];

export default function CaraPemesananPage() {
  return (
    <div className="wrap max-w-3xl py-6 sm:py-10">
      <h1 className="h-page text-ink">Cara Pemesanan Katering</h1>
      <p className="mt-1 text-sm text-ink-soft">
        Alur pemesanan nasi box {WARTEG_CONFIG.NAMA_WARTEG} dari pilih menu hingga ambil mandiri.
      </p>

      {/* Ringkasan aturan dalam daftar definisi (bukan 4 kartu identik) */}
      <dl className="card card-pad mt-5 grid gap-4 sm:grid-cols-2">
        <div>
          <dt className="text-xs font-bold text-ink-soft">Jumlah pesanan</dt>
          <dd className="mt-0.5 text-sm font-extrabold text-ink">
            Minimal {WARTEG_CONFIG.MINIMAL_BOX} box, kapasitas dapur {WARTEG_CONFIG.KAPASITAS_HARIAN}{" "}
            box/hari
          </dd>
        </div>
        <div>
          <dt className="text-xs font-bold text-ink-soft">Waktu pesan dan ambil</dt>
          <dd className="mt-0.5 text-sm font-extrabold text-ink">
            Minimal H-1, ambil pukul {WARTEG_CONFIG.JAM_BUKA} s.d. {WARTEG_CONFIG.JAM_TUTUP} WIB
          </dd>
        </div>
        <div>
          <dt className="text-xs font-bold text-ink-soft">Potongan rombongan</dt>
          <dd className="mt-0.5 text-sm font-extrabold text-ok">
            Diskon {WARTEG_CONFIG.PERSEN_DISKON}% otomatis mulai {WARTEG_CONFIG.MIN_BOX_DISKON} box
          </dd>
        </div>
        <div>
          <dt className="text-xs font-bold text-ink-soft">Pengambilan</dt>
          <dd className="mt-0.5 text-sm font-extrabold text-ink">
            Ambil mandiri di {WARTEG_CONFIG.ALAMAT}
          </dd>
        </div>
      </dl>

      <ol className="mt-6 divide-y divide-rule rounded-card border border-rule bg-paper">
        {STEPS.map((s) => (
          <li key={s.num} className="flex gap-4 p-4 sm:p-5">
            <span className="num flex h-8 w-8 shrink-0 items-center justify-center rounded-ctl bg-sand text-sm font-extrabold text-ink">
              {s.num}
            </span>
            <div>
              <h2 className="text-base font-extrabold text-ink">{s.title}</h2>
              <p className="mt-1 text-sm text-ink-soft">{s.desc}</p>
            </div>
          </li>
        ))}
      </ol>

      <div className="mt-6 flex flex-col gap-2.5 sm:flex-row">
        <Link href="/" className="btn btn-primary w-full sm:w-auto">
          Pilih Menu Sekarang
        </Link>
        <Link href="/cek-status" className="btn btn-secondary w-full sm:w-auto">
          Cek Status Pesanan
        </Link>
      </div>
    </div>
  );
}
