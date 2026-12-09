import { CustomerFooter } from "@/components/customer/CustomerFooter";
import { CustomerNavbar } from "@/components/customer/CustomerNavbar";
import { CartProvider } from "@/context/CartContext";

export default function CustomerLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <CartProvider>
      <div className="flex min-h-dvh flex-col">
        <CustomerNavbar />
        <main id="konten" className="flex-1">
          {children}
        </main>
        <div className="pad-for-bar md:pb-0">
          <CustomerFooter />
        </div>
      </div>
    </CartProvider>
  );
}
