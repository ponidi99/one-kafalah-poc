-- sertifikat-ijk-service

CREATE TABLE tagihan_ijk (
  id               bigserial PRIMARY KEY,
  permohonan_id    bigint NOT NULL UNIQUE,
  nomor_permohonan varchar(40) NOT NULL,
  nik              varchar(16) NOT NULL,
  nama_terjamin    varchar(120) NOT NULL,
  jumlah_ijk       numeric(19,2) NOT NULL,
  biaya_meterai    numeric(19,2) NOT NULL,
  biaya_administrasi numeric(19,2) NOT NULL,
  total_tagihan    numeric(19,2) NOT NULL,
  status           varchar(15) NOT NULL,        -- BELUM_BAYAR / LUNAS
  referensi_bayar  varchar(60),
  dibayar_pada     timestamptz,
  data_permohonan  jsonb NOT NULL,              -- payload event penjaminan.disetujui (snapshot)
  dibuat_pada      timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE sertifikat (
  id               bigserial PRIMARY KEY,
  nomor            varchar(40) NOT NULL UNIQUE,
  permohonan_id    bigint NOT NULL,
  nomor_permohonan varchar(40) NOT NULL,
  pks_id           bigint NOT NULL,
  pks_versi        int NOT NULL,
  kode_cabang      varchar(10) NOT NULL,
  asal_data        varchar(10) NOT NULL,
  nik              varchar(16) NOT NULL,
  nama_terjamin    varchar(120) NOT NULL,
  cif              varchar(40),
  plafond          numeric(19,2) NOT NULL,
  coverage         numeric(5,4) NOT NULL,
  nilai_penjaminan numeric(19,2) NOT NULL,
  tenor_bulan      int NOT NULL,
  tanggal_mulai    date NOT NULL,
  tanggal_akhir    date NOT NULL,
  ijk              numeric(19,2) NOT NULL,
  status_ijk       varchar(15) NOT NULL,        -- LUNAS
  status           varchar(15) NOT NULL,        -- AKTIF / KLAIM / BATAL
  klaim_params     jsonb NOT NULL,
  pdf_path         varchar(300),
  diterbitkan_pada timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_sertifikat_nik ON sertifikat(nik);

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

CREATE TABLE processed_event (            -- idempotensi consumer
  event_id    uuid PRIMARY KEY,
  topic       varchar(80) NOT NULL,
  diproses_pada timestamptz NOT NULL DEFAULT now()
);
