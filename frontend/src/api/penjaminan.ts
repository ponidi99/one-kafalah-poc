// Query dan mutation penjaminan (originasi-service, docs/02 §1).
import { useMutation, useQuery, useQueryClient, keepPreviousData } from '@tanstack/react-query';
import { originasi } from './client';
import type {
  KeputusanTugas, Permohonan, PermohonanPreview, PermohonanRequest, PksAktif, PksRingkas, TugasPenjaminan,
} from './types';

/** Role yang memutus persetujuan berjenjang penjaminan (matriks PENJAMINAN). */
export const ROLE_APPROVER_PENJAMINAN = ['CHECKER_CABANG', 'KEPALA_CABANG', 'KEPALA_WILAYAH', 'DIREKSI'];

export const usePksList = () =>
  useQuery({ queryKey: ['pks'], queryFn: () => originasi.get<PksRingkas[]>('/pks'), staleTime: 30_000 });

export const usePksAktif = (pksId?: number) =>
  useQuery({
    queryKey: ['pks', pksId, 'aktif'],
    queryFn: () => originasi.get<PksAktif>(`/pks/${pksId}/aktif`),
    enabled: !!pksId,
    staleTime: 10_000,
  });

/** Preview IJK; `req` null = input belum lengkap (query tidak jalan). Hasil lama dipertahankan saat menghitung ulang. */
export const usePreview = (req: PermohonanRequest | null) =>
  useQuery({
    queryKey: ['permohonan-preview', req],
    queryFn: () => originasi.post<PermohonanPreview>('/permohonan/preview', req),
    enabled: !!req,
    placeholderData: keepPreviousData,
    retry: false,
    staleTime: 0,
  });

export const usePermohonanList = (status?: string) =>
  useQuery({
    queryKey: ['permohonan', 'list', status ?? ''],
    queryFn: () => originasi.get<Permohonan[]>('/permohonan', status ? { status } : undefined),
    refetchInterval: 5000,
  });

export const usePermohonan = (id: number) =>
  useQuery({
    queryKey: ['permohonan', 'detail', id],
    queryFn: () => originasi.get<Permohonan>(`/permohonan/${id}`),
    enabled: Number.isFinite(id),
    // Selama menunggu persetujuan, status bisa berubah oleh user lain.
    refetchInterval: (q) => (q.state.data?.status === 'MENUNGGU_PERSETUJUAN' ? 5000 : false),
  });

export const useSubmitPermohonan = () => {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (req: PermohonanRequest) => originasi.post<Permohonan>('/permohonan', req),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['permohonan'] }),
  });
};

export const useTugas = (role?: string) =>
  useQuery({
    queryKey: ['tugas', role],
    queryFn: () => originasi.get<TugasPenjaminan[]>('/tugas', { role }),
    enabled: !!role,
    refetchInterval: 5000,
  });

export const useSelesaikanTugas = () => {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ taskId, ...body }: KeputusanTugas & { taskId: string }) =>
      originasi.post<{ taskId: string; permohonanId: number; status: string }>(`/tugas/${encodeURIComponent(taskId)}/selesai`, body),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['tugas'] });
      void qc.invalidateQueries({ queryKey: ['permohonan'] });
    },
  });
};
