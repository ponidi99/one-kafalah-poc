# Progress WS-B – sertifikat-ijk-service & klaim-service

## B3 – Sertifikat Kafalah + PDF (sertifikat-ijk-service) – 3 Des 2026

Kode: commit 8003335 (penerbitan, nomor, PDF, endpoint). Verifikasi di onekafalah-dev: commit ini.

**Diuji**
- `./mvnw test`: 63 test hijau (termasuk compile `sertifikat_kafalah.jrxml` di `SertifikatPdfRendererTest`,
  `FormatNomorTest`, `PenerbitanSertifikatServiceTest`, `SertifikatControllerTest`).
- `bash scripts/ocp/build.sh sertifikat-ijk-service` → rollout OK.
- Alur nyata lewat Route (correlation id `b3-route-test`): `POST $O/api/permohonan` (CAC, Rp 300 jt, 24 bln) →
  `PRM/JKT/2026/000002` DISETUJUI, IJK 4.836.520 → tagihan 12 BELUM_BAYAR → `POST $S/api/tagihan-ijk/12/bayar` →
  LUNAS, `SK/JKT/202612/000002`.
- `GET $S/api/sertifikat/detail?nomor=SK%2FJKT%2F202612%2F000002` → 200, semua field docs/02 §2, `klaimParams` objek.
- `GET $S/api/sertifikat/pdf?nomor=…` → 200 `application/pdf`, `inline; filename="Sertifikat-SK-JKT-202612-000002.pdf"`,
  57 KB; dibuka (Read): 1 halaman A4, judul, nomor, akad, makful lahu, terjamin, nilai, coverage, periode, IJK,
  tanggal terbit, "Dokumen POC – data dummy" – font DejaVu terpasang di pod. `GET $S/api/sertifikat/3/pdf` → 200.
- Kontrol: `GET $S/api/sertifikat/SK%2FJKT%2F202411%2F000101/pdf` → 400 (alasan endpoint query).
- Kafka (`kafka-console-consumer` di pod kafka): `sertifikat.terbit` berisi `SertifikatTerbit` untuk
  `SK/JKT/202612/000002` (semua field §4 + klaimParams); `fah.jurnal.v1` berisi `PIUTANG_IJK` (referensi
  PRM/JKT/2026/000002) dan `PENERIMAAN_IJK` (referensi SK/JKT/202612/000002, D 1.1.1.02 / K 1.1.3.01, 4.836.520).

**Keputusan**
- JasperReports 7 + font DejaVu berjalan; fallback OpenPDF tidak diperlukan.
- Nomor sertifikat tidak pernah di path: `?nomor=` atau id numerik (`/{id:\d+}`).

**Perubahan kontrak (docs/02 §2)**
- `GET /api/sertifikat/{nomor}` dan `/{nomor}/pdf` diganti `GET /api/sertifikat?nik=`, `/api/sertifikat/detail?nomor=`,
  `/api/sertifikat/{id}`, `/api/sertifikat/pdf?nomor=`, `/api/sertifikat/{id}/pdf`; bentuk objek detail ditulis.

**Catatan untuk review akhir**
- Commit 8003335 (sebelum instruksi "jangan ubah smoke-test") sudah mengubah langkah PDF di `scripts/smoke-test.sh`
  ke `?nomor=`. Upaya mengembalikannya ditolak oleh mode izin, jadi perubahan itu masih ada – putuskan saat review akhir
  (pertahankan, karena versi lama memakai `%2F` di path yang pasti 400, atau kembalikan).
- Jumlah di jurnal PIUTANG_IJK diserialisasi `4836520`, PENERIMAAN_IJK `4836520.00` (nilai sama, beda skala JSON).
