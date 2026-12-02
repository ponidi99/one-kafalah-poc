import { useEffect, useState } from 'react';

/** Nilai yang baru berubah setelah `ms` tanpa perubahan (dibandingkan lewat JSON agar objek baru tidak memicu ulang). */
export function useDebounced<T>(value: T, ms: number): T {
  const [v, setV] = useState(value);
  const key = JSON.stringify(value);
  useEffect(() => {
    const t = setTimeout(() => setV(value), ms);
    return () => clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key, ms]);
  return v;
}
