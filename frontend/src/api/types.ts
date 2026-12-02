// Tipe payload sesuai docs/02-API-EVENTS.md (§1–§5). Field opsional = belum dijamin semua endpoint.

export interface HasilRule {
  kode: string;
  lulus: boolean;
  pesan: string;
}

export interface PksVersi {
  id: number;
  versi: number;
  status: string;
  berlakuMulai: string;
  params: Record<string, unknown>;
  catatan?: string;
}

export interface Pks {
  id: number;
  kode: string;
  nama?: string;
  mitra?: string;
  produk?: string;
  versiAktif?: PksVersi;
  versi?: PksVersi[];
}

export interface MatriksBaris {
  proses: 'PENJAMINAN' | 'KLAIM';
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

export interface PermohonanRequest {
  pksId: number;
  nik: string;
  namaTerjamin: string;
  plafond: number;
  tenorBulan: number;
  marginPerTahun?: number;
  tanggalAkad: string;
  asalData: 'BARU' | 'EX_JPAS' | 'EX_JSR';
  kodeCabang: string;
}

export interface Permohonan {
  id: number;
  nomor: string;
  status: string;
  jenis: 'CAC' | 'CBC' | null;
  cif?: string;
  cifSumber?: string;
  nik?: string;
  namaTerjamin?: string;
  plafond?: number;
  nilaiPenjaminan: number;
  ijk: number;
  serviceCharge: number;
  hasilRules: HasilRule[];
  pksVersi: number;
  dibuatPada?: string;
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
