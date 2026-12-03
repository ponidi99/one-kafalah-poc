package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.permohonan.Permohonan;
import id.co.pgi.onekafalah.originasi.domain.permohonan.StatusPermohonan;
import id.co.pgi.onekafalah.originasi.domain.persetujuan.Keputusan;
import id.co.pgi.onekafalah.originasi.domain.persetujuan.Persetujuan;
import id.co.pgi.onekafalah.originasi.domain.pks.PksParams;
import id.co.pgi.onekafalah.originasi.infra.persistence.PermohonanRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PersetujuanRepository;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import id.co.pgi.onekafalah.originasi.infra.security.UserContext;
import id.co.pgi.onekafalah.originasi.infra.workflow.PersetujuanWorkflow;
import id.co.pgi.onekafalah.originasi.infra.workflow.PersetujuanWorkflow.TugasAktif;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * Inbox dan keputusan persetujuan berjenjang penjaminan CBC (docs/01 §4 UC1 langkah 4–5, docs/02 §1). Satu transaksi
 * per keputusan: baris {@code persetujuan} + audit + penyelesaian tugas Flowable + (bila proses selesai) status akhir dan
 * outbox {@code penjaminan.disetujui}.
 */
@Service
public class TugasService {

	private static final Logger log = LoggerFactory.getLogger(TugasService.class);

	private final PersetujuanWorkflow workflow;
	private final PermohonanRepository permohonanRepository;
	private final PersetujuanRepository persetujuanRepository;
	private final PksService pksService;
	private final AuditService auditService;
	private final OutboxWriter outboxWriter;
	private final JsonMapper mapper;
	private final Clock clock;

	public TugasService(PersetujuanWorkflow workflow, PermohonanRepository permohonanRepository,
			PersetujuanRepository persetujuanRepository, PksService pksService, AuditService auditService,
			OutboxWriter outboxWriter, JsonMapper mapper, Clock clock) {
		this.workflow = workflow;
		this.permohonanRepository = permohonanRepository;
		this.persetujuanRepository = persetujuanRepository;
		this.pksService = pksService;
		this.auditService = auditService;
		this.outboxWriter = outboxWriter;
		this.mapper = mapper;
		this.clock = clock;
	}

	/** Respons {@code GET /api/tugas} (docs/02 §5). */
	public record TugasView(String taskId, Long permohonanId, String nomorPermohonan, Integer level, String jabatan,
			BigDecimal nilaiPenjaminan, OffsetDateTime dibuatPada) {

		static TugasView dari(TugasAktif t) {
			return new TugasView(t.taskId(), t.permohonanId(), t.nomorPermohonan(), t.level(), t.jabatan(),
					PermohonanService.utuh(t.nilaiPenjaminan()), t.dibuatPada());
		}
	}

	/** Respons {@code POST /api/tugas/{taskId}/selesai}. */
	public record SelesaiView(String taskId, Long permohonanId, String nomorPermohonan, Integer level, String jabatan,
			Keputusan keputusan, StatusPermohonan statusPermohonan, boolean prosesSelesai) {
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
		TugasAktif tugas = workflow.tugas(taskId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
					"Tugas " + taskId + " tidak ditemukan atau sudah selesai."));
		if (!user.hasRole(tugas.jabatan())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Tugas level " + tugas.level() + " hanya dapat diputus oleh role " + tugas.jabatan() + ".");
		}
		Permohonan p = permohonanRepository.findById(tugas.permohonanId())
			.orElseThrow(() -> new IllegalStateException("Permohonan " + tugas.permohonanId() + " tidak ada."));
		if (p.getStatus() != StatusPermohonan.MENUNGGU_PERSETUJUAN) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Permohonan " + p.getNomor() + " berstatus " + p.getStatus() + ".");
		}
		OffsetDateTime sekarang = OffsetDateTime.now(clock);
		String cat = catatan == null || catatan.isBlank() ? null : catatan.trim();
		persetujuanRepository.save(new Persetujuan(p.getId(), tugas.level(), tugas.jabatan(), keputusan, cat,
				user.username(), sekarang));

		StatusPermohonan sebelum = p.getStatus();
		boolean prosesSelesai = workflow.selesaikan(tugas, keputusan);
		if (prosesSelesai) {
			StatusPermohonan hasil = keputusan == Keputusan.TOLAK ? StatusPermohonan.DITOLAK : StatusPermohonan.DISETUJUI;
			p.putuskan(hasil, sekarang);
			permohonanRepository.save(p);
			if (hasil == StatusPermohonan.DISETUJUI) {
				PksService.VersiSnapshot versi = pksService.snapshotVersi(p.getPksVersiId());
				outboxWriter.tulis(PermohonanService.TOPIC_PENJAMINAN_DISETUJUI, String.valueOf(p.getId()),
						"PenjaminanDisetujui", PermohonanService.PenjaminanDisetujui.dari(p, versi.versi(),
								mapper.treeToValue(versi.params(), PksParams.class)));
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
		auditSesudah.put("status", p.getStatus());
		auditService.catat("PERMOHONAN", String.valueOf(p.getId()), "PERSETUJUAN_" + keputusan.name(),
				mapper.writeValueAsString(auditSebelum), mapper.writeValueAsString(auditSesudah));

		log.info("Permohonan {} level {} ({}) {} oleh {} → {}", p.getNomor(), tugas.level(), tugas.jabatan(),
				keputusan, user.username(), p.getStatus());
		return new SelesaiView(taskId, p.getId(), p.getNomor(), tugas.level(), tugas.jabatan(), keputusan,
				p.getStatus(), prosesSelesai);
	}
}
