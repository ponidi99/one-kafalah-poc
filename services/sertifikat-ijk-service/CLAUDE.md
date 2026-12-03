# sertifikat-ijk-service (port 8082, DB `sertifikat_ijk`) – WS-B

Owner of: engine IJK (stateless), tagihan IJK + bayar (simulasi IFG Pay), penerbitan Sertifikat Kafalah + PDF,
jurnal FAH (PIUTANG_IJK, PENERIMAAN_IJK).
Spec: `docs/01-POC-SPEC.md` §4 UC1 steps 6–8, §5.2; contract: `docs/02-API-EVENTS.md` §2 and §4.

Key design points
- `IjkCalculator` is pure Java (no Spring) with unit tests from the §5.2 test vectors. BigDecimal scale 10,
  HALF_UP to rupiah only for final amounts. Return the monthly schedule too.
- Consumer `penjaminan.disetujui` is idempotent (`processed_event`). Creates `tagihan_ijk` BELUM_BAYAR and outbox
  journal PIUTANG_IJK.
- `POST /api/tagihan-ijk/{id}/bayar` → LUNAS → issue certificate in the same transaction → outbox `sertifikat.terbit`
  and journal PENERIMAAN_IJK.
- Certificate number from `formatNomorSertifikat` tokens `{CABANG} {YYYY} {MM} {SEQ6}`; sequence per resolved prefix in
  `nomor_urut` (SELECT … FOR UPDATE).
- FAH topic = Connection Registry `FAH_TOPIC` (GET `${ORIGINASI_URL}/api/koneksi/FAH_TOPIC/aktif`, in-memory cache in
  `FahTopicResolver`, evicted on `config.changed` KONEKSI; registry 404/timeout → `onekafalah.fah.topic-default`, WARN
  once). Resolve the topic when publishing, not when writing the outbox row: journal rows are written with topic
  `FAH_TOPIC` (`OutboxWriter.TOPIC_FAH`) and the publisher stores the real topic on the row once sent.
- Outbox writer/publisher are copied from originasi (commit 8c82cbd) on purpose – no shared library.
- Certificate issuance hook: `app/PenerbitanSertifikat` (called inside the bayar transaction), implemented by
  `PenerbitanSertifikatService` (idempotent per tagihan; mitra/nomor PKS from `GET ${ORIGINASI_URL}/api/pks/{id}`,
  failure → issued without mitra name). Certificate numbers contain '/': endpoints take `?nomor=` or numeric id only.
- PDF: JasperReports 7 `reports/sertifikat_kafalah.jrxml` (JRXML 7 format – see root CLAUDE.md pitfalls), embed DejaVu
  fonts (font extension) so it renders in the OpenShift pod; check the PDF on the Route right after the first deploy.
  Footer text: "Dokumen POC – data dummy".
- COA mapping in `application.yml` (`onekafalah.coa.*`), values in docs/02 §4.
