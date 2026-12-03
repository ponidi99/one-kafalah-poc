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

## B4 – klaim-service: cache sertifikat & validasi klaim – 3 Des 2026

**Dibuat**
- `sertifikat_ref` dari `sertifikat.terbit`: `SertifikatTerbitListener` → `SertifikatRefService` (idempoten lewat
  `processed_event`; nomor yang sudah ada dilewati agar status `KLAIM` tidak tertimpa). Pesan rusak di-log ERROR lalu
  dilewati.
- Drools 10.2.0 (sama dengan originasi) `rules/klaim.drl` K01–K06, `KlaimRulesEngine` (KieBase sekali, stateless
  session per evaluasi). Ambang dari `klaimParams` snapshot sertifikat; tanggal pengajuan = `Clock` WIB.
- `GET /api/sertifikat-ref?nik=&nomor=`, `POST /api/klaim/validasi`.

**Diuji**
- `./mvnw test`: 27 test hijau. `ValidasiKlaimServiceTest` (Drools asli, seed `SK/JKT/202411/000101`): kolektibilitas 2
  → K03 gagal; kolektibilitas 3 + hari 95 → lulus, nilaiDisetujui 180.000.000; ambang ikut snapshot (min kol 2 →
  K03 lulus); K04, K05 (batas 180 hari tepat lulus, 181 gagal, tanggal di masa depan gagal), K06 (> 180 jt gagal),
  K01 (status KLAIM), 404. `SertifikatTerbitListenerTest` memakai event **nyata** dari topic B3.
- `bash scripts/ocp/build.sh klaim-service` → rollout OK, health UP.
- **sertifikat_ref dari event nyata**: segera setelah start, consumer (group baru, `earliest`) memproses event B3 –
  log `Sertifikat SK/JKT/202612/000001 … disimpan` (cid `smoke-10376`) dan `SK/JKT/202612/000002` (cid
  `b3-route-test`). `GET $K/api/sertifikat-ref` → 3 baris: dua dari event (AKTIF, LUNAS, nilai 225 jt, klaimParams
  lengkap) + seed.
- Route `POST $K/api/klaim/validasi`: seed kol 3 / hari 95 → `lulus=true`, `nilaiDisetujui=180000000`, checklist
  K01–K06; kol 2 → `lulus=false`, K03 "Kolektibilitas 2 < minimal 3"; sertifikat tidak dikenal → 404; `{}` → 400.

**Temuan (data dev, bukan kode B4)**
- Permohonan baru `PRM/JKT/2026/000003` (id 4) tidak membentuk tagihan: DB originasi pernah di-reset sedangkan
  sertifikat-ijk masih punya tagihan lama `permohonanId=4` → event dilewati sebagai duplikat. Diselesaikan oleh
  `reset-demo` kedua service (B5); bukti live diulang di B5.

**Keputusan**
- `nilaiDisetujui` = `nilaiDiajukan` bila semua lulus (K06 menjamin ≤ batas), `null` bila tidak – sama dengan mock
  frontend.
- `sertifikat-ref` memakai `nama` (bukan `namaTerjamin`) agar sama dengan objek sertifikat di sertifikat-ijk/frontend.

**Perubahan kontrak (docs/02 §3, hanya tambahan)**
- Bentuk item `GET /api/sertifikat-ref`, aturan filter, kode error dan semantik `nilaiDisetujui` `POST /api/klaim/validasi`.

## B5 – Workflow klaim + SK PDF + reset-demo – 3 Des 2026

**Dibuat (klaim-service)**
- Flowable **8.0.0** – versi sama dengan `ws-a/originasi` (`git show ws-a/originasi:…/pom.xml`), process engine saja
  (`async-executor-activate: false`, `history-level: activity`, IDM mati). `processes/persetujuanKlaim.bpmn20.xml`:
  userTask multi-instance sequential atas `levels`, `candidateGroups=${level.jabatan}`, TOLAK menghentikan loop (pola
  sama dengan `persetujuanPenjaminan`).
- `POST /api/klaim` (validasi → simpan → mulai proses dengan level dari originasi `GET /api/matriks/levels?proses=KLAIM`,
  Caffeine cache, evict saat `config.changed` MATRIKS), `GET /api/klaim`, `/{id}`, `/{id}/sk-pdf`, `GET /api/tugas`,
  `POST /api/tugas/{id}/selesai`, `GET /api/outbox`.
- Disetujui → nomor SK dari `formatNomorSkKlaim` snapshot sertifikat, `sertifikat_ref.status = KLAIM`, outbox
  `UTANG_KLAIM` ke topic FAH aktif (FahTopicResolver + outbox publisher disalin dari sertifikat-ijk), audit trail.
- PDF `reports/sk_klaim.jrxml` (JasperReports 7.1.1 + DejaVu, sama dengan sertifikat-ijk), dikompilasi sekali saat start.
- `POST /api/admin/reset-demo` (profil docker/demo, role `ADMIN_KONFIGURASI` seperti `scripts/reset-demo.sh`) di
  **klaim-service dan sertifikat-ijk-service**.

**Diuji**
- `./mvnw test`: klaim-service 62 hijau (KlaimServiceTest, TugasKlaimServiceTest, SkKlaimPdfRendererTest,
  ResetDemoServiceTest, ConfigChangedListener MATRIKS, …); sertifikat-ijk-service 65 hijau (+ ResetDemoServiceTest).
- Build kedua service → rollout OK. klaim-service start 14 s, 359 Mi (limit 768 Mi); Flowable 8.0.0 jalan di Boot 4.2.0.
- reset-demo lewat Route: klaim `{klaimDihapus:0, sertifikatRefDihapus:3, prosesFlowableDihapus:0}`, sertifikat-ijk
  `{tagihanDihapus:12, sertifikatDihapus:3}`; tanpa role → 403. Setelah reset hanya seed `SK/JKT/202411/000101`
  (dengan nama mitra). originasi **tidak** di-reset (milik WS-A, dev bersama).
- **UC2 lewat Route** (cid `b5-uc2`), sertifikat `SK/JKT/202411/000101`:
  validasi kol 2 → `lulus=false`, K03 "Kolektibilitas 2 < minimal 3" → submit kol 3 / hari 95 → 201
  `KLM/JKT/2026/00001` MENUNGGU_PERSETUJUAN, nilaiDisetujui 180.000.000 → matriks KLAIM 180 jt = 2 level →
  `pemutus.cabang` mencoba tugas level 1 → 403 → `pemrakarsa.klaim` SETUJU (proses berlanjut) → `pemutus.cabang`
  SETUJU → DISETUJUI, `SKK/JKT/2026/00001`. Detail berisi riwayat 2 level. `GET /api/klaim/1/sk-pdf` → 200
  `application/pdf`, 57 KB, dibuka (Read): judul, nomor SK, rincian, nilai disetujui Rp 180.000.000, riwayat
  persetujuan, "Dokumen POC – data dummy". `sertifikat-ref` → `KLAIM`; klaim kedua atas sertifikat yang sama →
  DITOLAK_SISTEM (K01).
- Kafka `fah.jurnal.v1` (topic FAH aktif dari registry): `UTANG_KLAIM`, key `KLM/JKT/2026/00001`, D 5.1.1.01 Beban
  Klaim / K 2.1.2.01 Utang Klaim 180.000.000, asalData EX_JPAS, header `X-Correlation-Id: b5-uc2`. `GET $K/api/outbox`
  menampilkan event yang sama.
- `audit_trail` klaim: RESET_DEMO, AJUKAN, PERSETUJUAN_SETUJU ×2 (pemrakarsa, pemutus), AJUKAN (DITOLAK_SISTEM).
- **Bukti live B4 (diulang setelah reset)**: UC1 CAC `PRM/JKT/2026/000004` → tagihan 1 → bayar →
  `SK/JKT/202612/000001` → dalam beberapa detik klaim-service log `Sertifikat SK/JKT/202612/000001 … disimpan`
  (cid `b5-live-b4`) dan `sertifikat-ref?nomor=` mengembalikannya AKTIF. Masalah data B4 selesai.

**Keputusan**
- Nomor klaim `KLM/{CABANG}/{YYYY}/{SEQ5}` (konfigurasi `onekafalah.klaim.format-nomor`; spec tidak menetapkan, mock
  frontend memakai pola ini). Nomor SK dari PKS (`formatNomorSkKlaim`).
- Nilai untuk matriks = `nilaiDisetujui`. Satu klaim `MENUNGGU_PERSETUJUAN` per sertifikat (409).
- PDF SK dirender saat diminta; kolom `sk_pdf_path` tidak dipakai (pod tidak menyimpan file).
- Jurnal `UTANG_KLAIM`: referensi/key = nomor klaim (docs/02 §4), jumlah = nilaiDisetujui (rupiah utuh).
- Role reset-demo = `ADMIN_KONFIGURASI` (yang dikirim `scripts/reset-demo.sh`), sama dengan originasi ws-a.
- reset-demo sertifikat-ijk menjalankan ulang `V2__seed.sql` + UPDATE data dari V3 (konstanta, diuji sama dengan file V3).

**Belum terbukti / catatan**
- Jalur 3 level (PEMUTUS_WILAYAH, nilai > 250 jt) hanya di unit test: dengan seed, nilai klaim maksimal 180 jt
  (sertifikat migrasi) atau 168,75 jt (sertifikat UC1), jadi tidak bisa dicapai lewat Route tanpa mengubah matriks.
- `scripts/reset-demo.sh` juga memanggil originasi; di dev saya hanya memanggil endpoint K dan S.

**Perubahan kontrak (docs/02, hanya tambahan)**
- §3: bentuk objek klaim, format nomor klaim, kode 401/409/503, item `GET /api/tugas` + `dibuatPada`, body/respons/kode
  error `POST /api/tugas/{id}/selesai`, efek persetujuan (SK, sertifikat-ref KLAIM, UTANG_KLAIM, audit), 409 sk-pdf,
  bentuk `GET /api/outbox`.
- §6: role reset-demo dan respons/efek per service.
