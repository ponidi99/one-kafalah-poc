// Data mock in-memory dari seed docs/01 (§5.1, §6.2, §6.3, §7) dan contoh docs/02. Hanya untuk dev (MSW).
import type {
  AuditTrail,
  IntegrationLog,
  Klaim,
  Koneksi,
  MatriksBaris,
  OutboxEvent,
  Permohonan,
  Pks,
  Sertifikat,
  TagihanIjk,
  TugasPenjaminan,
} from '../api/types';

const now = () => new Date().toISOString();

export const PARAMS_PKS_001 = {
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

const PARAMS_PKS_002 = {
  ...PARAMS_PKS_001,
  jenisPengajuan: ['CBC'],
  batasPlafonCac: 0,
  coverage: 1,
  metodeIjk: 'PLAFOND',
  skemaAngsuran: 'FLAT',
};

export const db = {
  pks: [
    {
      id: 1,
      kode: 'PKS-001',
      nama: 'PKS Pembiayaan Modal Kerja Syariah',
      mitra: 'Bank Syariah Nusantara (BSN)',
      produk: 'PMK-SY',
      versiAktif: { id: 1, versi: 1, status: 'AKTIF', berlakuMulai: '2024-01-01', params: PARAMS_PKS_001 },
      versi: [{ id: 1, versi: 1, status: 'AKTIF', berlakuMulai: '2024-01-01', params: PARAMS_PKS_001 }],
    },
    {
      id: 2,
      kode: 'PKS-002',
      nama: 'PKS Kafalah Kontra Bank Garansi',
      mitra: 'BPRS Amanah Sejahtera (BAS)',
      produk: 'KBG-SY',
      versiAktif: { id: 2, versi: 1, status: 'AKTIF', berlakuMulai: '2024-01-01', params: PARAMS_PKS_002 },
      versi: [{ id: 2, versi: 1, status: 'AKTIF', berlakuMulai: '2024-01-01', params: PARAMS_PKS_002 }],
    },
  ] as Pks[],

  matriks: [
    { proses: 'PENJAMINAN', level: 1, jabatan: 'CHECKER_CABANG', nilaiMin: 0 },
    { proses: 'PENJAMINAN', level: 2, jabatan: 'KEPALA_CABANG', nilaiMin: 0 },
    { proses: 'PENJAMINAN', level: 3, jabatan: 'KEPALA_WILAYAH', nilaiMin: 750000000 },
    { proses: 'PENJAMINAN', level: 4, jabatan: 'DIREKSI', nilaiMin: 2500000000 },
    { proses: 'KLAIM', level: 1, jabatan: 'PEMRAKARSA_KLAIM', nilaiMin: 0 },
    { proses: 'KLAIM', level: 2, jabatan: 'PEMUTUS_CABANG', nilaiMin: 0 },
    { proses: 'KLAIM', level: 3, jabatan: 'PEMUTUS_WILAYAH', nilaiMin: 250000000 },
  ] as MatriksBaris[],

  koneksi: [
    {
      id: 1, kode: 'IFG_ID', nama: 'IFG ID (resolve CIF)', tipe: 'REST', url: 'http://wiremock-ifgid:8080/a',
      username: null, secretRef: null, timeoutMs: 3000, retry: 2, status: 'AKTIF', versi: 1,
    },
    {
      id: 2, kode: 'ODS_SOURCE', nama: 'ODS data existing', tipe: 'DATABASE',
      url: 'jdbc:postgresql://postgres:5432/ods_jpas', username: 'ods', secretRef: 'ODS_PASSWORD',
      timeoutMs: 3000, retry: 0, status: 'AKTIF', versi: 1,
    },
    {
      id: 3, kode: 'FAH_TOPIC', nama: 'Topic jurnal FAH', tipe: 'KAFKA_TOPIC', url: 'fah.jurnal.v1',
      username: null, secretRef: null, timeoutMs: 3000, retry: 0, status: 'AKTIF', versi: 1,
    },
  ] as Koneksi[],

  permohonan: [] as Permohonan[],
  tugas: [] as TugasPenjaminan[],

  audit: [
    {
      id: 1, entitas: 'PKS', entitasId: '1', aksi: 'SEED', user: 'system', waktu: '2026-12-01T08:00:00+07:00',
      sebelum: null, sesudah: { versi: 1 },
    },
  ] as AuditTrail[],

  integrationLog: [] as IntegrationLog[],

  tagihan: [] as TagihanIjk[],

  sertifikat: [
    {
      nomor: 'SK/JKT/202411/000101', permohonanId: 0, nik: '3273011505850001', nama: 'Ahmad Fauzi',
      nilaiPenjaminan: 225000000, tanggalMulai: '2024-11-15', tanggalAkhir: '2026-11-15', status: 'AKTIF', statusIjk: 'LUNAS',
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

  seq: { permohonan: 0, tagihan: 0, audit: 1, log: 0, klaim: 0, sertifikat: 0, draft: 100 },
};

export function addAudit(entitas: string, entitasId: string | number, aksi: string, user: string, sebelum: unknown, sesudah: unknown) {
  db.audit.unshift({ id: ++db.seq.audit, entitas, entitasId: String(entitasId), aksi, user, waktu: now(), sebelum, sesudah });
}

export function addOutbox(target: OutboxEvent[], eventType: string, topic: string, source: string, data: Record<string, unknown>) {
  target.unshift({ eventId: crypto.randomUUID?.() ?? String(Date.now()), eventType, topic, occurredAt: now(), source, data });
}

/** Perhitungan IJK sesuai docs/01 §5.2 (pembulatan rupiah hanya di hasil akhir). */
export function hitungIjk(plafond: number, tenor: number, margin: number, p: Record<string, unknown>) {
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
