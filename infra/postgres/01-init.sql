-- Databases per service + two ODS sources used for the Connection Registry demo
CREATE DATABASE originasi;
CREATE DATABASE sertifikat_ijk;
CREATE DATABASE klaim;
CREATE DATABASE ods_jpas;
CREATE DATABASE ods_jamsyar;

-- ODS Ex-JPAS (dummy)
\c ods_jpas
CREATE TABLE nasabah_existing (
  nik            varchar(16) PRIMARY KEY,
  nama           varchar(120) NOT NULL,
  produk         varchar(80)  NOT NULL,
  nomor_sertifikat varchar(40),
  outstanding    numeric(19,2) NOT NULL,
  kolektibilitas smallint NOT NULL,
  asal_data      varchar(10) NOT NULL DEFAULT 'EX_JPAS'
);
INSERT INTO nasabah_existing VALUES
 ('3273011505850001','Ahmad Fauzi','Pembiayaan Modal Kerja Syariah','SK/JKT/202301/000077', 85000000, 1, 'EX_JPAS'),
 ('3273019876540004','Dewi Lestari','Pembiayaan Investasi Syariah','SK/BDG/202305/000310', 420000000, 2, 'EX_JPAS'),
 ('3273011212700005','Hendra Gunawan','Kafalah Kontra Bank Garansi','SK/JKT/202402/000045', 150000000, 1, 'EX_JPAS');

-- ODS Ex-Jamsyar (dummy) – same NIK as Ahmad Fauzi so the switch is visible
\c ods_jamsyar
CREATE TABLE nasabah_existing (
  nik            varchar(16) PRIMARY KEY,
  nama           varchar(120) NOT NULL,
  produk         varchar(80)  NOT NULL,
  nomor_sertifikat varchar(40),
  outstanding    numeric(19,2) NOT NULL,
  kolektibilitas smallint NOT NULL,
  asal_data      varchar(10) NOT NULL DEFAULT 'EX_JSR'
);
INSERT INTO nasabah_existing VALUES
 ('3273011505850001','Ahmad Fauzi','Kafalah Pembiayaan Mikro','JSR/KFL/2022/008812', 25000000, 1, 'EX_JSR'),
 ('3273015506910006','Rina Marlina','Kafalah Pembiayaan Konsumtif','JSR/KFL/2023/011204', 60000000, 1, 'EX_JSR'),
 ('3273010303820007','PT Sinar Amanah','Kafalah Surety Bond','JSR/SB/2024/000391', 750000000, 3, 'EX_JSR');
