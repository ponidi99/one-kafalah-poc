// Query dan mutation sertifikat-ijk-service (docs/02 §2): tagihan IJK, bayar (simulasi IFG Pay), sertifikat + PDF.
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { sertifikat } from './client';
import type { HasilBayar, Sertifikat, TagihanIjk } from './types';

export const useTagihanList = (status?: string) =>
  useQuery({
    queryKey: ['tagihan-ijk', status ?? ''],
    queryFn: () => sertifikat.get<TagihanIjk[]>('/tagihan-ijk', status ? { status } : undefined),
    // Tagihan dibuat async dari event penjaminan.disetujui.
    refetchInterval: 5000,
  });

export const useBayarTagihan = () => {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => sertifikat.post<HasilBayar>(`/tagihan-ijk/${id}/bayar`),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['tagihan-ijk'] });
      void qc.invalidateQueries({ queryKey: ['sertifikat'] });
      void qc.invalidateQueries({ queryKey: ['outbox'] });
    },
  });
};

export const useSertifikatList = (nik?: string) =>
  useQuery({
    queryKey: ['sertifikat', 'list', nik ?? ''],
    queryFn: () => sertifikat.get<Sertifikat[]>('/sertifikat', nik ? { nik } : undefined),
    refetchInterval: 5000,
  });

export const useSertifikat = (id: number) =>
  useQuery({
    queryKey: ['sertifikat', 'detail', id],
    queryFn: () => sertifikat.get<Sertifikat>(`/sertifikat/${id}`),
    enabled: Number.isFinite(id),
  });

/** Nomor sertifikat berisi "/" → selalu lewat query ?nomor= (docs/02 §2), tidak pernah sebagai segmen path. */
export const cariSertifikatNomor = (nomor: string) => sertifikat.get<Sertifikat>('/sertifikat/detail', { nomor });

export const pdfSertifikat = (id: number) => sertifikat.blob(`/sertifikat/${id}/pdf`);

/** Jumlah tagihan BELUM_BAYAR untuk badge menu (error = tanpa badge). */
export function useTagihanBelumBayar(aktif: boolean): number | undefined {
  const q = useQuery({
    queryKey: ['tagihan-ijk', 'BELUM_BAYAR'],
    queryFn: () => sertifikat.get<TagihanIjk[]>('/tagihan-ijk', { status: 'BELUM_BAYAR' }),
    enabled: aktif,
    refetchInterval: 5000,
    retry: false,
  });
  return Array.isArray(q.data) ? q.data.length : undefined;
}
