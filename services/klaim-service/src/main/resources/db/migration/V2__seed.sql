-- Cache sertifikat migrasi (sama dengan seed sertifikat-ijk-service) agar UC2 bisa didemokan tanpa menunggu UC1
INSERT INTO sertifikat_ref (nomor, nik, nama_terjamin, kode_cabang, asal_data, nilai_penjaminan, coverage,
  tanggal_mulai, tanggal_akhir, status_ijk, status, klaim_params)
VALUES ('SK/JKT/202411/000101', '3273010808790008', 'Rahmat Hidayat', 'JKT', 'EX_JPAS', 300000000, 0.75,
  '2024-11-15', '2027-11-15', 'LUNAS', 'AKTIF',
  '{"minKolektibilitasKlaim": 3, "minHariTunggakanKlaim": 90, "daluwarsaKlaimHari": 180,
    "formatNomorSkKlaim": "SKK/{CABANG}/{YYYY}/{SEQ5}"}');
