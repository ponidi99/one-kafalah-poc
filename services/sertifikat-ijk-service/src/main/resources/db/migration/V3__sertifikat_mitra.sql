-- Sertifikat Kafalah: makful lahu (mitra) dan nomor PKS untuk PDF. Event penjaminan.disetujui hanya membawa pksId,
-- jadi keduanya diambil dari originasi (GET /api/pks/{pksId}) saat terbit lalu disimpan sebagai snapshot.
ALTER TABLE sertifikat ADD COLUMN nomor_pks  varchar(40);
ALTER TABLE sertifikat ADD COLUMN nama_mitra varchar(120);
ALTER TABLE sertifikat ADD COLUMN tagihan_id bigint UNIQUE;   -- satu sertifikat per tagihan (null = migrasi)

UPDATE sertifikat SET nomor_pks = 'PKS-001', nama_mitra = 'Bank Syariah Nusantara (dummy)'
 WHERE nomor = 'SK/JKT/202411/000101';
