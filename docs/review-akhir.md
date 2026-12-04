# Review akhir gelombang 3–4 – One Kafalah POC

Dijalankan **Jumat 4 Des 2026, 17.05–17.40 WIB** di `onekafalah-dev` (cluster TechZone), terhadap image yang sedang
berjalan: originasi build #13, sertifikat-ijk #9, klaim #5, frontend #5 (semua dibangun 17.00–17.05 hari ini).
Sumber yang dibaca: `docs/progress/ws-a.md`, `ws-b.md`, `ws-c.md` (branch `ws-c/frontend`), docs/03 (DoD), docs/05
(naskah demo), docs/07 (branch `ws-c/frontend`), kode di checkout `main` (originasi = `ws-a/originasi`; sertifikat-ijk
dan klaim = merge `ws-b/sertifikat-klaim`, saat review dimulai masih di-stage, lihat P1-2) dan
`ws-c/frontend` untuk frontend. Selama review, merge ws-b diselesaikan oleh commit `de876a6` (17.21, sudah di
`origin/main`); kode service di commit itu sama dengan yang di-review dan di-deploy.

Satu-satunya perubahan di review ini: **C6 `scripts/smoke-test.sh`**. Temuan lain hanya dicatat, tidak diperbaiki.

## Ringkasan

- **Backend siap untuk demo lewat API.** `reset-demo` + `smoke-test` hijau **2× berturut-turut** (118 s dan 122 s,
  0 peringatan); semua segmen docs/05 dapat dijalankan lewat API, termasuk H2H dan perpindahan FAH_TOPIC.
- **Portal di dev belum versi terbaru.** Frontend yang ter-deploy adalah frontend `main` (C2): halaman Tagihan IJK,
  Sertifikat, Konfigurasi (PKS, matriks, koneksi, ODS), Klaim, dan Monitor (C3–C5, `ws-c/frontend`) **belum ada di dev**.
  Dari delapan segmen demo yang memakai portal, enam belum bisa dijalankan dari UI di dev dan satu hanya sebagian.
- **2 temuan P1 terbuka** (wajib sebelum gladi Senin; P1-2 sudah selesai saat review), **6 P2**, **10 P3**.
- **Contekan docs/05 vs layar:** Kasus B sesudah S1 tertulis IJK 24.242.811, sistem menampilkan **24.242.812** (P2-6).

## C6 – smoke test

`scripts/smoke-test.sh` dilengkapi mengikuti urutan naskah demo. URL dari `scripts/ocp/urls.sh` (atau `O/S/K` untuk
IDE), `curl $CURL_OPTS`, keluar ≠ 0 pada langkah pertama yang gagal (dengan body RFC 7807 dan correlation id),
kompatibel bash 3.2 (macOS) dan Git Bash. Semua request membawa `X-Correlation-Id` berawalan `smoke-<jam>-<pid>`.

| Langkah | Yang diuji |
|---|---|
| 0 | health 3 service; refresh `/penjaminan` di portal (200); peringatan bila data belum di-reset |
| 1 UC1 CAC (Kasus A, `mitra.bsn`) | preview (IJK 4.836.520, service charge), submit → CAC DISETUJUI, `CIF-A-`, R01–R06 lulus, format `PRM/JKT/YYYY/NNNNNN` |
| 2 IJK & sertifikat | **polling** tagihan dari `penjaminan.disetujui`; bayar → `SK/JKT/YYYYMM/NNNNNN`; bayar ulang 409; detail `?nomor=`; PDF `%PDF`; **polling** `sertifikat-ref` di klaim (`sertifikat.terbit`) |
| 3 UC1 CBC (Kasus B) | 900 jt → tugas checker; Kepala Cabang memutus tugas level 1 → 403; checker → kacab → kawil (tiap tugas di-polling); riwayat 3 level; audit SUBMIT + 3 keputusan; tagihan + sertifikat |
| 4 Kasus C | `DITOLAK_SISTEM`, R05 gagal, tanpa tagihan |
| 5 PKS-001 v2 | maker cabang 403; approve sebelum submit 409; approve oleh pembuat 403; diff `sebelum`/`payload`; approve → preview Kasus B **CAC**, IJK 29.091.373 → **24.242.812** (rentang uji 24.242.810–813, lihat P2-6), PKS v2; riwayat versi ≥ 2; permohonan lama tetap v1 |
| 6 Matriks | levels 300 jt: 2 → 3 setelah Kawil 150 jt; Kasus D (PKS-002) diputus checker → kacab → kawil |
| 7 UC2 | kolek 2 → K03 gagal; kolek 3/95 hari → lulus 180 jt; ajukan; klaim ganda 409; pemrakarsa → pemutus; `SKK/JKT/YYYY/NNNNN` + PDF; **polling** `UTANG_KLAIM` 180 jt di outbox klaim; sertifikat → `KLAIM` |
| 8 IFG_ID | URL salah → uji gagal → approve 409 → reject; `/b` → uji → approve → permohonan baru `CIF-B-`/`IFG-ID-B`; integration log mencatat endpoint `/b` |
| 9 ODS | `ods_jpas` → uji → approve → `ods_jamsyar` seketika; audit APPROVE oleh `approver.konfig` |
| 10 Kafka | (mode OpenShift) baca topic FAH aktif + `config.changed` sekali, saring correlation id run ini: PIUTANG_IJK, PENERIMAAN_IJK, UTANG_KLAIM (D = K), `config.changed` PKS 1 / MATRIKS PENJAMINAN / KONEKSI IFG_ID / ODS_SOURCE |

Waktu tunggu event = polling tiap 0,5 s, maks `POLL_MAX` (default 15 s); event nyata muncul dalam 0–1 s. Langkah 10
tidak di-polling: event sudah dipublikasikan (outbox 1 s) jauh sebelumnya dan `kafka-console-consumer` butuh ±10 s
per baca. `GET /api/outbox` sertifikat-ijk belum ada (P1-3) → jurnal sertifikat dicek di Kafka; dari IDE (tanpa `oc`)
menjadi peringatan. Skrip mengubah konfigurasi dev; selalu akhiri dengan `bash scripts/reset-demo.sh`.

Hasil (log lengkap per run di output terminal review):
| Run | Correlation id | Hasil | Waktu |
|---|---|---|---|
| `reset-demo && smoke-test` #1 | `smoke-171544-93860` | SEMUA LANGKAH LULUS, 0 peringatan | 118 s |
| `reset-demo && smoke-test` #2 | `smoke-171755-95055` | SEMUA LANGKAH LULUS, 0 peringatan; nomor dokumen identik dengan run #1 (reset lengkap) | 122 s |
| `reset-demo` saja | – | 3 service OK | 7,7 s |

## Definition of Done (docs/03)

| Kriteria | Hasil | Bukti / catatan |
|---|---|---|
| Endpoint sesuai docs/02 | **Gagal** (2 penyimpangan) | Semua path lain ada di `/v3/api-docs`. Tidak ada `GET /api/outbox` sertifikat-ijk (P1-3); `levelDibutuhkan` tidak ada di detail permohonan CBC (P2-1) |
| Terdokumentasi di Swagger | **Lulus** | `/swagger-ui.html` dan `/v3/api-docs` 200 di ketiga Route |
| Unit test logika (IJK, rules, matriks) | **Lulus** | `./mvnw test`: originasi 96, sertifikat-ijk 65, klaim 62 – 0 gagal. Test vector §5.2 (4.836.520 / 4.687.500 / 9.000.000) di `IjkCalculatorTest`; `PermohonanRulesEngineTest`, `ValidasiKlaimServiceTest`, `MatriksServiceTest`, `MatriksKewenanganPolicyTest` |
| Audit trail konfigurasi dan keputusan | **Lulus** | PKS/MATRIKS/KONEKSI: DRAFT_DIBUAT, SUBMIT, TEST_KONEKSI, APPROVE (sebelum/sesudah terisi), REJECT; permohonan SUBMIT + PERSETUJUAN_*; klaim AJUKAN + PERSETUJUAN_* (ws-b B5) |
| Log membawa correlation id | **Lulus** | Run `smoke-171755-95055`: 41 / 18 / 7 baris log di originasi / sertifikat-ijk / klaim; ikut ke envelope dan header Kafka, sampai ke jurnal FAH |
| Jalan di `onekafalah-dev` lewat `build.sh` | **Lulus** backend / **Gagal** frontend | 3 service Running, 0 restart, 340–420 Mi dari 768 Mi. Portal = frontend `main` (C2), bukan `ws-c` (P1-1) |
| Langkah docs/05 bisa dijalankan orang lain | **Lulus** via API / **Gagal** via UI | Smoke test 2× hijau; segmen UI lihat tabel berikut. `onekafalah-demo` belum dibuat (terjadwal Senin, D1) |

## Segmen demo (docs/05)

| Menit | Segmen | Lewat API (dev) | Lewat UI (dev, portal saat ini) | Catatan |
|---|---|---|---|---|
| Persiapan | reset + seed | **Lulus** | – | Seed sesudah reset: CAC ≤ 500 jt, Kawil ≥ 750 jt, IFG_ID `/a`, ODS `ods_jpas`, FAH `fah.jurnal.v1`; reset 7,7 s. Kafka **tidak** ikut bersih (P2-3) |
| 0–25 | Arsitektur & Topology | **Lulus** | n/a | 8 pod Running; anotasi `connects-to` ada |
| 25–35 | UC1 – CAC (Portal Mitra) | **Lulus** | **Lulus** | Form + preview + submit ada di C2. `CIF-A-…`, DISETUJUI |
| 35–42 | IJK & sertifikat | **Lulus** | **Gagal** | Halaman Tagihan IJK/Sertifikat (C3) belum ter-deploy. Kafka Console menampilkan PIUTANG/PENERIMAAN/`sertifikat.terbit` |
| 42–50 | UC1 – CBC | **Lulus** | Sebagian | Inbox persetujuan (C2) ada; terbit sertifikat butuh C3 |
| 50–58 | Konfigurasi PKS | **Lulus** | **Gagal** | C4 belum ter-deploy. Kasus B → CAC, IJK 24.242.812 (contekan 24.242.811, P2-6), Kasus A 4.030.434, versi lama tersimpan |
| 58–65 | Matriks kewenangan | **Lulus** | **Gagal** | C4. Kasus D 2 → 3 level terbukti lewat inbox; `levelDibutuhkan` kosong (P2-1) |
| 65–80 | UC2 – Klaim | **Lulus** | **Gagal** | C5. K03 merah → hijau, 180 jt, SKK + PDF, UTANG_KLAIM |
| 80–92 | Koneksi IFG ID | **Lulus** | **Gagal** | C4. URL salah → uji gagal, approve terkunci (409); `/b` → `CIF-B-` tanpa restart |
| 92–100 | Koneksi ODS | **Lulus** | **Gagal** | C4. `ods_jpas` (PMK Syariah, SK/JKT/202301/000077, Rp 85 jt) → `ods_jamsyar` (Kafalah Pembiayaan Mikro, JSR/KFL/2022/008812, Rp 25 jt) sama dengan contekan; audit sebelum/sesudah |
| 100–120 | Tanya jawab (opsional) | **Lulus** | n/a | H2H `X-API-Key: demo-bsn-key` → 201 `kanal H2H`, key salah → 401. FAH_TOPIC → `fah.jurnal.v2`: jurnal berikutnya masuk v2 tanpa restart |
| Cadangan | Monitor Event bila Kafka Console kosong | **Gagal** sebagian | **Gagal** | Hanya event klaim yang tersedia (P1-3) |

## Temuan

### P1 – wajib sebelum gladi (Senin pagi, sebelum code freeze 12.00)

| # | Temuan | File / lokasi | Usulan perbaikan |
|---|---|---|---|
| P1-1 | Portal di `onekafalah-dev` adalah frontend `main` (C2): bundle `index-BIMp2nRH.js` dibangun 17.03 dari `frontend/` checkout `main`, tidak berisi "Inbox Klaim", "Konfirmasi Bayar", "Persetujuan Konfigurasi". `ws-c/frontend` (C3–C5, `ad8f34d`) belum di-merge dan belum pernah di-deploy (ws-c.md: `oc` belum login). | `frontend/` di `main` vs branch `ws-c/frontend` | Merge `ws-c/frontend` ke `main`, `bash scripts/ocp/build.sh frontend`, lalu jalankan cek refresh dan `/v3/api-docs` dari ws-c.md "Tindak lanjut setelah login" dan uji klik seluruh naskah demo di portal dev |
| P1-2 | **Selesai 17.21 (`de876a6`, induk `5e4adb0` + `9c1f854`).** Saat review dimulai, merge `ws-b/sertifikat-klaim` ke `main` tertahan: `MERGE_HEAD` ada, konflik `docs/02` sudah diselesaikan dan 96 file di-stage, tapi belum di-commit. Image sertifikat-ijk #9 dan klaim #5 di dev dibangun dari working tree ini, jadi tidak bisa dilacak ke commit; `promote-demo.sh` akan menyalin image yang tidak ada di Git. | checkout `main` (`.git/MERGE_HEAD` = `9c1f854`) | Sudah di-commit. Sisa: merge `ws-c`, lalu `bash scripts/ocp/build.sh all` dari `main` yang bersih + `reset-demo` + `smoke-test` (prosedur checkpoint 17.00, docs/03) agar image dev bisa dilacak ke commit |
| P1-3 | `GET /api/outbox` sertifikat-ijk tidak ada (docs/02 §2 mencantumkannya). Akibatnya layar Monitor → Event FAH hanya menampilkan event klaim, padahal docs/05 "Jika ada masalah" memakai layar ini sebagai cadangan Kafka Console untuk PIUTANG_IJK/PENERIMAAN_IJK. | `services/sertifikat-ijk-service/.../api/` (tidak ada `OutboxController`) | Salin `klaim-service/.../api/OutboxController.java` + query repository (100 event `TERKIRIM` terbaru, envelope + `topic`); unit test seperti di klaim. Smoke test otomatis memakai endpoint ini begitu ada |

### P2 – sebaiknya sebelum demo

| # | Temuan | File / lokasi | Usulan perbaikan |
|---|---|---|---|
| P2-1 | `levelDibutuhkan` tidak ada di respons permohonan (POST maupun `GET /api/permohonan/{id}`), padahal docs/02 §1 menyebutnya untuk CBC. Detail permohonan tidak bisa menampilkan level yang masih menunggu. | `originasi-service/.../app/PermohonanService.java` (pembentukan view) | Simpan levels saat proses dimulai (variabel proses atau kolom) dan kembalikan di view; atau hapus dari docs/02 bila memang tidak dipakai UI |
| P2-2 | Tidak ada `CommonErrorHandler` Kafka: default Spring Kafka mencoba 10× tanpa jeda lalu melewati pesan. Gangguan DB sesaat saat event `penjaminan.disetujui`/`sertifikat.terbit` datang → tagihan / `sertifikat_ref` tidak pernah terbentuk. | `@KafkaListener` di `sertifikat-ijk-service/.../infra/kafka/PenjaminanDisetujuiListener.java:34`, `klaim-service/.../infra/kafka/SertifikatTerbitListener.java:34`, `ConfigChangedListener` ketiga service | Bean `DefaultErrorHandler(new FixedBackOff(2000, 30))` per service (pesan rusak sudah ditangani listener); log ERROR saat menyerah |
| P2-3 | `reset-demo` mengosongkan DB tetapi tidak Kafka. Nomor dokumen diulang dari 000001 setiap reset, jadi Kafka Console menampilkan banyak jurnal dengan referensi sama: `SK/JKT/202612/000001` kini ada **6×** di `fah.jurnal.v1` (dev). Di `onekafalah-demo` hal yang sama terjadi setelah `promote-demo.sh` (reset → smoke → reset) dan gladi. | `scripts/reset-demo.sh`, `scripts/ocp/promote-demo.sh` | Untuk demo: sesudah reset terakhir (H-60 menit), hapus dan buat ulang topic FAH, `penjaminan.disetujui`, `sertifikat.terbit` lewat `kafka-topics.sh` di pod kafka (opsi `--kafka` di reset-demo, khusus `onekafalah-demo`); atau tunjukkan Kafka Console dengan filter offset/waktu terbaru |
| P2-4 | Identitas dari header `X-User`/`X-Roles` (sesuai desain POC) di Route yang terbuka: siapa pun yang tahu URL bisa memanggil `POST /api/admin/reset-demo` atau approve konfigurasi dengan header role. Route TechZone terjangkau dari laptop review. | `api/AdminController.java` ketiga service; Route di `deploy/openshift/apps.yaml` | Untuk `onekafalah-demo`: anotasi Route `haproxy.router.openshift.io/ip_whitelist` (IP kantor/lokasi demo) atau header rahasia tambahan khusus `/api/admin/**`; jelaskan di Q&A bahwa produksi memakai SSO (Bab 9) |
| P2-5 | Akses UI belum pernah diuji end-to-end terhadap backend nyata (ws-c hanya diuji dengan MSW mock). Penyimpangan bentuk respons (mis. `levelDibutuhkan`, outbox sertifikat) baru ketahuan di gladi. | `frontend/` (`ws-c`) | Setelah P1-1: satu orang selain pembuat menjalankan seluruh docs/05 di portal dev (DoD "dijalankan orang lain"), catat di `docs/progress/ws-c.md` |
| P2-6 | Contekan S1 di `docs/05-DEMO-SCRIPT.md:31` dan `docs/demo/naskah-demo.html:106,209` menulis Kasus B sesudah perubahan PKS = IJK **24.242.811**; sistem menampilkan **24.242.812**. Rumus docs/01 §5.2 dengan presisi penuh = 24.242.810,85 → 24.242.811 (contekan benar). Penyebab: tarif bulanan dibulatkan ke skala 10 sebelum dikalikan (0,0125/12 → 0,0010416667, +3,3×10⁻¹¹ × Σ outstanding ±2,3×10¹⁰ ≈ +0,8). Tarif 1,5% (/12 tepat) tidak terdampak: A 4.836.520, B 29.091.373, A v2 4.030.434 sama dengan rumus. | `sertifikat-ijk-service/.../domain/ijk/IjkCalculator.java:30` | Perbaiki kode: kalikan `outstanding × tarif` dulu, bagi 12 di akhir (atau skala 20 untuk tarif bulanan), tambah test vector B v2 = 24.242.811 di `IjkCalculatorTest`. Bila tidak sempat sebelum freeze: ubah contekan ke 24.242.812 |

### P3 – catat, perbaiki bila sempat atau untuk produksi

| # | Temuan | File / lokasi | Usulan perbaikan |
|---|---|---|---|
| P3-1 | Validasi body dijalankan sebelum cek role: `POST /api/pks/1/draft` oleh `MAKER_CABANG` dengan body tidak lengkap → 400, bukan 403. | `originasi-service/.../api/PksController.java:54` (`@Valid DraftPksRequest`) | Cek role di awal controller atau dengan interceptor sebelum binding |
| P3-2 | Format nomor di PKS hanya dicek tidak kosong. Draft PKS dengan `formatNomorSertifikat` tanpa `{SEQn}` atau dengan token salah tetap bisa di-approve; error baru muncul saat bayar (sertifikat-ijk `FormatNomor.resolve` → 500). | `originasi-service/.../domain/pks/PksParams.java:148` | Validasi dengan aturan yang sama dengan `FormatNomor` (token `{CABANG}{YYYY}{MM}{SEQn}`, tepat satu SEQ) saat draft → 400 |
| P3-3 | Approve PKS tidak memeriksa versi dasar draft: dua draft dari v1, approve kedua menimpa perubahan draft pertama tanpa peringatan (diff yang dilihat approver dari basis lama). `berlakuMulai` disimpan tetapi versi baru langsung aktif. | `originasi-service/.../app/PksConfigApplier.java:33` (pola sama di matriks) | Simpan `versiDasar` di payload draft; approve → 409 bila versi aktif ≠ versi dasar. Tanggal efektif: dokumentasikan bahwa POC langsung aktif |
| P3-4 | Outbox: `send().get(5 s)` per baris di dalam transaksi yang mengunci batch; tanpa batas percobaan (baris gagal permanen dicoba dan di-log WARN tiap detik); kegagalan satu baris bisa membuat urutan event berubah. | `OutboxPublisher.java:48–77` ketiga service | Hentikan batch pada kegagalan pertama, kolom `percobaan` + status `GAGAL` setelah N kali, log ringkas |
| P3-5 | Panggilan HTTP di dalam transaksi DB: matriks KLAIM (3 s, ber-cache) saat ajukan klaim; info PKS (nama mitra) saat bayar; resolve topic FAH di dalam transaksi outbox. Pool Hikari hanya 5. | `klaim-service/.../app/KlaimService.java:103`, `sertifikat-ijk-service/.../infra/koneksi/PksClient.java`, `FahTopicResolver` | Ambil data remote sebelum transaksi (pola `PermohonanService` originasi) |
| P3-6 | Bila `GET /api/koneksi/FAH_TOPIC/aktif` gagal, jurnal dikirim ke default `fah.jurnal.v1` walau topic aktif `v2` (sesuai docs/02, tetapi diam-diam). | `FahTopicResolver` sertifikat-ijk dan klaim | Pakai nilai cache terakhir yang diketahui sebelum fallback; log WARN |
| P3-7 | Data pribadi di log/DB: klaim mencatat nama terjamin di log INFO; `integration_log` menyimpan body request/response IFG ID dan ODS (NIK, nama). Data dummy, tapi pola ini tidak boleh terbawa ke produksi. | `klaim-service/.../app/SertifikatRefService.java:56`; `integration_log` originasi | Log nomor saja; masking NIK/nama di `integration_log` untuk produksi |
| P3-8 | Kredensial dummy di Git: Secret `onekafalah-db` (`stringData` password `onekafalah`), default `${DB_PASSWORD:onekafalah}` di `application.yml`, API key `demo-bsn-key` di seed. Sesuai POC (dummy, terdokumentasi); tidak ada token/kredensial nyata yang ditemukan. | `deploy/openshift/infra.yaml:21–24`, `application.yml` ketiga service, `V2__seed.sql` | Produksi: Secret dari vault/SealedSecret, tanpa default password |
| P3-9 | Pesan `IntegrasiGagalException` (502) dikirim apa adanya ke klien, termasuk host internal (mis. `wiremock-ifgid:8080`). Berguna untuk demo, tetapi membocorkan topologi. | `originasi-service/.../api/ProblemDetailsHandler.java` (`handleIntegrasiGagal`) | Produksi: pesan generik + detail di `integration_log` (correlation id) |
| P3-10 | Ketidakseragaman kecil kontrak: jumlah `PIUTANG_IJK` diserialisasi `4836520`, `PENERIMAAN_IJK` `4836520.00` (ws-b B3); `nilaiDisetujui` klaim = nilai diajukan (bukan `min(...)` seperti `services/klaim-service/CLAUDE.md`, tetapi sesuai docs/02 §3 dan K06). | `JurnalFah` sertifikat-ijk; `ValidasiKlaimService` | Samakan skala jumlah jurnal (rupiah utuh); selaraskan CLAUDE.md klaim dengan docs/02 |

## Yang sudah baik (diperiksa, tidak ada temuan)

- **Idempotensi consumer**: `processed_event` dicek dan ditulis dalam transaksi yang sama dengan tagihan/`sertifikat_ref`
  dan outbox; tambahan pengaman satu tagihan per `permohonanId` (kolom `UNIQUE`) dan nomor sertifikat yang sudah ada
  tidak ditimpa. Pesan rusak di-log lalu dilewati.
- **Outbox**: `FOR UPDATE SKIP LOCKED`, at-least-once, correlation id diteruskan ke envelope dan header Kafka.
- **Nomor dokumen**: originasi upsert atomik `ON CONFLICT … RETURNING`; sertifikat-ijk dan klaim `SELECT … FOR UPDATE`
  dengan `Propagation.MANDATORY`; urutan per prefix hasil resolve; luapan digit SEQ ditolak. Nomor berisi `/` tidak
  pernah menjadi segmen path (tidak ada `@*Mapping` dengan `{nomor}`); smoke test memakai `?nomor=` ter-encode.
- **Maker-checker**: draft dikunci `PESSIMISTIC_WRITE`; role, pembuat ≠ pemutus, dan status dicek; approve = terapkan +
  audit + outbox `config.changed` dalam satu transaksi. Koneksi hanya bisa di-approve setelah uji sukses ≤ 10 menit.
- **Transaksi**: panggilan IFG ID di luar transaksi; bayar mengunci tagihan (`PESSIMISTIC_WRITE`) → bayar ganda 409;
  Flowable memakai transaksi Spring yang sama dengan data klaim/permohonan.
- **Error handling**: RFC 7807 dengan `correlationId` di ketiga service; 500 tidak membocorkan pesan internal.
- **Actuator**: hanya `health,info` terekspos.

## Urutan kerja yang disarankan (Sabtu–Senin)

1. P1-1 (merge ws-c, `build.sh all` dari `main`, reset + smoke) – hari ini/Sabtu pagi.
2. P1-3 (outbox sertifikat-ijk, ±1 jam termasuk test) → build sertifikat-ijk → smoke.
3. P2-6 (IJK skala tarif bulanan atau contekan), P2-5 uji klik seluruh naskah di portal dev oleh orang kedua; P2-1, P2-2
   bila sempat sebelum Minggu 17.00.
4. Senin sebelum gladi: P2-3 (topic Kafka bersih di `onekafalah-demo`) dan P2-4 (pembatasan akses Route demo).
