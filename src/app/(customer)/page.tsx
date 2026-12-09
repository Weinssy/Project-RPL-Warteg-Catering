import { HomeCatalogClient } from "@/components/customer/HomeCatalogClient";
import { getMinPickupDateISO } from "@/lib/business-rules";
import { fetchCatalogAndQuota } from "@/lib/queries";
import { createSupabaseServerClient } from "@/lib/supabase/server";

export const dynamic = "force-dynamic";

export default async function HomePage() {
  const defaultTanggal = getMinPickupDateISO();
  let initialData = {
    tanggal: defaultTanggal,
    quota: { tanggal: defaultTanggal, kapasitas: 120, terpakai: 0, sisa: 120, persen: 0 },
    menus: [] as Awaited<ReturnType<typeof fetchCatalogAndQuota>>["menus"],
  };

  try {
    const supabase = createSupabaseServerClient();
    initialData = await fetchCatalogAndQuota(supabase, defaultTanggal, false);
  } catch {
    // Jika env belum siap saat build awal, HomeCatalogClient tetap merender rapi
  }

  return (
    <HomeCatalogClient
      initialTanggal={initialData.tanggal}
      initialQuota={initialData.quota}
      initialMenus={initialData.menus}
    />
  );
}
