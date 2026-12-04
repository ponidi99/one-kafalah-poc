# Progress WS-A – originasi-service

Catatan per langkah (docs/04-PROMPTS.md). Semua uji dilakukan di `onekafalah-dev` lewat Route
(`source scripts/ocp/urls.sh`), kecuali disebut lain.

## A4 – Persetujuan berjenjang (Flowable) — 3 Des 2026

Implementasi: commit `95a4833`. Langkah ini = verifikasi ulang setelah build/deploy terbaru.

**Versi library**
- Maven Central `org.flowable:flowable-spring-boot-starter-process`: `<latest>`/`<release>` = **8.0.0** (dicek 3 Des 2026).
  Tetap 8.0.0; berjalan di Spring Boot **4.2.0** tanpa masalah (tidak ada pendekatan alternatif yang dibutuhkan).

**Yang diuji**
| Uji | Hasil |
|---|---|
| `./mvnw test` | 78 test, 0 gagal |
| `bash scripts/ocp/build.sh originasi-service` | rollout sukses |
| Kasus B: PKS-001, NIK 3273012003900002, plafond 1.200.000.000, tenor 36, margin 10% | `CBC`, `MENUNGGU_PERSETUJUAN`, nilai penjaminan 900 jt, IJK 29.091.373 (permohonan id 11) |
| `GET /api/tugas?role=` → `POST /api/tugas/{id}/selesai` SETUJU: checker.jkt (L1) → kacab.jkt (L2) → kawil.jabar (L3) | tiap tugas muncul hanya di inbox role-nya, berurutan; setelah L3 `DISETUJUI`, `riwayatPersetujuan` berisi 3 baris |
| Topic `penjaminan.disetujui` (kafka-console-consumer di pod kafka) | ada pesan key `11`, payload sesuai docs/02 §4 |
| Tagihan di sertifikat-ijk `GET /api/tagihan-ijk` | tagihan id 10, `BELUM_BAYAR`, total 29.151.373 (= IJK + meterai + admin) |
| Jalur TOLAK: permohonan id 12, checker SETUJU → kacab **TOLAK** | `DITOLAK`, proses selesai, tidak ada tugas KEPALA_WILAYAH, **tidak** ada event key `12` |
| audit_trail (cek via psql, `/api/audit` baru dibuat di A6) | SUBMIT + `PERSETUJUAN_SETUJU`/`PERSETUJUAN_TOLAK` per keputusan, user sesuai |

**Pod** (`originasi-service-57649df9ff-mnfsz`, request 384 Mi / limit 768 Mi)
- Waktu start: `Started OriginasiServiceApplication in 16.71 seconds` (batas readiness 150 s).
- Memori setelah alur di atas (`oc adm top pod`): **402 Mi**, CPU 15m, restart 0.

**Keputusan / catatan**
- Tidak ada perubahan kode di langkah ini.
- Catatan kecil: `riwayatPersetujuan[].diputusPada` diserialisasi dalam UTC (`...Z`), sementara `dibuatPada` tugas
  dalam +07:00. Keduanya ISO-8601 yang valid; dibiarkan.

**Perubahan kontrak**: tidak ada.

## A5 – Connection Registry + runtime switch — 3 Des 2026

**Implementasi**
- `KoneksiController`: `GET /api/koneksi`, `GET /api/koneksi/{kode}/aktif`, `POST /api/koneksi/{kode}/draft`,
  `POST /api/koneksi/draft/{id}/test`. Submit/approve/reject tetap lewat `/api/konfigurasi/draft/...` (generik).
- `KoneksiConfigApplier`: approve hanya bila `hasilUji.sukses` (409 bila belum dites / gagal); versi lama →
  `connection_registry_riwayat`, `versi` + 1; cache registry di-evict setelah commit (sudah ada sejak A2).
- `DefaultKoneksiTester`: REST `GET {url}/health`; DATABASE `select 1` (password dari env var `secretRef`, timeout
  connect/login/socket dari `timeoutMs`); KAFKA_TOPIC AdminClient describe → create bila belum ada. Network call di luar
  transaksi DB; hasil disimpan ke draft + audit `TEST_KONEKSI` + integration_log.
- `OdsDataSourceManager` + `OdsReader` + `GET /api/ods/nasabah?nik=`: Hikari kecil (max 2, min idle 0, read-only,
  lazy). Setiap pemakaian membandingkan koneksi registry; berubah → pool baru, pool lama di-`close()`. Approve
  ODS_SOURCE juga membangun ulang segera setelah commit.
- Validasi draft (`KoneksiValidator`): DATABASE dibatasi ke `jdbc:postgresql://` (cegah driver JDBC lain), `secretRef`
  harus env var yang diizinkan (`onekafalah.koneksi.secret-refs`, default `ODS_PASSWORD`) agar password lain di pod
  tidak bisa dikirim ke host sembarang.
- Unit test baru: `KoneksiValidatorTest`, `KoneksiServiceTest` (merge draft, 403/400/404, test → hasilUji, approve 409,
  approve sukses + riwayat, daftar), `OdsDataSourceManagerTest` (pool dipakai ulang / dibangun ulang + pool lama ditutup).

**Yang diuji** (`./mvnw test` 91 test lulus; deploy OK, start 15,1 s)
| Uji | Hasil |
|---|---|
| `GET /api/koneksi`, `/api/koneksi/FAH_TOPIC/aktif`, `/api/koneksi/XXX/aktif` | 3 koneksi seed v1; FAH tanpa secret; XXX → 404 |
| IFG_ID → `http://wiremock-ifgid:8080/b`: draft → submit → approve **tanpa test** | **409** "test koneksi terakhir SUKSES (belum pernah dites)" |
| test draft | `{sukses:true, latencyMs:6, pesan:"OK (HTTP 200)", diujiPada}` |
| approve oleh user yang juga pembuat | 403 (maker-checker) |
| approve `approver.konfig` → `POST /api/ifgid/cif` dan `POST /api/permohonan` (Rina Marlina 50 jt) | `CIF-B-20261203-…`, `cifSumber: IFG-ID-B`, **tanpa restart** |
| ODS sebelum: `GET /api/ods/nasabah?nik=3273011505850001` | `sumber: ods_jpas`, produk "Pembiayaan Modal Kerja Syariah", outstanding 85.000.000 |
| draft ODS ke `ods_tidakada` → test | `sukses:false`, "database \"ods_tidakada\" does not exist"; approve → 409; lalu reject |
| draft ODS `jdbc:h2:mem:x` | 400 |
| ODS → `ods_jamsyar`: draft → submit → test (`OK (select 1 ke ods_jamsyar)`) → approve | NIK sama → `sumber: ods_jamsyar`, produk "Kafalah Pembiayaan Mikro", outstanding 25.000.000; daftar NIK berbeda. Log: `Pool ODS dibangun ulang: ods_jpas (v1) → ods_jamsyar (v2), pool lama ditutup` |
| FAH_TOPIC → `fah.jurnal.v2`: test 2× lalu reject | "topic fah.jurnal.v2 dibuat" lalu "… ada, 1 partisi"; FAH tetap v1 |
| Kembalikan IFG_ID → `/a` dan ODS → `ods_jpas` (alur yang sama) | CIF kembali `CIF-A-…`, ODS kembali `ods_jpas`. Versi kini **3** (nilai = seed); riwayat v1, v2 tersimpan |
| audit_trail KONEKSI / integration_log | DRAFT_DIBUAT, SUBMIT, TEST_KONEKSI, APPROVE/REJECT per draft; log per test (`GET`/`JDBC`/`DESCRIBE`/`CREATE`) dan per query ODS (`SQL`) |

**Keputusan**
- Test boleh di status `DRAFT` maupun `MENUNGGU_PERSETUJUAN` (smoke-test memanggil test setelah submit) dan boleh oleh
  maker atau approver.
- Test KAFKA_TOPIC membuat topic bila belum ada (sesuai docs/01 §6.3) – efek samping disengaja; topic
  `fah.jurnal.v2` kini ada di Kafka `onekafalah-dev`.
- Query ODS ikut menulis integration_log dan memakai `retry` dari registry.
- Data uji yang tertinggal di dev: permohonan id 13 (CIF-B), draft koneksi id 2–8.
- **Koreksi susulan** (commit `fix(originasi): A5 …`): services/originasi-service/CLAUDE.md mensyaratkan hasil test
  ≤ 10 menit saat approve; ini terlewat di A5 dan ditambahkan (lebih tua → 409 "ulangi test"). Diverifikasi ulang
  lewat Route di langkah A6.

**Perubahan kontrak** (hanya penambahan, ditulis di docs/02 §1): field respons `GET /api/koneksi` dan
`/api/koneksi/{kode}/aktif` (+`nama`, `timeoutMs`, `retry`), aturan validasi/status/role untuk draft & test koneksi,
perilaku `GET /api/ods/nasabah` tanpa `nik` / nik tidak valid / ODS gagal. Tidak ada field atau endpoint yang diubah.

## A6 – Audit & integration log API, detail permohonan, reset-demo — 3 Des 2026

**Implementasi**
- `GET /api/audit` (`AuditController` + `AuditQueryService`): filter `entitas`, `entitasId`, `aksi`, `user`; paging
  `page`/`size`; terbaru dulu; total di header `X-Total-Count`. Field `user` (= kolom `pengguna`) menyamakan tipe
  `AuditTrail` frontend.
- `GET /api/integration-log`: tambah filter `sukses`, `correlationId`, dan `page` (`limit` tetap ukuran halaman); respons
  tetap array sesuai docs/02.
- Cakupan audit diperiksa: draft/submit/approve/reject untuk PKS, MATRIKS, KONEKSI; `TEST_KONEKSI`; `SUBMIT` permohonan;
  `PERSETUJUAN_SETUJU`/`PERSETUJUAN_TOLAK` per keputusan; `RESET_DEMO`. Tidak ada aksi yang belum tercatat.
- `GET /api/permohonan/{id}` sudah memuat `hasilRules`, `riwayatPersetujuan`, `cif`, `cifSumber` (sejak A3/A4) –
  diverifikasi, tidak diubah.
- `POST /api/admin/reset-demo` (`AdminController` `@Profile({"docker","demo"})` + `ResetDemoService`, satu transaksi):
  hapus process instance Flowable (runtime + history), `TRUNCATE … RESTART IDENTITY CASCADE` semua tabel V1, jalankan
  ulang `V2__seed.sql`, outbox `config.changed` untuk 2 PKS + 2 proses matriks + 3 koneksi, evict cache lokal +
  bangun ulang pool ODS setelah commit, audit `RESET_DEMO`. Sequence `permohonan.id` dilanjutkan (lihat Keputusan).
- Unit test baru: `ResetDemoServiceTest` (daftar tabel reset = semua `CREATE TABLE` di `db/migration/V*.sql`, jadi tabel
  V3+ yang lupa didaftarkan membuat test gagal), `AuditAdminControllerTest` (filter/paging/header, array integration-log,
  reset 403 tanpa role). Total 96 test lulus.

**Yang diuji** (deploy OK, start 16,2 s, memori pod 367 Mi)
| Uji | Hasil |
|---|---|
| Kondisi kotor: PKS-001 v2 (batas CAC 1,5 M, tarif 1,25%), matriks PENJAMINAN v2 (Kawil ≥ 150 jt), IFG_ID → `/b` (test lalu approve), CBC 1,8 M menunggu | semua `DISETUJUI`; permohonan id 14 `CBC`, `CIF-B-…`, `pksVersi 2` |
| `GET /api/permohonan/14` | `hasilRules` R01–R06 lulus, `cif`/`cifSumber` IFG-ID-B, `riwayatPersetujuan` [] |
| `GET /api/audit?entitas=PERMOHONAN&entitasId=14` / `?size=3&page=0` lalu `page=1` / `?entitas=koneksi&aksi=approve` | 1 baris SUBMIT; `X-Total-Count: 68`, id 68,67,66 lalu 65,64,63; filter tidak peka huruf besar; `size=500` → 400 |
| `GET /api/integration-log?kode=IFG_ID&limit=2` / `?sukses=false` | `X-Total-Count: 21`, terbaru dulu; hanya baris gagal (ods_tidakada) |
| `POST /api/admin/reset-demo` dengan `MAKER_CABANG` | 403 |
| `POST /api/admin/reset-demo` dengan `ADMIN_KONFIGURASI` | `{permohonanDihapus:14, prosesFlowableDihapus:1, configChanged:[7 kunci]}` |
| Isi DB sesudah reset (psql) | `pks_versi` 1v1, 2v1 AKTIF saja; matriks hanya v1; registry IFG_ID `/a` v1, ODS `ods_jpas` v1, FAH `fah.jurnal.v1` v1; draft, permohonan, nomor_urut, ACT_RU/ACT_HI = 0 |
| Runtime sesudah reset | PKS-001 aktif v1 (batas CAC 500 jt, tarif 1,5%); levels 225 jt = checker+kacab, 900 jt + kawil; `/api/ods/nasabah` = ods_jpas; inbox kosong; audit hanya `RESET_DEMO`; outbox 7 `config.changed` TERKIRIM, terlihat di topic `config.changed` |
| Kasus B setelah reset | `PRM/JKT/2026/000001`, CBC, `CIF-A-…`, checker → kacab → kawil → DISETUJUI, tagihan terbentuk di sertifikat-ijk |

**Keputusan**
- Reset = TRUNCATE + jalankan ulang `V2__seed.sql` (bukan menyalin nilai seed di kode) → satu sumber kebenaran seed.
  Konsekuensi: migrasi V3+ yang menambah data seed harus ikut dijalankan di reset (catatan di `ResetDemoService`).
- Reset butuh role `ADMIN_KONFIGURASI` (dikirim `scripts/reset-demo.sh`).
- **`permohonan.id` tidak diulang dari 1.** Uji pertama (dengan RESTART IDENTITY penuh) memperlihatkan Kasus B baru
  mendapat id 1, padahal sertifikat-ijk masih menyimpan tagihan `permohonanId 1` lama → tagihan baru tidak dibuat
  (idempoten per permohonanId). Sequence kini dilanjutkan; diverifikasi: permohonan id 2 → tagihan id 11 terbentuk.
- Audit trail dan integration log ikut dikosongkan (data transaksi demo), diganti satu baris `RESET_DEMO`.
- Uji ulang aturan 10 menit (fix A5) lewat Route tidak dilakukan (butuh menunggu > 10 menit); dicakup unit test
  `approveDitolak409BilaTestLebihDari10Menit`. Approve dalam 10 menit tetap berhasil (IFG_ID → `/b` di uji A6).

**Perlu tindak lanjut (di luar WS-A)**
- `scripts/reset-demo.sh` memanggil klaim → sertifikat-ijk → originasi dengan `curl -f`; klaim-service dan
  sertifikat-ijk-service **belum** punya `POST /api/admin/reset-demo` (tidak ada di kode branch ini), jadi skrip akan
  berhenti di langkah pertama. Perlu dibuat oleh WS-B. Reset originasi di dev dipanggil langsung lewat Route.
- Reset di `onekafalah-dev` menghapus data originasi bersama di dev (permohonan id 1–14 dan draft/audit uji).

**Perubahan kontrak** (penambahan saja, ditulis di docs/02 §1 dan §6): parameter dan field `GET /api/audit`, parameter
tambahan `GET /api/integration-log` dan header `X-Total-Count`, role/respons/perilaku sequence `reset-demo` originasi.
