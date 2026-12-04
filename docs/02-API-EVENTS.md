# 02 – Kontrak API dan Event

Sumber kebenaran kontrak antarservice. Semua JSON `camelCase`, uang dalam angka (rupiah, tanpa desimal di UI).
Header umum: `X-User`, `X-Roles` (dipisah koma), `X-Correlation-Id`. Error: RFC 7807 (`application/problem+json`).
Setiap service menyediakan Swagger UI di `/swagger-ui.html` dan health di `/actuator/health`.

## 1. originasi-service (8081)

### Konfigurasi – PKS
| Method | Path | Keterangan |
|---|---|---|
| GET | `/api/pks` | Daftar PKS + versi aktif |
| GET | `/api/pks/{pksId}` | Detail + riwayat versi |
| GET | `/api/pks/{pksId}/aktif` | Params versi aktif (dipakai service lain) |
| POST | `/api/pks/{pksId}/draft` | Body `{ "params": {...}, "berlakuMulai": "2026-12-08", "catatan": "..." }` → versi `DRAFT` |
| POST | `/api/konfigurasi/draft/{draftId}/submit` | `DRAFT` → `MENUNGGU_PERSETUJUAN` |
| POST | `/api/konfigurasi/draft/{draftId}/approve` | → `AKTIF`, versi lama `NONAKTIF`, audit + `config.changed` |
| POST | `/api/konfigurasi/draft/{draftId}/reject` | Body opsional `{ "catatan": "..." }` → `DITOLAK` |
| GET | `/api/konfigurasi/draft?status=&tipe=` | Daftar draft (inbox approver), terbaru dulu |
| GET | `/api/konfigurasi/draft/{draftId}` | Detail draft: `payload` dan `sebelum` (untuk diff) |

Pola draft/submit/approve yang sama dipakai untuk matriks dan koneksi (`/api/konfigurasi/draft/...` generik dengan `tipe`).
- Draft PKS: `params` boleh sebagian, digabung di atas params versi aktif lalu divalidasi (kunci tak dikenal → 400).
  `payload` draft = `{ params (lengkap), berlakuMulai, catatan }`; versi baru AKTIF saat approve.
- Draft respons: `{ id, tipe, referensi, status, payload, sebelum, hasilUji, dibuatOleh, dibuatPada, diputusOleh, diputusPada, catatan }`.
- Buat draft/submit: role `ADMIN_KONFIGURASI`; approve/reject: role `APPROVER_KONFIGURASI` dan bukan pembuat draft
  (maker-checker) → selain itu **403**. Status draft tidak sesuai (approve/reject butuh `MENUNGGU_PERSETUJUAN`,
  submit butuh `DRAFT`) → **409**.

### Konfigurasi – Matriks kewenangan
| GET | `/api/matriks?proses=PENJAMINAN\|KLAIM` | Baris aktif |
| POST | `/api/matriks/draft` | Body `{ "proses": "PENJAMINAN", "baris": [{ "level": 3, "jabatan": "KEPALA_WILAYAH", "nilaiMin": 150000000 }], "catatan": "..." }` – `baris` digabung per `level` di atas baris aktif |
| GET | `/api/matriks/levels?proses=PENJAMINAN&nilai=225000000` | Level yang dibutuhkan `[{level, jabatan, nilaiMin}]` (dipakai klaim-service) |

### Konfigurasi – Connection Registry
| GET | `/api/koneksi` | Semua koneksi + draft |
| GET | `/api/koneksi/{kode}/aktif` | Koneksi aktif (tanpa secret) – dipakai service lain; minimal `{ kode, tipe, url, versi }` (untuk `KAFKA_TOPIC`, `url` = nama topic) |
| POST | `/api/koneksi/{kode}/draft` | Body `{ "url": "...", "username": "...", "secretRef": "ODS_PASSWORD", "timeoutMs": 3000, "retry": 2 }` |
| POST | `/api/koneksi/draft/{draftId}/test` | Hasil `{ "sukses": true, "latencyMs": 42, "pesan": "OK" }`, disimpan di draft |
| POST | `/api/konfigurasi/draft/{draftId}/approve` | Ditolak (409) bila test terakhir tidak sukses |

Detail tambahan Connection Registry (ditambahkan di A5):
- `GET /api/koneksi`: `[{ kode, nama, tipe, url, username, secretRef, timeoutMs, retry, status: "AKTIF", versi, diubahOleh,
  diubahPada, draftId, draftStatus, testTerakhir, draft: [Draft respons] }]` – `draft` = draft yang belum diputus
  (`DRAFT`/`MENUNGGU_PERSETUJUAN`); `draftId`/`draftStatus`/`testTerakhir` = draft terbuka terbaru (atau `null`).
- `GET /api/koneksi/{kode}/aktif`: `{ kode, nama, tipe, url, timeoutMs, retry, versi }`; kode tak terdaftar → 404.
- Draft koneksi: semua field body opsional, field kosong diambil dari koneksi aktif; respons 201 = Draft respons (`tipe`
  `KONEKSI`, `referensi` = kode). Validasi → 400: `REST` URL http/https; `DATABASE` hanya `jdbc:postgresql://host:port/db`,
  `username` wajib, `secretRef` harus env var yang diizinkan (`onekafalah.koneksi.secret-refs`, default `ODS_PASSWORD`);
  `KAFKA_TOPIC` nama topic `[A-Za-z0-9._-]`; `timeoutMs` 100–60000; `retry` 0–5.
- Test koneksi: role `ADMIN_KONFIGURASI` atau `APPROVER_KONFIGURASI` (selain itu 403), draft berstatus `DRAFT` atau
  `MENUNGGU_PERSETUJUAN` (sudah diputus → 409). Test gagal tetap 200 dengan `sukses: false`. Setiap test menulis
  `audit_trail` (aksi `TEST_KONEKSI`) dan satu baris `integration_log` (`metode` `GET` / `JDBC` / `DESCRIBE` / `CREATE`).
- Approve koneksi: versi lama disimpan di `connection_registry_riwayat`, `versi` + 1, cache dikosongkan setelah commit;
  untuk `ODS_SOURCE` pool ODS dibangun ulang dan pool lama ditutup.

### Penjaminan
| POST | `/api/permohonan/preview` | Hitung tanpa simpan (memanggil `sertifikat-ijk /api/ijk/hitung` dengan params PKS aktif). Body = request permohonan (wajib `pksId, plafond, tenorBulan`; `marginPerTahun` wajib bila PKS OUTSTANDING/ANUITAS → selain itu 400). Response = respons `/api/ijk/hitung` + `pksId, nomorPks, pksVersi, jenis (CAC/CBC), plafond, tenorBulan`; engine tak terjangkau → 502 |
| POST | `/api/permohonan` | Submit (web), 201. Tanpa `X-User` → 401. IFG ID gagal → 502 (tidak ada yang disimpan) |
| POST | `/api/h2h/v1/permohonan` | Submit H2H, header `X-API-Key: demo-bsn-key` (= `mitra.api_key`); key salah → 401, PKS bukan milik mitra → 403 |
| GET | `/api/permohonan?status=` | Daftar |
| GET | `/api/permohonan/{id}` | Detail + hasil rules + riwayat persetujuan |
| GET | `/api/tugas?role=` | Inbox tugas Flowable untuk role |
| POST | `/api/tugas/{taskId}/selesai` | Body `{ "keputusan": "SETUJU\|TOLAK", "catatan": "..." }` |

Request permohonan:
```json
{ "pksId": 1, "nik": "3273011505850001", "namaTerjamin": "Ahmad Fauzi", "plafond": 300000000,
  "tenorBulan": 24, "marginPerTahun": 0.10, "tanggalAkad": "2026-12-08", "asalData": "BARU", "kodeCabang": "JKT" }
```
Response (ringkas):
```json
{ "id": 12, "nomor": "PRM/JKT/2026/000012", "status": "DISETUJUI", "jenis": "CAC", "cif": "CIF-A-20261208-0001",
  "nilaiPenjaminan": 225000000, "ijk": 4836520, "serviceCharge": 4896520,
  "hasilRules": [{ "kode": "R06", "lulus": true, "pesan": "Plafond ≤ batas CAC → CAC" }], "pksVersi": 1 }
```
`hasilRules` selalu berisi R01–R06 (lulus/gagal, urut kode). Nomor `PRM/{CABANG}/{YYYY}/{SEQ6}`. Event `penjaminan.disetujui` (key = `permohonanId`) hanya untuk status `DISETUJUI`.

- `POST /api/permohonan/preview`: `nik`/`namaTerjamin` boleh kosong (diabaikan); validasi dan response lihat tabel di atas.
- `GET /api/permohonan` (daftar, terbaru dulu): field response permohonan tanpa `riwayatPersetujuan`/`levelDibutuhkan`.
- `GET /api/permohonan/{id}`: response permohonan lengkap (juga `pksId, nomorPks, kanal, kodeCabang, asalData, nik,
  namaTerjamin, plafond, tenorBulan, marginPerTahun, tanggalAkad, biayaMeterai, biayaAdministrasi, dibuatOleh, dibuatPada`) +
  `riwayatPersetujuan: [{ level, jabatan, keputusan, catatan, diputusOleh, diputusPada }]` (tabel `persetujuan`) +
  `levelDibutuhkan: [{ level, jabatan, nilaiMin }]` (hanya CBC; level yang dihitung saat proses dimulai).
- `POST /api/tugas/{taskId}/selesai` → `{ taskId, permohonanId, status }` (status permohonan setelah keputusan). Role user
  harus sama dengan `jabatan` tugas → selain itu 403; `TOLAK` tanpa catatan → 400.

### Lain-lain
| GET | `/api/ods/nasabah?nik=` | Baca dari koneksi `ODS_SOURCE` aktif; response menyertakan `sumber` (nama database) |
| GET | `/api/audit?entitas=&entitasId=` | Audit trail |
| GET | `/api/integration-log?kode=&limit=50` | Log integrasi per percobaan, terbaru dulu: `[{id, kodeKoneksi, endpoint, metode, requestBody, responseBody, httpStatus, sukses, latencyMs, correlationId, waktu}]` |
| POST | `/api/ifgid/cif` | Uji pembentukan CIF lewat koneksi `IFG_ID` aktif. Body `{ "nik", "nama" }` → `{ cif, sumber, endpoint }`; gagal setelah retry → 502 |

`GET /api/audit` (tambahan A6): filter opsional `entitas`, `entitasId`, `aksi`, `user`; paging `page` (mulai 0, default 0)
dan `size` (default 50, maks 200); urut terbaru dulu. Respons array `[{id, entitas, entitasId, aksi, user, sebelum, sesudah,
correlationId, waktu}]`; total baris di header `X-Total-Count`.
`GET /api/integration-log` (tambahan A6): filter opsional `sukses` (true/false) dan `correlationId`, paging `page` (mulai 0;
`limit` = ukuran halaman); respons tetap array, total baris di header `X-Total-Count`.

`GET /api/ods/nasabah` (tambahan A5): tanpa `nik` → semua baris, urut NIK; `nik` bukan 16 digit → 400; ODS tak terbaca
setelah retry → 502. `outstanding` dalam rupiah utuh. Setiap query menulis `integration_log` (`kodeKoneksi` `ODS_SOURCE`,
`metode` `SQL`).

IFG ID (WireMock): `POST {IFG_ID}/ifgid/v1/cif` body `{ "nik": "...", "nama": "..." }` → `{ "cif": "CIF-A-...", "sumber": "IFG-ID-A" }`.
Endpoint B mengembalikan prefix `CIF-B-` dan `"sumber": "IFG-ID-B"`. Health: `GET {IFG_ID}/health`.
Client IFG ID membaca `url`, `timeoutMs`, `retry` (= jumlah ulang setelah percobaan pertama; hanya untuk error jaringan/timeout/5xx) dari registry tiap panggilan; satu baris `integration_log` per percobaan.

## 2. sertifikat-ijk-service (8082)
| Method | Path | Keterangan |
|---|---|---|
| POST | `/api/ijk/hitung` | Stateless. Body di bawah |
| GET | `/api/tagihan-ijk?status=` | Daftar tagihan |
| POST | `/api/tagihan-ijk/{id}/bayar` | Simulasi IFG Pay → LUNAS → terbitkan sertifikat. Respons `{ tagihanId, status, referensiBayar, nomorSertifikat }`; 404 bila tidak ada, 409 bila sudah `LUNAS` |
| GET | `/api/sertifikat?nik=` | Daftar (terbaru dulu; `nik` opsional). Item = objek detail |
| GET | `/api/sertifikat/detail?nomor=` / `/api/sertifikat/{id}` | Detail lewat nomor (query) atau `id` numerik; 404 bila tidak ada |
| GET | `/api/sertifikat/pdf?nomor=` / `/api/sertifikat/{id}/pdf` | PDF Sertifikat Kafalah (`application/pdf`, `inline`), dirender saat diminta |
| GET | `/api/outbox` | Event yang sudah dipublikasikan (untuk layar monitor) |

Nomor sertifikat berisi `/` (mis. `SK/JKT/202612/000001`) sehingga **tidak pernah** dilewatkan sebagai segmen path:
Tomcat menolak `%2F` (400) dan nginx men-decode-nya. Pakai `?nomor=` (URL-encoded) atau `id`.
Detail sertifikat: `{ id, nomor, permohonanId, nomorPermohonan, pksId, pksVersi, nomorPks, namaMitra, kodeCabang,
asalData, nik, nama, cif, plafond, coverage, nilaiPenjaminan, tenorBulan, tanggalMulai, tanggalAkhir, ijk, statusIjk,
status, klaimParams, diterbitkanPada }` (`nama` = nama terjamin, `namaMitra` = makful lahu).
Nomor terbit dari `formatNomorSertifikat` PKS (token `{CABANG} {YYYY} {MM} {SEQn}`); urutan per prefix hasil resolve
(mis. `SK/JKT/202612/`) di tabel `nomor_urut`.

`/api/ijk/hitung` request/response:
```json
{ "plafond": 300000000, "tenorBulan": 24, "marginPerTahun": 0.10,
  "params": { "coverage": 0.75, "metodeIjk": "OUTSTANDING", "skemaAngsuran": "ANUITAS", "tarifIjkPerTahun": 0.015,
              "biayaMeterai": 10000, "biayaAdministrasi": 50000 } }
```
```json
{ "nilaiPenjaminan": 225000000, "ijk": 4836520, "biayaMeterai": 10000, "biayaAdministrasi": 50000,
  "serviceCharge": 4896520, "jadwal": [{ "bulan": 1, "outstandingAwal": 300000000, "ijkBulan": 375000 }] }
```
Tagihan dibuat dari `penjaminan.disetujui` (idempoten per `eventId`, satu tagihan per `permohonanId`):
`totalTagihan = ijk + biayaMeterai + biayaAdministrasi` (= service charge), status `BELUM_BAYAR`.

`params.skemaAngsuran` wajib bila `metodeIjk = OUTSTANDING`; `marginPerTahun` wajib bila skema `ANUITAS` (selain itu 400 problem+json).
Nominal hasil dalam rupiah utuh; baris `jadwal` dibulatkan untuk tampilan, `ijk` = jumlah nilai bulanan sebelum dibulatkan.

## 3. klaim-service (8083)
| Method | Path | Keterangan |
|---|---|---|
| GET | `/api/sertifikat-ref?nik=&nomor=` | Cache sertifikat (dari event) |
| POST | `/api/klaim/validasi` | Dry-run validasi → checklist K01–K06 |
| POST | `/api/klaim` | Submit; lulus → mulai Flowable `persetujuanKlaim` |
| GET | `/api/klaim` / `/api/klaim/{id}` | Daftar / detail |
| GET | `/api/tugas?role=` / POST `/api/tugas/{taskId}/selesai` | Inbox klaim |
| GET | `/api/klaim/{id}/sk-pdf` | PDF SK Klaim |
| GET | `/api/outbox` | Event terpublikasi |

Request klaim:
```json
{ "nomorSertifikat": "SK/JKT/202411/000101", "kolektibilitas": 3, "hariTunggakan": 95,
  "tanggalWanprestasi": "2026-12-03", "outstandingPokok": 240000000, "nilaiDiajukan": 180000000 }
```

`GET /api/sertifikat-ref`: tanpa parameter = semua (terbaru dulu); `nomor` (URL-encoded, berisi `/`) dan/atau `nik`
menyaring. Item: `{ nomor, nik, nama, kodeCabang, asalData, nilaiPenjaminan, coverage, tanggalMulai, tanggalAkhir,
statusIjk, status, klaimParams, diperbaruiPada }` (`nama` = nama terjamin; `status` `AKTIF`/`KLAIM`). Diisi dari
`sertifikat.terbit` (idempoten per `eventId`; nomor yang sudah ada tidak ditimpa) + seed `SK/JKT/202411/000101`.

`POST /api/klaim/validasi`: 404 bila sertifikat tidak ada di `sertifikat-ref`, 400 bila body tidak valid
(`kolektibilitas` 1–5, `hariTunggakan` ≥ 0, `outstandingPokok`/`nilaiDiajukan` > 0). Ambang K03–K05 dari
`klaimParams` sertifikat; tanggal pengajuan = hari ini (WIB). `checklist` selalu K01–K06 urut kode;
`nilaiDisetujui` = `nilaiDiajukan` (dibulatkan ke rupiah) bila semua lulus, selain itu `null`.

`POST /api/klaim` → 201, objek klaim: `{ id, nomor, nomorSertifikat, status, kolektibilitas, hariTunggakan,
tanggalWanprestasi, outstandingPokok, nilaiDiajukan, nilaiDisetujui, nomorSk, checklist, riwayatPersetujuan[{level,
jabatan, keputusan, catatan, diputusOleh, diputusPada}], dibuatOleh, dibuatPada }` (sama untuk `GET /api/klaim` dan
`/{id}`). Nomor klaim `KLM/{CABANG}/{YYYY}/{SEQ5}` (`onekafalah.klaim.format-nomor`, bukan parameter PKS). Gagal
validasi → disimpan `DITOLAK_SISTEM` tanpa proses; lulus → `MENUNGGU_PERSETUJUAN`, level dari
`GET originasi /api/matriks/levels?proses=KLAIM&nilai={nilaiDisetujui}` (cache, dibuang saat `config.changed` MATRIKS).
401 tanpa `X-User`; 409 bila sertifikat sudah punya klaim `MENUNGGU_PERSETUJUAN`; 503 bila matriks tidak terbaca
(tidak ada yang tersimpan).
`GET /api/tugas` (klaim) item: `{ taskId, klaimId, nomorKlaim, level, jabatan, nilaiKlaim, dibuatPada }`; tanpa `role`
dipakai role pertama dari `X-Roles`. `POST /api/tugas/{taskId}/selesai` body `{ "keputusan": "SETUJU|TOLAK",
"catatan": "..." }` → `{ taskId, klaimId, nomorKlaim, level, jabatan, keputusan, statusKlaim, prosesSelesai, nomorSk }`;
403 bila role ≠ `jabatan` tugas, 400 bila `TOLAK` tanpa catatan, 404 bila tugas tidak ada, 409 bila klaim tidak
`MENUNGGU_PERSETUJUAN`. Disetujui di level terakhir → `DISETUJUI`, nomor SK dari `formatNomorSkKlaim` snapshot
sertifikat (urutan per prefix di `nomor_urut`), `sertifikat-ref` → `KLAIM`, jurnal `UTANG_KLAIM` (referensi = nomor
klaim, jumlah = `nilaiDisetujui`) ke topic FAH aktif. Setiap pengajuan/keputusan menulis `audit_trail`.
`GET /api/klaim/{id}/sk-pdf` → `application/pdf` (`inline`), dirender saat diminta; 409 bila klaim belum `DISETUJUI`.
`GET /api/outbox` (klaim) → 100 event `TERKIRIM` terbaru: envelope §4 + `topic` Kafka sebenarnya.

## 4. Event Kafka
Envelope semua event:
```json
{ "eventId": "uuid", "eventType": "PenjaminanDisetujui", "version": 1, "occurredAt": "2026-12-08T09:30:00+07:00",
  "source": "originasi-service", "correlationId": "uuid", "data": { } }
```

| Topic | Producer | Consumer | `data` |
|---|---|---|---|
| `penjaminan.disetujui` | originasi | sertifikat-ijk | permohonanId, nomorPermohonan, pksId, pksVersi, jenis, kodeCabang, asalData, terjamin {nik, nama, cif}, plafond, tenorBulan, coverage, nilaiPenjaminan, ijk, biayaMeterai, biayaAdministrasi, tanggalMulai, tanggalAkhir, formatNomorSertifikat, klaimParams {minKolektibilitasKlaim, minHariTunggakanKlaim, daluwarsaKlaimHari, formatNomorSkKlaim} |
| `sertifikat.terbit` | sertifikat-ijk | klaim | nomorSertifikat, permohonanId, nik, nama, kodeCabang, asalData, nilaiPenjaminan, coverage, tanggalMulai, tanggalAkhir, statusIjk, klaimParams |
| `config.changed` | originasi | semua | tipe (PKS/MATRIKS/KONEKSI), kode (pksId sebagai string / proses / kode koneksi), versi. Key Kafka `tipe:kode` |
| **topic FAH aktif** (`FAH_TOPIC`, seed `fah.jurnal.v1`) | sertifikat-ijk, klaim | FAH (disimulasikan, dilihat di Kafka Console) | jenisTransaksi (`PIUTANG_IJK`/`PENERIMAAN_IJK`/`UTANG_KLAIM`), referensi, tanggal, asalData, baris [{coa, posisi D/K, jumlah}] |

Event jurnal: `eventType` `JurnalFah`, key Kafka = `referensi` (nomor permohonan / sertifikat / klaim). `baris` selalu
satu D dan satu K dengan jumlah sama, tiap baris `{coa, namaAkun, posisi, jumlah}`. Jumlah `PIUTANG_IJK` dan
`PENERIMAAN_IJK` = `ijk` (tanpa meterai dan administrasi). Topic dibaca dari registry saat publish; bila
`GET /api/koneksi/FAH_TOPIC/aktif` gagal (404/timeout), producer memakai default `fah.jurnal.v1` dari `application.yml`.

Mapping COA (dummy, di `application.yml` masing-masing):
| Jenis | Debit | Kredit |
|---|---|---|
| PIUTANG_IJK | 1.1.3.01 Piutang IJK | 2.1.5.01 Pendapatan IJK Ditangguhkan |
| PENERIMAAN_IJK | 1.1.1.02 Bank | 1.1.3.01 Piutang IJK |
| UTANG_KLAIM | 5.1.1.01 Beban Klaim | 2.1.2.01 Utang Klaim |

## 5. Field respons yang wajib ada (dipakai `scripts/smoke-test.sh` dan frontend)
| Endpoint | Field minimal |
|---|---|
| `POST /api/permohonan` (originasi) | `id, nomor, status, jenis, cif, cifSumber, nilaiPenjaminan, ijk, serviceCharge, hasilRules[{kode,lulus,pesan}], pksVersi` |
| `POST /api/permohonan/preview` | `nilaiPenjaminan, ijk, biayaMeterai, biayaAdministrasi, serviceCharge, jadwal, jenis, pksVersi` |
| `GET /api/permohonan/{id}` | field `POST /api/permohonan` + `namaTerjamin, nik, plafond, riwayatPersetujuan[{level, jabatan, keputusan, catatan, diputusOleh, diputusPada}]` |
| `GET /api/tugas` (originasi) | `[{taskId, permohonanId, nomorPermohonan, level, jabatan, nilaiPenjaminan, dibuatPada}]` |
| `GET /api/ods/nasabah` | `{sumber, data:[{nik, nama, produk, nomorSertifikat, outstanding, kolektibilitas, asalData}]}` |
| `POST /api/koneksi/draft/{id}/test` | `{sukses, latencyMs, pesan, diujiPada}` |
| `GET /api/tagihan-ijk` | `[{id, permohonanId, nomorPermohonan, namaTerjamin, totalTagihan, status}]` |
| `POST /api/tagihan-ijk/{id}/bayar` | `{tagihanId, status, nomorSertifikat}` |
| `POST /api/klaim/validasi` | `{lulus, nilaiDisetujui, checklist:[{kode, lulus, pesan}]}` |
| `POST /api/klaim` / `GET /api/klaim/{id}` | `id, nomor, status, nilaiDisetujui, nomorSk, checklist` |
| `GET /api/tugas` (klaim) | `[{taskId, klaimId, nomorKlaim, level, jabatan, nilaiKlaim}]` |

## 6. Admin (hanya profil `docker`/`demo`)
`POST /api/admin/reset-demo` di ketiga service: hapus data transaksi dan process instance Flowable, kembalikan
konfigurasi ke seed (originasi), lalu terbitkan `config.changed`. Dipakai `scripts/reset-demo.sh`.
