// Handler MSW per grup "layanan:grup" (lihat enabled.ts). Path sama dengan yang dipanggil frontend: /api/<layanan>/...
// Bentuk respons mengikuti docs/02 dan DTO backend yang sudah ter-deploy. Logika seminimal mungkin – hanya agar UI
// bisa didemokan sebelum backend siap.
import { delay, http, HttpResponse, type HttpHandler } from 'msw';
import type {
  DraftView, HasilRule, KeputusanTugas, Koneksi, LevelKewenangan, MatriksBaris, Permohonan, PermohonanRequest, PksParams,
  TipeKonfigurasi,
} from '../api/types';
import { addAudit, addOutbox, db, hitungIjk, PARAM_KEYS, paramsAktif, type MockPks } from './data';
import { pdfSederhana } from './pdf';

const O = '/api/originasi';
const S = '/api/sertifikat';
const K = '/api/klaim';

const problem = (status: number, title: string, detail: string) =>
  HttpResponse.json({ type: 'about:blank', title, status, detail }, { status, headers: { 'Content-Type': 'application/problem+json' } });
const tidakAda = (apa: string) => problem(404, 'Not Found', `${apa} tidak ditemukan.`);

const userOf = (req: Request) => req.headers.get('X-User') ?? 'anonim';
const rolesOf = (req: Request) => (req.headers.get('X-Roles') ?? '').split(',').map((r) => r.trim()).filter(Boolean);
const nowIso = () => new Date().toISOString();
const hariIni = () => new Date().toLocaleDateString('sv-SE'); // YYYY-MM-DD waktu lokal

async function bodyOf<T>(request: Request): Promise<T | null> {
  try {
    return (await request.json()) as T;
  } catch {
    return null;
  }
}

// ---------------------------------------------------------------- konfigurasi (PKS, matriks, draft generik)

const MAKER = 'ADMIN_KONFIGURASI';
const APPROVER = 'APPROVER_KONFIGURASI';
const butuhRole = (role: string) => problem(403, 'Forbidden', `Aksi ini membutuhkan role ${role}.`);

function ringkas(p: MockPks) {
  const { versi: _versi, ...r } = p;
  return r;
}

function buatDraft(request: Request, tipe: TipeKonfigurasi, referensi: string, payload: Record<string, unknown>, sebelum: Record<string, unknown> | null): DraftView {
  const d: DraftView = {
    id: ++db.seq.draft, tipe, referensi, status: 'DRAFT', payload, sebelum, hasilUji: null, dibuatOleh: userOf(request),
    dibuatPada: nowIso(), diputusOleh: null, diputusPada: null, catatan: (payload.catatan as string | undefined) ?? null,
  };
  db.drafts.unshift(d);
  addAudit(tipe, referensi, 'DRAFT_DIBUAT', d.dibuatOleh, sebelum, payload);
  return d;
}

function levelsFor(proses: string, nilai: number): LevelKewenangan[] {
  return db.matriks
    .filter((m) => m.proses === proses && m.status === 'AKTIF' && m.nilaiMin < nilai)
    .sort((a, b) => a.level - b.level)
    .map(({ level, jabatan, nilaiMin }) => ({ level, jabatan, nilaiMin }));
}

function terapkanDraft(d: DraftView, user: string) {
  if (d.tipe === 'PKS') {
    const p = db.pks.find((x) => String(x.id) === d.referensi)!;
    p.versi.forEach((v) => v.status === 'AKTIF' && (v.status = 'NONAKTIF'));
    const v = {
      id: 1000 + d.id, versi: p.versi.length + 1, status: 'AKTIF', berlakuMulai: String(d.payload.berlakuMulai),
      params: d.payload.params as PksParams, dibuatOleh: d.dibuatOleh, disetujuiOleh: user, disetujuiPada: nowIso(),
      catatan: d.catatan,
    };
    p.versi.unshift(v);
    Object.assign(p, { versiAktif: v.versi, pksVersiIdAktif: v.id, berlakuMulai: v.berlakuMulai });
  } else if (d.tipe === 'MATRIKS') {
    const proses = d.referensi as MatriksBaris['proses'];
    const lama = db.matriks.filter((m) => m.proses === proses && m.status === 'AKTIF');
    const versi = (lama[0]?.versi ?? 0) + 1;
    lama.forEach((m) => (m.status = 'NONAKTIF'));
    for (const b of d.payload.baris as LevelKewenangan[]) {
      db.matriks.push({ ...b, id: db.matriks.length + 1, proses, versi, status: 'AKTIF' });
    }
  } else {
    const k = db.koneksi.find((x) => x.kode === d.referensi)!;
    const { catatan: _c, ...isi } = d.payload;
    Object.assign(k, isi, { versi: k.versi + 1, status: 'AKTIF', draftId: undefined, testTerakhir: d.hasilUji });
  }
}

const konfigurasi: HttpHandler[] = [
  http.get(`${O}/pks`, () => HttpResponse.json(db.pks.map(ringkas))),
  http.get(`${O}/pks/:id`, ({ params }) => {
    const p = db.pks.find((x) => x.id === Number(params.id));
    if (!p) return tidakAda('PKS');
    return HttpResponse.json({
      pks: ringkas(p), riwayatVersi: [...p.versi].sort((a, b) => b.versi - a.versi),
      draft: db.drafts.filter((d) => d.tipe === 'PKS' && d.referensi === String(p.id)),
    });
  }),
  http.get(`${O}/pks/:id/aktif`, ({ params }) => {
    const p = db.pks.find((x) => x.id === Number(params.id));
    const v = p?.versi.find((x) => x.status === 'AKTIF');
    if (!p || !v) return tidakAda('PKS');
    return HttpResponse.json({
      pksId: p.id, nomorPks: p.nomorPks, pksVersiId: v.id, versi: v.versi, berlakuMulai: v.berlakuMulai,
      tanggalAwal: p.tanggalAwal, tanggalAkhir: p.tanggalAkhir, params: v.params,
    });
  }),
  http.post(`${O}/pks/:id/draft`, async ({ params, request }) => {
    if (!rolesOf(request).includes(MAKER)) return butuhRole(MAKER);
    const p = db.pks.find((x) => x.id === Number(params.id));
    if (!p) return tidakAda('PKS');
    const b = await bodyOf<{ params?: Record<string, unknown>; berlakuMulai?: string; catatan?: string }>(request);
    if (!b?.params || !Object.keys(b.params).length || !b.berlakuMulai) return problem(400, 'Bad Request', 'params dan berlakuMulai wajib diisi.');
    const asing = Object.keys(b.params).filter((k) => !PARAM_KEYS.includes(k));
    if (asing.length) return problem(400, 'Bad Request', `Kunci params tidak dikenal: ${asing.join(', ')}.`);
    const aktif = p.versi.find((v) => v.status === 'AKTIF')!;
    const d = buatDraft(request, 'PKS', String(p.id), { params: { ...aktif.params, ...b.params }, berlakuMulai: b.berlakuMulai, catatan: b.catatan ?? null },
      { versi: aktif.versi, params: aktif.params, berlakuMulai: aktif.berlakuMulai });
    return HttpResponse.json(d, { status: 201 });
  }),

  http.get(`${O}/matriks`, ({ request }) => {
    const proses = new URL(request.url).searchParams.get('proses');
    if (proses !== 'PENJAMINAN' && proses !== 'KLAIM') return problem(400, 'Bad Request', 'proses harus PENJAMINAN atau KLAIM.');
    return HttpResponse.json(db.matriks.filter((m) => m.proses === proses && m.status === 'AKTIF').sort((a, b) => a.level - b.level));
  }),
  http.get(`${O}/matriks/levels`, ({ request }) => {
    const q = new URL(request.url).searchParams;
    return HttpResponse.json(levelsFor(q.get('proses') ?? 'PENJAMINAN', Number(q.get('nilai') ?? 0)));
  }),
  http.post(`${O}/matriks/draft`, async ({ request }) => {
    if (!rolesOf(request).includes(MAKER)) return butuhRole(MAKER);
    const b = await bodyOf<{ proses: string; baris: LevelKewenangan[]; catatan?: string }>(request);
    if (!b || (b.proses !== 'PENJAMINAN' && b.proses !== 'KLAIM') || !b.baris?.length) return problem(400, 'Bad Request', 'proses dan baris wajib diisi.');
    const aktif = db.matriks.filter((m) => m.proses === b.proses && m.status === 'AKTIF');
    const gabung = new Map(aktif.map(({ level, jabatan, nilaiMin }) => [level, { level, jabatan, nilaiMin }]));
    b.baris.forEach((x) => gabung.set(x.level, x));
    const baris = [...gabung.values()].sort((x, y) => x.level - y.level);
    const versi = aktif[0]?.versi ?? 0;
    const strip = aktif.map(({ level, jabatan, nilaiMin }) => ({ level, jabatan, nilaiMin }));
    const d = buatDraft(request, 'MATRIKS', b.proses, { proses: b.proses, versi: versi + 1, baris, catatan: b.catatan ?? null },
      { proses: b.proses, versi, baris: strip });
    return HttpResponse.json(d, { status: 201 });
  }),

  http.get(`${O}/konfigurasi/draft`, ({ request }) => {
    const q = new URL(request.url).searchParams;
    return HttpResponse.json(
      db.drafts.filter((d) => (!q.get('status') || d.status === q.get('status')) && (!q.get('tipe') || d.tipe === q.get('tipe'))),
    );
  }),
  http.get(`${O}/konfigurasi/draft/:id`, ({ params }) => {
    const d = db.drafts.find((x) => x.id === Number(params.id));
    return d ? HttpResponse.json(d) : tidakAda('Draft');
  }),
  http.post(`${O}/konfigurasi/draft/:id/submit`, ({ params, request }) => {
    if (!rolesOf(request).includes(MAKER)) return butuhRole(MAKER);
    const d = db.drafts.find((x) => x.id === Number(params.id));
    if (!d) return tidakAda('Draft');
    if (d.status !== 'DRAFT') return problem(409, 'Conflict', `Draft berstatus ${d.status}, submit butuh DRAFT.`);
    d.status = 'MENUNGGU_PERSETUJUAN';
    addAudit(d.tipe, d.referensi, 'DRAFT_DIAJUKAN', userOf(request), null, { draftId: d.id });
    return HttpResponse.json(d);
  }),
  ...(['approve', 'reject'] as const).map((aksi) =>
    http.post(`${O}/konfigurasi/draft/:id/${aksi}`, async ({ params, request }) => {
      const d = db.drafts.find((x) => x.id === Number(params.id));
      if (!d) return tidakAda('Draft');
      if (!rolesOf(request).includes(APPROVER)) return butuhRole(APPROVER);
      const user = userOf(request);
      if (user.toLowerCase() === d.dibuatOleh.toLowerCase())
        return problem(403, 'Forbidden', `Maker-checker: draft tidak boleh diputus oleh pembuatnya (${d.dibuatOleh}).`);
      if (d.status !== 'MENUNGGU_PERSETUJUAN') return problem(409, 'Conflict', `Draft berstatus ${d.status}, butuh MENUNGGU_PERSETUJUAN.`);
      if (aksi === 'approve') {
        if (d.tipe === 'KONEKSI' && !d.hasilUji?.sukses)
          return problem(409, 'Conflict', 'Draft koneksi hanya bisa disetujui bila uji koneksi terakhir SUKSES.');
        terapkanDraft(d, user);
        d.status = 'DISETUJUI';
      } else {
        const b = await bodyOf<{ catatan?: string }>(request);
        d.status = 'DITOLAK';
        if (b?.catatan) d.catatan = b.catatan;
      }
      d.diputusOleh = user;
      d.diputusPada = nowIso();
      addAudit(d.tipe, d.referensi, aksi === 'approve' ? 'DRAFT_DISETUJUI' : 'DRAFT_DITOLAK', user, d.sebelum, d.payload);
      return HttpResponse.json(d);
    }),
  ),
];

// ---------------------------------------------------------------- Connection Registry

const koneksi: HttpHandler[] = [
  http.get(`${O}/koneksi`, () => HttpResponse.json(db.koneksi)),
  http.get(`${O}/koneksi/:kode/aktif`, ({ params }) => {
    const k = db.koneksi.find((x) => x.kode === params.kode);
    return k ? HttpResponse.json({ ...k, secretRef: undefined }) : tidakAda('Koneksi');
  }),
  http.post(`${O}/koneksi/:kode/draft`, async ({ params, request }) => {
    if (!rolesOf(request).includes(MAKER)) return butuhRole(MAKER);
    const k = db.koneksi.find((x) => x.kode === params.kode);
    if (!k) return tidakAda('Koneksi');
    const b = (await bodyOf<Partial<Koneksi> & { catatan?: string }>(request)) ?? {};
    const sebelum = { url: k.url, username: k.username, secretRef: k.secretRef, timeoutMs: k.timeoutMs, retry: k.retry };
    const d = buatDraft(request, 'KONEKSI', k.kode, { ...sebelum, ...b }, sebelum);
    k.draftId = d.id;
    return HttpResponse.json(d, { status: 201 });
  }),
  http.post(`${O}/koneksi/draft/:id/test`, async ({ params }) => {
    const d = db.drafts.find((x) => x.id === Number(params.id) && x.tipe === 'KONEKSI');
    if (!d) return tidakAda('Draft');
    const url = String(d.payload.url ?? '');
    const valid = /wiremock-ifgid:8080\/(a|b)$|postgres:5432\/ods_(jpas|jamsyar)$|^fah\.jurnal\.v[12]$/.test(url);
    await delay(300);
    d.hasilUji = {
      sukses: valid, latencyMs: valid ? 42 : 3000, pesan: valid ? 'OK' : 'Gagal terhubung: timeout 3000 ms', diujiPada: nowIso(),
    };
    return HttpResponse.json(d.hasilUji);
  }),
];

// ---------------------------------------------------------------- Permohonan (preview, submit, daftar, detail)

/** Validasi input yang sama untuk preview dan submit; null = valid. */
function cekInput(b: Partial<PermohonanRequest> | null, p: PksParams | undefined, lengkap: boolean): string | null {
  if (!b || !b.pksId || !p) return 'pksId tidak valid.';
  if (!b.plafond || b.plafond <= 0) return 'plafond harus > 0.';
  if (!b.tenorBulan || b.tenorBulan <= 0) return 'tenorBulan harus > 0.';
  if (p.metodeIjk === 'OUTSTANDING' && p.skemaAngsuran === 'ANUITAS' && (b.marginPerTahun === undefined || b.marginPerTahun === null))
    return 'marginPerTahun wajib untuk skema ANUITAS.';
  if (lengkap) {
    if (!/^\d{16}$/.test(b.nik ?? '')) return 'nik harus 16 digit.';
    if (!b.namaTerjamin?.trim()) return 'namaTerjamin wajib diisi.';
    if (!b.tanggalAkad) return 'tanggalAkad wajib diisi.';
    if (!b.kodeCabang) return 'kodeCabang wajib diisi.';
  }
  return null;
}

const jenisDari = (p: PksParams, plafond: number): 'CAC' | 'CBC' | null =>
  p.jenisPengajuan.includes('CAC') && plafond <= p.batasPlafonCac ? 'CAC' : p.jenisPengajuan.includes('CBC') ? 'CBC' : null;

const BLACKLIST_SHS = ['3273010101800009'];

async function submitPermohonan(request: Request, kanal: 'WEB' | 'H2H') {
  await delay(400);
  const b = await bodyOf<PermohonanRequest>(request);
  const pks = db.pks.find((x) => x.id === b?.pksId);
  const versi = pks?.versi.find((v) => v.status === 'AKTIF');
  const p = versi?.params;
  const salah = cekInput(b, p, true);
  if (salah || !b || !pks || !versi || !p) return problem(400, 'Bad Request', salah ?? 'Permohonan tidak valid.');

  const h = hitungIjk(b.plafond, b.tenorBulan, b.marginPerTahun ?? 0, p);
  const ifg = db.koneksi.find((k) => k.kode === 'IFG_ID')!;
  const varian = ifg.url.endsWith('/b') ? 'B' : 'A';
  const id = ++db.seq.permohonan;
  const terpakai = db.permohonan
    .filter((x) => x.pksId === pks.id && (x.status === 'DISETUJUI' || x.status === 'MENUNGGU_PERSETUJUAN'))
    .reduce((s, x) => s + x.nilaiPenjaminan, 0);
  const jenis = jenisDari(p, b.plafond);
  const masaBerlaku = b.tanggalAkad >= pks.tanggalAwal && b.tanggalAkad <= pks.tanggalAkhir;
  const shs = BLACKLIST_SHS.includes(b.nik);
  const rules: HasilRule[] = [
    { kode: 'R01', lulus: masaBerlaku, pesan: masaBerlaku ? 'PKS aktif dan tanggal akad dalam masa berlaku PKS' : 'Tanggal akad di luar masa berlaku PKS' },
    { kode: 'R02', lulus: b.plafond >= p.minPlafond && b.plafond <= p.maxPlafond, pesan: `Plafond dalam rentang ${p.minPlafond}–${p.maxPlafond}` },
    { kode: 'R03', lulus: b.tenorBulan <= p.maxTenorBulan, pesan: `Tenor ≤ ${p.maxTenorBulan} bulan` },
    { kode: 'R04', lulus: terpakai + h.nilaiPenjaminan <= p.uclKuota, pesan: 'Sisa UCL mencukupi nilai penjaminan' },
    { kode: 'R05', lulus: !shs, pesan: shs ? 'SHS belum lunas' : 'NIK tidak ada di daftar SHS/blacklist' },
    { kode: 'R06', lulus: jenis !== null, pesan: jenis === 'CAC' ? 'Plafond ≤ batas CAC → CAC' : p.jenisPengajuan.includes('CAC') ? 'Plafond > batas CAC → CBC' : 'PKS hanya CBC → CBC' },
  ];
  const tolak = rules.some((r) => !r.lulus);
  const levels = !tolak && jenis === 'CBC' ? levelsFor('PENJAMINAN', h.nilaiPenjaminan) : undefined;
  const tgl = hariIni().replaceAll('-', '');
  const pm: Permohonan = {
    id, nomor: `PRM/${b.kodeCabang}/${tgl.slice(0, 4)}/${String(id).padStart(6, '0')}`,
    status: tolak ? 'DITOLAK_SISTEM' : jenis === 'CAC' ? 'DISETUJUI' : 'MENUNGGU_PERSETUJUAN',
    jenis: tolak ? null : jenis,
    cif: `CIF-${varian}-${tgl}-${String(id).padStart(4, '0')}`, cifSumber: `IFG-ID-${varian}`,
    pksId: pks.id, nomorPks: pks.nomorPks, pksVersi: versi.versi, kanal, kodeCabang: b.kodeCabang, asalData: b.asalData,
    nik: b.nik, namaTerjamin: b.namaTerjamin, plafond: b.plafond, tenorBulan: b.tenorBulan,
    marginPerTahun: b.marginPerTahun ?? null, tanggalAkad: b.tanggalAkad,
    nilaiPenjaminan: h.nilaiPenjaminan, ijk: h.ijk, biayaMeterai: h.biayaMeterai, biayaAdministrasi: h.biayaAdministrasi,
    serviceCharge: h.serviceCharge, hasilRules: rules, dibuatOleh: userOf(request), dibuatPada: nowIso(),
    riwayatPersetujuan: [], levelDibutuhkan: levels,
  };
  db.permohonan.unshift(pm);
  db.integrationLog.unshift({
    id: ++db.seq.log, kode: 'IFG_ID', endpoint: `${ifg.url}/ifgid/v1/cif`, status: 'SUKSES', httpStatus: 200, latencyMs: 35, waktu: nowIso(),
  });
  addAudit('PERMOHONAN', id, 'SUBMIT', pm.dibuatOleh!, null, { status: pm.status, jenis: pm.jenis });
  if (levels?.length) buatTugas(pm, levels[0]);
  if (pm.status === 'DISETUJUI') buatTagihan(pm);
  return HttpResponse.json(pm, { status: 201 });
}

function buatTugas(pm: Permohonan, lv: LevelKewenangan) {
  db.tugas.push({
    taskId: `task-${++db.seq.task}`, permohonanId: pm.id, nomorPermohonan: pm.nomor, level: lv.level, jabatan: lv.jabatan,
    nilaiPenjaminan: pm.nilaiPenjaminan, dibuatPada: nowIso(),
  });
}

const permohonan: HttpHandler[] = [
  http.post(`${O}/permohonan/preview`, async ({ request }) => {
    const b = await bodyOf<PermohonanRequest>(request);
    const pks = db.pks.find((x) => x.id === b?.pksId);
    const versi = pks?.versi.find((v) => v.status === 'AKTIF');
    const salah = cekInput(b, versi?.params, false);
    if (salah || !b || !versi) return problem(400, 'Bad Request', salah ?? 'Permohonan tidak valid.');
    await delay(150);
    const h = hitungIjk(b.plafond, b.tenorBulan, b.marginPerTahun ?? 0, versi.params);
    return HttpResponse.json({ ...h, jenis: jenisDari(versi.params, b.plafond), pksVersi: versi.versi });
  }),
  http.post(`${O}/permohonan`, ({ request }) => submitPermohonan(request, 'WEB')),
  http.post(`${O}/h2h/v1/permohonan`, ({ request }) =>
    request.headers.get('X-API-Key') === 'demo-bsn-key' ? submitPermohonan(request, 'H2H') : problem(401, 'Unauthorized', 'X-API-Key tidak valid.'),
  ),
  http.get(`${O}/permohonan`, ({ request }) => {
    const status = new URL(request.url).searchParams.get('status');
    return HttpResponse.json(
      db.permohonan.filter((p) => !status || p.status === status).map(({ riwayatPersetujuan: _r, levelDibutuhkan: _l, ...x }) => x),
    );
  }),
  http.get(`${O}/permohonan/:id`, ({ params }) => {
    const p = db.permohonan.find((x) => x.id === Number(params.id));
    return p ? HttpResponse.json(p) : tidakAda('Permohonan');
  }),
];

// ---------------------------------------------------------------- Inbox tugas persetujuan penjaminan

const tugas: HttpHandler[] = [
  http.get(`${O}/tugas`, ({ request }) => {
    const role = new URL(request.url).searchParams.get('role');
    return HttpResponse.json(db.tugas.filter((t) => !role || t.jabatan === role));
  }),
  http.post(`${O}/tugas/:taskId/selesai`, async ({ params, request }) => {
    const t = db.tugas.find((x) => x.taskId === params.taskId);
    if (!t) return tidakAda('Tugas');
    if (!rolesOf(request).includes(t.jabatan)) return problem(403, 'Forbidden', `Tugas ini untuk role ${t.jabatan}.`);
    const b = await bodyOf<KeputusanTugas>(request);
    if (b?.keputusan !== 'SETUJU' && b?.keputusan !== 'TOLAK') return problem(400, 'Bad Request', 'keputusan harus SETUJU atau TOLAK.');
    if (b.keputusan === 'TOLAK' && !b.catatan?.trim()) return problem(400, 'Bad Request', 'Catatan wajib diisi bila menolak.');
    const pm = db.permohonan.find((x) => x.id === t.permohonanId)!;
    db.tugas = db.tugas.filter((x) => x !== t);
    const user = userOf(request);
    pm.riwayatPersetujuan = [
      ...(pm.riwayatPersetujuan ?? []),
      { level: t.level, jabatan: t.jabatan, keputusan: b.keputusan, catatan: b.catatan ?? null, diputusOleh: user, diputusPada: nowIso() },
    ];
    const sebelum = pm.status;
    if (b.keputusan === 'TOLAK') pm.status = 'DITOLAK';
    else {
      const next = (pm.levelDibutuhkan ?? []).find((l) => l.level > t.level);
      if (next) buatTugas(pm, next);
      else {
        pm.status = 'DISETUJUI';
        buatTagihan(pm);
      }
    }
    addAudit('PERMOHONAN', pm.id, `PERSETUJUAN_L${t.level}_${b.keputusan}`, user, { status: sebelum }, { status: pm.status, catatan: b.catatan ?? null });
    return HttpResponse.json({ taskId: t.taskId, permohonanId: pm.id, status: pm.status });
  }),
];

// ---------------------------------------------------------------- ODS, audit, integration log

const monitor: HttpHandler[] = [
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
    id: ++db.seq.tagihan, permohonanId: pm.id, nomorPermohonan: pm.nomor, nik: pm.nik, namaTerjamin: pm.namaTerjamin ?? '',
    jumlahIjk: pm.ijk, biayaMeterai: pm.biayaMeterai ?? 0, biayaAdministrasi: pm.biayaAdministrasi ?? 0,
    totalTagihan: pm.serviceCharge, status: 'BELUM_BAYAR', referensiBayar: null, dibayarPada: null, dibuatPada: nowIso(),
  });
  addOutbox(db.outboxSertifikat, 'JurnalFah', fahTopic(), 'sertifikat-ijk-service', {
    jenisTransaksi: 'PIUTANG_IJK', referensi: pm.nomor, jumlah: pm.ijk,
  });
}

const ijk: HttpHandler[] = [
  http.post(`${S}/ijk/hitung`, async ({ request }) => {
    const b = await bodyOf<{ plafond: number; tenorBulan: number; marginPerTahun?: number; params: Partial<PksParams> }>(request);
    if (!b?.params || !b.plafond || !b.tenorBulan) return problem(400, 'Bad Request', 'plafond, tenorBulan dan params wajib diisi.');
    if (b.params.metodeIjk === 'OUTSTANDING' && !b.params.skemaAngsuran) return problem(400, 'Bad Request', 'params.skemaAngsuran wajib untuk metode OUTSTANDING.');
    if (b.params.metodeIjk === 'OUTSTANDING' && b.params.skemaAngsuran === 'ANUITAS' && b.marginPerTahun == null)
      return problem(400, 'Bad Request', 'marginPerTahun wajib untuk skema ANUITAS.');
    return HttpResponse.json(hitungIjk(b.plafond, b.tenorBulan, b.marginPerTahun ?? 0, b.params));
  }),
];

const tagihan: HttpHandler[] = [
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
    t.referensiBayar = `IFGPAY-${Date.now()}`;
    t.dibayarPada = nowIso();
    const pm = db.permohonan.find((x) => x.id === t.permohonanId);
    const params2 = paramsAktif(pm?.pksId ?? 1);
    const nomor = `SK/${pm?.kodeCabang ?? 'JKT'}/202612/${String(++db.seq.sertifikat).padStart(6, '0')}`;
    const mulai = pm?.tanggalAkad ?? hariIni();
    const akhir = new Date(mulai);
    akhir.setMonth(akhir.getMonth() + (pm?.tenorBulan ?? 12));
    const pks = db.pks.find((x) => x.id === pm?.pksId);
    db.sertifikat.unshift({
      id: ++db.seq.sertifikatId, nomor, permohonanId: t.permohonanId, nomorPermohonan: t.nomorPermohonan, pksId: pm?.pksId,
      pksVersi: pm?.pksVersi, nomorPks: pks?.nomorPks, namaMitra: pks?.namaMitra, kodeCabang: pm?.kodeCabang, asalData: pm?.asalData,
      nik: pm?.nik ?? '', nama: t.namaTerjamin, cif: pm?.cif, plafond: pm?.plafond, coverage: params2?.coverage,
      nilaiPenjaminan: pm?.nilaiPenjaminan ?? 0, tenorBulan: pm?.tenorBulan, tanggalMulai: mulai,
      tanggalAkhir: akhir.toLocaleDateString('sv-SE'), ijk: pm?.ijk, status: 'AKTIF', statusIjk: 'LUNAS',
      klaimParams: params2 && {
        minKolektibilitasKlaim: params2.minKolektibilitasKlaim, minHariTunggakanKlaim: params2.minHariTunggakanKlaim,
        daluwarsaKlaimHari: params2.daluwarsaKlaimHari, formatNomorSkKlaim: params2.formatNomorSkKlaim,
      },
      diterbitkanPada: nowIso(),
    });
    addOutbox(db.outboxSertifikat, 'JurnalFah', fahTopic(), 'sertifikat-ijk-service', {
      jenisTransaksi: 'PENERIMAAN_IJK', referensi: nomor, jumlah: t.jumlahIjk,
    });
    addOutbox(db.outboxSertifikat, 'SertifikatTerbit', 'sertifikat.terbit', 'sertifikat-ijk-service', { nomorSertifikat: nomor });
    return HttpResponse.json({ tagihanId: t.id, status: t.status, referensiBayar: t.referensiBayar, nomorSertifikat: nomor });
  }),
  http.get(`${S}/sertifikat`, ({ request }) => {
    const nik = new URL(request.url).searchParams.get('nik');
    return HttpResponse.json(db.sertifikat.filter((x) => !nik || x.nik === nik));
  }),
  // Nomor berisi "/" → hanya lewat ?nomor= (docs/02 §2). Rute statis didaftarkan sebelum /:id.
  http.get(`${S}/sertifikat/detail`, ({ request }) => {
    const s = db.sertifikat.find((x) => x.nomor === new URL(request.url).searchParams.get('nomor'));
    return s ? HttpResponse.json(s) : problem(404, 'Tidak ditemukan', 'Sertifikat tidak ditemukan');
  }),
  http.get(`${S}/sertifikat/:id/pdf`, ({ params }) => {
    const s = db.sertifikat.find((x) => x.id === Number(params.id));
    if (!s) return problem(404, 'Tidak ditemukan', 'Sertifikat tidak ditemukan');
    return new HttpResponse(
      pdfSederhana('SERTIFIKAT KAFALAH', [
        `Nomor: ${s.nomor}`, `Terjamin: ${s.nama} (NIK ${s.nik})`, `Nilai penjaminan: Rp ${s.nilaiPenjaminan.toLocaleString('id-ID')}`,
        `Masa: ${s.tanggalMulai} s.d. ${s.tanggalAkhir}`, `Penerima jaminan: ${s.namaMitra ?? '-'}`,
      ]),
      { headers: { 'Content-Type': 'application/pdf' } },
    );
  }),
  http.get(`${S}/sertifikat/:id`, ({ params }) => {
    const s = db.sertifikat.find((x) => x.id === Number(params.id));
    return s ? HttpResponse.json(s) : problem(404, 'Tidak ditemukan', 'Sertifikat tidak ditemukan');
  }),
];

const outbox: HttpHandler[] = [http.get(`${S}/outbox`, () => HttpResponse.json(db.outboxSertifikat))];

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
  const batas = Math.min(b.outstandingPokok * Number(paramsAktif(1)?.coverage ?? 0.75), s?.nilaiPenjaminan ?? 0);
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

/** Kunci = "layanan:grup" (GRUP_MOCK di enabled.ts). */
export const handlersByGroup: Record<string, HttpHandler[]> = {
  'originasi:konfigurasi': konfigurasi,
  'originasi:koneksi': koneksi,
  'originasi:permohonan': permohonan,
  'originasi:tugas': tugas,
  'originasi:monitor': monitor,
  'sertifikat:ijk': ijk,
  'sertifikat:tagihan': tagihan,
  'sertifikat:outbox': outbox,
  'klaim:klaim': klaimHandlers,
};
