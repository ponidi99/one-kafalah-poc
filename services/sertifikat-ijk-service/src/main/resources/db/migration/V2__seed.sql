-- Sertifikat hasil migrasi Ex-JPAS (dummy) untuk demo klaim (UC2)
INSERT INTO sertifikat (nomor, permohonan_id, nomor_permohonan, pks_id, pks_versi, kode_cabang, asal_data,
  nik, nama_terjamin, cif, plafond, coverage, nilai_penjaminan, tenor_bulan, tanggal_mulai, tanggal_akhir,
  ijk, status_ijk, status, klaim_params, diterbitkan_pada)
VALUES ('SK/JKT/202411/000101', 900101, 'MIG/JPAS/2024/000101', 1, 1, 'JKT', 'EX_JPAS',
  '3273010808790008', 'Rahmat Hidayat', 'CIF-MIG-0000101', 400000000, 0.75, 300000000, 36,
  '2024-11-15', '2027-11-15', 7450000, 'LUNAS', 'AKTIF',
  '{"minKolektibilitasKlaim": 3, "minHariTunggakanKlaim": 90, "daluwarsaKlaimHari": 180,
    "formatNomorSkKlaim": "SKK/{CABANG}/{YYYY}/{SEQ5}"}',
  '2024-11-15 10:00:00+07');
