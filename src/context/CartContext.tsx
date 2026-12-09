"use client";

import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import {
  calculateOrderPricing,
  getMaxPickupDateISO,
  getMinPickupDateISO,
  type PricingSummary,
} from "@/lib/business-rules";
import { WARTEG_CONFIG } from "@/lib/config";

export interface CartItem {
  menu_id: number;
  nama: string;
  harga: number;
  kategori: string;
  unit: "box" | "porsi";
  foto_url: string;
  jumlah: number;
}

interface StoredCartState {
  tanggalAmbil: string;
  jamAmbil: string;
  items: CartItem[];
}

interface CartContextValue {
  items: CartItem[];
  tanggalAmbil: string;
  jamAmbil: string;
  pricing: PricingSummary;
  hydrated: boolean;
  setTanggalAmbil: (tanggal: string) => void;
  setJamAmbil: (jam: string) => void;
  setItemQuantity: (item: Omit<CartItem, "jumlah">, jumlah: number) => void;
  incrementItem: (item: Omit<CartItem, "jumlah">, step?: number) => void;
  decrementItem: (menuId: number, step?: number) => void;
  removeItem: (menuId: number) => void;
  syncCatalogPrices: (
    menus: Array<{ id: number; nama: string; harga: number; foto_url: string; tersedia_hari_ini: boolean; sisa_stok_hari_ini: number }>
  ) => void;
  clearCart: () => void;
}

const STORAGE_KEY = "warteg_pak_sanam_cart_v2";
const CartContext = createContext<CartContextValue | null>(null);

export function CartProvider({ children }: { children: React.ReactNode }) {
  const [items, setItems] = useState<CartItem[]>([]);
  const [tanggalAmbil, setTanggalState] = useState<string>(() => getMinPickupDateISO());
  const [jamAmbil, setJamState] = useState<string>("11:00");
  const [hydrated, setHydrated] = useState(false);

  useEffect(() => {
    try {
      const raw = window.localStorage.getItem(STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw) as Partial<StoredCartState>;
        const minDate = getMinPickupDateISO();
        const maxDate = getMaxPickupDateISO();
        if (
          typeof parsed.tanggalAmbil === "string" &&
          /^\d{4}-\d{2}-\d{2}$/.test(parsed.tanggalAmbil) &&
          parsed.tanggalAmbil >= minDate &&
          parsed.tanggalAmbil <= maxDate
        ) {
          setTanggalState(parsed.tanggalAmbil);
        }
        if (typeof parsed.jamAmbil === "string" && /^\d{2}:\d{2}$/.test(parsed.jamAmbil)) {
          setJamState(parsed.jamAmbil);
        }
        if (Array.isArray(parsed.items)) {
          setItems(
            parsed.items.filter(
              (it) =>
                it &&
                typeof it.menu_id === "number" &&
                typeof it.jumlah === "number" &&
                it.jumlah > 0
            )
          );
        }
      }
    } catch {
      // Abaikan jika localStorage korup
    } finally {
      setHydrated(true);
    }
  }, []);

  useEffect(() => {
    if (!hydrated) return;
    try {
      const payload: StoredCartState = { tanggalAmbil, jamAmbil, items };
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(payload));
    } catch {
      // Abaikan jika storage penuh
    }
  }, [tanggalAmbil, jamAmbil, items, hydrated]);

  const setTanggalAmbil = useCallback((tanggal: string) => {
    if (/^\d{4}-\d{2}-\d{2}$/.test(tanggal)) {
      setTanggalState(tanggal);
    }
  }, []);

  const setJamAmbil = useCallback((jam: string) => {
    setJamState(jam.slice(0, 5));
  }, []);

  const setItemQuantity = useCallback((item: Omit<CartItem, "jumlah">, jumlah: number) => {
    const cleanQty = Math.max(0, Math.min(WARTEG_CONFIG.KAPASITAS_HARIAN, Math.floor(jumlah)));
    setItems((prev) => {
      if (cleanQty <= 0) {
        return prev.filter((x) => x.menu_id !== item.menu_id);
      }
      const idx = prev.findIndex((x) => x.menu_id === item.menu_id);
      if (idx >= 0) {
        const next = [...prev];
        next[idx] = { ...item, jumlah: cleanQty };
        return next;
      }
      return [...prev, { ...item, jumlah: cleanQty }];
    });
  }, []);

  const incrementItem = useCallback((item: Omit<CartItem, "jumlah">, step = 1) => {
    setItems((prev) => {
      const idx = prev.findIndex((x) => x.menu_id === item.menu_id);
      if (idx >= 0) {
        const next = [...prev];
        const nextQty = Math.min(WARTEG_CONFIG.KAPASITAS_HARIAN, next[idx].jumlah + step);
        next[idx] = { ...item, jumlah: nextQty };
        return next;
      }
      return [...prev, { ...item, jumlah: Math.min(WARTEG_CONFIG.KAPASITAS_HARIAN, step) }];
    });
  }, []);

  const decrementItem = useCallback((menuId: number, step = 1) => {
    setItems((prev) => {
      const idx = prev.findIndex((x) => x.menu_id === menuId);
      if (idx < 0) return prev;
      const nextQty = prev[idx].jumlah - step;
      if (nextQty <= 0) {
        return prev.filter((x) => x.menu_id !== menuId);
      }
      const next = [...prev];
      next[idx] = { ...next[idx], jumlah: nextQty };
      return next;
    });
  }, []);

  const removeItem = useCallback((menuId: number) => {
    setItems((prev) => prev.filter((x) => x.menu_id !== menuId));
  }, []);

  const syncCatalogPrices = useCallback(
    (
      menus: Array<{
        id: number;
        nama: string;
        harga: number;
        foto_url: string;
        tersedia_hari_ini: boolean;
        sisa_stok_hari_ini: number;
      }>
    ) => {
      const menuMap = new Map(menus.map((m) => [m.id, m]));
      setItems((prev) =>
        prev
          .map((it) => {
            const latest = menuMap.get(it.menu_id);
            if (!latest || !latest.tersedia_hari_ini || latest.sisa_stok_hari_ini <= 0) {
              return null;
            }
            return {
              ...it,
              nama: latest.nama,
              harga: latest.harga,
              foto_url: latest.foto_url,
              jumlah: Math.min(it.jumlah, latest.sisa_stok_hari_ini),
            };
          })
          .filter((x): x is CartItem => x !== null && x.jumlah > 0)
      );
    },
    []
  );

  const clearCart = useCallback(() => {
    setItems([]);
  }, []);

  const pricing = useMemo(() => calculateOrderPricing(items), [items]);

  const value = useMemo<CartContextValue>(
    () => ({
      items,
      tanggalAmbil,
      jamAmbil,
      pricing,
      hydrated,
      setTanggalAmbil,
      setJamAmbil,
      setItemQuantity,
      incrementItem,
      decrementItem,
      removeItem,
      syncCatalogPrices,
      clearCart,
    }),
    [
      items,
      tanggalAmbil,
      jamAmbil,
      pricing,
      hydrated,
      setTanggalAmbil,
      setJamAmbil,
      setItemQuantity,
      incrementItem,
      decrementItem,
      removeItem,
      syncCatalogPrices,
      clearCart,
    ]
  );

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}

export function useCart(): CartContextValue {
  const ctx = useContext(CartContext);
  if (!ctx) {
    throw new Error("useCart harus digunakan di dalam CartProvider");
  }
  return ctx;
}
