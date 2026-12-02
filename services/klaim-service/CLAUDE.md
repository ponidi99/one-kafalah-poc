# klaim-service (port 8083, DB `klaim`) – WS-B

Owner of: klaim, validasi klaim (Drools), workflow pemrakarsa–pemutus (Flowable), SK Klaim PDF, jurnal UTANG_KLAIM.
Spec: `docs/01-POC-SPEC.md` §4 UC2, §5.4, §6.2; contract: `docs/02-API-EVENTS.md` §3 and §4.

Key design points
- `sertifikat_ref` is a local read model filled from `sertifikat.terbit` (idempotent via `processed_event`).
  Seed contains the migrated certificate `SK/JKT/202411/000101` so UC2 works even before UC1 runs.
- Validation uses the certificate's `klaim_params` snapshot (PKS version at issuance), not the current PKS.
- Drools `rules/klaim.drl` K01–K06; `POST /api/klaim/validasi` returns the checklist and `nilaiDisetujui`
  = min(nilaiDiajukan, outstandingPokok × coverage, nilaiPenjaminan).
- Approval levels from originasi `GET /api/matriks/levels?proses=KLAIM&nilai=` (Caffeine cache, evict on `config.changed`).
- Flowable process `persetujuanKlaim`: multi-instance sequential user task over `levels`.
- On approval: SK number from `formatNomorSkKlaim` (`{CABANG} {YYYY} {SEQ5}`), PDF `reports/sk_klaim.jrxml`,
  outbox journal UTANG_KLAIM to the active `FAH_TOPIC`, `sertifikat_ref.status = KLAIM`, audit trail.
