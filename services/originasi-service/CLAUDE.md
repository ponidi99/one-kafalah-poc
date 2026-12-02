# originasi-service (port 8081, DB `originasi`) – WS-A

Owner of: konfigurasi (PKS berversi, matriks kewenangan, Connection Registry), permohonan penjaminan, workflow
persetujuan (Flowable), rules (Drools), IFG ID client, ODS reader, audit trail, integration log.
Spec: `docs/01-POC-SPEC.md` §4 UC1, §5.1, §5.3, §6; contract: `docs/02-API-EVENTS.md` §1 and §4.

Key design points
- PKS params live in `pks_versi.params` (JSONB) → map to a `PksParams` record; never hard-code thresholds.
- Maker-checker for all configuration via `konfigurasi_draft` (tipe PKS/MATRIKS/KONEKSI). Approver ≠ creator.
  Approve = apply change + `audit_trail` (sebelum/sesudah) + outbox `config.changed`.
- Connection Registry is read through `ConnectionRegistryService` with a Caffeine cache, evicted on approve.
  `IfgIdClient` resolves the base URL per call. `OdsDataSourceManager` rebuilds a HikariDataSource for `ODS_SOURCE`
  when the active version changes (close the old pool). Password = env var named in `secret_ref`.
- Approve a KONEKSI draft only when `hasil_uji.sukses = true` and the test is ≤ 10 minutes old (else HTTP 409).
- Flowable process `persetujuanPenjaminan`: one multi-instance sequential user task over `levels`;
  `candidateGroups=${level.jabatan}`; any TOLAK ends the process as DITOLAK.
- Drools: `rules/permohonan.drl`, facts `Permohonan`, `PksParams`, `SisaUcl`, `BlacklistHit`; collect `HasilRule` list.
- Outbox publisher (@Scheduled 1 s) sends `outbox_event` rows with status BARU, marks TERKIRIM.
- Numbering permohonan: `PRM/{CABANG}/{YYYY}/{SEQ6}` via `nomor_urut` (SELECT … FOR UPDATE).

Normal loop: `./mvnw test` → `bash scripts/ocp/build.sh originasi-service` → curl the Route.
Debug from the IDE (optional, docs/06 §7): `oc scale deploy/originasi-service --replicas=0`, `bash scripts/ocp/port-forward.sh`,
`bash scripts/ocp/registry-mode.sh local`, run with `DB_HOST=localhost KAFKA_BOOTSTRAP=localhost:29092`; afterwards
`registry-mode.sh cluster` and `oc scale deploy/originasi-service --replicas=1`.
