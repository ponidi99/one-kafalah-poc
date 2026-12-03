package id.co.pgi.onekafalah.klaim.app;

import id.co.pgi.onekafalah.klaim.api.dto.KlaimView;
import id.co.pgi.onekafalah.klaim.domain.jurnal.CoaProperties;
import id.co.pgi.onekafalah.klaim.domain.jurnal.JenisTransaksi;
import id.co.pgi.onekafalah.klaim.domain.jurnal.JurnalFah;
import id.co.pgi.onekafalah.klaim.domain.klaim.FormatNomor;
import id.co.pgi.onekafalah.klaim.domain.klaim.Klaim;
import id.co.pgi.onekafalah.klaim.domain.klaim.KlaimParams;
import id.co.pgi.onekafalah.klaim.domain.klaim.StatusKlaim;
import id.co.pgi.onekafalah.klaim.domain.persetujuan.Keputusan;
import id.co.pgi.onekafalah.klaim.domain.persetujuan.PersetujuanKlaim;
import id.co.pgi.onekafalah.klaim.domain.sertifikat.SertifikatRef;
import id.co.pgi.onekafalah.klaim.infra.persistence.KlaimRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.NomorUrutRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.PersetujuanKlaimRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.SertifikatRefRepository;
import id.co.pgi.onekafalah.klaim.infra.security.CurrentUser;
import id.co.pgi.onekafalah.klaim.infra.security.UserContext;
import id.co.pgi.onekafalah.klaim.infra.workflow.PersetujuanKlaimWorkflow;
import id.co.pgi.onekafalah.klaim.infra.workflow.PersetujuanKlaimWorkflow.TugasAktif;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Inbox dan keputusan persetujuan klaim (pemrakarsa → pemutus). Satu transaksi per keputusan: baris
 * {@code persetujuan_klaim} + audit + penyelesaian tugas Flowable + (bila disetujui di level terakhir) nomor SK dari
 * {@code formatNomorSkKlaim} snapshot sertifikat, sertifikat_ref → KLAIM, outbox jurnal UTANG_KLAIM ke topic FAH aktif.
 */
@Service
public class TugasKlaimService {

	private static final Logger log = LoggerFactory.getLogger(TugasKlaimService.class);

	private final PersetujuanKlaimWorkflow workflow;
	private final KlaimRepository klaimRepository;
	private final PersetujuanKlaimRepository persetujuanRepository;
	private final SertifikatRefRepository sertifikatRepository;
	private final ValidasiKlaimService validasiService;
	private final NomorUrutRepository nomorUrut;
	private final OutboxWriter outboxWriter;
	private final CoaProperties coa;
	private final AuditService auditService;
	private final Clock clock;

	public TugasKlaimService(PersetujuanKlaimWorkflow workflow, KlaimRepository klaimRepository,
			PersetujuanKlaimRepository persetujuanRepository, SertifikatRefRepository sertifikatRepository,
			ValidasiKlaimService validasiService, NomorUrutRepository nomorUrut, OutboxWriter outboxWriter,
			CoaProperties coa, AuditService auditService, Clock clock) {
		this.workflow = workflow;
		this.klaimRepository = klaimRepository;
		this.persetujuanRepository = persetujuanRepository;
		this.sertifikatRepository = sertifikatRepository;
		this.validasiService = validasiService;
		this.nomorUrut = nomorUrut;
		this.outboxWriter = outboxWriter;
		this.coa = coa;
		this.auditService = auditService;
		this.clock = clock;
	}

	/** Item {@code GET /api/tugas} (docs/02 §5). */
	public record TugasView(String taskId, Long klaimId, String nomorKlaim, Integer level, String jabatan,
			BigDecimal nilaiKlaim, OffsetDateTime dibuatPada) {

		static TugasView dari(TugasAktif t) {
			return new TugasView(t.taskId(), t.klaimId(), t.nomorKlaim(), t.level(), t.jabatan(),
					KlaimView.utuh(t.nilaiKlaim()), t.dibuatPada());
		}
	}

	/** Respons {@code POST /api/tugas/{taskId}/selesai}. */
	public record SelesaiView(String taskId, Long klaimId, String nomorKlaim, Integer level, String jabatan,
			Keputusan keputusan, StatusKlaim statusKlaim, boolean prosesSelesai, String nomorSk) {
	}

	/** Inbox role: bila {@code role} kosong dipakai role pertama dari header X-Roles. */
	@Transactional(readOnly = true)
	public List<TugasView> inbox(String role) {
		String r = role == null || role.isBlank() ? UserContext.get().roles().stream().findFirst().orElse(null)
				: role.trim().toUpperCase();
		if (r == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Parameter role (atau header X-Roles) wajib diisi.");
		}
		return workflow.tugasUntuk(r).stream().map(TugasView::dari).toList();
	}

	@Transactional
	public SelesaiView selesai(String taskId, Keputusan keputusan, String catatan) {
		CurrentUser user = UserContext.get();
		if (user.isAnonymous()) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Header X-User wajib diisi.");
		}
		String cat = catatan == null || catatan.isBlank() ? null : catatan.trim();
		if (keputusan == Keputusan.TOLAK && cat == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Catatan wajib diisi bila menolak klaim.");
		}
		TugasAktif tugas = workflow.tugas(taskId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
					"Tugas " + taskId + " tidak ditemukan atau sudah selesai."));
		if (!user.hasRole(tugas.jabatan())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Tugas level " + tugas.level() + " hanya dapat diputus oleh role " + tugas.jabatan() + ".");
		}
		Klaim k = klaimRepository.findById(tugas.klaimId())
			.orElseThrow(() -> new IllegalStateException("Klaim " + tugas.klaimId() + " tidak ada."));
		if (k.getStatus() != StatusKlaim.MENUNGGU_PERSETUJUAN) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Klaim " + k.getNomor() + " berstatus " + k.getStatus() + ".");
		}
		OffsetDateTime sekarang = OffsetDateTime.now(clock);
		persetujuanRepository.save(new PersetujuanKlaim(k.getId(), tugas.level(), tugas.jabatan(), keputusan, cat,
				user.username(), sekarang));

		StatusKlaim sebelum = k.getStatus();
		boolean prosesSelesai = workflow.selesaikan(tugas, keputusan);
		if (prosesSelesai) {
			if (keputusan == Keputusan.TOLAK) {
				k.tolak();
			}
			else {
				terbitkanSk(k, sekarang);
			}
		}

		Map<String, Object> auditSebelum = new LinkedHashMap<>();
		auditSebelum.put("status", sebelum);
		auditSebelum.put("level", tugas.level());
		auditSebelum.put("jabatan", tugas.jabatan());
		Map<String, Object> auditSesudah = new LinkedHashMap<>();
		auditSesudah.put("taskId", taskId);
		auditSesudah.put("level", tugas.level());
		auditSesudah.put("jabatan", tugas.jabatan());
		auditSesudah.put("keputusan", keputusan);
		auditSesudah.put("catatan", cat);
		auditSesudah.put("status", k.getStatus());
		auditSesudah.put("nomorSk", k.getNomorSk());
		auditService.catat("KLAIM", String.valueOf(k.getId()), "PERSETUJUAN_" + keputusan.name(), auditSebelum,
				auditSesudah);

		log.info("Klaim {} level {} ({}) {} oleh {} → {}{}", k.getNomor(), tugas.level(), tugas.jabatan(), keputusan,
				user.username(), k.getStatus(), k.getNomorSk() == null ? "" : ", SK " + k.getNomorSk());
		return new SelesaiView(taskId, k.getId(), k.getNomor(), tugas.level(), tugas.jabatan(), keputusan,
				k.getStatus(), prosesSelesai, k.getNomorSk());
	}

	private void terbitkanSk(Klaim k, OffsetDateTime sekarang) {
		SertifikatRef s = sertifikatRepository.findById(k.getNomorSertifikat())
			.orElseThrow(() -> new IllegalStateException("Sertifikat " + k.getNomorSertifikat() + " tidak ada."));
		KlaimParams params = validasiService.params(s);
		FormatNomor f = FormatNomor.resolve(params.formatNomorSkKlaim(), s.getKodeCabang(), sekarang.toLocalDate());
		String nomorSk = f.nomor(nomorUrut.berikutnya(f.prefix()));
		k.setujui(nomorSk);
		s.tandaiKlaim(sekarang);
		JurnalFah jurnal = JurnalFah.dua(JenisTransaksi.UTANG_KLAIM, k.getNomor(), sekarang.toLocalDate(),
				s.getAsalData(), coa.untuk(JenisTransaksi.UTANG_KLAIM), KlaimView.utuh(k.getNilaiDisetujui()));
		outboxWriter.tulis(OutboxWriter.TOPIC_FAH, k.getNomor(), "JurnalFah", jurnal);
	}
}
