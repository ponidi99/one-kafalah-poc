-- klaim-service (Flowable membuat tabelnya sendiri)

CREATE TABLE sertifikat_ref (               -- cache dari event sertifikat.terbit
  nomor            varchar(40) PRIMARY KEY,
  nik              varchar(16) NOT NULL,
  nama_terjamin    varchar(120) NOT NULL,
  kode_cabang      varchar(10) NOT NULL,
  asal_data        varchar(10) NOT NULL,
  nilai_penjaminan numeric(19,2) NOT NULL,
  coverage         numeric(5,4) NOT NULL,
  tanggal_mulai    date NOT NULL,
  tanggal_akhir    date NOT NULL,
  status_ijk       varchar(15) NOT NULL,
  status           varchar(15) NOT NULL,      -- AKTIF / KLAIM / BATAL
  klaim_params     jsonb NOT NULL,
  diperbarui_pada  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE klaim (
  id                 bigserial PRIMARY KEY,
  nomor              varchar(40) NOT NULL UNIQUE,
  nomor_sertifikat   varchar(40) NOT NULL REFERENCES sertifikat_ref(nomor),
  kolektibilitas     smallint NOT NULL,
  hari_tunggakan     int NOT NULL,
  tanggal_wanprestasi date NOT NULL,
  outstanding_pokok  numeric(19,2) NOT NULL,
  nilai_diajukan     numeric(19,2) NOT NULL,
  nilai_disetujui    numeric(19,2),
  hasil_validasi     jsonb NOT NULL,
  status             varchar(25) NOT NULL,     -- DITOLAK_SISTEM / MENUNGGU_PERSETUJUAN / DISETUJUI / DITOLAK
  nomor_sk           varchar(40),
  sk_pdf_path        varchar(300),
  process_instance_id varchar(64),
  dibuat_oleh        varchar(60) NOT NULL,
  dibuat_pada        timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE persetujuan_klaim (
  id            bigserial PRIMARY KEY,
  klaim_id      bigint NOT NULL REFERENCES klaim(id),
  level         int NOT NULL,
  jabatan       varchar(40) NOT NULL,
  keputusan     varchar(10) NOT NULL,
  catatan       varchar(500),
  diputus_oleh  varchar(60) NOT NULL,
  diputus_pada  timestamptz NOT NULL DEFAULT now()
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

CREATE TABLE nomor_urut (
  prefix   varchar(60) PRIMARY KEY,
  terakhir bigint NOT NULL
);

CREATE TABLE outbox_event (
  id          uuid PRIMARY KEY,
  topic       varchar(80) NOT NULL,
  kunci       varchar(80),
  payload     jsonb NOT NULL,
  status      varchar(10) NOT NULL DEFAULT 'BARU',
  dibuat_pada timestamptz NOT NULL DEFAULT now(),
  terkirim_pada timestamptz
);

CREATE TABLE processed_event (
  event_id    uuid PRIMARY KEY,
  topic       varchar(80) NOT NULL,
  diproses_pada timestamptz NOT NULL DEFAULT now()
);
