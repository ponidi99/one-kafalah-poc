// klaim-service (docs/02 §3): sertifikat-ref, validasi K01–K06, klaim, inbox tugas pemrakarsa–pemutus, SK Klaim PDF.
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { klaim } from './client';
import type { Klaim, KlaimRequest, KeputusanTugas, SelesaiKlaim, SertifikatRef, TugasKlaim, ValidasiKlaim } from './types';

/** Role yang memutus klaim berjenjang (matriks KLAIM). */
export const ROLE_APPROVER_KLAIM = ['PEMRAKARSA_KLAIM', 'PEMUTUS_CABANG', 'PEMUTUS_WILAYAH'];

export const useSertifikatRef = () =>
  useQuery({ queryKey: ['sertifikat-ref'], queryFn: () => klaim.get<SertifikatRef[]>('/sertifikat-ref'), staleTime: 5000 });

export const useValidasiKlaim = () =>
  useMutation({ mutationFn: (req: KlaimRequest) => klaim.post<ValidasiKlaim>('/klaim/validasi', req) });

export const useAjukanKlaim = () => {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (req: KlaimRequest) => klaim.post<Klaim>('/klaim', req),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['klaim'] });
      void qc.invalidateQueries({ queryKey: ['tugas'] });
      void qc.invalidateQueries({ queryKey: ['sertifikat-ref'] });
    },
  });
};

export const useKlaimList = () =>
  useQuery({ queryKey: ['klaim', 'list'], queryFn: () => klaim.get<Klaim[]>('/klaim'), refetchInterval: 5000 });

export const useKlaim = (id: number) =>
  useQuery({
    queryKey: ['klaim', 'detail', id],
    queryFn: () => klaim.get<Klaim>(`/klaim/${id}`),
    enabled: Number.isFinite(id),
    refetchInterval: (q) => (q.state.data?.status === 'MENUNGGU_PERSETUJUAN' ? 5000 : false),
  });

export const useTugasKlaim = (role?: string) =>
  useQuery({
    queryKey: ['tugas', 'klaim', role],
    queryFn: () => klaim.get<TugasKlaim[]>('/tugas', { role }),
    enabled: !!role,
    refetchInterval: 5000,
  });

export const useSelesaikanTugasKlaim = () => {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ taskId, ...body }: KeputusanTugas & { taskId: string }) =>
      klaim.post<SelesaiKlaim>(`/tugas/${encodeURIComponent(taskId)}/selesai`, body),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['tugas'] });
      void qc.invalidateQueries({ queryKey: ['klaim'] });
      void qc.invalidateQueries({ queryKey: ['outbox'] });
    },
  });
};

export const pdfSkKlaim = (id: number) => klaim.blob(`/klaim/${id}/sk-pdf`);
