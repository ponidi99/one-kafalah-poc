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
