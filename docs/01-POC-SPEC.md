# 01 – Spesifikasi POC One Kafalah

Acuan: Proposal Teknis Bab 13 (Rencana Demo/POC), Bab 9 (arsitektur), RKS Lampiran A (BRD v2.0.0) Bab 5, 7, 8.

## 1. Tujuan dan kriteria sukses
| # | Yang dibuktikan | Kriteria sukses (saat demo) |
|---|---|---|
| S1 | UC1 berjalan end-to-end | Permohonan CAC dan CBC sampai Sertifikat Kafalah PDF terbit, event jurnal terlihat di Kafka Console |
| S2 | Modul dapat dikonfigurasi | Ubah parameter PKS → preview IJK/jenis CAC-CBC berubah tanpa ubah kode; ubah matriks kewenangan → jumlah level persetujuan berubah |
| S3 | Koneksi dapat dikonfigurasi | Ganti endpoint IFG ID (A→B) dan koneksi ODS (ods_jpas→ods_jamsyar) dari Connection Registry: test koneksi, approve, langsung dipakai tanpa restart, tercatat di audit trail dan integration log |
| S4 | UC2 berjalan end-to-end | Klaim atas sertifikat: validasi otomatis (gagal lalu lolos), pemrakarsa → pemutus, SK Klaim PDF, event jurnal utang klaim |

Prioritas: **S1 + S2 + S3 = wajib**, S4 = sangat diharapkan (IFG menilai minimal 1 use case sukses).

## 2. Di luar lingkup POC
SSO/IdP (diganti role switcher), H2H security penuh (cukup API key), multi-entitas, reasuransi, subrogasi, laporan,
migrasi data, deployment ke platform Kubernetes IFG (OpenShift atau distribusi lain), HA. Disebutkan secara lisan sebagai bagian solusi penuh (Proposal Teknis Bab 9).

## 3. Pengguna dan peran (role switcher di halaman login)
| User | Role | Dipakai di |
|---|---|---|
| `mitra.bsn` | `MITRA` | Input permohonan dari Portal Mitra (Bank Syariah Nusantara – dummy) |
| `maker.jkt` | `MAKER_CABANG` | Input permohonan internal, input klaim |
| `checker.jkt` | `CHECKER_CABANG` | Level 1 persetujuan penjaminan CBC |
| `kacab.jkt` | `KEPALA_CABANG` | Level 2 persetujuan penjaminan CBC |
| `kawil.jabar` | `KEPALA_WILAYAH` | Level 3 (nilai penjaminan > ambang) |
| `direksi` | `DIREKSI` | Level 4 (nilai penjaminan > ambang) |
| `pemrakarsa.klaim` | `PEMRAKARSA_KLAIM` | Klaim level 1 |
| `pemutus.cabang` | `PEMUTUS_CABANG` | Klaim level 2 |
| `pemutus.wilayah` | `PEMUTUS_WILAYAH` | Klaim level 3 (nilai klaim > ambang) |
| `admin.konfig` | `ADMIN_KONFIGURASI` | Maker konfigurasi (PKS, matriks, koneksi) |
| `approver.konfig` | `APPROVER_KONFIGURASI` | Checker/approver konfigurasi |

## 4. Alur use case

### UC1 – Permohonan penjaminan s.d. Sertifikat Kafalah
1. Input permohonan (Portal Mitra atau internal; atau H2H `POST /api/h2h/v1/permohonan`): PKS, NIK & nama terjamin,
   plafond, tenor (bulan), margin (% p.a., untuk skema outstanding), tanggal akad, asal data (BARU/EX_JPAS/EX_JSR).
2. **Preview** (sebelum submit) memanggil `sertifikat-ijk-service /api/ijk/hitung` dengan snapshot parameter PKS aktif →
   tampil IJK, nilai penjaminan, biaya meterai & administrasi, service charge, jadwal outstanding (opsional).
3. Submit → originasi:
   a. Resolve CIF ke **IFG ID** (REST via Connection Registry `IFG_ID`) → simpan CIF + catat integration log.
   b. Jalankan **Drools** `permohonan.drl` dengan fakta `Permohonan` + `PksParams` → hasil: daftar pelanggaran (REJECT) dan
      keputusan jenis `CAC`/`CBC`.
   c. Cek **SHS/blacklist** (tabel `blacklist_shs`): NIK dengan Saldo Hak Subrogasi belum lunas → REJECT.
   d. Jika REJECT → status `DITOLAK_SISTEM` dengan alasan. Jika `CAC` → `DISETUJUI` otomatis.
      Jika `CBC` → mulai proses Flowable `persetujuanPenjaminan` dengan daftar level dari matriks kewenangan (§6.2).
4. Persetujuan berjenjang (inbox per role): setujui / tolak / kembalikan dengan catatan. Semua keputusan → audit trail.
5. Saat `DISETUJUI` → outbox `penjaminan.disetujui` (Kafka).
6. sertifikat-ijk-service konsumsi event → buat **tagihan IJK** (`BELUM_BAYAR`) + jurnal `PIUTANG_IJK` ke FAH.
7. User klik **"Konfirmasi Bayar (simulasi IFG Pay)"** → tagihan `LUNAS` → **terbitkan Sertifikat Kafalah** (nomor dari
   format PKS, PDF JasperReports) → outbox `sertifikat.terbit` + jurnal `PENERIMAAN_IJK`.
8. Frontend menampilkan sertifikat + tombol unduh PDF; Kafka Console menampilkan event di topic FAH aktif.

### UC2 – Klaim
1. Input klaim: nomor sertifikat, kolektibilitas (1–5), hari tunggakan, tanggal wanprestasi, outstanding pokok,
   nilai klaim diajukan.
2. **Validasi otomatis** (Drools `klaim.drl`, data sertifikat dari cache `sertifikat_ref` yang diisi event
   `sertifikat.terbit`): sertifikat AKTIF, IJK LUNAS, kolektibilitas ≥ minimal PKS, hari tunggakan ≥ minimal PKS,
   pengajuan ≤ daluwarsa (hari sejak wanprestasi), nilai klaim ≤ batas maksimal. Tampilkan checklist lulus/gagal.
3. Lulus → proses Flowable `persetujuanKlaim`: `PEMRAKARSA_KLAIM` → pemutus sesuai matriks KLAIM (§6.2).
4. Disetujui → **SK Klaim PDF** (nomor dari format PKS) → outbox jurnal `UTANG_KLAIM` ke FAH; sertifikat_ref status `KLAIM`.

## 5. Aturan bisnis dan perhitungan

### 5.1 Parameter PKS (JSONB `pks_versi.params`, berversi dengan `berlaku_mulai`)
| Kunci | Contoh PKS-001 | Arti |
|---|---|---|
| `jenisPengajuan` | `["CAC","CBC"]` | Jenis yang diizinkan |
| `batasPlafonCac` | 500000000 | Plafond ≤ nilai ini → CAC (bila CAC diizinkan) |
| `coverage` | 0.75 | Nilai penjaminan = plafond × coverage |
| `metodeIjk` | `OUTSTANDING` | `PLAFOND` atau `OUTSTANDING` |
| `skemaAngsuran` | `ANUITAS` | `FLAT`, `EFEKTIF`, `ANUITAS` (untuk metode OUTSTANDING) |
| `tarifIjkPerTahun` | 0.015 | Tarif IJK per tahun |
| `minPlafond` / `maxPlafond` | 10000000 / 5000000000 | Rentang plafond |
| `maxTenorBulan` | 60 | Maksimal tenor (POJK 11, produk non-program) |
| `uclKuota` | 50000000000 | Kuota UCL (total nilai penjaminan aktif PKS) |
| `biayaMeterai` / `biayaAdministrasi` | 10000 / 50000 | Biaya |
| `minKolektibilitasKlaim` | 3 | Klaim minimal kolektibilitas |
| `minHariTunggakanKlaim` | 90 | Klaim minimal hari tunggakan |
| `daluwarsaKlaimHari` | 180 | Batas hari sejak wanprestasi untuk mengajukan klaim |
| `formatNomorSertifikat` | `SK/{CABANG}/{YYYY}{MM}/{SEQ6}` | Penomoran sertifikat |
| `formatNomorSkKlaim` | `SKK/{CABANG}/{YYYY}/{SEQ5}` | Penomoran SK klaim |

Perubahan parameter = buat **versi draft** → submit → approve (maker-checker) → versi `AKTIF`, versi lama `NONAKTIF`.
Permohonan menyimpan `pks_versi_id`; sertifikat dan klaim memakai snapshot versi saat permohonan (berlaku per tanggal efektif).

### 5.2 Perhitungan IJK (`sertifikat-ijk-service`, stateless)
- `nilaiPenjaminan = plafond × coverage`
- `PLAFOND`: `ijk = plafond × tarif × tenor / 12`
- `OUTSTANDING`: `ijk = Σ(m=1..n) outstandingAwal_m × tarif / 12`
  - `FLAT` dan `EFEKTIF`: pokok lurus → `outstandingAwal_m = plafond × (1 − (m−1)/n)`
  - `ANUITAS`: `r = margin/12`, `angsuran = P·r / (1 − (1+r)^−n)`, `outstanding_{m+1} = outstanding_m − (angsuran − outstanding_m·r)`
- `serviceCharge = ijk + biayaMeterai + biayaAdministrasi`
- Hitung dengan BigDecimal skala 10, bulatkan HALF_UP ke rupiah hanya di hasil akhir.

**Test vector (wajib jadi unit test)** – plafond 300.000.000, tenor 24, tarif 1,5%, coverage 75%, margin 10%:
| Metode / skema | IJK |
|---|---|
| PLAFOND | 9.000.000 |
| OUTSTANDING / FLAT | 4.687.500 |
| OUTSTANDING / EFEKTIF | 4.687.500 |
| OUTSTANDING / ANUITAS | 4.836.520 (toleransi ±1) |
Nilai penjaminan 225.000.000; service charge (ANUITAS) = 4.896.520.

### 5.3 Rules permohonan (`permohonan.drl`)
| Kode | Aturan | Hasil |
|---|---|---|
| R01 | PKS versi aktif dan tanggal akad dalam masa berlaku PKS | REJECT bila tidak |
| R02 | `minPlafond ≤ plafond ≤ maxPlafond` | REJECT |
| R03 | `tenor ≤ maxTenorBulan` | REJECT |
| R04 | Sisa UCL ≥ nilai penjaminan | REJECT |
| R05 | NIK tidak ada di `blacklist_shs` | REJECT ("SHS belum lunas") |
| R06 | `CAC` diizinkan dan `plafond ≤ batasPlafonCac` → `CAC`, selain itu `CBC` (jika `CBC` diizinkan) | keputusan jenis |

### 5.4 Rules klaim (`klaim.drl`)
| Kode | Aturan |
|---|---|
| K01 | Sertifikat status `AKTIF` |
| K02 | IJK `LUNAS` |
| K03 | `kolektibilitas ≥ minKolektibilitasKlaim` |
| K04 | `hariTunggakan ≥ minHariTunggakanKlaim` |
| K05 | `hari(tanggal pengajuan − tanggal wanprestasi) ≤ daluwarsaKlaimHari` |
| K06 | `nilaiKlaim ≤ min(outstandingPokok × coverage, nilaiPenjaminan)`; nilai disetujui = nilai tersebut |

## 6. Konfigurasi

### 6.1 Maker-checker konfigurasi
Semua perubahan (PKS, matriks, koneksi) = draft oleh `ADMIN_KONFIGURASI` → approve oleh `APPROVER_KONFIGURASI`
(tidak boleh user yang sama) → aktif → event `config.changed` → service lain evict cache.

### 6.2 Matriks kewenangan (`matriks_kewenangan`, per proses)
Level yang dibutuhkan = semua baris aktif dengan `nilai_min < nilai` (nilai penjaminan untuk PENJAMINAN, nilai klaim untuk
KLAIM), urut `level`. Seed:
| Proses | Level | Jabatan | nilai_min |
|---|---|---|---|
| PENJAMINAN | 1 | CHECKER_CABANG | 0 |
| PENJAMINAN | 2 | KEPALA_CABANG | 0 |
| PENJAMINAN | 3 | KEPALA_WILAYAH | 750.000.000 |
| PENJAMINAN | 4 | DIREKSI | 2.500.000.000 |
| KLAIM | 1 | PEMRAKARSA_KLAIM | 0 |
| KLAIM | 2 | PEMUTUS_CABANG | 0 |
| KLAIM | 3 | PEMUTUS_WILAYAH | 250.000.000 |

Flowable: satu user task multi-instance **sequential** atas koleksi `levels`; `candidateGroups = ${level.jabatan}`;
tolak di level mana pun → selesai `DITOLAK`. Level dihitung saat proses dimulai.

### 6.3 Connection Registry (`connection_registry`)
| Kode | Tipe | Nilai aktif (seed) | Alternatif untuk demo |
|---|---|---|---|
| `IFG_ID` | REST | `http://wiremock-ifgid:8080/a` | `http://wiremock-ifgid:8080/b` |
| `ODS_SOURCE` | DATABASE | `jdbc:postgresql://postgres:5432/ods_jpas` | `jdbc:postgresql://postgres:5432/ods_jamsyar` |
| `FAH_TOPIC` | KAFKA_TOPIC | `fah.jurnal.v1` | `fah.jurnal.v2` |

Field: kode, nama, tipe, url/target, username, secretRef (nama env var, bukan password), timeoutMs, retry, status, versi.
- **Test koneksi**: REST → `GET {url}/health`; DATABASE → buka koneksi + `select 1`; KAFKA_TOPIC → AdminClient describe/create topic.
- Draft hanya bisa di-approve bila test terakhir **SUKSES**.
- Runtime: IFG ID client membaca URL aktif per panggilan (cache, evict saat `config.changed`); ODS reader membangun ulang
  `HikariDataSource` saat koneksi aktif berubah (tanpa restart); producer jurnal membaca topic aktif per publish.
- Kredensial lewat env var (`secretRef`), tidak disimpan di DB.

## 7. Data dummy (lihat `V2__seed.sql` tiap service dan `infra/postgres`)
- Mitra: Bank Syariah Nusantara (BSN), BPRS Amanah Sejahtera (BAS) – fiktif.
- Produk: `PMK-SY` Pembiayaan Modal Kerja Syariah (Cash Financing); `KBG-SY` Kafalah Kontra Bank Garansi (Non Cash Financing).
- PKS-001 (BSN, PMK-SY, CAC+CBC, OUTSTANDING/ANUITAS) dan PKS-002 (BAS, KBG-SY, CBC saja, PLAFOND, coverage 100%).
- Blacklist SHS: NIK `3273010101800009`.
- Sertifikat migrasi `SK/JKT/202411/000101` (Ex-JPAS, IJK lunas, PKS-001 v1) untuk demo klaim.
- ODS: `ods_jpas` berisi 3 nasabah Ex-JPAS, `ods_jamsyar` berisi 3 nasabah Ex-JSR (NIK sama untuk 1 orang agar perbedaan terlihat).
