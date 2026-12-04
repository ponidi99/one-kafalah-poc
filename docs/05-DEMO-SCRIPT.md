# 05 – Naskah Demo (Selasa 8 Des 2026, ± 2 jam)

Selaras dengan Proposal Teknis Bab 13. Versi interaktif untuk gladi dan hari H (checklist, status Lulus/Gagal per langkah,
timer per segmen): `docs/demo/naskah-demo.html` – buka langsung di browser. Presenter: Andhika (narasi), operator: 1 developer (klik). Dua browser:
**Chrome** (internal) dan **Edge/Incognito** (Portal Mitra). Semua di project OpenShift `onekafalah-demo`. Tab tetap:
portal, Kafka Console, Swagger originasi, OpenShift console → Topology `onekafalah-demo`.

## Persiapan (H-1 dan 60 menit sebelum)
- [ ] `oc get pods -n onekafalah-demo` → semua Ready; `OCP_NS=onekafalah-demo bash scripts/smoke-test.sh` hijau (H-1)
- [ ] `OCP_NS=onekafalah-demo bash scripts/reset-demo.sh` (data transaksi kosong, konfigurasi seed: CAC ≤ 500 jt, Kawil > 750 jt, IFG_ID=A, ODS=ods_jpas, FAH=fah.jurnal.v1)
- [ ] Akses ke Route `onekafalah-demo` dari lokasi demo teruji (jalur jaringan yang dipilih), token `oc login` baru,
      zoom browser 110%, notifikasi OS dimatikan
- [ ] Video cadangan setiap segmen ada di desktop; laptop kedua (cukup browser + bookmark) siap
- [ ] Kertas contekan data input (tabel di bawah)

## Data input
| Kasus | PKS | NIK | Nama | Plafond | Tenor | Margin | Harapan |
|---|---|---|---|---|---|---|---|
| A – CAC | PKS-001 | 3273011505850001 | Ahmad Fauzi | 300.000.000 | 24 | 10% | CAC, nilai 225 jt, IJK 4.836.520, service charge 4.896.520, langsung disetujui |
| B – CBC | PKS-001 | 3273012003900002 | Siti Rahmawati | 1.200.000.000 | 36 | 10% | CBC, nilai 900 jt, IJK 29.091.373 → checker, kacab, kawil |
| C – ditolak | PKS-001 | 3273010101800009 | Budi Santoso | 100.000.000 | 12 | 10% | Ditolak R05 (SHS belum lunas) |
| D – NCF | PKS-002 | 3273010607880003 | CV Berkah Konstruksi | 300.000.000 | 12 | – | CBC (PKS-002 hanya CBC), nilai 300 jt, IJK 3.600.000 (PLAFOND 1,2%) → checker, kacab |
| Klaim | – | – | sertifikat `SK/JKT/202411/000101` | outstanding 240 jt | – | – | Kolek 2 → gagal K03; kolek 3, 95 hari → lulus, nilai 180 jt |

## Kertas contekan konfigurasi (S1–S4)
Pola tiap segmen: **hasil sebelum → ubah konfigurasi (maker) → approve (checker, lihat diff) → ulangi transaksi yang sama →
hasil berubah**, tanpa ubah kode dan tanpa restart. Dua jendela Chrome berdampingan: `admin.konfig` dan `approver.konfig`.

| Segmen | Sebelum | Perubahan | Sesudah | Narasi kunci |
|---|---|---|---|---|
| S1 PKS-001 | Kasus B: CBC, IJK 29.091.373; Kasus A: IJK 4.836.520 | Tarif 1,5% → 1,25%; batas CAC 500 jt → 1,5 M. Coba approve dengan `admin.konfig` → ditolak (maker-checker) | Kasus B: **CAC**, IJK **24.242.811**; Kasus A: IJK **4.030.434** | Permohonan lama tetap versi 1; riwayat versi tersimpan |
| S2 Matriks | Kasus D: 2 level (Checker → Kacab) | KEPALA_WILAYAH nilai_min 750 jt → 150 jt | Kasus D: **3 level** (+ Kawil) | Level dikunci saat proses dimulai |
| S3 IFG_ID | CIF `CIF-A-…` | URL `/salah` → uji GAGAL, approve terkunci → URL `/b` → uji SUKSES → approve | CIF **`CIF-B-…`**; Log Integrasi ke `/b` | Konfigurasi tidak bisa aktif tanpa uji sukses |
| S4 ODS | NIK 3273011505850001: PMK Syariah, SK/JKT/202301/000077, Rp 85 jt, `ods_jpas` | `ods_jpas` → `ods_jamsyar`, uji, approve | Kafalah Pembiayaan Mikro, JSR/KFL/2022/008812, Rp 25 jt, `ods_jamsyar` | Dasar cut-over migrasi JPAS–Jamsyar |

Bukti penutup: Audit Trail (siapa, kapan, sebelum/sesudah), topic `config.changed` (satu event per approve), dan OpenShift
Pods (nama pod sama, Restarts = 0 seperti sebelum S1).

## Alur
| Menit | Segmen | Langkah dan yang ditunjukkan | Harapan / poin narasi |
|---|---|---|---|
| 0–25 | Pembukaan & arsitektur | Slide pemahaman kebutuhan; walkthrough Usulan Solusi Arsitektur (diagram A3); tunjukkan OpenShift Topology: 3 layanan domain, Kafka, PostgreSQL, Flowable/Drools tertanam | "Stack POC = stack produksi Bab 9, sudah berjalan di OpenShift – platform yang sedang diimplementasikan IFG" |
| 25–35 | UC1 – CAC | Portal Mitra (`mitra.bsn`): input Kasus A → preview IJK → submit | Rules R01–R06 lulus, CIF `CIF-A-...` dari IFG ID, status DISETUJUI (CAC) |
| 35–42 | UC1 – IJK & sertifikat | `maker.jkt`: tagihan IJK → Konfirmasi Bayar → buka PDF sertifikat; Kafka Console: `PIUTANG_IJK`, `PENERIMAAN_IJK`, `sertifikat.terbit` | Nomor `SK/JKT/202612/000001`; jurnal siap dikonsumsi FAH |
| 42–50 | UC1 – CBC | Input Kasus B → CBC → login berurutan checker → kacab → kawil (inbox) → terbit sertifikat | Persetujuan berjenjang sesuai matriks; audit trail tiap keputusan |
| 50–58 | Konfigurasi PKS | `admin.konfig`: draft PKS-001 v2 (tarif 1,5% → 1,25%, batas CAC 500 jt → 1,5 M) → `approver.konfig` approve (tunjukkan diff) → preview ulang Kasus B | IJK turun, Kasus B kini **CAC** tanpa ubah kode; versi lama tersimpan |
| 58–65 | Matriks kewenangan | Ubah ambang KEPALA_WILAYAH 750 jt → 150 jt → approve → input Kasus D | Kasus D (300 jt) kini butuh 3 level, sebelumnya 2 |
| 65–80 | UC2 – Klaim | `maker.jkt`: klaim sertifikat migrasi, kolek 2 → Validasi (K03 merah) → ubah kolek 3, 95 hari → hijau → submit → `pemrakarsa.klaim` → `pemutus.cabang` → SK Klaim PDF; Kafka Console `UTANG_KLAIM` | Validasi otomatis berbasis parameter PKS; nilai disetujui = min(240 jt × 75%, nilai penjaminan) = 180 jt |
| 80–92 | Koneksi integrasi | Connection Registry: draft IFG_ID → isi URL salah → Uji Koneksi GAGAL (approve terkunci) → URL `http://wiremock-ifgid:8080/b` → Uji SUKSES → approve → input permohonan baru | CIF kini `CIF-B-...` tanpa restart; integration log menunjukkan endpoint baru |
| 92–100 | Koneksi basis data | Halaman Cek Data Existing (ODS) NIK `3273011505850001` (sumber ods_jpas) → ubah ODS_SOURCE ke ods_jamsyar → uji → approve → refresh | Data dan label sumber berubah seketika; audit trail mencatat siapa, kapan, sebelum/sesudah |
| 100–120 | Tanya jawab | Opsional: H2H via Swagger/curl (`X-API-Key`), ganti FAH_TOPIC ke `fah.jurnal.v2` | Tutup dengan ringkasan S1–S4 |

## Jika ada masalah
| Gejala | Tindakan cepat |
|---|---|
| Service tidak merespons | `oc rollout restart deploy/<service> -n onekafalah-demo` (±60 detik) sambil lanjut narasi arsitektur |
| PDF gagal | Tunjukkan PDF yang sudah dihasilkan saat gladi (folder `demo-assets/`) |
| Kafka Console kosong | Tunjukkan layar Monitor Event (dari tabel outbox) |
| Data berantakan | `OCP_NS=onekafalah-demo bash scripts/reset-demo.sh` (±5 detik) |
| Laptop bermasalah | Pindah ke laptop kedua (aplikasi ada di OpenShift, cukup browser) |
| Jaringan ke OpenShift kantor putus | Hotspot HP + VPN; bila tetap gagal, putar video segmen terkait |
