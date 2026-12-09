import type { Metadata, Viewport } from "next";
import { Plus_Jakarta_Sans } from "next/font/google";
import "./globals.css";

/* Plus Jakarta Sans: huruf humanis yang hangat dan terbaca di layar kecil, dipilih pemilik pada mockup awal. */
const plusJakartaSans = Plus_Jakarta_Sans({
  subsets: ["latin"],
  weight: ["400", "500", "600", "700", "800"],
  variable: "--font-plus-jakarta-sans",
  display: "swap",
});

export const metadata: Metadata = {
  title: {
    default: "Warteg Pak Sanam: Pesan Katering Nasi Box Harian",
    template: "%s | Warteg Pak Sanam",
  },
  description:
    "Pesan katering nasi box Warteg Pak Sanam, Cilandak Barat, Jakarta Selatan. Minimal 10 box, maksimal 120 box per hari, diambil sendiri di warteg.",
};

export const viewport: Viewport = {
  width: "device-width",
  initialScale: 1,
  themeColor: "#faf7f2",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="id" className={plusJakartaSans.variable}>
      <body className="min-h-dvh font-sans">{children}</body>
    </html>
  );
}
