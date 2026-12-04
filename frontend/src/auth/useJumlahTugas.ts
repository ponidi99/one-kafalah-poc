import { useQueries } from '@tanstack/react-query';
import { http } from '../api/client';
import { DUMMY_USERS, type DummyUser } from './users';

const BERTUGAS = DUMMY_USERS.filter((u) => u.sumberTugas);

/**
 * Jumlah tugas menunggu per pengguna dummy (GET /api/originasi/tugas?role= dan /api/klaim/tugas?role=), dengan header
 * X-User/X-Roles milik pengguna itu. Error / endpoint belum ada = undefined, badge disembunyikan.
 * Key diawali 'tugas' agar ikut di-refresh saat tugas diputus (invalidateQueries(['tugas'])).
 */
export function useJumlahTugas(aktif = true): Record<string, number | undefined> {
  const hasil = useQueries({
    queries: BERTUGAS.map((u: DummyUser) => ({
      queryKey: ['tugas', 'jumlah', u.sumberTugas, u.role],
      queryFn: () =>
        http
          .get<unknown>(`/${u.sumberTugas}/tugas`, {
            params: { role: u.role },
            headers: { 'X-User': u.user, 'X-Roles': u.role },
            timeout: 8000,
          })
          .then((r) => (Array.isArray(r.data) ? r.data.length : null)),
      enabled: aktif,
      retry: false,
      staleTime: 5000,
      refetchInterval: 5000, // docs/07 §5: badge refetch tiap 5 s
    })),
  });
  const out: Record<string, number | undefined> = {};
  BERTUGAS.forEach((u, i) => {
    const d = hasil[i];
    out[u.user] = !d.isError && typeof d.data === 'number' ? d.data : undefined;
  });
  return out;
}
