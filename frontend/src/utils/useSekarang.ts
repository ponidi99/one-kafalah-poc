import { useEffect, useState } from 'react';

/** Waktu sekarang yang diperbarui tiap `ms` (untuk aturan berbasis umur, mis. uji koneksi ≤ 10 menit). */
export function useSekarang(ms = 15_000): number {
  const [t, setT] = useState(() => Date.now());
  useEffect(() => {
    const id = setInterval(() => setT(Date.now()), ms);
    return () => clearInterval(id);
  }, [ms]);
  return t;
}
