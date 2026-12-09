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
      <div className="flex min-h-screen flex-col">
        <CustomerNavbar />
        <main className="flex-1">{children}</main>
        <CustomerFooter />
      </div>
    </CartProvider>
  );
}
