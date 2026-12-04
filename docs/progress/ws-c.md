# Progress WS-C – Frontend

## Status deploy (berlaku untuk semua langkah di bawah)
- 4 Des 2026, setelah `oc login`: build `frontend-6` (BuildConfig binary) Complete, `deploy/frontend` rolled out.
  Bundle di Route `portal` (`index-BYPI4RoQ.js`) = hasil build lokal dari `ad8f34d`, tanpa mock (`VITE_USE_MOCK`
  tidak diset).
- Route `portal`: `GET $F/` 200 dan refresh sub-halaman `GET $F/konfigurasi/pks` 200 (nginx fallback ke index.html).
- `GET <Route>/v3/api-docs` untuk `$O`, `$S`, `$K` dapat diakses; semua path yang dipanggil `frontend/src/api` ada,
  **kecuali** `GET $S/api/outbox` (404, belum ada di sertifikat-ijk-service). Smoke lewat Route: `$O/api/pks`,
  `/api/koneksi`, `/api/audit`, `$S/api/tagihan-ijk`, `/api/sertifikat`, `$K/api/klaim`, `/api/outbox`,
  `/api/sertifikat-ref` → 200.
- Akibatnya halaman Monitor → Event FAH hanya memuat event klaim-service dan menampilkan peringatan untuk sumber
  sertifikat-ijk. Tindak lanjut WS-B: tambah `GET /api/outbox` (bentuk sama dengan klaim-service). Sementara bisa
  build dengan `VITE_USE_MOCK=sertifikat:outbox bash scripts/ocp/build.sh frontend` bila perlu tampil lengkap.

## Langkah 1 – docs/07 P1 (tema IFG, login, header, status tag, uang, form, inbox) – 4 Des 2026
Sudah ada dari commit sebelumnya: tema IFG (`theme.ts` + `brand.css`), halaman masuk sesuai mockup, header "Ganti
pengguna" dengan badge langkah/tugas, logo dari `/brand/ifg-logo.png` (tidak digambar ulang), `StatusTag`/`NadaTag`,
`formatRupiah`, preview IJK debounce 400 ms, inbox Setuju/Tolak.

Ditambahkan sekarang:
- `layout/Halaman.tsx`: kerangka area kerja (breadcrumb → judul 26 px + deskripsi satu baris → aksi utama kanan), konten
  maks 1280 px; dipakai semua halaman.
- Sidebar per grup (Penjaminan · Klaim · Konfigurasi · Monitor) dengan badge tugas; Mitra tetap 2 menu.
- Status dengan label bisnis (`Menunggu Persetujuan`, bukan enum), jabatan `Kepala Cabang` (bukan `KEPALA_CABANG`).
- Daftar permohonan: filter chip status + pencarian (nomor/nama/NIK/CIF), header tabel sticky, uang rata kanan.
- Form permohonan: 3 bagian bernomor (Data Terjamin → Fasilitas → PKS), tombol Ajukan aktif hanya bila form valid,
  kartu preview IJK sticky, nilai penjaminan/IJK lebih besar.
- Inbox: kerangka baru, Tolak = outline, empty state; detail permohonan: breadcrumb + aksi Setuju/Tolak di kanan atas.
- Warna abu ikon dipindah ke `WARNA.ikonRedup` (tidak ada hex di halaman).

Cek: `tsc -b` OK, `npm run build` OK. Deploy: lihat Status deploy di atas.

## Langkah 2 – C3 Sertifikat & IJK – 4 Des 2026
- Endpoint dipakai (sertifikat-ijk, dari `TagihanIjkController`/`SertifikatController` di `ws-b/sertifikat-klaim`, sudah
  di-deploy menurut docs/progress/ws-b.md B3/B5): `GET /api/tagihan-ijk?status=`, `POST /api/tagihan-ijk/{id}/bayar`,
  `GET /api/sertifikat`, `GET /api/sertifikat/{id}`, `GET /api/sertifikat/detail?nomor=`, `GET /api/sertifikat/{id}/pdf`.
  Nomor sertifikat berisi `/` → tidak pernah dipakai sebagai segmen path (sesuai docs/02 §2 di branch ws-b).
- Halaman **Tagihan IJK** (`/tagihan-ijk`): filter chip Belum Bayar/Lunas + cari, rincian IJK/meterai+admin/total,
  tombol **Konfirmasi Bayar** → modal "Konfirmasi Bayar (simulasi IFG Pay)" berisi rincian → banner hasil (referensi
  IFG Pay, nomor sertifikat) dengan tombol **Lihat Sertifikat & PDF**; tagihan lunas menautkan sertifikatnya. Badge
  jumlah tagihan belum bayar di menu.
- **Sertifikat** (`/sertifikat`): filter Aktif/Diklaim, cari, nomor bisa disalin; **detail** (`/sertifikat/:id`): data
  sertifikat + preview PDF di iframe (`components/PdfViewer`: PDF diambil via axios sebagai Blob → object URL, tombol
  Unduh dan Buka di tab baru; dipakai lagi untuk SK Klaim).
- Detail permohonan DISETUJUI (internal): banner langkah berikutnya (tagihan belum bayar → Ke Tagihan IJK; sudah
  terbit → Lihat Sertifikat & PDF). Ringkasan uang di detail jadi baris angka besar (tidak terpotong).
- Mock MSW `sertifikat:tagihan` disamakan dengan `TagihanView`/`SertifikatView`/`HasilBayar`; PDF mock dibuat di
  browser (`mocks/pdf.ts`).
- Cek: `tsc -b` + `npm run build` OK. Alur UC1 di dev server dengan mock (Playwright headless, 1366 px): isi Kasus A →
  Ajukan → detail (CAC, tagihan belum bayar) → Tagihan IJK → Konfirmasi Bayar → banner → detail sertifikat; PDF dari
  iframe diekstrak dan valid (1 halaman). Deploy ke `onekafalah-dev`: lihat Status deploy di atas.

## Langkah 3 – C4 Konfigurasi – 4 Des 2026
- Endpoint dipakai (originasi, dari controller di `ws-a/originasi` A2/A5/A6, sudah di-deploy menurut ws-a.md):
  `GET /api/pks`, `GET /api/pks/{id}` (`PksDetail`: pks, riwayatVersi, draft), `POST /api/pks/{id}/draft`,
  `GET /api/matriks?proses=`, `POST /api/matriks/draft`, `GET /api/koneksi` (`KoneksiView` + `draft[]`),
  `POST /api/koneksi/{kode}/draft`, `POST /api/koneksi/draft/{id}/test`, `GET /api/konfigurasi/draft?status=&tipe=`,
  `POST /api/konfigurasi/draft/{id}/submit|approve|reject`, `GET /api/ods/nasabah?nik=`.
- **PKS** (`/konfigurasi/pks`, `/konfigurasi/pks/:id`): daftar dengan versi aktif + jumlah draft; detail = parameter versi
  aktif per grup, riwayat versi (timeline + diff antar versi), draft terbuka; **Ubah Parameter** (Admin) → drawer berisi
  semua 17 params docs/01 §5.1 + berlaku mulai + catatan, hanya nilai berubah dikirim (backend menggabung), tombol
  Simpan Draft / Simpan & Ajukan.
- **Persetujuan Konfigurasi** (`/konfigurasi/persetujuan`, badge jumlah menunggu): kartu draft dengan banner status,
  **diff sebelum/sesudah berdampingan** (baris berubah disorot, default hanya yang berubah untuk PKS), Setujui/Tolak
  (alasan wajib) dengan konfirmasi; tab Semua draft (filter status, baris bisa dibuka untuk diff).
- Maker-checker di UI: Setujui/Tolak nonaktif untuk pembuat draft dan non-approver, dengan tooltip alasan.
- **Matriks** (`/konfigurasi/matriks`): tab Penjaminan/Klaim, mode Ubah Ambang per level → Ajukan (draft + submit),
  kartu "Cek level untuk suatu nilai" (Kasus D 300 jt: 2 level → 3 level setelah ambang Kawil 150 jt).
- **Connection Registry** (`/konfigurasi/koneksi`): satu kartu per koneksi (URL aktif, versi, timeout/retry, diubah oleh)
  + draft terbaru (draft lain dilipat); **Uji Koneksi** dengan hasil inline (✓ Sukses · 42 ms / ✗ pesan); Setujui
  terkunci sampai uji sukses ≤ 10 menit (tooltip; jam diperbarui tiap 15 s). Form Ubah: URL (+ username/secret untuk
  DATABASE), timeout, retry, catatan. Backend mengizinkan beberapa draft terbuka → URL salah cukup dibuat draft baru.
- **Cek Data ODS** (`/konfigurasi/ods`): label sumber aktif (dari respons `sumber`) + info ODS_SOURCE di registry, cari NIK
  (default NIK demo), tombol Cek Data mengambil ulang walau NIK sama.
- Mock MSW `originasi:konfigurasi`/`koneksi`/`monitor` disamakan: `KoneksiView` (draft, draftId, testTerakhir), payload
  koneksi = snapshot lengkap, aturan uji ≤ 10 menit (409), validasi URL/timeout/retry, test menulis integration log +
  audit; audit/integration-log memakai field dan paging A6 (`X-Total-Count`).
- Perbaikan saat uji: isian drawer PKS kosong (wrapper `Isian` tidak meneruskan props Form.Item) – diperbaiki.
- Cek: `tsc -b` + `npm run build` OK. Playwright (mock, 1366 px): admin ubah PKS-001 (CAC 1,5 M, tarif 1,25%) →
  tombol Setujui nonaktif untuk maker → approver lihat diff 3 nilai → setujui → v2 aktif; matriks Kawil 150 jt →
  approve → Kasus D 3 level; IFG_ID URL salah → uji gagal → Setujui terkunci → draft `/b` → uji sukses → approve; ODS
  menampilkan `ods_jpas`. Tanpa error konsol. Deploy: lihat Status deploy di atas.

## Langkah 4 – C5 Klaim & Monitor – 4 Des 2026
- Endpoint dipakai: klaim-service (`ws-b`, B4/B5 sudah di-deploy) `GET /api/sertifikat-ref`, `POST /api/klaim/validasi`,
  `POST /api/klaim`, `GET /api/klaim`, `GET /api/klaim/{id}`, `GET /api/klaim/{id}/sk-pdf`, `GET /api/tugas?role=`,
  `POST /api/tugas/{taskId}/selesai`, `GET /api/outbox`; originasi (`ws-a` A6) `GET /api/audit` dan
  `GET /api/integration-log` (filter + paging, total dari `X-Total-Count`).
- **Endpoint belum ada → mock:** `GET /api/outbox` di **sertifikat-ijk-service** tidak ada di kode `ws-b/sertifikat-klaim`
  (docs/02 §2 mencantumkannya). Halaman Event FAH menggabungkan dua sumber dengan `Promise.allSettled`, menampilkan
  peringatan "Sumber event tidak tersedia: sertifikat-ijk" dan tetap menampilkan event klaim. Sampai WS-B menambah
  endpoint itu, build dev bisa memakai `VITE_USE_MOCK=sertifikat:outbox bash scripts/ocp/build.sh frontend` (event
  sertifikat dari mock in-memory). **Tindak lanjut WS-B:** `GET /api/outbox` sertifikat-ijk (bentuk sama dengan klaim:
  envelope §4 + `topic`, 100 TERKIRIM terbaru). Tidak ada kode backend yang diubah di WS-C.
- **Klaim Baru** (`/klaim/baru`, juga dari tombol "Ajukan Klaim" di detail sertifikat AKTIF → `?nomor=`): pilih sertifikat
  (cari nomor/nama/NIK; ringkasan nilai, coverage, syarat klaim dari `klaimParams`), kolektibilitas, hari tunggakan,
  tanggal wanprestasi, outstanding, nilai diajukan → **Validasi** → checklist K01–K06 hijau/merah (ikon + pesan) dan nilai
  disetujui sistem; **Ajukan Klaim** aktif hanya bila validasi terakhir lulus untuk input yang sama persis.
- **Daftar Klaim** (filter chip + cari), **detail** (ringkasan uang, checklist, riwayat persetujuan, SK Klaim PDF di
  iframe + unduh bila DISETUJUI, Setuju/Tolak bila tugas saya), **Inbox Klaim** (`/klaim/inbox`, badge menu, refetch
  5 s). Pemrakarsa/pemutus langsung diarahkan ke Inbox Klaim setelah ganti pengguna; Approver Konfigurasi ke
  Persetujuan Konfigurasi.
- Setuju/Tolak penjaminan dan klaim memakai satu komponen `TombolKeputusan` (Tolak outline, alasan wajib, konfirmasi).
- **Monitor:** Audit Trail (filter entitas/pengguna/aksi, paging server, baris dibuka → diff JSON terformat
  sebelum/sesudah + correlationId); Log Integrasi (chip koneksi + Sukses/Gagal, paging, request/response JSON di bagian
  yang bisa dibuka, latensi); Event FAH (gabungan outbox, chip jenis jurnal, waktu relatif, indikator auto-refresh 5 dtk,
  baris dibuka → jurnal D/K per COA, tombol **Buka Kafka Console**: di cluster host `portal-…` → `kafka-console-…`, saat
  `npm run dev` dari `VITE_KAFKA_CONSOLE_URL` – ditambahkan ke `.env.development.local.example` dan `vite-env.d.ts`).
- Perbaikan tata letak: tabel lebar (`max-content`) sempat melebarkan area kerja dan menyempitkan sidebar →
  `.ant-layout-content { min-width: 0 }`; tabel dengan baris yang bisa dibuka tidak memakai `max-content` (kolom
  terdorong keluar saat dibuka). Remah breadcrumb terakhir tidak lagi dobel.
- Mock MSW klaim disamakan dengan `KlaimView`/`TugasView`/`SelesaiView`/`SertifikatRefView`: level dari matriks KLAIM,
  pemrakarsa → pemutus, TOLAK wajib catatan, 403 role ≠ jabatan, 409 klaim ganda, SK PDF (409 bila belum disetujui),
  jurnal `UTANG_KLAIM`; semua jurnal mock kini berisi `baris` D/K + COA docs/02.
- Cek: `tsc -b` + `VITE_USE_MOCK=false npm run build` OK (tanpa kode MSW di bundle). Playwright (mock): UC2 kolek 2 →
  K03 merah, Ajukan nonaktif → kolek 3 (Ajukan tetap nonaktif sampai divalidasi ulang) → lulus 180 jt → Ajukan →
  pemrakarsa.klaim Setuju → pemutus.cabang Setuju → DISETUJUI `SKK/JKT/2026/00001`, PDF SK; Event FAH, Audit, Log
  Integrasi terisi; reload langsung di `/klaim/baru`, `/klaim/inbox`, `/monitor/event-fah`, `/konfigurasi/pks/1`,
  `/sertifikat/1`, `/tagihan-ijk` (dev server) tampil benar; tanpa error konsol. Uji ulang C3 dan C4 tetap hijau.
  Deploy ke `onekafalah-dev` dan cek refresh lewat Route nginx: OK (lihat Status deploy di atas).
