# 04 – Prompt Claude Code (copy-paste, berurutan)

Aturan: jalankan berurutan per workstream; untuk prompt bertanda **[PLAN]** aktifkan Plan Mode (pilih mode Plan di kotak prompt
Claude Code, atau Shift+Tab di CLI), review rencananya, baru setujui. Setelah setiap prompt: test, deploy ke onekafalah-dev (`scripts/ocp/build.sh`), uji lewat Route,
commit. Panduan lengkap OpenShift: `docs/06-OPENSHIFT.md`.

---
## WS-0 – Fondasi di OpenShift (Andhika, cluster-admin)
Sebelum mulai: `oc login` di terminal VS Code (docs/06 §2–3). Claude Code tidak perlu dan tidak boleh melihat token.

**0.1 Preflight** (baca saja, tidak mengubah apa pun)
```
Baca CLAUDE.md, docs/06-OPENSHIFT.md, deploy/openshift/ dan scripts/ocp/. Jangan mengubah apa pun dulu.
Lakukan preflight OpenShift dengan oc (saya sudah login): versi cluster dan oc, user saya dan apakah cluster-admin
(oc auth can-i '*' '*' --all-namespaces), StorageClass default, status image registry internal
(oc get configs.imageregistry.operator.openshift.io cluster -o jsonpath='{.spec.managementState}'), apakah ada
ResourceQuota/LimitRange bawaan untuk project baru, dan sisa kapasitas node (oc adm top nodes). Cek juga tools di
laptop: java -version (harus 21), node -v (≥ 20), npm -v, jq --version, git --version.
Tulis hasilnya di docs/ocp-preflight.md (tabel: cek, hasil, dampak, tindakan) dan sebutkan jalur bootstrap yang
disarankan: normal / tanpa StorageClass (emptyDir) / tanpa internet di cluster (oc image mirror, docs/06 §9).
Kebutuhan POC per project: request ±0,8 vCPU / ±2,2 GiB, limit ±6,5 vCPU / ±5 GiB; ada 2 project (dev + demo)
ditambah build sesaat 1 GiB. Bandingkan dengan kapasitas node. Commit.
```

**0.2 Bootstrap project dev**
```
Jalankan bash scripts/ocp/bootstrap.sh onekafalah-dev lalu pantau sampai postgres, kafka, kafka-console, dan
wiremock-ifgid Running dan Ready (pod aplikasi boleh ImagePullBackOff karena image belum dibangun). Verifikasi:
(1) 5 database ada (oc exec deploy/postgres -- psql -U onekafalah -l) dan tabel nasabah_existing di ods_jpas dan
ods_jamsyar berisi data; (2) Kafka bisa membuat, me-list, lalu menghapus topic uji
(oc exec deploy/kafka -- /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 ...);
(3) WireMock /a/health dan /b/health menjawab (oc exec deploy/kafka -- curl tidak tersedia, jadi pakai
oc port-forward svc/wiremock-ifgid 8091:8080 di background lalu curl localhost:8091, hentikan port-forward setelahnya);
(4) Route kafka-console terbuka (curl -k → 200). Jika ada pod gagal, diagnosa dengan oc describe/logs/events,
perbaiki di deploy/openshift atau scripts/ocp (bukan patch manual di cluster), jalankan ulang bootstrap, dan catat
perbaikannya di docs/ocp-preflight.md. Commit.
```

**0.3 [PLAN] Kerangka 3 layanan** (bisa dipecah: tiap developer mengerjakan layanannya sendiri)
```
Buat proyek Spring Boot 4.x GA terbaru (Java 21, Maven wrapper) untuk services/originasi-service,
services/sertifikat-ijk-service, dan services/klaim-service sesuai CLAUDE.md, dengan starter Boot 4: webmvc,
validation, data-jpa, flyway, kafka, actuator, ditambah driver postgresql dan springdoc-openapi 3.x (ikuti
"Spring Boot 4 pitfalls"). Jangan ubah Dockerfile dan file Flyway yang sudah ada. Konfigurasi hanya dari env var
sesuai CLAUDE.md "Runtime: OpenShift" dengan default localhost; port 8081/8082/8083; aktifkan probe actuator
liveness/readiness dan graceful shutdown. Tambahkan filter correlation id + header X-User/X-Roles ke SecurityContext
sederhana dan handler error RFC 7807. Terapkan "Resource budget". Tanpa Docker/Testcontainers: tulis unit test
context-less saja. Jalankan ./mvnw test di tiap service, lalu tunjukkan ringkasan versi Spring Boot, springdoc,
dan Jackson dari ./mvnw dependency:tree. Commit per service.
```

**0.4 Deploy pertama ke onekafalah-dev**
```
Jalankan bash scripts/ocp/build.sh services. Setelah rollout, source scripts/ocp/urls.sh lalu pastikan untuk
ketiga service: /actuator/health = UP lewat Route, /swagger-ui.html terbuka, tabel flyway_schema_history terisi
(oc exec deploy/postgres -- psql -U onekafalah -d <db> -c "select version, success from flyway_schema_history"),
log tanpa error (oc logs deploy/<service> --tail=100), dan pemakaian memori pod (oc adm top pods) di bawah limit.
Ukur waktu start (log "Started ... in X seconds"). Jika gagal, baca oc describe pod dan oc logs --previous,
perbaiki di kode atau manifest, build ulang. Commit.
```

**Ritme setelah setiap prompt A/B/C**: `./mvnw test` → `bash scripts/ocp/build.sh <service>` → uji endpoint lewat
Route (`source scripts/ocp/urls.sh && curl $CURL_OPTS ...`) → commit. Claude Code sudah diarahkan oleh CLAUDE.md untuk
melakukan ini; cukup tambahkan "lalu deploy ke onekafalah-dev dan uji lewat Route" di akhir prompt bila perlu.

---
## WS-A – originasi-service (Developer 1)

**A1 [PLAN]** Konfigurasi PKS & matriks
```
Implementasikan konfigurasi PKS berversi dan matriks kewenangan sesuai docs/01 §5.1, §6.1, §6.2 dan endpoint di docs/02 §1
(pks, matriks, konfigurasi/draft submit/approve/reject). Maker-checker: approver tidak boleh sama dengan pembuat draft.
Saat approve: versi lama NONAKTIF, tulis audit_trail (before/after JSON), simpan outbox `config.changed`.
Tambahkan outbox publisher terjadwal (1 s). Unit test: levels(PENJAMINAN, 225jt)=[CHECKER_CABANG, KEPALA_CABANG];
levels(PENJAMINAN, 900jt) menambah KEPALA_WILAYAH.
```

**A2** Preview & IFG ID
```
Implementasikan POST /api/permohonan/preview yang mengambil params PKS aktif lalu memanggil sertifikat-ijk-service
POST /api/ijk/hitung (base URL dari application.yml). Lalu buat IfgIdClient yang membaca URL dari Connection Registry
kode IFG_ID (cache Caffeine, evict saat config.changed), timeout & retry dari registry, dan menulis integration_log
untuk setiap panggilan. Deploy ke onekafalah-dev lalu uji lewat Route (seed registry: http://wiremock-ifgid:8080/a);
cek baris integration_log-nya.
```

**A3 [PLAN]** Permohonan + Drools
```
Implementasikan POST /api/permohonan dan POST /api/h2h/v1/permohonan (X-API-Key) sesuai docs/01 §4 UC1 langkah 3.
Tambahkan Drools: src/main/resources/rules/permohonan.drl untuk R01–R06 (docs/01 §5.3), fakta Permohonan + PksParams +
SisaUcl, hasil berupa daftar HasilRule. Semua ambang dari PksParams. Status DITOLAK_SISTEM / DISETUJUI (CAC) /
MENUNGGU_PERSETUJUAN (CBC). Simpan pks_versi_id. CAC → outbox penjaminan.disetujui (payload docs/02 §4).
Unit test: plafond 300jt PKS-001 → CAC; 1,2M → CBC; tenor 72 → R03 gagal; NIK 3273010101800009 → R05 gagal.
```

**A4 [PLAN]** Flowable persetujuan
```
Tambahkan Flowable 8 (embedded, versi yang mendukung Spring Boot 4). Buat processes/persetujuanPenjaminan.bpmn20.xml: satu userTask multi-instance
sequential atas koleksi `levels` (candidateGroups = ${level.jabatan}), keluar bila ada TOLAK. Mulai proses saat CBC
dengan levels dari matriks aktif. Endpoint GET /api/tugas?role= dan POST /api/tugas/{taskId}/selesai.
Setiap keputusan → tabel persetujuan + audit_trail. Selesai disetujui → DISETUJUI + outbox penjaminan.disetujui.
Uji alur 1,2M: checker → kacab → kawil.
```

**A5 [PLAN]** Connection Registry + runtime switch
```
Implementasikan Connection Registry sesuai docs/01 §6.3 dan docs/02 §1: draft, test koneksi (REST GET {url}/health,
DATABASE select 1 dengan password dari env var secretRef, KAFKA_TOPIC describe/create topic via AdminClient),
approve hanya jika test terakhir sukses (409 jika tidak). Saat aktif: evict cache, IFG ID langsung memakai URL baru,
dan OdsDataSourceManager membangun ulang HikariDataSource untuk ODS_SOURCE tanpa restart (tutup pool lama).
Endpoint GET /api/ods/nasabah?nik= mengembalikan data + field `sumber`. Tulis audit_trail untuk semua perubahan.
Uji: ganti IFG_ID ke http://wiremock-ifgid:8080/b → CIF berprefix CIF-B; ganti ODS ke ods_jamsyar → data berbeda.
```

**A6** Audit & integration log API
```
Lengkapi GET /api/audit dan GET /api/integration-log (filter, urut terbaru, paging). Pastikan semua aksi konfigurasi,
keputusan persetujuan, dan perubahan koneksi tercatat. Tambahkan endpoint GET /api/permohonan/{id} yang memuat
hasil rules, riwayat persetujuan, dan CIF. Tambahkan POST /api/admin/reset-demo (profil docker/demo) sesuai docs/02 §6.
Pastikan field respons sesuai docs/02 §5.
```

---
## WS-B – sertifikat-ijk-service lalu klaim-service (Developer 2)

**B1 [PLAN]** Engine IJK
```
Implementasikan POST /api/ijk/hitung (stateless) sesuai docs/01 §5.2 dan docs/02 §2, termasuk jadwal per bulan.
BigDecimal skala 10, pembulatan HALF_UP ke rupiah hanya di hasil akhir. Unit test wajib memakai test vector §5.2
(PLAFOND 9.000.000; FLAT/EFEKTIF 4.687.500; ANUITAS 4.836.520 ±1; nilai penjaminan 225.000.000).
```

**B2** Tagihan & bayar
```
Konsumsi topic penjaminan.disetujui (idempoten berdasarkan eventId) → buat tagihan_ijk BELUM_BAYAR dan outbox jurnal
PIUTANG_IJK ke topic dari Connection Registry FAH_TOPIC (GET originasi /api/koneksi/FAH_TOPIC/aktif, cache, evict saat
config.changed). POST /api/tagihan-ijk/{id}/bayar → LUNAS (simulasi IFG Pay) lalu panggil penerbitan sertifikat.
```

**B3 [PLAN]** Sertifikat + PDF
```
Terbitkan Sertifikat Kafalah: nomor dari formatNomorSertifikat ({CABANG},{YYYY},{MM},{SEQ6}; sequence per prefix di
tabel nomor_urut), simpan snapshot klaimParams, outbox sertifikat.terbit dan jurnal PENERIMAAN_IJK. Buat template
JasperReports reports/sertifikat_kafalah.jrxml (A4: judul "SERTIFIKAT KAFALAH", nomor, akad kafalah, makful lahu = mitra,
terjamin, nilai penjaminan, coverage, jangka waktu, IJK, tanggal terbit, catatan "Dokumen POC – data dummy").
GET /api/sertifikat/{nomor}/pdf. Pakai JasperReports 7 (format JRXML 7 dan artefak PDF terpisah); compile template di
unit test dulu. Pastikan PDF jalan di container (font DejaVu). Bila lebih dari 1 jam bermasalah, pakai fallback OpenPDF
sesuai CLAUDE.md.
```

**B4** klaim-service: cache & validasi
```
Di klaim-service: konsumsi sertifikat.terbit → tabel sertifikat_ref (idempoten). Implementasikan Drools klaim.drl
K01–K06 (docs/01 §5.4) dan POST /api/klaim/validasi yang mengembalikan checklist + nilaiDisetujui.
Unit test dengan sertifikat seed SK/JKT/202411/000101: kolektibilitas 2 → K03 gagal; kolektibilitas 3, hari 95 → lulus.
```

**B5 [PLAN]** Workflow klaim + SK PDF
```
POST /api/klaim: simpan, jika lulus mulai Flowable persetujuanKlaim (multi-instance sequential, levels dari
originasi GET /api/matriks/levels?proses=KLAIM&nilai=). Inbox GET /api/tugas, POST /api/tugas/{id}/selesai.
Disetujui → nomor SK dari formatNomorSkKlaim, PDF reports/sk_klaim.jrxml, outbox jurnal UTANG_KLAIM ke FAH_TOPIC aktif,
sertifikat_ref status KLAIM. GET /api/klaim/{id}/sk-pdf. Tambahkan POST /api/admin/reset-demo di kedua service
(docs/02 §6) dan pastikan field respons sesuai docs/02 §5.
```

---
## WS-C – Frontend & demo (Andhika)

**C1 [PLAN]** Shell
```
Buat frontend React 19 + Vite + TS + Ant Design 6 (+ @ant-design/icons 6) + TanStack Query + React Router di folder
frontend (jangan ubah frontend/Dockerfile dan frontend/nginx.conf). Vite proxy sesuai frontend/CLAUDE.md: target dari
.env.development.local (Route onekafalah-dev hasil source scripts/ocp/urls.sh), changeOrigin, secure:false, rewrite
/api/<nama> → /api. Buat .env.development.local.example. Halaman login berupa pemilih user
dummy (docs/01 §3) yang menyimpan X-User/X-Roles dan menambahkannya ke setiap request. Layout: sidebar menu
Dashboard, Penjaminan, Klaim, Konfigurasi (PKS, Matriks, Koneksi), Monitor (Audit, Integrasi, Event FAH). Label Bahasa
Indonesia, format Rp 1.234.567. Tambahkan MSW mock dari contoh di docs/02 agar UI bisa jalan sebelum backend siap.
Lalu bash scripts/ocp/build.sh frontend dan pastikan Route portal terbuka dan refresh di sub-halaman tidak 404.
```

**C2** Penjaminan
```
Form permohonan dengan preview IJK live (debounce) menampilkan nilai penjaminan, IJK, service charge dan jenis CAC/CBC;
submit; daftar permohonan dengan status berwarna; detail permohonan (hasil rules R01–R06 sebagai checklist, CIF + sumber
IFG ID, riwayat persetujuan). Inbox tugas per role dengan tombol Setuju/Tolak + catatan.
```

**C3** Sertifikat & IJK
```
Halaman tagihan IJK dengan tombol "Konfirmasi Bayar (simulasi IFG Pay)", daftar sertifikat, detail + preview PDF (iframe).
```

**C4 [PLAN]** Konfigurasi
```
Layar PKS: daftar, detail versi aktif + riwayat versi, form edit draft (semua params docs/01 §5.1, berlaku mulai),
submit, dan inbox persetujuan konfigurasi (approve/reject, tampilkan diff before/after). Layar Matriks kewenangan
(per proses, edit ambang). Layar Connection Registry: daftar, edit draft, tombol "Uji Koneksi" (hasil + latency),
approve hanya aktif bila uji sukses. Halaman "Cek Data Existing (ODS)" menampilkan sumber database aktif.
```

**C5** Klaim & monitor
```
Form klaim dengan tombol "Validasi" (checklist K01–K06 hijau/merah), submit, inbox klaim, unduh SK Klaim.
Monitor: Audit trail (diff JSON), Integration log, Event FAH (gabungan /api/outbox sertifikat & klaim) + link Kafka Console: di cluster = window.location.origin dengan awalan host "portal-" diganti "kafka-console-"
(Route di project yang sama), saat npm run dev pakai VITE_KAFKA_CONSOLE_URL.
```

**C6** Skrip demo
```
Lengkapi scripts/smoke-test.sh agar menjalankan UC1 (CAC & CBC), perubahan PKS, perubahan koneksi IFG_ID/ODS, dan UC2
lewat curl + jq ke Route onekafalah-dev (URL otomatis dari scripts/ocp/urls.sh, curl memakai $CURL_OPTS), berhenti
dengan exit code ≠ 0 bila ada langkah gagal. Pastikan scripts/reset-demo.sh berjalan, lalu jalankan
bash scripts/reset-demo.sh && bash scripts/smoke-test.sh dua kali berturut-turut. Waktu tunggu event Kafka pakai
polling (maks 15 detik), bukan sleep tetap.
```

---
## WS-D – Demo environment & hari H (Andhika, Senin 7 Des)

**D1 Code freeze & promosi ke onekafalah-demo**
```
Code freeze. Pastikan main sudah berisi semua merge dan smoke test di onekafalah-dev hijau. Jalankan
bash scripts/ocp/promote-demo.sh (membuat project onekafalah-demo bila belum ada, menyalin image dari dev, rollout,
reset, smoke test, reset). Laporkan: URL Route demo (portal, kafka-console, swagger 3 service), tag snapshot dan
digest image per komponen, status pod, pemakaian resource (oc adm top pods -n onekafalah-demo). Jangan mengubah
apa pun di onekafalah-demo selain lewat script. Tulis ringkasannya di docs/demo-runbook.md. Commit.
```

**D2 Uji ketahanan sebelum gladi**
```
Di onekafalah-demo: hapus satu pod originasi-service (oc delete pod -l app=originasi-service, minta izin saya dulu),
ukur waktu sampai Ready lagi dan pastikan alur UC1 tetap jalan; lakukan juga untuk kafka (catat bahwa topic hilang
karena emptyDir, lalu pastikan outbox publisher mengirim ulang / layar Monitor Event tetap terisi). Tulis hasil dan
langkah pemulihan cepat di docs/demo-runbook.md.
```

## Prompt bantuan (kapan saja)

**T1 Diagnosa pod bermasalah**
```
Pod <nama> di onekafalah-dev <gejala: CrashLoopBackOff / ImagePullBackOff / Pending / 503 di Route>. Diagnosa dengan
oc get pods, oc describe pod, oc logs (termasuk --previous), oc get events --sort-by=.lastTimestamp. Jelaskan akar
masalahnya dan usulkan perbaikan di kode, Dockerfile, atau deploy/openshift. Terapkan setelah saya setujui, lalu
verifikasi lewat Route.
```

**T2 Build gagal**
```
bash scripts/ocp/build.sh <komponen> gagal. Baca output Maven/npm atau oc logs build/<nama-build>. Perbaiki penyebabnya
(jangan menonaktifkan test atau menurunkan versi stack tanpa bertanya), lalu jalankan ulang build.
```
