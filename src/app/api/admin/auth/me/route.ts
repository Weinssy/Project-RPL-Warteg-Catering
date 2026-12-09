import { NextResponse } from "next/server";
import { getVerifiedAdminSession } from "@/lib/auth";

export const dynamic = "force-dynamic";

export async function GET() {
  const session = await getVerifiedAdminSession();
  if (!session) {
    return NextResponse.json({ ok: false, pesan: "Belum login." }, { status: 401 });
  }
  return NextResponse.json({ ok: true, admin: session.admin });
}
