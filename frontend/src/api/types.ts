// Tipe payload sesuai docs/02-API-EVENTS.md (§1–§5). Field opsional = belum dijamin semua endpoint.

export interface HasilRule {
  kode: string;
  lulus: boolean;
  pesan: string;
}

export interface PksParams {
  jenisPengajuan: ('CAC' | 'CBC')[];
  batasPlafonCac: number;
  coverage: number;
  metodeIjk: 'PLAFOND' | 'OUTSTANDING';
  skemaAngsuran: 'FLAT' | 'EFEKTIF' | 'ANUITAS';
  tarifIjkPerTahun: number;
  minPlafond: number;
  maxPlafond: number;
  maxTenorBulan: number;
  uclKuota: number;
  biayaMeterai: number;
  biayaAdministrasi: number;
  minKolektibilitasKlaim: number;
  minHariTunggakanKlaim: number;
  daluwarsaKlaimHari: number;
  formatNomorSertifikat: string;
  formatNomorSkKlaim: string;
}

/** GET /api/pks (PksService.PksRingkas). */
export interface PksRingkas {
  id: number;
  nomorPks: string;
  kodeMitra: string;
  namaMitra: string;
  kodeProduk: string;
  namaProduk: string;
  tanggalAwal: string;
  tanggalAkhir: string;
  aktif: boolean;
  versiAktif: number | null;
  pksVersiIdAktif: number | null;
  berlakuMulai: string | null;
}

export interface PksVersiView {
  id: number;
  versi: number;
  status: string;
  berlakuMulai: string;
  params: PksParams;
  dibuatOleh?: string | null;
  disetujuiOleh?: string | null;
  disetujuiPada?: string | null;
  catatan?: string | null;
}

/** GET /api/pks/{id}. */
export interface PksDetail {
  pks: PksRingkas;
  riwayatVersi: PksVersiView[];
  draft: DraftView[];
}

/** GET /api/pks/{id}/aktif. */
export interface PksAktif {
  pksId: number;
  nomorPks: string;
  pksVersiId: number;
  versi: number;
  berlakuMulai: string;
  tanggalAwal: string;
  tanggalAkhir: string;
  params: PksParams;
}

export type TipeKonfigurasi = 'PKS' | 'MATRIKS' | 'KONEKSI';
export type StatusDraft = 'DRAFT' | 'MENUNGGU_PERSETUJUAN' | 'DISETUJUI' | 'DITOLAK';

/** Draft konfigurasi generik (docs/02 §1). */
export interface DraftView {
  id: number;
  tipe: TipeKonfigurasi;
  referensi: string;
  status: StatusDraft;
  payload: Record<string, unknown>;
  sebelum: Record<string, unknown> | null;
  hasilUji: TestKoneksi | null;
  dibuatOleh: string;
  dibuatPada: string;
  diputusOleh: string | null;
  diputusPada: string | null;
  catatan: string | null;
}

/** GET /api/matriks?proses= (MatriksService.BarisView). */
export interface MatriksBaris {
  id: number;
  proses: 'PENJAMINAN' | 'KLAIM';
  versi: number;
  level: number;
  jabatan: string;
  nilaiMin: number;
  status: string;
}

export interface LevelKewenangan {
  level: number;
  jabatan: string;
  nilaiMin: number;
}

export interface TestKoneksi {
  sukses: boolean;
  latencyMs: number;
  pesan: string;
  diujiPada: string;
}

export interface Koneksi {
  id: number;
  kode: string;
  nama: string;
  tipe: 'REST' | 'DATABASE' | 'KAFKA_TOPIC';
  url: string;
  username?: string | null;
  secretRef?: string | null;
  timeoutMs: number;
  retry: number;
  status: string;
  versi: number;
  draftId?: number;
  testTerakhir?: TestKoneksi | null;
}

export type AsalData = 'BARU' | 'EX_JPAS' | 'EX_JSR';

export interface PermohonanRequest {
  pksId: number;
  nik: string;
  namaTerjamin: string;
  plafond: number;
  tenorBulan: number;
  marginPerTahun?: number;
  tanggalAkad: string;
  asalData: AsalData;
  kodeCabang: string;
}

/** POST /api/permohonan/preview: hasil /api/ijk/hitung + keputusan jenis (R06) dari params PKS aktif. */
export interface PermohonanPreview extends IjkHitungResponse {
  jenis: 'CAC' | 'CBC' | null;
  pksVersi: number;
}

export interface RiwayatPersetujuan {
  level: number;
  jabatan: string;
  keputusan: 'SETUJU' | 'TOLAK';
  catatan?: string | null;
  diputusOleh: string;
  diputusPada: string;
}

export interface Permohonan {
  id: number;
  nomor: string;
  status: string;
  jenis: 'CAC' | 'CBC' | null;
  cif?: string | null;
  cifSumber?: string | null;
  pksId?: number;
  nomorPks?: string;
  pksVersi: number;
  kanal?: string;
  kodeCabang?: string;
  asalData?: AsalData;
  nik?: string;
  namaTerjamin?: string;
  plafond?: number;
  tenorBulan?: number;
  marginPerTahun?: number | null;
  tanggalAkad?: string;
  nilaiPenjaminan: number;
  ijk: number;
  biayaMeterai?: number;
  biayaAdministrasi?: number;
  serviceCharge: number;
  hasilRules: HasilRule[];
  dibuatOleh?: string;
  dibuatPada?: string;
  /** Hanya di detail: keputusan persetujuan berjenjang (tabel persetujuan). */
  riwayatPersetujuan?: RiwayatPersetujuan[];
  /** Hanya di detail CBC: level yang dibutuhkan saat proses dimulai (matriks aktif). */
  levelDibutuhkan?: LevelKewenangan[];
}

export interface TugasPenjaminan {
  taskId: string;
  permohonanId: number;
  nomorPermohonan: string;
  level: number;
  jabatan: string;
  nilaiPenjaminan: number;
  dibuatPada: string;
}

export interface KeputusanTugas {
  keputusan: 'SETUJU' | 'TOLAK';
  catatan?: string;
}

export interface OdsNasabah {
  sumber: string;
  data: {
    nik: string;
    nama: string;
    produk: string;
    nomorSertifikat: string;
    outstanding: number;
    kolektibilitas: number;
    asalData: string;
  }[];
}

export interface AuditTrail {
  id: number;
  entitas: string;
  entitasId: string;
  aksi: string;
  user: string;
  waktu: string;
  sebelum?: unknown;
  sesudah?: unknown;
}

export interface IntegrationLog {
  id: number;
  kode: string;
  endpoint: string;
  status: string;
  httpStatus?: number;
  latencyMs: number;
  waktu: string;
  correlationId?: string;
}

export interface IjkHitungResponse {
  nilaiPenjaminan: number;
  ijk: number;
  biayaMeterai: number;
  biayaAdministrasi: number;
  serviceCharge: number;
  jadwal?: { bulan: number; outstandingAwal: number; ijkBulan: number }[];
}

export interface TagihanIjk {
  id: number;
  permohonanId: number;
  nomorPermohonan: string;
  namaTerjamin: string;
  totalTagihan: number;
  status: string;
}

export interface Sertifikat {
  nomor: string;
  permohonanId: number;
  nik: string;
  nama: string;
  nilaiPenjaminan: number;
  tanggalMulai: string;
  tanggalAkhir: string;
  status: string;
  statusIjk: string;
}

export interface OutboxEvent {
  eventId: string;
  eventType: string;
  topic: string;
  occurredAt: string;
  source: string;
  correlationId?: string;
  data: Record<string, unknown>;
}

export interface Klaim {
  id: number;
  nomor: string;
  nomorSertifikat: string;
  status: string;
  nilaiDiajukan?: number;
  nilaiDisetujui: number | null;
  nomorSk: string | null;
  checklist: HasilRule[];
}
