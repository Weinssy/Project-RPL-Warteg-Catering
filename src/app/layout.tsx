import type { Metadata } from "next";
import { Plus_Jakarta_Sans } from "next/font/google";
import "./globals.css";

const plusJakartaSans = Plus_Jakarta_Sans({
  subsets: ["latin"],
  weight: ["400", "500", "600", "700", "800"],
  variable: "--font-plus-jakarta-sans",
  display: "swap",
});

export const metadata: Metadata = {
  title: {
    default: "Warteg Pak Sanam — Pre-Order Katering Nasi Box Harian",
    template: "%s | Warteg Pak Sanam",
  },
  description:
    "Pesan katering nasi box rumahan Warteg Pak Sanam, Cilandak Barat Jakarta Selatan. Kapasitas 120 box/hari, minimal 10 box, diskon 5% untuk pesanan 80 box ke atas, ambil mandiri (self-pickup).",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="id" className={plusJakartaSans.variable}>
      <body className="min-h-screen bg-[#faf7f2] text-[#231815] font-sans antialiased">
        {children}
      </body>
    </html>
  );
}
