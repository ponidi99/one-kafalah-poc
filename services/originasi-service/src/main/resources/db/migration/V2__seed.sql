-- Data dummy POC (fiktif)

INSERT INTO mitra (kode, nama, jenis, api_key) VALUES
 ('BSN', 'Bank Syariah Nusantara (dummy)', 'BANK_SYARIAH', 'demo-bsn-key'),
 ('BAS', 'BPRS Amanah Sejahtera (dummy)', 'BPRS', 'demo-bas-key');

INSERT INTO produk (kode, nama, tipe) VALUES
 ('PMK-SY', 'Pembiayaan Modal Kerja Syariah', 'CF'),
 ('KBG-SY', 'Kafalah Kontra Bank Garansi', 'NCF');

INSERT INTO pks (nomor_pks, mitra_id, produk_id, tanggal_awal, tanggal_akhir) VALUES
 ('PKS-001', 1, 1, '2026-01-01', '2027-12-31'),
 ('PKS-002', 2, 2, '2026-01-01', '2027-12-31');

INSERT INTO pks_versi (pks_id, versi, params, berlaku_mulai, status, dibuat_oleh, disetujui_oleh, disetujui_pada, catatan) VALUES
 (1, 1, '{
   "jenisPengajuan": ["CAC","CBC"], "batasPlafonCac": 500000000, "coverage": 0.75,
   "metodeIjk": "OUTSTANDING", "skemaAngsuran": "ANUITAS", "tarifIjkPerTahun": 0.015,
   "minPlafond": 10000000, "maxPlafond": 5000000000, "maxTenorBulan": 60, "uclKuota": 50000000000,
   "biayaMeterai": 10000, "biayaAdministrasi": 50000,
   "minKolektibilitasKlaim": 3, "minHariTunggakanKlaim": 90, "daluwarsaKlaimHari": 180,
   "formatNomorSertifikat": "SK/{CABANG}/{YYYY}{MM}/{SEQ6}", "formatNomorSkKlaim": "SKK/{CABANG}/{YYYY}/{SEQ5}"
 }', '2026-01-01', 'AKTIF', 'seed', 'seed', now(), 'Parameter awal PKS-001'),
 (2, 1, '{
   "jenisPengajuan": ["CBC"], "batasPlafonCac": 0, "coverage": 1.0,
   "metodeIjk": "PLAFOND", "skemaAngsuran": "FLAT", "tarifIjkPerTahun": 0.012,
   "minPlafond": 25000000, "maxPlafond": 10000000000, "maxTenorBulan": 36, "uclKuota": 20000000000,
   "biayaMeterai": 10000, "biayaAdministrasi": 100000,
   "minKolektibilitasKlaim": 3, "minHariTunggakanKlaim": 60, "daluwarsaKlaimHari": 90,
   "formatNomorSertifikat": "SKB/{CABANG}/{YYYY}{MM}/{SEQ6}", "formatNomorSkKlaim": "SKK/{CABANG}/{YYYY}/{SEQ5}"
 }', '2026-01-01', 'AKTIF', 'seed', 'seed', now(), 'Parameter awal PKS-002');

INSERT INTO matriks_kewenangan (proses, versi, level, jabatan, nilai_min, status) VALUES
 ('PENJAMINAN', 1, 1, 'CHECKER_CABANG',   0,          'AKTIF'),
 ('PENJAMINAN', 1, 2, 'KEPALA_CABANG',    0,          'AKTIF'),
 ('PENJAMINAN', 1, 3, 'KEPALA_WILAYAH',   750000000,  'AKTIF'),
 ('PENJAMINAN', 1, 4, 'DIREKSI',          2500000000, 'AKTIF'),
 ('KLAIM',      1, 1, 'PEMRAKARSA_KLAIM', 0,          'AKTIF'),
 ('KLAIM',      1, 2, 'PEMUTUS_CABANG',   0,          'AKTIF'),
 ('KLAIM',      1, 3, 'PEMUTUS_WILAYAH',  250000000,  'AKTIF');

-- URL memakai nama Service OpenShift (sama dengan hostname Docker Compose). Run dari IDE: scripts/ocp/registry-mode.sh local.
INSERT INTO connection_registry (kode, nama, tipe, url, username, secret_ref, timeout_ms, retry, diubah_oleh) VALUES
 ('IFG_ID',     'Layanan IFG ID (pembentukan CIF)', 'REST',        'http://wiremock-ifgid:8080/a',             NULL,         NULL,           3000, 2, 'seed'),
 ('ODS_SOURCE', 'Sumber data existing (ODS)',       'DATABASE',    'jdbc:postgresql://postgres:5432/ods_jpas',  'onekafalah', 'ODS_PASSWORD', 5000, 1, 'seed'),
 ('FAH_TOPIC',  'Topic jurnal ke FAH/ERP',          'KAFKA_TOPIC', 'fah.jurnal.v1',                             NULL,         NULL,           3000, 1, 'seed');

INSERT INTO blacklist_shs (nik, nama, saldo_shs, keterangan) VALUES
 ('3273010101800009', 'Budi Santoso', 45000000, 'Klaim dibayar 2025, subrogasi belum lunas');
