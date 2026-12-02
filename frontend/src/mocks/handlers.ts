// Handler MSW per layanan (path sama dengan yang dipanggil frontend: /api/<layanan>/...).
// Bentuk respons mengikuti docs/02 §5. Logika dibuat seminimal mungkin – hanya agar UI bisa didemokan sebelum backend siap.
import { delay, http, HttpResponse, type HttpHandler } from 'msw';
import type { HasilRule, Koneksi, MatriksBaris, Permohonan, PermohonanRequest } from '../api/types';
import { addAudit, addOutbox, db, hitungIjk } from './data';

const O = '/api/originasi';
const S = '/api/sertifikat';
const K = '/api/klaim';

const problem = (status: number, title: string, detail: string) =>
  HttpResponse.json({ type: 'about:blank', title, status, detail }, { status, headers: { 'Content-Type': 'application/problem+json' } });

const userOf = (req: Request) => req.headers.get('X-User') ?? 'anonim';

// Draft konfigurasi generik (PKS / MATRIKS / KONEKSI) – pola draft → submit → approve (docs/02 §1).
interface Draft {
  id: number;
  tipe: 'PKS' | 'MATRIKS' | 'KONEKSI';
  kode: string;
  status: string;
  dibuatOleh: string;
  sebelum: unknown;
  sesudah: Record<string, unknown>;
  testTerakhir?: { sukses: boolean; latencyMs: number; pesan: string; diujiPada: string };
}
const drafts: Draft[] = [];

function levelsFor(proses: string, nilai: number): MatriksBaris[] {
  return db.matriks.filter((m) => m.proses === proses && m.nilaiMin < nilai).sort((a, b) => a.level - b.level);
}

const originasi: HttpHandler[] = [
  // --- PKS
  http.get(`${O}/pks`, () => HttpResponse.json(db.pks)),
  http.get(`${O}/pks/:id`, ({ params }) => {
    const p = db.pks.find((x) => x.id === Number(params.id));
    return p ? HttpResponse.json(p) : problem(404, 'Tidak ditemukan', 'PKS tidak ditemukan');
  }),
  http.get(`${O}/pks/:id/aktif`, ({ params }) => {
    const p = db.pks.find((x) => x.id === Number(params.id));
    return p ? HttpResponse.json(p.versiAktif) : problem(404, 'Tidak ditemukan', 'PKS tidak ditemukan');
  }),
  http.post(`${O}/pks/:id/draft`, async ({ params, request }) => {
    const p = db.pks.find((x) => x.id === Number(params.id));
    if (!p) return problem(404, 'Tidak ditemukan', 'PKS tidak ditemukan');
    const body = (await request.json()) as Record<string, unknown>;
    const d: Draft = {
      id: ++db.seq.draft, tipe: 'PKS', kode: p.kode, status: 'DRAFT', dibuatOleh: userOf(request),
      sebelum: p.versiAktif?.params, sesudah: body,
    };
    drafts.push(d);
    return HttpResponse.json({ draftId: d.id, status: d.status, versi: (p.versi?.length ?? 0) + 1 }, { status: 201 });
  }),

  // --- Draft generik
  http.get(`${O}/konfigurasi/draft`, () => HttpResponse.json(drafts)),
  http.post(`${O}/konfigurasi/draft/:id/submit`, ({ params }) => {
    const d = drafts.find((x) => x.id === Number(params.id));
    if (!d) return problem(404, 'Tidak ditemukan', 'Draft tidak ditemukan');
    d.status = 'MENUNGGU_PERSETUJUAN';
    return HttpResponse.json(d);
  }),
  http.post(`${O}/konfigurasi/draft/:id/reject`, ({ params, request }) => {
    const d = drafts.find((x) => x.id === Number(params.id));
    if (!d) return problem(404, 'Tidak ditemukan', 'Draft tidak ditemukan');
    d.status = 'DITOLAK';
    addAudit(d.tipe, d.kode, 'REJECT', userOf(request), d.sebelum, d.sesudah);
    return HttpResponse.json(d);
  }),
  http.post(`${O}/konfigurasi/draft/:id/approve`, ({ params, request }) => {
    const d = drafts.find((x) => x.id === Number(params.id));
    if (!d) return problem(404, 'Tidak ditemukan', 'Draft tidak ditemukan');
    const user = userOf(request);
    if (user === d.dibuatOleh) return problem(409, 'Maker-checker', 'Approver tidak boleh sama dengan pembuat draft');
    if (d.tipe === 'KONEKSI' && !d.testTerakhir?.sukses)
      return problem(409, 'Uji koneksi belum sukses', 'Draft koneksi hanya bisa disetujui bila uji koneksi terakhir SUKSES');
    if (d.tipe === 'PKS') {
      const p = db.pks.find((x) => x.kode === d.kode)!;
      p.versi?.forEach((v) => (v.status = 'NONAKTIF'));
      const v = {
        id: d.id, versi: (p.versi?.length ?? 0) + 1, status: 'AKTIF',
        berlakuMulai: String(d.sesudah.berlakuMulai ?? new Date().toISOString().slice(0, 10)),
        params: (d.sesudah.params as Record<string, unknown>) ?? {}, catatan: String(d.sesudah.catatan ?? ''),
      };
      p.versi = [...(p.versi ?? []), v];
      p.versiAktif = v;
    } else if (d.tipe === 'MATRIKS') {
      const proses = String(d.sesudah.proses);
      for (const b of d.sesudah.baris as MatriksBaris[]) {
        const row = db.matriks.find((m) => m.proses === proses && m.level === b.level);
        if (row) Object.assign(row, b);
        else db.matriks.push({ ...b, proses: proses as MatriksBaris['proses'] });
      }
    } else {
      const k = db.koneksi.find((x) => x.kode === d.kode)!;
      Object.assign(k, d.sesudah, { versi: k.versi + 1, status: 'AKTIF', draftId: undefined, testTerakhir: d.testTerakhir });
    }
    d.status = 'AKTIF';
    addAudit(d.tipe, d.kode, 'APPROVE', user, d.sebelum, d.sesudah);
    return HttpResponse.json(d);
  }),

  // --- Matriks
  http.get(`${O}/matriks`, ({ request }) => {
    const proses = new URL(request.url).searchParams.get('proses');
    return HttpResponse.json(db.matriks.filter((m) => !proses || m.proses === proses).sort((a, b) => a.level - b.level));
  }),
  http.get(`${O}/matriks/levels`, ({ request }) => {
    const q = new URL(request.url).searchParams;
    return HttpResponse.json(levelsFor(q.get('proses') ?? 'PENJAMINAN', Number(q.get('nilai') ?? 0)));
  }),
  http.post(`${O}/matriks/draft`, async ({ request }) => {
    const body = (await request.json()) as Record<string, unknown>;
    const d: Draft = {
      id: ++db.seq.draft, tipe: 'MATRIKS', kode: String(body.proses), status: 'DRAFT', dibuatOleh: userOf(request),
      sebelum: db.matriks.filter((m) => m.proses === body.proses), sesudah: body,
    };
    drafts.push(d);
    return HttpResponse.json({ draftId: d.id, status: d.status }, { status: 201 });
  }),

  // --- Connection Registry
  http.get(`${O}/koneksi`, () => HttpResponse.json(db.koneksi)),
  http.get(`${O}/koneksi/:kode/aktif`, ({ params }) => {
    const k = db.koneksi.find((x) => x.kode === params.kode);
    return k ? HttpResponse.json({ ...k, secretRef: undefined }) : problem(404, 'Tidak ditemukan', 'Koneksi tidak ditemukan');
  }),
  http.post(`${O}/koneksi/:kode/draft`, async ({ params, request }) => {
    const k = db.koneksi.find((x) => x.kode === params.kode);
    if (!k) return problem(404, 'Tidak ditemukan', 'Koneksi tidak ditemukan');
    const body = (await request.json()) as Partial<Koneksi>;
    const d: Draft = {
      id: ++db.seq.draft, tipe: 'KONEKSI', kode: k.kode, status: 'DRAFT', dibuatOleh: userOf(request),
      sebelum: { url: k.url, username: k.username, secretRef: k.secretRef, timeoutMs: k.timeoutMs, retry: k.retry },
      sesudah: body as Record<string, unknown>,
    };
    drafts.push(d);
    k.draftId = d.id;
    return HttpResponse.json({ draftId: d.id, status: d.status }, { status: 201 });
  }),
  http.post(`${O}/koneksi/draft/:id/test`, async ({ params }) => {
    const d = drafts.find((x) => x.id === Number(params.id));
    if (!d) return problem(404, 'Tidak ditemukan', 'Draft tidak ditemukan');
    const url = String(d.sesudah.url ?? '');
    const valid = /wiremock-ifgid:8080\/(a|b)$|postgres:5432\/ods_(jpas|jamsyar)$|^fah\.jurnal\.v[12]$/.test(url);
    await delay(300);
    d.testTerakhir = {
      sukses: valid, latencyMs: valid ? 42 : 3000, pesan: valid ? 'OK' : 'Gagal terhubung: timeout 3000 ms',
      diujiPada: new Date().toISOString(),
    };
    return HttpResponse.json(d.testTerakhir);
  }),

  // --- Permohonan
  http.post(`${O}/permohonan/preview`, async ({ request }) => {
    const b = (await request.json()) as PermohonanRequest;
    const p = db.pks.find((x) => x.id === b.pksId)?.versiAktif?.params ?? {};
    const h = hitungIjk(b.plafond, b.tenorBulan, b.marginPerTahun ?? 0, p);
    const cacOk = (p.jenisPengajuan as string[]).includes('CAC') && b.plafond <= Number(p.batasPlafonCac);
    return HttpResponse.json({ ...h, jenis: cacOk ? 'CAC' : 'CBC' });
  }),
  http.post(`${O}/permohonan`, async ({ request }) => {
    await delay(400);
    const b = (await request.json()) as PermohonanRequest;
    const pks = db.pks.find((x) => x.id === b.pksId);
    if (!pks?.versiAktif) return problem(400, 'PKS tidak valid', 'PKS tidak ditemukan');
    const p = pks.versiAktif.params;
    const h = hitungIjk(b.plafond, b.tenorBulan, b.marginPerTahun ?? 0, p);
    const ifg = db.koneksi.find((k) => k.kode === 'IFG_ID')!;
    const varian = ifg.url.endsWith('/b') ? 'B' : 'A';
    const id = ++db.seq.permohonan;
    const rules: HasilRule[] = [
      { kode: 'R01', lulus: true, pesan: 'PKS aktif dan tanggal akad dalam masa berlaku' },
      { kode: 'R02', lulus: b.plafond >= Number(p.minPlafond) && b.plafond <= Number(p.maxPlafond), pesan: 'Plafond dalam rentang PKS' },
      { kode: 'R03', lulus: b.tenorBulan <= Number(p.maxTenorBulan), pesan: `Tenor ≤ ${p.maxTenorBulan} bulan` },
      { kode: 'R04', lulus: true, pesan: 'Sisa UCL mencukupi' },
      { kode: 'R05', lulus: b.nik !== '3273010101800009', pesan: b.nik === '3273010101800009' ? 'SHS belum lunas' : 'NIK tidak ada di blacklist SHS' },
    ];
    const cac = (p.jenisPengajuan as string[]).includes('CAC') && b.plafond <= Number(p.batasPlafonCac);
    rules.push({ kode: 'R06', lulus: true, pesan: cac ? 'Plafond ≤ batas CAC → CAC' : 'Plafond > batas CAC → CBC' });
    const tolak = rules.some((r) => !r.lulus);
    const pm: Permohonan = {
      id, nomor: `PRM/${b.kodeCabang}/2026/${String(id).padStart(6, '0')}`,
      status: tolak ? 'DITOLAK_SISTEM' : cac ? 'DISETUJUI' : 'MENUNGGU_PERSETUJUAN',
      jenis: tolak ? null : cac ? 'CAC' : 'CBC',
      cif: `CIF-${varian}-20261208-${String(id).padStart(4, '0')}`, cifSumber: `IFG-ID-${varian}`,
      nik: b.nik, namaTerjamin: b.namaTerjamin, plafond: b.plafond,
      nilaiPenjaminan: h.nilaiPenjaminan, ijk: h.ijk, serviceCharge: h.serviceCharge,
      hasilRules: rules, pksVersi: pks.versiAktif.versi, dibuatPada: new Date().toISOString(),
    };
    db.permohonan.unshift(pm);
    db.integrationLog.unshift({
      id: ++db.seq.log, kode: 'IFG_ID', endpoint: `${ifg.url}/ifgid/v1/cif`, status: 'SUKSES', httpStatus: 200,
      latencyMs: 35, waktu: new Date().toISOString(),
    });
    addAudit('PERMOHONAN', id, 'SUBMIT', userOf(request), null, { status: pm.status, jenis: pm.jenis });
    if (pm.status === 'MENUNGGU_PERSETUJUAN') {
      const lv = levelsFor('PENJAMINAN', pm.nilaiPenjaminan)[0];
      db.tugas.push({
        taskId: `t-${id}-1`, permohonanId: id, nomorPermohonan: pm.nomor, level: lv.level, jabatan: lv.jabatan,
        nilaiPenjaminan: pm.nilaiPenjaminan, dibuatPada: new Date().toISOString(),
      });
    }
    if (pm.status === 'DISETUJUI') buatTagihan(pm);
    return HttpResponse.json(pm, { status: 201 });
  }),
  http.get(`${O}/permohonan`, ({ request }) => {
    const status = new URL(request.url).searchParams.get('status');
    return HttpResponse.json(db.permohonan.filter((p) => !status || p.status === status));
  }),
  http.get(`${O}/permohonan/:id`, ({ params }) => {
    const p = db.permohonan.find((x) => x.id === Number(params.id));
    return p ? HttpResponse.json(p) : problem(404, 'Tidak ditemukan', 'Permohonan tidak ditemukan');
  }),
  http.get(`${O}/tugas`, ({ request }) => {
    const role = new URL(request.url).searchParams.get('role');
    return HttpResponse.json(db.tugas.filter((t) => !role || t.jabatan === role));
  }),
  http.post(`${O}/tugas/:taskId/selesai`, async ({ params, request }) => {
    const t = db.tugas.find((x) => x.taskId === params.taskId);
    if (!t) return problem(404, 'Tidak ditemukan', 'Tugas tidak ditemukan');
    const b = (await request.json()) as { keputusan: string; catatan?: string };
    const pm = db.permohonan.find((x) => x.id === t.permohonanId)!;
    db.tugas = db.tugas.filter((x) => x !== t);
    addAudit('PERMOHONAN', pm.id, `PERSETUJUAN_L${t.level}_${b.keputusan}`, userOf(request), null, b);
    if (b.keputusan === 'TOLAK') pm.status = 'DITOLAK';
    else {
      const next = levelsFor('PENJAMINAN', pm.nilaiPenjaminan).find((l) => l.level > t.level);
      if (next) db.tugas.push({ ...t, taskId: `t-${pm.id}-${next.level}`, level: next.level, jabatan: next.jabatan, dibuatPada: new Date().toISOString() });
      else {
        pm.status = 'DISETUJUI';
        buatTagihan(pm);
      }
    }
    return HttpResponse.json({ taskId: t.taskId, status: pm.status });
  }),

  // --- Lain-lain
  http.get(`${O}/ods/nasabah`, ({ request }) => {
    const nik = new URL(request.url).searchParams.get('nik');
    const sumber = db.koneksi.find((k) => k.kode === 'ODS_SOURCE')!.url.split('/').pop()!;
    return HttpResponse.json({ sumber, data: (db.ods[sumber] ?? []).filter((n) => !nik || n.nik === nik) });
  }),
  http.get(`${O}/audit`, ({ request }) => {
    const q = new URL(request.url).searchParams;
    return HttpResponse.json(
      db.audit.filter((a) => (!q.get('entitas') || a.entitas === q.get('entitas')) && (!q.get('entitasId') || a.entitasId === q.get('entitasId'))),
    );
  }),
  http.get(`${O}/integration-log`, ({ request }) => {
    const kode = new URL(request.url).searchParams.get('kode');
    return HttpResponse.json(db.integrationLog.filter((l) => !kode || l.kode === kode));
  }),
];

function fahTopic() {
  return db.koneksi.find((k) => k.kode === 'FAH_TOPIC')!.url;
}

function buatTagihan(pm: Permohonan) {
  db.tagihan.unshift({
    id: ++db.seq.tagihan, permohonanId: pm.id, nomorPermohonan: pm.nomor, namaTerjamin: pm.namaTerjamin ?? '',
    totalTagihan: pm.serviceCharge, status: 'BELUM_BAYAR',
  });
  addOutbox(db.outboxSertifikat, 'JurnalFah', fahTopic(), 'sertifikat-ijk-service', {
    jenisTransaksi: 'PIUTANG_IJK', referensi: pm.nomor, jumlah: pm.ijk,
  });
}

const sertifikatHandlers: HttpHandler[] = [
  http.post(`${S}/ijk/hitung`, async ({ request }) => {
    const b = (await request.json()) as { plafond: number; tenorBulan: number; marginPerTahun?: number; params: Record<string, unknown> };
    return HttpResponse.json(hitungIjk(b.plafond, b.tenorBulan, b.marginPerTahun ?? 0, b.params));
  }),
  http.get(`${S}/tagihan-ijk`, ({ request }) => {
    const status = new URL(request.url).searchParams.get('status');
    return HttpResponse.json(db.tagihan.filter((t) => !status || t.status === status));
  }),
  http.post(`${S}/tagihan-ijk/:id/bayar`, async ({ params }) => {
    const t = db.tagihan.find((x) => x.id === Number(params.id));
    if (!t) return problem(404, 'Tidak ditemukan', 'Tagihan tidak ditemukan');
    if (t.status === 'LUNAS') return problem(409, 'Sudah lunas', 'Tagihan sudah dibayar');
    await delay(500);
    t.status = 'LUNAS';
    const pm = db.permohonan.find((x) => x.id === t.permohonanId);
    const nomor = `SK/JKT/202612/${String(++db.seq.sertifikat).padStart(6, '0')}`;
    db.sertifikat.unshift({
      nomor, permohonanId: t.permohonanId, nik: pm?.nik ?? '', nama: t.namaTerjamin, nilaiPenjaminan: pm?.nilaiPenjaminan ?? 0,
      tanggalMulai: '2026-12-08', tanggalAkhir: '2028-12-08', status: 'AKTIF', statusIjk: 'LUNAS',
    });
    addOutbox(db.outboxSertifikat, 'JurnalFah', fahTopic(), 'sertifikat-ijk-service', {
      jenisTransaksi: 'PENERIMAAN_IJK', referensi: nomor, jumlah: t.totalTagihan,
    });
    addOutbox(db.outboxSertifikat, 'SertifikatTerbit', 'sertifikat.terbit', 'sertifikat-ijk-service', { nomorSertifikat: nomor });
    return HttpResponse.json({ tagihanId: t.id, status: t.status, nomorSertifikat: nomor });
  }),
  http.get(`${S}/sertifikat`, () => HttpResponse.json(db.sertifikat)),
  http.get(`${S}/sertifikat/:nomor`, ({ params }) => {
    const s = db.sertifikat.find((x) => x.nomor === decodeURIComponent(String(params.nomor)));
    return s ? HttpResponse.json(s) : problem(404, 'Tidak ditemukan', 'Sertifikat tidak ditemukan');
  }),
  http.get(`${S}/outbox`, () => HttpResponse.json(db.outboxSertifikat)),
];

const klaimHandlers: HttpHandler[] = [
  http.get(`${K}/sertifikat-ref`, ({ request }) => {
    const q = new URL(request.url).searchParams;
    return HttpResponse.json(
      db.sertifikat.filter((s) => (!q.get('nik') || s.nik === q.get('nik')) && (!q.get('nomor') || s.nomor === q.get('nomor'))),
    );
  }),
  http.post(`${K}/klaim/validasi`, async ({ request }) => HttpResponse.json(validasiKlaim(await request.json()))),
  http.post(`${K}/klaim`, async ({ request }) => {
    const b = (await request.json()) as Record<string, unknown>;
    const v = validasiKlaim(b);
    const id = ++db.seq.klaim;
    const k = {
      id, nomor: `KLM/JKT/2026/${String(id).padStart(5, '0')}`, nomorSertifikat: String(b.nomorSertifikat),
      status: v.lulus ? 'MENUNGGU_PERSETUJUAN' : 'DITOLAK_SISTEM', nilaiDiajukan: Number(b.nilaiDiajukan),
      nilaiDisetujui: v.lulus ? v.nilaiDisetujui : null, nomorSk: null, checklist: v.checklist,
    };
    db.klaim.unshift(k);
    return HttpResponse.json(k, { status: 201 });
  }),
  http.get(`${K}/klaim`, () => HttpResponse.json(db.klaim)),
  http.get(`${K}/klaim/:id`, ({ params }) => {
    const k = db.klaim.find((x) => x.id === Number(params.id));
    return k ? HttpResponse.json(k) : problem(404, 'Tidak ditemukan', 'Klaim tidak ditemukan');
  }),
  http.get(`${K}/tugas`, ({ request }) => {
    const role = new URL(request.url).searchParams.get('role');
    const out = db.klaim
      .filter((k) => k.status === 'MENUNGGU_PERSETUJUAN')
      .map((k) => ({ taskId: `k-${k.id}`, klaimId: k.id, nomorKlaim: k.nomor, level: 1, jabatan: 'PEMRAKARSA_KLAIM', nilaiKlaim: k.nilaiDisetujui }));
    return HttpResponse.json(out.filter((t) => !role || t.jabatan === role));
  }),
  http.get(`${K}/outbox`, () => HttpResponse.json(db.outboxKlaim)),
];

function validasiKlaim(raw: unknown) {
  const b = raw as { nomorSertifikat: string; kolektibilitas: number; hariTunggakan: number; outstandingPokok: number; nilaiDiajukan: number };
  const s = db.sertifikat.find((x) => x.nomor === b.nomorSertifikat);
  const batas = Math.min(b.outstandingPokok * 0.75, s?.nilaiPenjaminan ?? 0);
  const checklist: HasilRule[] = [
    { kode: 'K01', lulus: s?.status === 'AKTIF', pesan: 'Sertifikat berstatus AKTIF' },
    { kode: 'K02', lulus: s?.statusIjk === 'LUNAS', pesan: 'IJK sudah LUNAS' },
    { kode: 'K03', lulus: b.kolektibilitas >= 3, pesan: 'Kolektibilitas ≥ 3' },
    { kode: 'K04', lulus: b.hariTunggakan >= 90, pesan: 'Hari tunggakan ≥ 90' },
    { kode: 'K05', lulus: true, pesan: 'Pengajuan ≤ 180 hari sejak wanprestasi' },
    { kode: 'K06', lulus: b.nilaiDiajukan <= batas, pesan: `Nilai klaim ≤ ${batas}` },
  ];
  const lulus = checklist.every((c) => c.lulus);
  return { lulus, nilaiDisetujui: lulus ? Math.min(b.nilaiDiajukan, batas) : null, checklist };
}

export const handlersByService: Record<'originasi' | 'sertifikat' | 'klaim', HttpHandler[]> = {
  originasi,
  sertifikat: sertifikatHandlers,
  klaim: klaimHandlers,
};
