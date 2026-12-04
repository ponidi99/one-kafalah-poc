# 07 – Pedoman UI/UX Portal One Kafalah (POC)

Tujuan: portal terlihat seperti produk IFG, alur demo 2 jam lancar tanpa mencari-cari, dan setiap layar mudah
dipahami pengguna bisnis (cabang, wilayah, konfigurasi). Dipakai Claude Code untuk semua prompt WS-C (C2–C6) dan
perbaikan tampilan. Mockup acuan (login + ganti pengguna): https://claude.ai/artifact/ADZ7LmLsS7or5XUSk5d3v7

## 1. Lima prinsip
1. **Satu tujuan per layar.** Judul halaman = pekerjaan pengguna ("Permohonan Baru", "Inbox Persetujuan"), satu aksi
   utama di kanan atas, aksi lain sekunder.
2. **Status selalu terlihat.** Setiap permohonan, tagihan, sertifikat, klaim, dan draft konfigurasi menampilkan status
   dengan warna + ikon + label yang sama di semua layar.
3. **Uang dan keputusan paling menonjol.** Nilai penjaminan, IJK, dan tombol Setuju/Tolak lebih besar dan lebih tebal
   dari informasi lain.
4. **Bahasa bisnis Indonesia.** Tidak ada istilah teknis (UUID, enum, JSON mentah) di tampilan utama; detail teknis
   (correlationId, payload) hanya di bagian "Detail teknis" yang bisa dibuka.
5. **Demo-first.** Pindah peran, mengisi contoh, dan melihat hasil (PDF, event, audit) masing-masing ≤ 2 klik.

## 2. Identitas visual (tokens – satu file theme + AntD ConfigProvider)
| Token | Nilai | Pakai untuk |
|---|---|---|
| Merah IFG | `#E30427` | colorPrimary, tombol utama, badge tugas, nomor langkah (teks putih 4,9:1) |
| Merah tua | `#B8001F` | link, tab/menu aktif, teks merah di atas putih |
| Tint merah | `#FDE7EA` | latar menu/baris aktif; border tag `#F4B3BE` |
| Teks | `#1F2328` / sekunder `#5A6169` | semua teks; sekunder minimal 12 px |
| Netral | border `#E3E5E8`, latar halaman `#F6F7F9`, isian `#EEF0F2` | kartu, tabel, badge abu |
| Status | DISETUJUI/LUNAS `#1E7B4F` · MENUNGGU `#1F5C99` · BELUM_BAYAR `#9A4A0C` · DITOLAK/DITOLAK_SISTEM `#8F0018` | selalu + ikon + label |

- Tipografi: Inter (fallback system-ui); judul halaman 24–28 px semibold, isi 14–15 px, label 12–13 px. Angka uang
  dan tabel pakai `font-variant-numeric: tabular-nums`.
- Spasi kelipatan 4/8 (8, 12, 16, 24, 32); radius 10 (kartu 14); bayangan tipis hanya untuk kartu mengambang/dropdown.
- Logo IFG dari `/brand/ifg-logo.png`, selalu di atas latar putih (tidak di atas merah), tidak diubah warna/proporsi.
  Lencana "POC · data dummy" selalu terlihat di header.
- Hindari: gradient, emoji, lebih dari satu warna aksen, teks abu muda di bawah kontras 4,5:1, animasi berlebihan.

## 3. Kerangka aplikasi
- **Header**: logo + "One Kafalah" + lencana POC · (kanan) notifikasi · chip pengguna aktif (avatar, jabatan,
  username) dengan dropdown **Ganti pengguna** per alur, badge langkah dan tugas, tautan kembali ke halaman masuk.
- **Sidebar**: grup Penjaminan · Klaim · Konfigurasi · Monitor; badge merah jumlah tugas di "Inbox Persetujuan" dan
  "Inbox Klaim"; Mitra hanya melihat "Permohonan Baru" dan "Daftar Permohonan".
- **Area kerja**: breadcrumb kecil → judul + deskripsi satu baris → aksi utama kanan; lebar konten maksimal ±1280 px.
- **Halaman login**: sesuai mockup (panel merah + kartu logo putih; kartu pengguna sekali klik; urutan login bernomor).

## 4. Pola komponen inti
| Area | Pola |
|---|---|
| Uang | `Rp 1.234.567`, rata kanan di tabel; di kartu ringkasan boleh singkat "Rp 1,2 M" dengan tooltip nilai penuh |
| Tabel/daftar | Filter chip status di atas + pencarian; kolom identitas di kiri, uang rata kanan, aksi di kanan; header sticky; 10 baris per halaman; klik baris = buka detail di drawer kanan (tidak pindah halaman) |
| Form permohonan | 2 kolom: kiri form bertahap (Data Terjamin → Fasilitas → PKS), kanan **kartu preview IJK sticky** (nilai penjaminan, IJK, service charge, tag CAC/CBC) yang ter-update live (debounce 400 ms); validasi inline; tombol Ajukan aktif hanya bila valid; tombol kecil **"Isi contoh"** (Kasus A/B/C/D dari docs/05) khusus POC |
| Detail permohonan | Ringkasan di atas (nomor, status, jenis, nilai); **timeline persetujuan** (Steps: level, pejabat, keputusan, waktu, catatan); checklist rules R01–R06 hijau/merah dengan alasan; panel CIF + sumber IFG ID (A/B) |
| Inbox persetujuan | Kartu/baris tugas berisi ringkasan + tombol **Setuju** (utama) dan **Tolak** (outline); catatan wajib saat Tolak; modal konfirmasi; setelah aksi: toast, item hilang dari daftar, data di-refetch |
| Konfigurasi PKS/matriks | Banner status draft ("Menunggu persetujuan oleh approver"); **diff sebelum/sesudah berdampingan**, nilai berubah disorot; riwayat versi sebagai timeline; tombol Approve nonaktif untuk pembuat draft dengan tooltip alasan (maker-checker) |
| Connection Registry | Satu kartu per koneksi: nama, tipe, URL aktif, status, hasil uji terakhir; tombol **Uji Koneksi** dengan hasil inline (✓ 120 ms / ✗ pesan singkat); Approve terkunci sampai uji sukses ≤ 10 menit (tooltip) |
| Sertifikat & SK Klaim | Preview PDF di drawer/modal + tombol Unduh; nomor dokumen bisa disalin |
| Monitor | Audit trail: siapa, kapan, aksi, diff terformat; Event FAH: daftar dengan badge topic, jenis jurnal, waktu relatif, auto-refresh 5 s dengan indikator; link ke Kafka Console |

## 5. Umpan balik dan keadaan layar
- Loading: skeleton di area yang dimuat (bukan spinner satu layar penuh).
- Sukses/gagal: toast pesan bisnis ("Permohonan PRM/JKT/2026/000002 diajukan"); error RFC 7807 → kalimat ramah +
  "Detail teknis" berisi correlationId.
- Empty state: ilustrasi ringan/ikon + kalimat + aksi berikutnya ("Belum ada permohonan. Buat permohonan baru").
- Aksi yang tidak bisa dibatalkan (approve, bayar, keputusan klaim) selalu dengan konfirmasi.
- Badge dan inbox refetch otomatis tiap 5 s agar perpindahan peran saat demo langsung terlihat.

## 6. Aksesibilitas dan layar demo
- Kontras teks ≥ 4,5:1; focus ring jelas; semua aksi bisa dengan keyboard; ikon tanpa teks punya `aria-label`;
  status tidak hanya dibedakan warna (ikon + label).
- Uji di 1366×768 dan 1920×1080, zoom browser 110%; teks isi minimal 14 px; tidak ada scroll horizontal kecuali tabel
  lebar di dalam kotak sendiri.

## 7. Prioritas (sesuai sisa waktu)
| Prioritas | Isi | Target |
|---|---|---|
| P1 | Tema IFG + login baru + header Ganti pengguna + status tag + format uang + form dengan preview sticky + inbox | sebelum Sabtu 17.00 |
| P2 | Detail dengan timeline + diff konfigurasi + kartu koneksi dengan Uji Koneksi + preview PDF | Minggu |
| P3 | Skeleton, empty state, "Isi contoh", polish spasi | Senin pagi bila sempat (setelah code freeze hanya bug fix) |

## 8. Cek visual sebelum gladi
- [ ] Tidak ada sisa warna hijau tema lama; merah hanya untuk merek/aksi utama, status tetap semantik
- [ ] Semua uang `Rp` + titik ribuan, rata kanan di tabel
- [ ] Semua label Bahasa Indonesia; tidak ada JSON/UUID di tampilan utama
- [ ] Ganti pengguna ≤ 2 klik; badge tugas akurat setelah keputusan
- [ ] Refresh di setiap sub-halaman tidak 404; tampilan rapi di zoom 110%
