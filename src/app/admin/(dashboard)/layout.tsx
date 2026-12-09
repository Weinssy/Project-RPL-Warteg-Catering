import { redirect } from "next/navigation";
import { AdminShell } from "@/components/admin/AdminShell";
import { getVerifiedAdminSession } from "@/lib/auth";

export const dynamic = "force-dynamic";

export default async function AdminDashboardLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  const session = await getVerifiedAdminSession();
  if (!session) {
    redirect("/admin/login");
  }

  return <AdminShell admin={session.admin}>{children}</AdminShell>;
}
