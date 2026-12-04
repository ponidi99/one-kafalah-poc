// Konfigurasi (originasi-service, docs/02 §1): PKS berversi, matriks kewenangan, Connection Registry, draft maker-checker.
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { originasi } from './client';
import type {
  DraftKoneksiRequest, DraftView, Koneksi, LevelKewenangan, MatriksBaris, OdsNasabah, PksDetail, PksParams, StatusDraft,
  TestKoneksi, TipeKonfigurasi,
} from './types';

export const ROLE_MAKER_KONFIG = 'ADMIN_KONFIGURASI';
export const ROLE_APPROVER_KONFIG = 'APPROVER_KONFIGURASI';

/** Hasil uji koneksi berlaku 10 menit untuk approve (originasi A5). */
export const UMUR_UJI_MS = 10 * 60_000;
export const ujiMasihBerlaku = (t?: TestKoneksi | null, sekarang = Date.now()) =>
  !!t?.sukses && sekarang - Date.parse(t.diujiPada) <= UMUR_UJI_MS;

export const usePksDetail = (id: number) =>
  useQuery({
    queryKey: ['pks', id, 'detail'],
    queryFn: () => originasi.get<PksDetail>(`/pks/${id}`),
    enabled: Number.isFinite(id),
    refetchInterval: 5000,
  });

export const useMatriks = (proses: 'PENJAMINAN' | 'KLAIM') =>
  useQuery({
    queryKey: ['matriks', proses],
    queryFn: () => originasi.get<MatriksBaris[]>('/matriks', { proses }),
    refetchInterval: 5000,
  });

export const useKoneksiList = () =>
  useQuery({ queryKey: ['koneksi'], queryFn: () => originasi.get<Koneksi[]>('/koneksi'), refetchInterval: 5000 });

export const useDrafts = (filter: { status?: StatusDraft; tipe?: TipeKonfigurasi } = {}, aktif = true) =>
  useQuery({
    queryKey: ['draft', filter.status ?? '', filter.tipe ?? ''],
    queryFn: () => originasi.get<DraftView[]>('/konfigurasi/draft', { status: filter.status, tipe: filter.tipe }),
    enabled: aktif,
    refetchInterval: 5000,
  });

export const useOds = (nik?: string) =>
  useQuery({
    queryKey: ['ods', nik ?? ''],
    queryFn: () => originasi.get<OdsNasabah>('/ods/nasabah', nik ? { nik } : undefined),
    retry: false,
  });

/** Invalidate semua data konfigurasi setelah perubahan draft (versi aktif bisa berubah). */
function useSegarkan() {
  const qc = useQueryClient();
  return () => {
    for (const k of ['draft', 'pks', 'matriks', 'koneksi', 'ods', 'audit', 'integration-log', 'permohonan-preview'])
      void qc.invalidateQueries({ queryKey: [k] });
  };
}

export const useBuatDraftPks = () => {
  const segarkan = useSegarkan();
  return useMutation({
    mutationFn: ({ pksId, ...body }: { pksId: number; params: Partial<PksParams>; berlakuMulai: string; catatan?: string }) =>
      originasi.post<DraftView>(`/pks/${pksId}/draft`, body),
    onSuccess: segarkan,
  });
};

export const useBuatDraftMatriks = () => {
  const segarkan = useSegarkan();
  return useMutation({
    mutationFn: (body: { proses: string; baris: LevelKewenangan[]; catatan?: string }) => originasi.post<DraftView>('/matriks/draft', body),
    onSuccess: segarkan,
  });
};

export const useBuatDraftKoneksi = () => {
  const segarkan = useSegarkan();
  return useMutation({
    mutationFn: ({ kode, ...body }: DraftKoneksiRequest & { kode: string }) => originasi.post<DraftView>(`/koneksi/${kode}/draft`, body),
    onSuccess: segarkan,
  });
};

export const useUjiKoneksi = () => {
  const segarkan = useSegarkan();
  return useMutation({
    mutationFn: (draftId: number) => originasi.post<TestKoneksi>(`/koneksi/draft/${draftId}/test`),
    onSettled: segarkan,
  });
};

export type AksiDraft = 'submit' | 'approve' | 'reject';

export const useAksiDraft = () => {
  const segarkan = useSegarkan();
  return useMutation({
    mutationFn: ({ id, aksi, catatan }: { id: number; aksi: AksiDraft; catatan?: string }) =>
      originasi.post<DraftView>(`/konfigurasi/draft/${id}/${aksi}`, aksi === 'reject' ? { catatan } : undefined),
    onSettled: segarkan,
  });
};
