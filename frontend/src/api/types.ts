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

export type TipeKoneksi = 'REST' | 'DATABASE' | 'KAFKA_TOPIC';

/** GET /api/koneksi (KoneksiService.KoneksiView): koneksi aktif + draft terbuka. */
export interface Koneksi {
  kode: string;
  nama: string;
  tipe: TipeKoneksi;
  url: string;
  username?: string | null;
  secretRef?: string | null;
  timeoutMs: number;
  retry: number;
  status: string;
  versi: number;
  diubahOleh?: string | null;
  diubahPada?: string | null;
  /** Draft terbuka terbaru (DRAFT / MENUNGGU_PERSETUJUAN) atau null. */
  draftId?: number | null;
  draftStatus?: StatusDraft | null;
  testTerakhir?: TestKoneksi | null;
  draft?: DraftView[];
}

/** POST /api/koneksi/{kode}/draft – field kosong diambil dari koneksi aktif. */
export interface DraftKoneksiRequest {
  url?: string;
  username?: string;
  secretRef?: string;
  timeoutMs?: number;
  retry?: number;
  catatan?: string;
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

/** GET /api/audit (AuditQueryService.AuditView); total di header X-Total-Count. */
export interface AuditTrail {
  id: number;
  entitas: string;
  entitasId: string;
  aksi: string;
  user: string;
  sebelum?: unknown;
  sesudah?: unknown;
  correlationId?: string | null;
  waktu: string;
}

/** GET /api/integration-log (IntegrationLogService.LogView); total di header X-Total-Count. */
export interface IntegrationLog {
  id: number;
  kodeKoneksi: string;
  endpoint: string;
  metode: string;
  requestBody?: unknown;
  responseBody?: unknown;
  httpStatus?: number | null;
  sukses: boolean;
  latencyMs: number;
  correlationId?: string | null;
  waktu: string;
}

export interface IjkHitungResponse {
  nilaiPenjaminan: number;
  ijk: number;
  biayaMeterai: number;
  biayaAdministrasi: number;
  serviceCharge: number;
  jadwal?: { bulan: number; outstandingAwal: number; ijkBulan: number }[];
}

/** GET /api/tagihan-ijk (sertifikat-ijk TagihanView). */
export interface TagihanIjk {
  id: number;
  permohonanId: number;
  nomorPermohonan: string;
  nik?: string;
  namaTerjamin: string;
  jumlahIjk?: number;
  biayaMeterai?: number;
  biayaAdministrasi?: number;
  totalTagihan: number;
  status: 'BELUM_BAYAR' | 'LUNAS' | string;
  referensiBayar?: string | null;
  dibayarPada?: string | null;
  dibuatPada?: string;
}

/** POST /api/tagihan-ijk/{id}/bayar (TagihanService.HasilBayar). */
export interface HasilBayar {
  tagihanId: number;
  status: string;
  referensiBayar?: string;
  nomorSertifikat: string;
}

export interface KlaimParams {
  minKolektibilitasKlaim?: number;
  minHariTunggakanKlaim?: number;
  daluwarsaKlaimHari?: number;
  formatNomorSkKlaim?: string;
}

/** GET /api/sertifikat, /api/sertifikat/{id}, /api/sertifikat/detail?nomor= (SertifikatView). */
export interface Sertifikat {
  id: number;
  nomor: string;
  permohonanId: number | null;
  nomorPermohonan?: string | null;
  pksId?: number | null;
  pksVersi?: number | null;
  nomorPks?: string | null;
  namaMitra?: string | null;
  kodeCabang?: string | null;
  asalData?: string | null;
  nik: string;
  /** Nama terjamin. */
  nama: string;
  cif?: string | null;
  plafond?: number | null;
  coverage?: number | null;
  nilaiPenjaminan: number;
  tenorBulan?: number | null;
  tanggalMulai: string;
  tanggalAkhir: string;
  ijk?: number | null;
  statusIjk: string;
  status: string;
  klaimParams?: KlaimParams | null;
  diterbitkanPada?: string | null;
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
