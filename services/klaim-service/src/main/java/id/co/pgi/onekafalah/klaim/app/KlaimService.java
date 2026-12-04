package id.co.pgi.onekafalah.klaim.app;

import id.co.pgi.onekafalah.klaim.api.dto.KlaimRequest;
import id.co.pgi.onekafalah.klaim.api.dto.KlaimView;
import id.co.pgi.onekafalah.klaim.app.ValidasiKlaimService.HasilValidasi;
import id.co.pgi.onekafalah.klaim.domain.klaim.FormatNomor;
import id.co.pgi.onekafalah.klaim.domain.klaim.KeputusanKlaim;
import id.co.pgi.onekafalah.klaim.domain.klaim.Klaim;
import id.co.pgi.onekafalah.klaim.domain.klaim.StatusKlaim;
import id.co.pgi.onekafalah.klaim.domain.persetujuan.PersetujuanKlaim;
import id.co.pgi.onekafalah.klaim.domain.sertifikat.SertifikatRef;
import id.co.pgi.onekafalah.klaim.infra.matriks.LevelKewenangan;
import id.co.pgi.onekafalah.klaim.infra.matriks.MatriksClient;
import id.co.pgi.onekafalah.klaim.infra.pdf.SkKlaimData;
import id.co.pgi.onekafalah.klaim.infra.pdf.SkKlaimPdfRenderer;
import id.co.pgi.onekafalah.klaim.infra.persistence.KlaimRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.NomorUrutRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.PersetujuanKlaimRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.SertifikatRefRepository;
import id.co.pgi.onekafalah.klaim.infra.security.CurrentUser;
import id.co.pgi.onekafalah.klaim.infra.security.UserContext;
import id.co.pgi.onekafalah.klaim.infra.workflow.PersetujuanKlaimWorkflow;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pengajuan klaim (docs/01 §4 UC2 langkah 1–3): validasi K01–K06 → simpan → bila lulus mulai Flowable
 * {@code persetujuanKlaim} dengan level dari matriks KLAIM originasi (nilai = nilai disetujui). Gagal validasi →
 * {@code DITOLAK_SISTEM} tanpa proses. Satu transaksi; matriks tidak terbaca → 503 dan tidak ada yang tersimpan.
 */
@Service
public class KlaimService {

	private static final Logger log = LoggerFactory.getLogger(KlaimService.class);

	private final ValidasiKlaimService validasiService;
	private final KlaimRepository klaimRepository;
	private final PersetujuanKlaimRepository persetujuanRepository;
	private final SertifikatRefRepository sertifikatRepository;
	private final NomorUrutRepository nomorUrut;
	private final MatriksClient matriksClient;
	private final PersetujuanKlaimWorkflow workflow;
	private final AuditService auditService;
	private final SkKlaimPdfRenderer renderer;
	private final JsonMapper mapper;
	private final Clock clock;
	private final String formatNomorKlaim;

	public KlaimService(ValidasiKlaimService validasiService, KlaimRepository klaimRepository,
			PersetujuanKlaimRepository persetujuanRepository, SertifikatRefRepository sertifikatRepository,
			NomorUrutRepository nomorUrut, MatriksClient matriksClient, PersetujuanKlaimWorkflow workflow,
			AuditService auditService, SkKlaimPdfRenderer renderer, JsonMapper mapper, Clock clock,
			@Value("${onekafalah.klaim.format-nomor}") String formatNomorKlaim) {
		this.validasiService = validasiService;
		this.klaimRepository = klaimRepository;
		this.persetujuanRepository = persetujuanRepository;
		this.sertifikatRepository = sertifikatRepository;
		this.nomorUrut = nomorUrut;
		this.matriksClient = matriksClient;
		this.workflow = workflow;
		this.auditService = auditService;
		this.renderer = renderer;
		this.mapper = mapper;
		this.clock = clock;
		this.formatNomorKlaim = formatNomorKlaim;
	}

	public record PdfSk(String nomorSk, byte[] isi) {

		public String namaFile() {
			return "SK-Klaim-" + nomorSk.replaceAll("[^A-Za-z0-9]+", "-") + ".pdf";
		}
	}

	@Transactional
	public KlaimView ajukan(KlaimRequest req) {
		CurrentUser user = UserContext.get();
		if (user.isAnonymous()) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Header X-User wajib diisi.");
		}
		HasilValidasi v = validasiService.validasi(req);
		SertifikatRef s = v.sertifikat();
		KeputusanKlaim k = v.keputusan();
		List<LevelKewenangan> levels = null;
		if (k.isLulus()) {
			if (klaimRepository.existsByNomorSertifikatAndStatus(s.getNomor(), StatusKlaim.MENUNGGU_PERSETUJUAN)) {
				throw new ResponseStatusException(HttpStatus.CONFLICT,
						"Sertifikat " + s.getNomor() + " sudah memiliki klaim yang menunggu persetujuan.");
			}
			try {
				levels = matriksClient.levels(k.getNilaiDisetujui());
			}
			catch (RuntimeException ex) {
				throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
						"Matriks kewenangan KLAIM tidak dapat dibaca dari originasi: " + ex.getMessage(), ex);
			}
		}
		OffsetDateTime sekarang = OffsetDateTime.now(clock);
		FormatNomor f = FormatNomor.resolve(formatNomorKlaim, s.getKodeCabang(), sekarang.toLocalDate());
		String nomor = f.nomor(nomorUrut.berikutnya(f.prefix()));
		Klaim klaim = klaimRepository.save(new Klaim(nomor, s.getNomor(), req.kolektibilitas(), req.hariTunggakan(),
				req.tanggalWanprestasi(), req.outstandingPokok(), req.nilaiDiajukan(), k.getNilaiDisetujui(),
				mapper.writeValueAsString(k.getChecklist()), k.isLulus(), user.username(), sekarang));
		if (levels != null) {
			klaim.mulaiProses(workflow.mulai(klaim.getId(), nomor, k.getNilaiDisetujui(), levels));
		}
		Map<String, Object> sesudah = new LinkedHashMap<>();
		sesudah.put("nomor", nomor);
		sesudah.put("nomorSertifikat", s.getNomor());
		sesudah.put("status", klaim.getStatus());
		sesudah.put("nilaiDiajukan", req.nilaiDiajukan());
		sesudah.put("nilaiDisetujui", k.getNilaiDisetujui());
		sesudah.put("checklist", k.getChecklist());
		sesudah.put("levels", levels);
		auditService.catat("KLAIM", String.valueOf(klaim.getId()), "AJUKAN", null, sesudah);
		log.info("Klaim {} atas {} diajukan oleh {} → {} ({} level)", nomor, s.getNomor(), user.username(),
				klaim.getStatus(), levels == null ? 0 : levels.size());
		return KlaimView.dari(klaim, List.of(), mapper);
	}

	@Transactional(readOnly = true)
	public List<KlaimView> daftar() {
		return klaimRepository.findAllByOrderByIdDesc()
			.stream()
			.map(k -> KlaimView.dari(k, persetujuanRepository.findByKlaimIdOrderByLevelAscIdAsc(k.getId()), mapper))
			.toList();
	}

	@Transactional(readOnly = true)
	public KlaimView detail(Long id) {
		Klaim k = cari(id);
		return KlaimView.dari(k, persetujuanRepository.findByKlaimIdOrderByLevelAscIdAsc(id), mapper);
	}

	/** PDF SK dirender saat diminta dari data klaim + sertifikat + riwayat. 409 bila klaim belum disetujui. */
	@Transactional(readOnly = true)
	public PdfSk skPdf(Long id) {
		Klaim k = cari(id);
		if (k.getStatus() != StatusKlaim.DISETUJUI || k.getNomorSk() == null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Klaim " + k.getNomor() + " berstatus " + k.getStatus() + "; SK hanya untuk klaim DISETUJUI.");
		}
		SertifikatRef s = sertifikatRepository.findById(k.getNomorSertifikat())
			.orElseThrow(() -> new IllegalStateException("Sertifikat " + k.getNomorSertifikat() + " tidak ada."));
		List<PersetujuanKlaim> riwayat = persetujuanRepository.findByKlaimIdOrderByLevelAscIdAsc(id);
		LocalDate tanggalSk = riwayat.isEmpty() ? LocalDate.now(clock)
				: riwayat.getLast().getDiputusPada().atZoneSameInstant(clock.getZone()).toLocalDate();
		SkKlaimData d = new SkKlaimData(k.getNomorSk(), k.getNomor(), s.getNomor(), s.getNamaTerjamin(), s.getNik(),
				s.getKodeCabang(), s.getAsalData(), k.getKolektibilitas(), k.getHariTunggakan(),
				k.getTanggalWanprestasi(), k.getOutstandingPokok(), s.getCoverage(), s.getNilaiPenjaminan(),
				k.getNilaiDiajukan(), k.getNilaiDisetujui(), tanggalSk,
				riwayat.stream()
					.map(p -> new SkKlaimData.Persetujuan(p.getLevel(), p.getJabatan(), p.getKeputusan().name(),
							p.getDiputusOleh()))
					.toList());
		return new PdfSk(k.getNomorSk(), renderer.render(d));
	}

	private Klaim cari(Long id) {
		return klaimRepository.findById(id)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Klaim id " + id + " tidak ditemukan."));
	}
}
