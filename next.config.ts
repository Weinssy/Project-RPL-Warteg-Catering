import path from "path";
import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  outputFileTracingRoot: path.join(__dirname),
  images: {
    remotePatterns: [
      {
        protocol: "https",
        hostname: "**.supabase.co",
        pathname: "/storage/v1/**",
      },
    ],
  },
  async headers() {
    return [
      {
        source: "/(.*)",
        headers: [
          { key: "X-Content-Type-Options", value: "nosniff" },
          { key: "X-Frame-Options", value: "DENY" },
          { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" },
          {
            key: "Permissions-Policy",
            value: "camera=(), microphone=(), geolocation=()",
          },
        ],
      },
    ];
  },
  async redirects() {
    return [
      { source: "/github-pages", destination: "/", permanent: true },
      { source: "/github-pages/index.html", destination: "/", permanent: true },
      { source: "/index.html", destination: "/", permanent: true },
      { source: "/github-pages/checkout.html", destination: "/checkout", permanent: true },
      { source: "/checkout.html", destination: "/checkout", permanent: true },
      { source: "/github-pages/pembayaran.html", destination: "/pembayaran", permanent: true },
      { source: "/pembayaran.html", destination: "/pembayaran", permanent: true },
      { source: "/github-pages/cek_status.html", destination: "/cek-status", permanent: true },
      { source: "/cek_status.html", destination: "/cek-status", permanent: true },
      { source: "/github-pages/invoice.html", destination: "/invoice", permanent: true },
      { source: "/invoice.html", destination: "/invoice", permanent: true },
      { source: "/github-pages/cara-pemesanan.html", destination: "/cara-pemesanan", permanent: true },
      { source: "/cara-pemesanan.html", destination: "/cara-pemesanan", permanent: true },
      { source: "/github-pages/admin/login.html", destination: "/admin/login", permanent: true },
      { source: "/github-pages/admin/index.html", destination: "/admin", permanent: true },
      { source: "/github-pages/admin/verifikasi.html", destination: "/admin/verifikasi", permanent: true },
      { source: "/github-pages/admin/pemesan.html", destination: "/admin/pemesan", permanent: true },
      { source: "/github-pages/admin/rekap.html", destination: "/admin/rekap", permanent: true },
      { source: "/github-pages/admin/menu_harian.html", destination: "/admin/menu-harian", permanent: true },
      { source: "/github-pages/admin/tambah_menu.html", destination: "/admin/tambah-menu", permanent: true },
      { source: "/github-pages/admin/qris.html", destination: "/admin/qris", permanent: true },
      { source: "/github-pages/admin/admin.html", destination: "/admin/akun", permanent: true },
      { source: "/github-pages/admin/profil.html", destination: "/admin/profil", permanent: true },
    ];
  },
};

export default nextConfig;
