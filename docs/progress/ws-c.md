# Progress WS-C – Frontend

## Status deploy (berlaku untuk semua langkah di bawah)
- Sesi 4 Des 2026: `oc` **belum login** (`Unauthorized`), jadi `bash scripts/ocp/build.sh frontend`, cek Route `portal`
  (termasuk refresh sub-halaman) dan `GET <Route>/v3/api-docs` **belum dijalankan**. Yang sudah dicek per langkah:
  `tsc -b` + `VITE_USE_MOCK=false npm run build` hijau.
- Pengganti cek `/v3/api-docs`: controller/DTO di branch `ws-a/originasi` dan `ws-b/sertifikat-klaim` (+ docs/02 dan
  docs/progress/ws-a.md, ws-b.md di branch itu: endpoint sudah di-deploy ke `onekafalah-dev` per 3 Des). Frontend
  dibangun terhadap DTO itu; mock MSW disamakan bentuknya.
- Tindak lanjut setelah login: `bash scripts/ocp/build.sh frontend` → `source scripts/ocp/urls.sh` → buka `$F`, refresh
  di `/penjaminan`, `/penjaminan/baru`, `/sertifikat`, `/konfigurasi/pks`, `/klaim/baru`, `/monitor/event-fah`;
  `curl $CURL_OPTS $O/v3/api-docs | jq '.paths|keys'` (juga `$S`, `$K`) untuk memastikan semua path yang dipakai ada.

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

Cek: `tsc -b` OK, `npm run build` OK. Deploy: tertunda (belum login).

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
  iframe diekstrak dan valid (1 halaman). Deploy ke `onekafalah-dev`: tertunda (belum login).
