-- originasi-service: konfigurasi, permohonan, audit (Flowable membuat tabelnya sendiri)

CREATE TABLE mitra (
  id          bigserial PRIMARY KEY,
  kode        varchar(20)  NOT NULL UNIQUE,
  nama        varchar(120) NOT NULL,
  jenis       varchar(30)  NOT NULL,            -- BANK_SYARIAH, BPRS, LKS_NON_BANK
  api_key     varchar(80),                      -- POC H2H key
  aktif       boolean NOT NULL DEFAULT true
);

CREATE TABLE produk (
  id          bigserial PRIMARY KEY,
  kode        varchar(20)  NOT NULL UNIQUE,
  nama        varchar(120) NOT NULL,
  tipe        varchar(10)  NOT NULL,            -- CF (cash financing) / NCF (non cash financing)
  akad        varchar(40)  NOT NULL DEFAULT 'KAFALAH_BIL_UJRAH',
  aktif       boolean NOT NULL DEFAULT true
);

CREATE TABLE pks (
  id               bigserial PRIMARY KEY,
  nomor_pks        varchar(40) NOT NULL UNIQUE,
  mitra_id         bigint NOT NULL REFERENCES mitra(id),
  produk_id        bigint NOT NULL REFERENCES produk(id),
  tanggal_awal     date NOT NULL,
  tanggal_akhir    date NOT NULL,
  aktif            boolean NOT NULL DEFAULT true
);

-- versi parameter PKS yang sudah disetujui (AKTIF hanya satu per PKS)
CREATE TABLE pks_versi (
  id               bigserial PRIMARY KEY,
  pks_id           bigint NOT NULL REFERENCES pks(id),
  versi            int NOT NULL,
  params           jsonb NOT NULL,
  berlaku_mulai    date NOT NULL,
  status           varchar(15) NOT NULL,        -- AKTIF / NONAKTIF
  dibuat_oleh      varchar(60) NOT NULL,
  disetujui_oleh   varchar(60),
  disetujui_pada   timestamptz,
  catatan          varchar(500),
  UNIQUE (pks_id, versi)
);
CREATE UNIQUE INDEX ux_pks_versi_aktif ON pks_versi(pks_id) WHERE status = 'AKTIF';

CREATE TABLE matriks_kewenangan (
  id          bigserial PRIMARY KEY,
  proses      varchar(15) NOT NULL,              -- PENJAMINAN / KLAIM
  versi       int NOT NULL,
  level       int NOT NULL,
  jabatan     varchar(40) NOT NULL,
  nilai_min   numeric(19,2) NOT NULL DEFAULT 0,
  status      varchar(15) NOT NULL               -- AKTIF / NONAKTIF
);

CREATE TABLE connection_registry (
  kode          varchar(30) PRIMARY KEY,         -- IFG_ID / ODS_SOURCE / FAH_TOPIC
  nama          varchar(120) NOT NULL,
  tipe          varchar(15)  NOT NULL,           -- REST / DATABASE / KAFKA_TOPIC
  url           varchar(300) NOT NULL,
  username      varchar(80),
  secret_ref    varchar(80),                     -- nama env var, bukan password
  timeout_ms    int NOT NULL DEFAULT 3000,
  retry         int NOT NULL DEFAULT 1,
  versi         int NOT NULL DEFAULT 1,
  diubah_oleh   varchar(60),
  diubah_pada   timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE connection_registry_riwayat (
  id          bigserial PRIMARY KEY,
  kode        varchar(30) NOT NULL,
  versi       int NOT NULL,
  snapshot    jsonb NOT NULL,
  dicatat_pada timestamptz NOT NULL DEFAULT now()
);

-- draft generik untuk maker-checker konfigurasi
CREATE TABLE konfigurasi_draft (
  id            bigserial PRIMARY KEY,
  tipe          varchar(15) NOT NULL,            -- PKS / MATRIKS / KONEKSI
  referensi     varchar(40) NOT NULL,            -- pks id, proses, atau kode koneksi
  payload       jsonb NOT NULL,
  sebelum       jsonb,                           -- snapshot konfigurasi aktif saat draft dibuat (untuk diff)
  status        varchar(25) NOT NULL,            -- DRAFT / MENUNGGU_PERSETUJUAN / DISETUJUI / DITOLAK
  hasil_uji     jsonb,                           -- khusus KONEKSI: {sukses, latencyMs, pesan, diujiPada}
  dibuat_oleh   varchar(60) NOT NULL,
  dibuat_pada   timestamptz NOT NULL DEFAULT now(),
  diputus_oleh  varchar(60),
  diputus_pada  timestamptz,
  catatan       varchar(500)
);

CREATE TABLE blacklist_shs (
  nik         varchar(16) PRIMARY KEY,
  nama        varchar(120) NOT NULL,
  saldo_shs   numeric(19,2) NOT NULL,
  keterangan  varchar(200)
);

CREATE TABLE permohonan (
  id               bigserial PRIMARY KEY,
  nomor            varchar(40) NOT NULL UNIQUE,
  pks_id           bigint NOT NULL REFERENCES pks(id),
  pks_versi_id     bigint NOT NULL REFERENCES pks_versi(id),
  kanal            varchar(10) NOT NULL,         -- WEB / H2H
  jenis            varchar(5),                   -- CAC / CBC
  kode_cabang      varchar(10) NOT NULL,
  asal_data        varchar(10) NOT NULL,         -- BARU / EX_JPAS / EX_JSR
  nik              varchar(16) NOT NULL,
  nama_terjamin    varchar(120) NOT NULL,
  cif              varchar(40),
  cif_sumber       varchar(20),
  plafond          numeric(19,2) NOT NULL,
  tenor_bulan      int NOT NULL,
  margin_per_tahun numeric(9,6),
  tanggal_akad     date NOT NULL,
  nilai_penjaminan numeric(19,2),
  ijk              numeric(19,2),
  biaya_meterai    numeric(19,2),
  biaya_administrasi numeric(19,2),
  service_charge   numeric(19,2),
  hasil_rules      jsonb,
  status           varchar(25) NOT NULL,         -- DITOLAK_SISTEM / MENUNGGU_PERSETUJUAN / DISETUJUI / DITOLAK
  process_instance_id varchar(64),
  dibuat_oleh      varchar(60) NOT NULL,
  dibuat_pada      timestamptz NOT NULL DEFAULT now(),
  diperbarui_pada  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_permohonan_status ON permohonan(status);

CREATE TABLE persetujuan (
  id             bigserial PRIMARY KEY,
  permohonan_id  bigint NOT NULL REFERENCES permohonan(id),
  level          int NOT NULL,
  jabatan        varchar(40) NOT NULL,
  keputusan      varchar(10) NOT NULL,           -- SETUJU / TOLAK
  catatan        varchar(500),
  diputus_oleh   varchar(60) NOT NULL,
  diputus_pada   timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE audit_trail (
  id          bigserial PRIMARY KEY,
  entitas     varchar(40) NOT NULL,
  entitas_id  varchar(60) NOT NULL,
  aksi        varchar(40) NOT NULL,
  sebelum     jsonb,
  sesudah     jsonb,
  pengguna    varchar(60) NOT NULL,
  correlation_id varchar(64),
  waktu       timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_audit_entitas ON audit_trail(entitas, entitas_id);

CREATE TABLE integration_log (
  id            bigserial PRIMARY KEY,
  kode_koneksi  varchar(30) NOT NULL,
  endpoint      varchar(300) NOT NULL,
  metode        varchar(10),
  request_body  jsonb,
  response_body jsonb,
  http_status   int,
  sukses        boolean NOT NULL,
  latency_ms    int,
  correlation_id varchar(64),
  waktu         timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE outbox_event (
  id          uuid PRIMARY KEY,
  topic       varchar(80) NOT NULL,
  kunci       varchar(80),
  payload     jsonb NOT NULL,
  status      varchar(10) NOT NULL DEFAULT 'BARU',  -- BARU / TERKIRIM / GAGAL
  dibuat_pada timestamptz NOT NULL DEFAULT now(),
  terkirim_pada timestamptz
);

CREATE TABLE nomor_urut (
  prefix   varchar(60) PRIMARY KEY,
  terakhir bigint NOT NULL
);
