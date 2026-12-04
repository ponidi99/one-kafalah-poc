// Data mock in-memory dari seed docs/01 (§5.1, §6.2, §6.3, §7) dan contoh docs/02. Hanya untuk dev (MSW).
import type {
  AuditTrail,
  DraftView,
  IntegrationLog,
  Klaim,
  Koneksi,
  MatriksBaris,
  OutboxEvent,
  Permohonan,
  PksParams,
  PksRingkas,
  PksVersiView,
  Sertifikat,
  TagihanIjk,
  TugasPenjaminan,
} from '../api/types';

const now = () => new Date().toISOString();

export const PARAMS_PKS_001: PksParams = {
  jenisPengajuan: ['CAC', 'CBC'],
  batasPlafonCac: 500000000,
  coverage: 0.75,
  metodeIjk: 'OUTSTANDING',
  skemaAngsuran: 'ANUITAS',
  tarifIjkPerTahun: 0.015,
  minPlafond: 10000000,
  maxPlafond: 5000000000,
  maxTenorBulan: 60,
  uclKuota: 50000000000,
  biayaMeterai: 10000,
  biayaAdministrasi: 50000,
  minKolektibilitasKlaim: 3,
  minHariTunggakanKlaim: 90,
  daluwarsaKlaimHari: 180,
  formatNomorSertifikat: 'SK/{CABANG}/{YYYY}{MM}/{SEQ6}',
  formatNomorSkKlaim: 'SKK/{CABANG}/{YYYY}/{SEQ5}',
};

// Sama dengan V2__seed.sql originasi-service.
const PARAMS_PKS_002: PksParams = {
  ...PARAMS_PKS_001,
  jenisPengajuan: ['CBC'],
  batasPlafonCac: 0,
  coverage: 1,
  metodeIjk: 'PLAFOND',
  skemaAngsuran: 'FLAT',
  tarifIjkPerTahun: 0.012,
  minPlafond: 25000000,
  maxPlafond: 10000000000,
  maxTenorBulan: 36,
  uclKuota: 20000000000,
  biayaAdministrasi: 100000,
  minHariTunggakanKlaim: 60,
  daluwarsaKlaimHari: 90,
  formatNomorSertifikat: 'SKB/{CABANG}/{YYYY}{MM}/{SEQ6}',
};

export const PARAM_KEYS = Object.keys(PARAMS_PKS_001);

const versiSeed = (id: number, params: PksParams, catatan: string): PksVersiView => ({
  id, versi: 1, status: 'AKTIF', berlakuMulai: '2026-01-01', params, dibuatOleh: 'seed', disetujuiOleh: 'seed',
  disetujuiPada: '2026-01-01T00:00:00+07:00', catatan,
});

export interface MockPks extends PksRingkas {
  versi: PksVersiView[];
}

export const db = {
  pks: [
    {
      id: 1, nomorPks: 'PKS-001', kodeMitra: 'BSN', namaMitra: 'Bank Syariah Nusantara (dummy)', kodeProduk: 'PMK-SY',
      namaProduk: 'Pembiayaan Modal Kerja Syariah', tanggalAwal: '2026-01-01', tanggalAkhir: '2027-12-31', aktif: true,
      versiAktif: 1, pksVersiIdAktif: 1, berlakuMulai: '2026-01-01',
      versi: [versiSeed(1, PARAMS_PKS_001, 'Parameter awal PKS-001')],
    },
    {
      id: 2, nomorPks: 'PKS-002', kodeMitra: 'BAS', namaMitra: 'BPRS Amanah Sejahtera (dummy)', kodeProduk: 'KBG-SY',
      namaProduk: 'Kafalah Kontra Bank Garansi', tanggalAwal: '2026-01-01', tanggalAkhir: '2027-12-31', aktif: true,
      versiAktif: 1, pksVersiIdAktif: 2, berlakuMulai: '2026-01-01',
      versi: [versiSeed(2, PARAMS_PKS_002, 'Parameter awal PKS-002')],
    },
  ] as MockPks[],

  drafts: [] as DraftView[],

  matriks: [
    { id: 1, versi: 1, status: 'AKTIF', proses: 'PENJAMINAN', level: 1, jabatan: 'CHECKER_CABANG', nilaiMin: 0 },
    { id: 2, versi: 1, status: 'AKTIF', proses: 'PENJAMINAN', level: 2, jabatan: 'KEPALA_CABANG', nilaiMin: 0 },
    { id: 3, versi: 1, status: 'AKTIF', proses: 'PENJAMINAN', level: 3, jabatan: 'KEPALA_WILAYAH', nilaiMin: 750000000 },
    { id: 4, versi: 1, status: 'AKTIF', proses: 'PENJAMINAN', level: 4, jabatan: 'DIREKSI', nilaiMin: 2500000000 },
    { id: 5, versi: 1, status: 'AKTIF', proses: 'KLAIM', level: 1, jabatan: 'PEMRAKARSA_KLAIM', nilaiMin: 0 },
    { id: 6, versi: 1, status: 'AKTIF', proses: 'KLAIM', level: 2, jabatan: 'PEMUTUS_CABANG', nilaiMin: 0 },
    { id: 7, versi: 1, status: 'AKTIF', proses: 'KLAIM', level: 3, jabatan: 'PEMUTUS_WILAYAH', nilaiMin: 250000000 },
  ] as MatriksBaris[],

  koneksi: [
    {
      kode: 'IFG_ID', nama: 'IFG ID (resolve CIF)', tipe: 'REST', url: 'http://wiremock-ifgid:8080/a',
      username: null, secretRef: null, timeoutMs: 3000, retry: 2, status: 'AKTIF', versi: 1, diubahOleh: 'seed', diubahPada: '2026-12-01T08:00:00+07:00',
    },
    {
      kode: 'ODS_SOURCE', nama: 'ODS data existing', tipe: 'DATABASE',
      url: 'jdbc:postgresql://postgres:5432/ods_jpas', username: 'ods', secretRef: 'ODS_PASSWORD',
      timeoutMs: 3000, retry: 0, status: 'AKTIF', versi: 1, diubahOleh: 'seed', diubahPada: '2026-12-01T08:00:00+07:00',
    },
    {
      kode: 'FAH_TOPIC', nama: 'Topic jurnal FAH', tipe: 'KAFKA_TOPIC', url: 'fah.jurnal.v1',
      username: null, secretRef: null, timeoutMs: 3000, retry: 0, status: 'AKTIF', versi: 1, diubahOleh: 'seed', diubahPada: '2026-12-01T08:00:00+07:00',
    },
  ] as Koneksi[],

  permohonan: [] as Permohonan[],
  tugas: [] as TugasPenjaminan[],

  audit: [
    {
      id: 1, entitas: 'PKS', entitasId: '1', aksi: 'SEED', user: 'seed', waktu: '2026-12-01T08:00:00+07:00',
      sebelum: null, sesudah: { versi: 1 },
    },
  ] as AuditTrail[],

  integrationLog: [] as IntegrationLog[],

  tagihan: [] as TagihanIjk[],

  sertifikat: [
    {
      id: 1, nomor: 'SK/JKT/202411/000101', permohonanId: null, nomorPermohonan: null, pksId: 1, pksVersi: 1,
      nomorPks: 'PKS-001', namaMitra: 'Bank Syariah Nusantara (dummy)', kodeCabang: 'JKT', asalData: 'EX_JPAS',
      nik: '3273011505850001', nama: 'Ahmad Fauzi', cif: null, plafond: 300000000, coverage: 0.75, nilaiPenjaminan: 225000000,
      tenorBulan: 36, tanggalMulai: '2024-11-15', tanggalAkhir: '2027-11-15', ijk: null, status: 'AKTIF', statusIjk: 'LUNAS',
      klaimParams: { minKolektibilitasKlaim: 3, minHariTunggakanKlaim: 90, daluwarsaKlaimHari: 180, formatNomorSkKlaim: 'SKK/{CABANG}/{YYYY}/{SEQ5}' },
      diterbitkanPada: '2024-11-15T10:00:00+07:00',
    },
  ] as Sertifikat[],

  outboxSertifikat: [] as OutboxEvent[],
  outboxKlaim: [] as OutboxEvent[],
  klaim: [] as Klaim[],

  ods: {
    ods_jpas: [
      { nik: '3273011505850001', nama: 'Ahmad Fauzi', produk: 'PMK-SY', nomorSertifikat: 'SK/JKT/202411/000101', outstanding: 240000000, kolektibilitas: 1, asalData: 'EX_JPAS' },
      { nik: '3273012003900002', nama: 'Siti Rahmawati', produk: 'PMK-SY', nomorSertifikat: 'JPAS/2023/00077', outstanding: 410000000, kolektibilitas: 1, asalData: 'EX_JPAS' },
      { nik: '3273010607880003', nama: 'CV Berkah Konstruksi', produk: 'KBG-SY', nomorSertifikat: 'JPAS/2022/00311', outstanding: 150000000, kolektibilitas: 2, asalData: 'EX_JPAS' },
    ],
    ods_jamsyar: [
      { nik: '3273011505850001', nama: 'Ahmad Fauzi', produk: 'KUR-SY', nomorSertifikat: 'JSR/2024/10023', outstanding: 75000000, kolektibilitas: 1, asalData: 'EX_JSR' },
      { nik: '3273019908920004', nama: 'Dewi Lestari', produk: 'PMK-SY', nomorSertifikat: 'JSR/2023/08811', outstanding: 120000000, kolektibilitas: 3, asalData: 'EX_JSR' },
      { nik: '3273015502870005', nama: 'Rudi Hartono', produk: 'KBG-SY', nomorSertifikat: 'JSR/2022/05520', outstanding: 300000000, kolektibilitas: 1, asalData: 'EX_JSR' },
    ],
  } as Record<string, { nik: string; nama: string; produk: string; nomorSertifikat: string; outstanding: number; kolektibilitas: number; asalData: string }[]>,

  seq: { permohonan: 0, tagihan: 0, audit: 1, log: 0, klaim: 0, sertifikat: 0, sertifikatId: 1, draft: 100, persetujuan: 0, task: 0 },
};

/** Params versi aktif PKS (mock). */
export function paramsAktif(pksId: number): PksParams | undefined {
  const p = db.pks.find((x) => x.id === pksId);
  return p?.versi.find((v) => v.status === 'AKTIF')?.params;
}

export function addAudit(entitas: string, entitasId: string | number, aksi: string, user: string, sebelum: unknown, sesudah: unknown) {
  db.audit.unshift({ id: ++db.seq.audit, entitas, entitasId: String(entitasId), aksi, user, waktu: now(), sebelum, sesudah });
}

export function addOutbox(target: OutboxEvent[], eventType: string, topic: string, source: string, data: Record<string, unknown>) {
  target.unshift({ eventId: crypto.randomUUID?.() ?? String(Date.now()), eventType, topic, occurredAt: now(), source, data });
}

/** Perhitungan IJK sesuai docs/01 §5.2 (pembulatan rupiah hanya di hasil akhir). */
export function hitungIjk(plafond: number, tenor: number, margin: number, p: Partial<PksParams>) {
  const coverage = Number(p.coverage ?? 1);
  const tarif = Number(p.tarifIjkPerTahun ?? 0);
  const meterai = Number(p.biayaMeterai ?? 0);
  const admin = Number(p.biayaAdministrasi ?? 0);
  const jadwal: { bulan: number; outstandingAwal: number; ijkBulan: number }[] = [];
  let ijk = 0;
  if (p.metodeIjk === 'PLAFOND') {
    ijk = (plafond * tarif * tenor) / 12;
  } else {
    let os = plafond;
    const r = margin / 12;
    const angsuran = r > 0 ? (plafond * r) / (1 - Math.pow(1 + r, -tenor)) : plafond / tenor;
    for (let m = 1; m <= tenor; m++) {
      const awal = p.skemaAngsuran === 'ANUITAS' ? os : plafond * (1 - (m - 1) / tenor);
      const ijkBulan = (awal * tarif) / 12;
      jadwal.push({ bulan: m, outstandingAwal: Math.round(awal), ijkBulan: Math.round(ijkBulan) });
      ijk += ijkBulan;
      os = os - (angsuran - os * r);
    }
  }
  const ijkBulat = Math.round(ijk);
  return {
    nilaiPenjaminan: Math.round(plafond * coverage),
    ijk: ijkBulat,
    biayaMeterai: meterai,
    biayaAdministrasi: admin,
    serviceCharge: ijkBulat + meterai + admin,
    jadwal,
  };
}
