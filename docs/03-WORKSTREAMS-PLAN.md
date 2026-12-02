# 03 – Rencana Kerja dan Pembagian Workstream

Tim: Andhika (lead + WS-C) dan 1–2 developer (WS-A, WS-B). Jika hanya 1 developer: dia pegang WS-A, Andhika
memegang WS-C, dan WS-B dibagi (sertifikat-ijk ke developer, klaim ke Andhika setelah proposal terkirim Jumat).

## Workstream
| WS | Pemilik | Lingkup | Folder |
|---|---|---|---|
| WS-0 | Andhika | Repo, preflight + bootstrap OpenShift, seed, kontrak (hari 1 pagi) | `deploy/openshift/`, `infra/`, `docs/`, `scripts/` |
| WS-A | Developer 1 | originasi-service: konfigurasi PKS + matriks + Connection Registry, permohonan, Drools, Flowable, IFG ID, ODS, audit | `services/originasi-service` |
| WS-B | Developer 2 | sertifikat-ijk-service (engine IJK, tagihan, sertifikat PDF, jurnal) lalu klaim-service | `services/sertifikat-ijk-service`, `services/klaim-service` |
| WS-C | Andhika | Frontend React, smoke test, reset demo, promosi ke `onekafalah-demo`, naskah demo, video cadangan | `frontend/`, `scripts/`, `docs/05` |

Ketergantungan: kontrak `docs/02` dan skema Flyway sudah final di kit ini, jadi WS-A/B/C bisa paralel sejak hari 1.
Frontend memakai mock (MSW) sampai endpoint nyata ter-deploy di `onekafalah-dev`. Semua berjalan di OpenShift kantor
(laptop tanpa Docker): panduan `docs/06-OPENSHIFT.md`.

## Jadwal (demo Selasa 8 Des) – runtime OpenShift, mulai Kamis
| Hari | WS-A originasi | WS-B sertifikat-ijk / klaim | WS-C frontend & demo | Checkpoint 17.00 |
|---|---|---|---|---|
| Kam 3 Des | 0.3–0.4 kerangka + deploy; CRUD PKS & matriks (read), audit | 0.3–0.4 kerangka + deploy; engine IJK + unit test vector | Pagi: 0.1–0.2 preflight + bootstrap `onekafalah-dev`; shell UI + login role switcher (MSW) | 3 service `/actuator/health` UP lewat Route dev |
| Jum 4 Des | Permohonan + Drools R01–R06 + IFG ID + preview | Konsumsi `penjaminan.disetujui`, tagihan, bayar | Form permohonan + preview IJK, daftar, detail (Andhika: submit proposal) | UC1 CAC jalan via API di dev |
| Sab 5 Des | Flowable CBC + inbox + maker-checker konfigurasi | Sertifikat PDF + nomor format PKS + jurnal FAH | Inbox persetujuan, sertifikat + PDF, layar konfigurasi | **UC1 CAC & CBC end-to-end dari UI** |
| Min 6 Des | Connection Registry: test, approve, runtime switch IFG ID & ODS; `config.changed` | klaim-service: cache sertifikat, Drools K01–K06, Flowable, SK PDF | Klaim, monitor (audit, integrasi, event), smoke test | S2 + S3 + UC2 end-to-end; smoke test hijau |
| Sen 7 Des | Bug fix s.d. 12.00 | Bug fix s.d. 12.00 | **Code freeze 12.00** → `promote-demo.sh`, D2, **gladi 2×**, video cadangan, uji akses dari luar kantor | `onekafalah-demo` stabil, smoke test hijau |

Catatan: start mundur satu hari dari rencana awal (Rabu terpakai untuk persiapan OpenShift). Fallback UC2 di bawah
berlaku bila Minggu 17.00 belum hijau.

## Definition of Done per fitur
- Endpoint sesuai `docs/02`, terdokumentasi di Swagger, ada unit test untuk logika (IJK, rules, matriks).
- Tercatat di audit trail (konfigurasi dan keputusan) dan log membawa correlation id.
- Jalan di `onekafalah-dev` (di-deploy dengan `scripts/ocp/build.sh`), bukan hanya di IDE.
- Langkah terkait di `docs/05-DEMO-SCRIPT.md` berhasil dijalankan orang lain.

## Cara kerja dengan Claude Code (VS Code)
- Setiap developer membuka **root repo** di VS Code, lalu menjalankan Claude Code dari folder service-nya
  (CLAUDE.md root + CLAUDE.md service otomatis terbaca).
- Pakai prompt berurutan di `docs/04-PROMPTS.md`. Untuk prompt besar: aktifkan Plan Mode dulu, review rencana, baru eksekusi.
- Satu prompt = satu commit + deploy ke `onekafalah-dev`. Branch per workstream (`ws-a/originasi`,
  `ws-b/sertifikat-klaim`, `ws-c/frontend`); hanya pemilik layanan yang men-deploy layanannya ke dev.
  Merge ke `main` setiap checkpoint 17.00, lalu `scripts/ocp/build.sh all` dari `main` + smoke test.
- Jika kontrak berubah, ubah `docs/02` di commit yang sama dan kabari tim.

## Risiko dan fallback
| Risiko | Fallback (putuskan paling lambat Jumat 12.00) |
|---|---|
| Integrasi Flowable memakan waktu | Tetap Flowable tapi BPMN sederhana (satu user task multi-instance); jangan pakai form Flowable |
| Drools lambat di-setup | Kie `KieHelper` dengan DRL dari classpath; tanpa KJAR/kmodule kompleks |
| JasperReports bermasalah di container | Pakai font bawaan (DejaVu) dan template sederhana; uji di container sejak Jumat |
| Kapasitas cluster kantor / OOMKilled | Request kecil sudah di manifest (±2,2 GiB per project); cek `oc adm top pods`; naikkan limit layanan yang OOM; outbox tetap mencatat sehingga monitor event bisa ditunjukkan tanpa Kafka Console |
| UC2 belum selesai Minggu | Demo fokus UC1 + konfigurasi (S1–S3); UC2 ditunjukkan via API/Swagger |
| Akses jaringan ke OpenShift kantor dari lokasi demo | Putuskan jalur akses (VPN / Route publik / presentasi jarak jauh) paling lambat Kamis; uji Senin dari luar kantor; video cadangan; laptop kedua cukup browser |
| Cluster tidak bisa menarik image dari internet | `oc image mirror` dari laptop (docs/06 §9); image disimpan di ImageStream lokal sehingga demo tidak bergantung internet |
